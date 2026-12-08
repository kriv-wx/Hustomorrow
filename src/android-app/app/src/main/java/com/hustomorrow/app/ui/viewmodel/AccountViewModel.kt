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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountState(
    val user: User? = null,
    val options: Options = Options(),
    val subscriptions: Set<Long> = emptySet(),
    val followedClubs: List<Club> = emptyList(),
    val followedMentors: List<Mentor> = emptyList(),
    val followedClubIds: Set<Long> = emptySet(),
    val followedMentorIds: Set<Long> = emptySet(),
    val busy: Boolean = false,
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
    private val mutableAccount = MutableStateFlow(AccountState())
    val account = mutableAccount.asStateFlow()
    private val mutableSetup = MutableStateFlow(SetupState())
    val setup = mutableSetup.asStateFlow()

    private val setupLoader = PageLoader(viewModelScope) { page ->
        val selection = setup.value
        repository.events(page, EventFilter(college = selection.college.takeIf { selection.recommendedOnly }))
    }
    val setupEvents = setupLoader.state
    val hasSession get() = repository.hasSession

    fun enter(onReady: (Boolean) -> Unit) = action {
        val user = if (repository.hasSession) repository.me() else repository.startSession()
        val options = repository.options()
        val subscriptions = repository.subscriptions()
        val follows = repository.follows()
        mutableAccount.update {
            it.copy(user = user, options = options, subscriptions = subscriptions).withFollows(follows)
        }
        if (!repository.isOnboarded) resetSetup()
        onReady(repository.isOnboarded)
    }

    fun resetSetup() {
        val current = account.value
        mutableSetup.value = SetupState(current.user?.college, current.subscriptions)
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

    fun toggleSubscription(id: Long) = action {
        val current = repository.subscriptions()
        val next = if (id in current) current - id else current + id
        val subscriptions = repository.saveSubscriptions(next)
        mutableAccount.update { it.copy(subscriptions = subscriptions) }
        notify(if (id in subscriptions) "已订阅" else "已取消订阅")
    }

    fun toggleClubFollow(id: Long) = action {
        val current = account.value
        val clubIds = if (id in current.followedClubIds) {
            current.followedClubIds - id
        } else {
            current.followedClubIds + id
        }
        val follows = repository.saveFollows(clubIds, current.followedMentorIds)
        mutableAccount.update { it.withFollows(follows) }
        notify(if (id in follows.club_ids) "已关注团队" else "已取消关注团队")
    }

    fun toggleMentorFollow(id: Long) = action {
        val current = account.value
        val mentorIds = if (id in current.followedMentorIds) {
            current.followedMentorIds - id
        } else {
            current.followedMentorIds + id
        }
        val follows = repository.saveFollows(current.followedClubIds, mentorIds)
        mutableAccount.update { it.withFollows(follows) }
        notify(if (id in follows.mentor_ids) "已关注导师" else "已取消关注导师")
    }

    fun saveProfile(nickname: String, studentId: String, college: String?, onDone: () -> Unit) = action {
        val user = repository.updateProfile(nickname.trim().ifBlank { null }, studentId.trim().ifBlank { null }, college)
        mutableAccount.update { it.copy(user = user) }
        notify("个人资料已保存")
        onDone()
    }

    fun logout(onDone: () -> Unit) = action {
        repository.logout()
        mutableAccount.value = AccountState(busy = true)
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
