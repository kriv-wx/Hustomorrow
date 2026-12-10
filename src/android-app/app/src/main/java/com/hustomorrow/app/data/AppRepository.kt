package com.hustomorrow.app.data

import com.google.gson.JsonObject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import retrofit2.Response

class ApiFailure(val status: Int, message: String) : Exception(message)

class AppRepository(private val store: SessionStore, private val api: ApiService) {
    private val sessionLock = Mutex()

    val hasSession get() = store.tokens() != null
    val isOnboarded get() = store.isOnboarded()

    suspend fun startSession(): User = sessionLock.withLock { guestLogin().user }

    fun finishOnboarding() = store.finishOnboarding()

    fun reminderLeadDays() = store.reminderLeadDays()

    fun setReminderLeadDays(days: Int) = store.setReminderLeadDays(days)

    fun reminderOverrides() = store.reminderOverrides()

    fun setReminderOverride(id: Long, days: Int?) = store.setReminderOverride(id, days)

    suspend fun logout() = sessionLock.withLock {
        val result = api.logout()
        if (!result.isSuccessful && result.code() != 401) throw result.failure()
        store.clearSession()
    }

    private suspend fun guestLogin(): TokenResponse =
        api.guestLogin(GuestRequest(store.deviceId())).required().also(store::saveSession)

    private suspend fun <T> authenticated(call: suspend () -> Response<T>): T {
        val previous = store.tokens() ?: throw ApiFailure(401, "请先以游客身份进入")
        val result = call()
        if (result.code() != 401) return result.required()
        result.errorBody()?.close()

        sessionLock.withLock {
            val current = store.tokens() ?: throw ApiFailure(401, "请先以游客身份进入")
            if (current == previous) {
                val refresh = api.refresh(RefreshRequest(current.refresh))
                if (refresh.code() == 401) {
                    refresh.errorBody()?.close()
                    guestLogin()
                } else {
                    store.saveSession(refresh.required())
                }
            }
        }
        return call().required()
    }

    suspend fun options() = api.options().required()
    suspend fun me() = authenticated { api.me() }
    suspend fun updateCollege(college: String) = authenticated {
        api.updateMe(JsonObject().apply { addProperty("college", college) })
    }

    suspend fun updateProfile(nickname: String?, studentId: String?, college: String?) = authenticated {
        api.updateMe(JsonObject().apply {
            addProperty("nickname", nickname)
            addProperty("student_id", studentId)
            addProperty("college", college)
        })
    }
    suspend fun subscriptions() = authenticated { api.getSubscriptions() }.competition_ids.toSet()
    suspend fun saveSubscriptions(ids: Set<Long>) =
        authenticated { api.putSubscriptions(SubscriptionsPayload(ids.sorted())) }.competition_ids.toSet()

    suspend fun follows() = authenticated { api.getFollows() }

    suspend fun saveFollows(clubIds: Set<Long>, mentorIds: Set<Long>) =
        authenticated {
            api.putFollows(FollowPayload(clubIds.sorted(), mentorIds.sorted()))
        }

    suspend fun subscribedEvents(page: Int) = authenticated {
        api.competitions(page = page, subscribed = true)
    }

    suspend fun events(page: Int = 1, filter: EventFilter = EventFilter(), pageSize: Int = 20) =
        api.competitions(
            page = page, pageSize = pageSize, eventType = filter.type, category = filter.category,
            college = filter.college, q = filter.query.trim().ifEmpty { null },
            deadlineStatus = filter.deadline, sort = filter.sort,
        ).required()

    suspend fun event(id: Long) = api.competition(id).required()
    suspend fun recommended() = authenticated { api.recommended(8) }
    suspend fun feedback(id: Long, reason: String, detail: String) = authenticated {
        api.feedback(id, FeedbackCreate(reason, detail.trim().ifEmpty { null }))
    }

    suspend fun mentors(page: Int, query: String, college: String?) =
        api.mentors(page = page, q = query.trim().ifEmpty { null }, college = college).required()
    suspend fun mentor(id: Long) = api.mentor(id).required()
    suspend fun clubs(page: Int, query: String, category: String?) =
        api.clubs(page = page, category = category, q = query.trim().ifEmpty { null }).required()
    suspend fun clubLogo(url: String?) = ClubLogoSource.load(url)

    private fun <T> Response<T>.required(): T =
        if (isSuccessful) body() ?: throw ApiFailure(code(), "服务器返回了空响应") else throw failure()

    private fun Response<*>.failure(): ApiFailure {
        val raw = errorBody()?.use { it.string() }
        val message = runCatching {
            JSONObject(raw.orEmpty()).optJSONObject("detail")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return ApiFailure(code(), message ?: "请求失败（${code()}）")
    }
}

data class EventFilter(
    val query: String = "",
    val type: String? = null,
    val category: String? = null,
    val college: String? = null,
    val deadline: String? = null,
    val sort: String = "deadline",
)
