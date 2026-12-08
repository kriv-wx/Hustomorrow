package com.hustomorrow.app.data

import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.Body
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
        @Query("q") q: String?,
    ): Response<Page<Club>>
}
