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

    fun lastCheckInDate(userId: Long) = store.lastCheckInDate(userId)

    fun checkInStreak(userId: Long) = store.checkInStreak(userId)

    fun saveCheckIn(userId: Long, date: String, streak: Int) =
        store.saveCheckIn(userId, date, streak)

    suspend fun logout() = sessionLock.withLock {
        val result = api.logout()
        if (!result.isSuccessful && result.code() != 401) throw result.failure()
        store.clearSession()
    }

    private suspend fun guestLogin(): TokenResponse =
        api.guestLogin(GuestRequest(store.deviceId())).required().also(store::saveSession)

    private suspend fun <T> authenticatedResponse(call: suspend () -> Response<T>): Response<T> {
        val previous = store.tokens() ?: throw ApiFailure(401, "请先以游客身份进入")
        val result = call()
        if (result.code() != 401) return result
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
        return call()
    }

    private suspend fun <T> authenticated(call: suspend () -> Response<T>): T =
        authenticatedResponse(call).required()

    private suspend fun <T> authenticatedEmpty(call: suspend () -> Response<T>) {
        val result = authenticatedResponse(call)
        if (!result.isSuccessful) throw result.failure()
        result.errorBody()?.close()
    }

    suspend fun options() = api.options().required()
    suspend fun me() = authenticated { api.me() }
    suspend fun exchangeSupabase(accessToken: String): TokenResponse {
        if (hasSession) me()
        return api.exchangeSupabase(SupabaseExchangeRequest(accessToken)).required().also(store::saveSession)
    }
    suspend fun updateCollege(college: String) = authenticated {
        api.updateMe(JsonObject().apply { addProperty("college", college) })
    }

    suspend fun updateProfile(
        nickname: String?,
        studentId: String?,
        college: String?,
        avatarData: String?,
    ) = authenticated {
        api.updateMe(JsonObject().apply {
            addProperty("nickname", nickname)
            addProperty("student_id", studentId)
            addProperty("college", college)
            addProperty("avatar_data", avatarData)
        })
    }
    suspend fun updateNameCardStyle(value: String) = authenticated {
        api.updateMe(JsonObject().apply { addProperty("name_card_style", value) })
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
    suspend fun clubs(page: Int, query: String, category: String?, college: String?) =
        api.clubs(page = page, category = category, college = college, q = query.trim().ifEmpty { null }).required()
    suspend fun clubLogo(url: String?) = ClubLogoSource.load(url)

    suspend fun teamRecruitments(page: Int = 1, query: String = "", status: String? = null) =
        authenticated {
            api.teamRecruitments(
                page = page,
                pageSize = 50,
                status = status,
                query = query.trim().ifEmpty { null },
            )
        }

    suspend fun createTeamRecruitment(body: TeamRecruitmentRequest) =
        authenticated { api.createTeamRecruitment(body) }

    suspend fun teamRecruitment(id: Long) = authenticated { api.teamRecruitment(id) }

    suspend fun updateTeamRecruitment(id: Long, body: TeamRecruitmentRequest) =
        authenticated { api.updateTeamRecruitment(id, body) }

    suspend fun updateTeamDashboard(
        id: Long,
        selfIntro: String?,
        contacts: List<TeamContact>?,
    ) = authenticated {
        val body = JsonObject()
        selfIntro?.let { body.addProperty("self_intro", it) }
        contacts?.let { values ->
            body.add(
                "contacts",
                com.google.gson.JsonArray().apply {
                    values.forEach { contact ->
                        add(JsonObject().apply {
                            addProperty("type", contact.type)
                            addProperty("value", contact.value)
                        })
                    }
                },
            )
        }
        api.updateTeamDashboard(id, body)
    }

    suspend fun deleteTeamRecruitment(id: Long) {
        authenticatedEmpty { api.deleteTeamRecruitment(id) }
    }

    suspend fun respondToTeam(id: Long, body: TeamResponseCreate) =
        authenticated { api.respondToTeamRecruitment(id, body) }

    suspend fun updateMyTeamResponse(id: Long, body: TeamResponseCreate) =
        authenticated { api.updateMyTeamRecruitmentResponse(id, body) }

    suspend fun withdrawTeamResponse(responseId: Long) {
        authenticatedEmpty { api.withdrawTeamResponse(responseId) }
    }

    suspend fun removeTeamMember(id: Long, memberId: Long) =
        authenticated { api.removeTeamMember(id, memberId) }

    suspend fun myTeams() = authenticated { api.myTeams() }

    suspend fun createTeam(body: TeamCreateRequest) =
        authenticated { api.createTeam(body) }

    suspend fun teamDashboard(id: Long) = authenticated { api.teamDashboard(id) }

    suspend fun updateTeam(id: Long, body: TeamUpdateRequest) =
        authenticated { api.updateTeam(id, body) }

    suspend fun dissolveTeam(id: Long) {
        authenticatedEmpty { api.dissolveTeam(id) }
    }

    suspend fun removeTeamWorkspaceMember(id: Long, memberId: Long) =
        authenticated { api.removeTeamWorkspaceMember(id, memberId) }

    suspend fun leaveTeam(id: Long) {
        authenticatedEmpty { api.leaveTeam(id) }
    }

    suspend fun teamResponses(id: Long) = authenticated { api.teamRecruitmentResponses(id) }

    suspend fun incomingTeamApplications() = authenticated { api.incomingTeamApplications() }

    suspend fun experiences(query: String = "") = authenticated {
        api.experiences(query = query.trim().ifEmpty { null })
    }

    suspend fun createExperience(body: ExperienceRequest) =
        authenticated { api.createExperience(body) }

    suspend fun myExperiences() = authenticated { api.myExperiences() }

    suspend fun updateExperience(id: Long, body: ExperienceRequest) =
        authenticated { api.updateExperience(id, body) }

    suspend fun deleteExperience(id: Long) {
        authenticatedEmpty { api.deleteExperience(id) }
    }

    suspend fun toggleExperienceLike(id: Long) =
        authenticated { api.toggleExperienceLike(id) }

    suspend fun announcements() = authenticated { api.announcements() }

    suspend fun acceptTeamResponse(id: Long, responseId: Long) =
        authenticated { api.acceptTeamResponse(id, responseId) }

    suspend fun rejectTeamResponse(id: Long, responseId: Long) {
        authenticatedEmpty { api.rejectTeamResponse(id, responseId) }
    }

    suspend fun playerResumes(query: String = "") = authenticated {
        api.playerResumes(query = query.trim().ifEmpty { null })
    }

    suspend fun myPlayerResumes() = authenticated { api.myPlayerResumes() }

    suspend fun createPlayerResume(body: PlayerResumeRequest) =
        authenticated { api.createPlayerResume(body) }

    suspend fun updatePlayerResume(id: Long, body: PlayerResumeRequest) =
        authenticated { api.updatePlayerResume(id, body) }

    suspend fun deletePlayerResume(id: Long) {
        authenticatedEmpty { api.deletePlayerResume(id) }
    }

    suspend fun invitePlayerResume(id: Long, body: ResumeInvitationRequest) =
        authenticated { api.invitePlayerResume(id, body) }

    suspend fun myResumeInvitations() =
        authenticated { api.myResumeInvitations() }

    suspend fun acceptResumeInvitation(id: Long) =
        authenticated { api.acceptResumeInvitation(id) }

    suspend fun rejectResumeInvitation(id: Long) {
        authenticatedEmpty { api.rejectResumeInvitation(id) }
    }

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
