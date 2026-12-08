package com.hustomorrow.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response

class AppRepository(private val store: SessionStore) {

    /** 启动时确保有会话：无 access_token 则用设备 UUID 游客登入。 */
    suspend fun ensureSession(): Boolean = withContext(Dispatchers.IO) {
        val token = store.accessToken()
        if (!token.isNullOrBlank()) {
            AuthHolder.accessToken = token
            AuthHolder.refreshToken = store.refreshToken()
            AuthHolder.deviceId = store.deviceId()
            val validation = try {
                ApiClient.api.me()
            } catch (_: Exception) {
                null
            }
            if (validation?.isSuccessful == true) {
                true
            } else {
                store.saveTokens(null, null)
                guestLogin()
            }
        } else {
            guestLogin()
        }
    }

    private suspend fun guestLogin(): Boolean {
        val deviceId = store.deviceId()
        AuthHolder.deviceId = deviceId
        return try {
            val resp = ApiClient.api.guestLogin(GuestRequest(deviceId))
            val body = resp.body()
            if (resp.isSuccessful && body != null && body.access_token.isNotBlank()) {
                store.saveTokens(body.access_token, body.refresh_token)
                body.device_id?.let { store.setDeviceId(it) }
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    /** 执行需要登录的请求；401 时 Authenticator 已尝试 refresh，仍失败则重新游客登入后重试一次。 */
    suspend fun <T> authed(call: suspend () -> Response<T>): T? = withContext(Dispatchers.IO) {
        var resp = call()
        if (resp.code() == 401) {
            if (AuthHolder.accessToken == null) {
                if (!guestLogin()) return@withContext null
            }
            resp = call()
        }
        if (resp.isSuccessful) resp.body() else null
    }

    suspend fun loadOptions(): Options? = authed { ApiClient.api.options() }

    suspend fun loadMe(): User? = authed { ApiClient.api.me() }

    suspend fun updateMe(college: String?, nickname: String? = null): User? =
        authed { ApiClient.api.updateMe(UserUpdate(college = college, nickname = nickname)) }

    suspend fun loadSubscriptions(): List<Long> =
        authed { ApiClient.api.getSubscriptions() }?.competition_ids ?: emptyList()

    suspend fun saveSubscriptions(ids: List<Long>): List<Long> =
        authed { ApiClient.api.putSubscriptions(SubscriptionsPayload(ids)) }?.competition_ids ?: emptyList()

    suspend fun loadCompetitions(
        query: String? = null,
        subscribed: Boolean = false,
        category: String? = null,
        college: String? = null,
        eventType: String? = null,
    ): List<Competition> {
        val page = authed {
            ApiClient.api.competitions(
                page = 1, pageSize = 50, category = category, college = college,
                eventType = eventType, q = query, sort = "deadline", subscribed = subscribed,
            )
        }
        return page?.items ?: emptyList()
    }

    suspend fun loadCompetition(id: Long): Competition? = authed { ApiClient.api.competition(id) }

    suspend fun loadRecommended(): List<Competition> =
        authed { ApiClient.api.recommended(20) } ?: emptyList()

    suspend fun submitFeedback(id: Long, reason: String, detail: String?): FeedbackOut? =
        authed { ApiClient.api.feedback(id, FeedbackCreate(reason, detail)) }

    suspend fun loadMentors(query: String? = null, college: String? = null): List<Mentor> {
        val page = authed {
            ApiClient.api.mentors(page = 1, pageSize = 50, college = college, q = query)
        }
        return page?.items ?: emptyList()
    }

    suspend fun loadClubs(): List<Club> = authed { ApiClient.api.clubs() }?.items ?: emptyList()
}
