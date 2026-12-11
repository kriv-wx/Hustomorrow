package com.hustomorrow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.data.EventFilter
import com.hustomorrow.app.data.FollowState
import com.hustomorrow.app.data.Mentor
import com.hustomorrow.app.data.Options
import com.hustomorrow.app.data.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

data class AccountState(
    val user: User? = null,
    val options: Options = Options(),
    val subscriptions: Set<Long> = emptySet(),
    val followedClubs: List<Club> = emptyList(),
    val followedMentors: List<Mentor> = emptyList(),
    val followedClubIds: Set<Long> = emptySet(),
    val followedMentorIds: Set<Long> = emptySet(),
    val busy: Boolean = false,
    val reminderLeadDays: Int = 1,
    val reminderOverrides: Map<Long, Int> = emptyMap(),
    val subscriptionRevision: Int = 0,
    val lastCheckInDate: String? = null,
    val checkInStreak: Int = 0,
)

data class SetupState(
    val college: String? = null,
    val selectedEvents: Set<Long> = emptySet(),
    val recommendedOnly: Boolean = true,
)

class AccountViewModel(
    private val repository: AppRepository,
    private val notify: (String) -> Unit,
) : ViewModel() {
    private val mutableAccount = MutableStateFlow(
        AccountState(
            reminderLeadDays = repository.reminderLeadDays(),
            reminderOverrides = repository.reminderOverrides(),
        ),
    )
    val account = mutableAccount.asStateFlow()
    private val mutableSetup = MutableStateFlow(SetupState())
    val setup = mutableSetup.asStateFlow()
    private val subscriptionGate = Mutex()
    private val followGate = Mutex()
    private var sessionEpoch = 0
    private var subscriptionDone: ((Boolean) -> Unit)? = null

    private val setupLoader = PageLoader(viewModelScope) { page ->
        val selection = setup.value
        repository.events(page, EventFilter(college = selection.college.takeIf { selection.recommendedOnly }))
    }
    val setupEvents = setupLoader.state
    val hasSession get() = repository.hasSession

    fun enter(onReady: (Boolean) -> Unit) = action {
        coroutineScope {
            val optionsDeferred = async { repository.options() }
            val user: User
            val subscriptions: Set<Long>
            val follows: FollowState
            if (repository.hasSession) {
                val me = async { repository.me() }
                val subs = async { repository.subscriptions() }
                val followed = async { repository.follows() }
                user = me.await()
                subscriptions = subs.await()
                follows = followed.await()
            } else {
                user = repository.startSession()
                val subs = async { repository.subscriptions() }
                val followed = async { repository.follows() }
                subscriptions = subs.await()
                follows = followed.await()
            }
            mutableAccount.update {
                it.copy(
                    user = user,
                    options = optionsDeferred.await(),
                    subscriptions = subscriptions,
                    lastCheckInDate = repository.lastCheckInDate(user.id),
                    checkInStreak = repository.checkInStreak(user.id),
                ).withFollows(follows)
            }
        }
        if (!repository.isOnboarded) resetSetup()
        onReady(repository.isOnboarded)
    }

    fun resetSetup() {
        val current = account.value
        mutableSetup.value = SetupState(current.user?.college, current.subscriptions)
    }

    fun checkIn() {
        val current = account.value
        val user = current.user ?: return
        val zone = ZoneId.of("Asia/Shanghai")
        val today = LocalDate.now(zone)
        val todayText = today.toString()
        if (current.lastCheckInDate == todayText) return
        val previous = current.lastCheckInDate?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        val streak = if (previous?.plusDays(1) == today) current.checkInStreak + 1 else 1
        repository.saveCheckIn(user.id, todayText, streak)
        mutableAccount.update {
            it.copy(lastCheckInDate = todayText, checkInStreak = streak)
        }
        notify("已连续打卡 $streak 天")
    }

    fun selectCollege(college: String) = mutableSetup.update { it.copy(college = college) }
    fun loadSetupEvents() = setupLoader.reload()
    fun moreSetupEvents() = setupLoader.more()

    fun selectSetupScope(recommendedOnly: Boolean) {
        if (setup.value.recommendedOnly == recommendedOnly) return
        mutableSetup.update { it.copy(recommendedOnly = recommendedOnly) }
        loadSetupEvents()
    }

    fun toggleSetupEvent(id: Long) = mutableSetup.update {
        val selected = it.selectedEvents
        it.copy(selectedEvents = if (id in selected) selected - id else selected + id)
    }

    fun finishSetup(onDone: () -> Unit) = action {
        val selection = setup.value
        val college = selection.college ?: return@action
        if (college != account.value.user?.college) {
            val user = repository.updateCollege(college)
            mutableAccount.update { it.copy(user = user) }
        }
        val subscriptions = repository.saveSubscriptions(selection.selectedEvents)
        mutableAccount.update { it.copy(subscriptions = subscriptions) }
        repository.finishOnboarding()
        onDone()
    }

    /** 先改本地勾选，书签立刻动；保存按最后一次勾选排队写回。 */
    fun toggleSubscription(id: Long, onDone: (Boolean) -> Unit = {}) {
        mutableAccount.update { current ->
            val next = if (id in current.subscriptions) current.subscriptions - id else current.subscriptions + id
            current.copy(subscriptions = next)
        }
        subscriptionDone = onDone
        viewModelScope.launch { flushSubscriptions() }
    }

    private suspend fun flushSubscriptions() = subscriptionGate.withLock {
        while (true) {
            val epoch = sessionEpoch
            val target = account.value.subscriptions
            var ok = true
            try {
                val saved = repository.saveSubscriptions(target)
                if (epoch != sessionEpoch) return@withLock
                if (account.value.subscriptions != target) continue
                mutableAccount.update {
                    it.copy(subscriptions = saved, subscriptionRevision = it.subscriptionRevision + 1)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (epoch != sessionEpoch) return@withLock
                ok = false
                notify(e.userMessage())
                val changed = account.value.subscriptions != target
                val remote = runCatching { repository.subscriptions() }.getOrNull()
                if (remote != null && epoch == sessionEpoch && !changed) {
                    mutableAccount.update { it.copy(subscriptions = remote) }
                }
                if (!changed) {
                    subscriptionDone?.invoke(false)
                    subscriptionDone = null
                    return@withLock
                }
                continue
            }
            if (epoch != sessionEpoch) return@withLock
            val done = subscriptionDone
            subscriptionDone = null
            done?.invoke(ok)
            if (subscriptionDone != null || account.value.subscriptions != target) continue
            return@withLock
        }
    }

    fun toggleClubFollow(id: Long) {
        mutableAccount.update { current ->
            val ids = if (id in current.followedClubIds) current.followedClubIds - id else current.followedClubIds + id
            current.copy(
                followedClubIds = ids,
                followedClubs = current.followedClubs.filter { it.id in ids },
            )
        }
        persistFollows()
    }

    fun toggleMentorFollow(id: Long) {
        mutableAccount.update { current ->
            val ids = if (id in current.followedMentorIds) {
                current.followedMentorIds - id
            } else {
                current.followedMentorIds + id
            }
            current.copy(
                followedMentorIds = ids,
                followedMentors = current.followedMentors.filter { it.id in ids },
            )
        }
        persistFollows()
    }

    private fun persistFollows() {
        viewModelScope.launch {
            followGate.withLock {
                while (true) {
                    val epoch = sessionEpoch
                    val current = account.value
                    val clubs = current.followedClubIds
                    val mentors = current.followedMentorIds
                    try {
                        val saved = repository.saveFollows(clubs, mentors)
                        if (epoch != sessionEpoch) return@withLock
                        val latest = account.value
                        if (latest.followedClubIds != clubs || latest.followedMentorIds != mentors) continue
                        mutableAccount.update { it.withFollows(saved) }
                        return@withLock
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (epoch != sessionEpoch) return@withLock
                        notify(e.userMessage())
                        val remote = runCatching { repository.follows() }.getOrNull()
                        if (remote != null && epoch == sessionEpoch) mutableAccount.update { it.withFollows(remote) }
                        return@withLock
                    }
                }
            }
        }
    }

    fun setReminderLeadDays(days: Int) {
        val value = days.coerceIn(-1, 30)
        repository.setReminderLeadDays(value)
        mutableAccount.update { it.copy(reminderLeadDays = value) }
    }

    fun setReminderOverride(id: Long, days: Int?) {
        val value = days?.coerceIn(-1, 30)
        repository.setReminderOverride(id, value)
        mutableAccount.update { state ->
            val next = state.reminderOverrides.toMutableMap()
            if (value == null) next.remove(id) else next[id] = value
            state.copy(reminderOverrides = next)
        }
    }

    fun saveProfile(
        nickname: String,
        studentId: String,
        college: String?,
        avatarData: String?,
        onDone: () -> Unit,
    ) = action {
        val user = repository.updateProfile(
            nickname.trim().ifBlank { null },
            studentId.trim().ifBlank { null },
            college,
            avatarData,
        )
        mutableAccount.update { it.copy(user = user) }
        notify("个人资料已保存")
        onDone()
    }

    fun saveNameCardStyle(value: String, onDone: () -> Unit) = action {
        val user = repository.updateNameCardStyle(value)
        mutableAccount.update { it.copy(user = user) }
        onDone()
    }

    fun logout(onDone: () -> Unit) = action {
        sessionEpoch++
        subscriptionDone = null
        repository.logout()
        mutableAccount.value = AccountState(
            busy = true,
            reminderLeadDays = repository.reminderLeadDays(),
            reminderOverrides = repository.reminderOverrides(),
        )
        mutableSetup.value = SetupState()
        onDone()
    }

    private fun action(block: suspend () -> Unit) {
        if (account.value.busy) return
        mutableAccount.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notify(e.userMessage())
            } finally {
                mutableAccount.update { it.copy(busy = false) }
            }
        }
    }
}

private fun AccountState.withFollows(value: FollowState) = copy(
    followedClubIds = value.club_ids.toSet(),
    followedMentorIds = value.mentor_ids.toSet(),
    followedClubs = value.clubs,
    followedMentors = value.mentors,
)
