package com.hustomorrow.app.data

import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // 认证
    @POST("auth/guest")
    suspend fun guestLogin(@Body body: GuestRequest): Response<TokenResponse>

    @POST("auth/exchange")
    suspend fun exchangeSupabase(@Body body: SupabaseExchangeRequest): Response<TokenResponse>

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): Response<TokenResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<Unit>

    // 用户与订阅
    @GET("users/me")
    suspend fun me(): Response<User>

    @PATCH("users/me")
    suspend fun updateMe(@Body body: JsonObject): Response<User>

    @GET("users/me/subscriptions")
    suspend fun getSubscriptions(): Response<SubscriptionsPayload>

    @PUT("users/me/subscriptions")
    suspend fun putSubscriptions(@Body body: SubscriptionsPayload): Response<SubscriptionsPayload>

    @GET("users/me/follows")
    suspend fun getFollows(): Response<FollowState>

    @PUT("users/me/follows")
    suspend fun putFollows(@Body body: FollowPayload): Response<FollowState>

    // 选项
    @GET("options")
    suspend fun options(): Response<Options>

    // 赛事
    @GET("competitions")
    suspend fun competitions(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20,
        @Query("event_type") eventType: String? = null,
        @Query("category") category: String? = null,
        @Query("college") college: String? = null,
        @Query("q") q: String? = null,
        @Query("deadline_status") deadlineStatus: String? = null,
        @Query("sort") sort: String = "deadline",
        @Query("subscribed") subscribed: Boolean = false,
    ): Response<Page<Competition>>

    @GET("competitions/recommended")
    suspend fun recommended(@Query("limit") limit: Int = 20): Response<List<Competition>>

    @GET("competitions/{id}")
    suspend fun competition(@Path("id") id: Long): Response<Competition>

    @POST("competitions/{id}/feedback")
    suspend fun feedback(@Path("id") id: Long, @Body body: FeedbackCreate): Response<FeedbackOut>

    // 导师
    @GET("mentors")
    suspend fun mentors(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20,
        @Query("college") college: String? = null,
        @Query("q") q: String? = null,
    ): Response<Page<Mentor>>

    @GET("mentors/{id}")
    suspend fun mentor(@Path("id") id: Long): Response<Mentor>

    // 社团
    @GET("clubs")
    suspend fun clubs(
        @Query("page") page: Int,
        @Query("category") category: String?,
        @Query("college") college: String?,
        @Query("q") q: String?,
    ): Response<Page<Club>>

    // 组队
    @GET("team-recruitments")
    suspend fun teamRecruitments(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50,
        @Query("competition_id") competitionId: Long? = null,
        @Query("status") status: String? = null,
        @Query("q") query: String? = null,
    ): Response<Page<TeamRecruitment>>

    @POST("team-recruitments")
    suspend fun createTeamRecruitment(@Body body: TeamRecruitmentRequest): Response<TeamRecruitment>

    @GET("team-recruitments/{id}")
    suspend fun teamRecruitment(@Path("id") id: Long): Response<TeamRecruitment>

    @PATCH("team-recruitments/{id}")
    suspend fun updateTeamRecruitment(
        @Path("id") id: Long,
        @Body body: TeamRecruitmentRequest,
    ): Response<TeamRecruitment>

    @PATCH("team-recruitments/{id}")
    suspend fun updateTeamDashboard(
        @Path("id") id: Long,
        @Body body: JsonObject,
    ): Response<TeamRecruitment>

    @DELETE("team-recruitments/{id}")
    suspend fun deleteTeamRecruitment(@Path("id") id: Long): Response<Unit>

    @POST("team-recruitments/{id}/responses")
    suspend fun respondToTeamRecruitment(
        @Path("id") id: Long,
        @Body body: TeamResponseCreate,
    ): Response<TeamRecruitment>

    @PATCH("team-recruitments/{id}/responses/mine")
    suspend fun updateMyTeamRecruitmentResponse(
        @Path("id") id: Long,
        @Body body: TeamResponseCreate,
    ): Response<TeamRecruitment>

    @GET("team-recruitments/{id}/responses")
    suspend fun teamRecruitmentResponses(@Path("id") id: Long): Response<TeamResponseList>

    @GET("team-recruitments/incoming-applications")
    suspend fun incomingTeamApplications(): Response<IncomingTeamApplicationList>

    @GET("experiences")
    suspend fun experiences(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50,
        @Query("q") query: String? = null,
    ): Response<Page<ExperiencePost>>

    @POST("experiences")
    suspend fun createExperience(@Body body: ExperienceRequest): Response<ExperiencePost>

    @GET("experiences/mine")
    suspend fun myExperiences(): Response<Page<ExperiencePost>>

    @PATCH("experiences/{id}")
    suspend fun updateExperience(
        @Path("id") id: Long,
        @Body body: ExperienceRequest,
    ): Response<ExperiencePost>

    @DELETE("experiences/{id}")
    suspend fun deleteExperience(@Path("id") id: Long): Response<Unit>

    @POST("experiences/{id}/like")
    suspend fun toggleExperienceLike(@Path("id") id: Long): Response<ExperienceLikeResult>

    @GET("announcements")
    suspend fun announcements(): Response<List<Announcement>>

    @POST("team-recruitments/{id}/responses/{responseId}/accept")
    suspend fun acceptTeamResponse(
        @Path("id") id: Long,
        @Path("responseId") responseId: Long,
    ): Response<TeamRecruitment>

    @POST("team-recruitments/{id}/responses/{responseId}/reject")
    suspend fun rejectTeamResponse(
        @Path("id") id: Long,
        @Path("responseId") responseId: Long,
    ): Response<Unit>

    @DELETE("team-recruitments/responses/{responseId}")
    suspend fun withdrawTeamResponse(@Path("responseId") responseId: Long): Response<Unit>

    @DELETE("team-recruitments/{id}/members/{memberId}")
    suspend fun removeTeamMember(
        @Path("id") id: Long,
        @Path("memberId") memberId: Long,
    ): Response<TeamRecruitment>

    // 队伍空间
    @GET("teams/mine")
    suspend fun myTeams(): Response<List<TeamInfo>>

    @POST("teams")
    suspend fun createTeam(@Body body: TeamCreateRequest): Response<TeamInfo>

    @GET("teams/{id}")
    suspend fun teamDashboard(@Path("id") id: Long): Response<TeamInfo>

    @PATCH("teams/{id}")
    suspend fun updateTeam(
        @Path("id") id: Long,
        @Body body: TeamUpdateRequest,
    ): Response<TeamInfo>

    @DELETE("teams/{id}")
    suspend fun dissolveTeam(@Path("id") id: Long): Response<Unit>

    @DELETE("teams/{id}/members/{memberId}")
    suspend fun removeTeamWorkspaceMember(
        @Path("id") id: Long,
        @Path("memberId") memberId: Long,
    ): Response<TeamInfo>

    @DELETE("teams/{id}/membership")
    suspend fun leaveTeam(@Path("id") id: Long): Response<Unit>

    // 个人简历与队伍邀请
    @GET("player-resumes")
    suspend fun playerResumes(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50,
        @Query("q") query: String? = null,
    ): Response<Page<PlayerResume>>

    @GET("player-resumes/mine")
    suspend fun myPlayerResumes(): Response<Page<PlayerResume>>

    @POST("player-resumes")
    suspend fun createPlayerResume(@Body body: PlayerResumeRequest): Response<PlayerResume>

    @PATCH("player-resumes/{id}")
    suspend fun updatePlayerResume(
        @Path("id") id: Long,
        @Body body: PlayerResumeRequest,
    ): Response<PlayerResume>

    @DELETE("player-resumes/{id}")
    suspend fun deletePlayerResume(@Path("id") id: Long): Response<Unit>

    @POST("player-resumes/{id}/invitations")
    suspend fun invitePlayerResume(
        @Path("id") id: Long,
        @Body body: ResumeInvitationRequest,
    ): Response<ResumeInvitation>

    @GET("resume-invitations/mine")
    suspend fun myResumeInvitations(): Response<ResumeInvitationList>

    @POST("resume-invitations/{id}/accept")
    suspend fun acceptResumeInvitation(@Path("id") id: Long): Response<ResumeInvitation>

    @POST("resume-invitations/{id}/reject")
    suspend fun rejectResumeInvitation(@Path("id") id: Long): Response<Unit>
}
