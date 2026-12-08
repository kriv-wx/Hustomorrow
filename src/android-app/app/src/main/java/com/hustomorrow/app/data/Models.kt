package com.hustomorrow.app.data

// ---- 认证 ----
data class User(
    val id: Long = 0,
    val email: String? = null,
    val nickname: String? = null,
    val student_id: String? = null,
    val college: String? = null,
    val role: String = "student",
    val status: String = "active",
)

data class TokenResponse(
    val access_token: String = "",
    val refresh_token: String = "",
    val token_type: String = "bearer",
    val expires_in: Int = 0,
    val is_new_user: Boolean = false,
    val device_id: String? = null,
    val user: User = User(),
)

data class GuestRequest(val device_id: String? = null)
data class RefreshRequest(val refresh_token: String)

// ---- 通用 ----
data class Page<T>(
    val items: List<T> = emptyList(),
    val page: Int = 1,
    val page_size: Int = 20,
    val total: Int = 0,
    val has_next: Boolean = false,
)

// ---- 赛事 ----
data class Competition(
    val id: Long = 0,
    val event_type: String = "competition",
    val title: String = "",
    val deadline: String? = null,
    val deadline_status: String = "unknown",
    val target_colleges: List<String> = emptyList(),
    val category: String = "",
    val tags: List<String> = emptyList(),
    val summary: String = "",
    val source_url: String = "",
    val source_title: String = "",
    val attachment_url: String? = null,
)

data class FeedbackCreate(val reason: String, val detail: String? = null)

data class FeedbackOut(
    val id: Long = 0,
    val competition_id: Long = 0,
    val reason: String = "",
    val detail: String? = null,
    val status: String = "",
)

// ---- 导师 / 社团 ----
data class Mentor(
    val id: Long = 0,
    val name: String = "",
    val college: String = "",
    val research_direction: String? = null,
    val profile_url: String = "",
    val source: String = "",
)

data class Club(
    val id: Long = 0,
    val slug: String = "",
    val name: String = "",
    val category: String = "",
    val college: String = "",
    val summary: String = "",
    val description: String? = null,
    val official_url: String = "",
    val logo_url: String? = null,
)

// ---- 订阅 / 选项 ----
data class SubscriptionsPayload(val competition_ids: List<Long> = emptyList())

data class FollowPayload(
    val club_ids: List<Long> = emptyList(),
    val mentor_ids: List<Long> = emptyList(),
)

data class FollowState(
    val club_ids: List<Long> = emptyList(),
    val mentor_ids: List<Long> = emptyList(),
    val clubs: List<Club> = emptyList(),
    val mentors: List<Mentor> = emptyList(),
)

data class FeedbackReason(val code: String = "", val label: String = "")

data class Options(
    val colleges: List<String> = emptyList(),
    val competition_categories: List<String> = emptyList(),
    val club_categories: List<String> = emptyList(),
    val feedback_reasons: List<FeedbackReason> = emptyList(),
)
