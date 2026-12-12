package com.hustomorrow.app.data

// ---- 认证 ----
data class User(
    val id: Long = 0,
    val email: String? = null,
    val nickname: String? = null,
    val student_id: String? = null,
    val college: String? = null,
    val avatar_data: String? = null,
    val name_card_style: String = "solid",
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

data class SupabaseExchangeRequest(val supabase_access_token: String)

data class SupabaseAuthUser(
    val id: String = "",
    val email: String = "",
    val email_confirmed_at: String? = null,
)

data class SupabaseSession(
    val access_token: String = "",
    val refresh_token: String = "",
    val user: SupabaseAuthUser = SupabaseAuthUser(),
)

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

// ---- 组队 ----
data class TeamUser(
    val id: Long = 0,
    val nickname: String? = null,
    val college: String? = null,
    val student_id: String? = null,
    val avatar_data: String? = null,
    val name_card_style: String = "solid",
)

data class TeamMember(
    val id: Long = 0,
    val nickname: String? = null,
    val college: String? = null,
    val student_id: String? = null,
    val avatar_data: String? = null,
    val name_card_style: String = "solid",
    val role_key: String? = null,
    val role_name: String = "成员",
    val is_leader: Boolean = false,
)

data class TeamInfo(
    val id: Long = 0,
    val competition_id: Long = 0,
    val competition_title: String = "",
    val competition_deadline: String? = null,
    val competition_end_date: String? = null,
    val name: String = "",
    val owner: TeamUser = TeamUser(),
    val declaration: String = "",
    val contacts: List<TeamContact> = emptyList(),
    val members: List<TeamMember> = emptyList(),
    val recruitment_id: Long? = null,
    val recruitment_status: String? = null,
    val my_role_name: String? = null,
    val is_owner: Boolean = false,
    val created_at: String = "",
    val updated_at: String = "",
)

data class TeamCreateRequest(
    val competition_id: Long,
    val name: String,
    val declaration: String,
    val contacts: List<TeamContact> = emptyList(),
)

data class TeamUpdateRequest(
    val name: String? = null,
    val declaration: String? = null,
    val contacts: List<TeamContact>? = null,
    val competition_end_date: String? = null,
    val clear_competition_end_date: Boolean = false,
)

data class TeamRole(
    val key: String = "",
    val name: String = "",
    val required_count: Int = 1,
    val accepted_count: Int = 0,
    val is_full: Boolean = false,
)

data class TeamRoleRequest(
    val key: String? = null,
    val name: String,
    val required_count: Int,
)

data class TeamContact(
    val type: String = "qq",
    val value: String = "",
)

data class TeamRecruitment(
    val id: Long = 0,
    val team_id: Long = 0,
    val competition_id: Long = 0,
    val competition_title: String = "",
    val competition_category: String = "",
    val team_name: String = "",
    val owner: TeamUser = TeamUser(),
    val contact_type: String = "qq",
    val contact_value: String = "",
    val contacts: List<TeamContact> = emptyList(),
    val team_size: Int = 2,
    val expected_recruits: Int = 1,
    val existing_members: Int = 1,
    val recruitment_deadline: String = "",
    val competition_deadline: String? = null,
    val members: List<TeamMember> = emptyList(),
    val accepted_count: Int = 0,
    val occupied_count: Int = 1,
    val pending_count: Int = 0,
    val is_full: Boolean = false,
    val is_expired: Boolean = false,
    val status: String = "open",
    val self_intro: String = "",
    val roles: List<TeamRole> = emptyList(),
    val missing_roles: List<String> = emptyList(),
    val commitment_hours: Int? = null,
    val collaboration_mode: String? = null,
    val is_owner: Boolean = false,
    val my_response_id: Long? = null,
    val my_response_status: String? = null,
    val my_response_role_key: String? = null,
    val my_response_role_name: String? = null,
    val my_response_resume: TeamApplicationResume? = null,
    val my_response_resume_status: String? = null,
    val created_at: String = "",
    val updated_at: String = "",
)

data class TeamRecruitmentRequest(
    val competition_id: Long,
    val team_id: Long? = null,
    val team_name: String,
    val contact_type: String = "qq",
    val contact_value: String,
    val contacts: List<TeamContact> = emptyList(),
    val team_size: Int,
    val expected_recruits: Int,
    val existing_members: Int,
    val recruitment_deadline: String,
    val roles: List<TeamRoleRequest>,
    val self_intro: String,
    val missing_roles: List<String>,
    val commitment_hours: Int?,
    val collaboration_mode: String?,
    val save_as_draft: Boolean = false,
)

data class TeamApplicationResume(
    val personal_info: String,
    val contact_type: String = "qq",
    val contact_value: String,
    val contacts: List<TeamContact> = emptyList(),
    val self_intro: String,
    val available_time: String,
    val skills: List<String> = emptyList(),
)

data class TeamResponseCreate(
    val role_key: String,
    val resume_id: Long? = null,
    val resume: TeamApplicationResume? = null,
    val publish_resume: Boolean = false,
)

data class TeamResponseItem(
    val id: Long = 0,
    val recruitment_id: Long = 0,
    val applicant: TeamUser = TeamUser(),
    val role_key: String? = null,
    val role_name: String? = null,
    val resume_id: Long? = null,
    val resume: TeamApplicationResume? = null,
    val personal_info: String = "",
    val contact_type: String = "qq",
    val contact_value: String = "",
    val status: String = "pending",
    val created_at: String = "",
    val updated_at: String = "",
)

data class TeamResponseList(
    val items: List<TeamResponseItem> = emptyList(),
    val total: Int = 0,
)

data class IncomingTeamApplication(
    val id: Long = 0,
    val recruitment_id: Long = 0,
    val team_name: String = "",
    val competition_title: String = "",
    val applicant: TeamUser = TeamUser(),
    val role_key: String? = null,
    val role_name: String? = null,
    val resume_id: Long? = null,
    val resume: TeamApplicationResume? = null,
    val personal_info: String = "",
    val contact_type: String = "qq",
    val contact_value: String = "",
    val status: String = "pending",
    val created_at: String = "",
    val updated_at: String = "",
)

data class IncomingTeamApplicationList(
    val items: List<IncomingTeamApplication> = emptyList(),
    val total: Int = 0,
)

data class ExperiencePost(
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val tags: List<String> = emptyList(),
    val author: TeamUser = TeamUser(),
    val status: String = "draft",
    val review_note: String? = null,
    val like_count: Int = 0,
    val liked: Boolean = false,
    val is_owner: Boolean = false,
    val created_at: String = "",
    val updated_at: String = "",
)

data class ExperienceRequest(
    val title: String,
    val content: String,
    val tags: List<String> = emptyList(),
    val save_as_draft: Boolean = false,
)

data class ExperienceLikeResult(
    val liked: Boolean = false,
    val like_count: Int = 0,
)

data class Announcement(
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val published: Boolean = true,
    val created_at: String = "",
    val updated_at: String = "",
)

// ---- 个人简历与队伍邀请 ----
data class PlayerResume(
    val id: Long = 0,
    val competition_id: Long = 0,
    val competition_title: String = "",
    val competition_category: String = "",
    val owner: TeamUser = TeamUser(),
    val personal_info: String = "",
    val contact_type: String = "qq",
    val contact_value: String = "",
    val contacts: List<TeamContact> = emptyList(),
    val self_intro: String = "",
    val available_time: String = "",
    val skills: List<String> = emptyList(),
    val status: String = "open",
    val is_owner: Boolean = false,
    val sent_invitation_status: String? = null,
    val created_at: String = "",
    val updated_at: String = "",
)

data class PlayerResumeRequest(
    val competition_id: Long,
    val personal_info: String,
    val contact_type: String,
    val contact_value: String,
    val contacts: List<TeamContact> = emptyList(),
    val self_intro: String,
    val available_time: String,
    val skills: List<String>,
    val status: String = "open",
    val save_as_draft: Boolean = false,
)

data class ResumeInvitationRequest(
    val team_id: Long,
    val role_key: String,
    val message: String?,
)

data class ResumeInvitation(
    val id: Long = 0,
    val resume_id: Long = 0,
    val team_id: Long = 0,
    val competition_id: Long = 0,
    val competition_title: String = "",
    val role_key: String = "",
    val role_name: String = "",
    val inviter: TeamUser = TeamUser(),
    val message: String? = null,
    val status: String = "pending",
    val created_at: String = "",
    val updated_at: String = "",
)

data class ResumeInvitationList(
    val items: List<ResumeInvitation> = emptyList(),
    val total: Int = 0,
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
    val club_colleges: List<String> = emptyList(),
    val feedback_reasons: List<FeedbackReason> = emptyList(),
)
