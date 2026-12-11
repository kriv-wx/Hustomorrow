package com.hustomorrow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.IncomingTeamApplication
import com.hustomorrow.app.data.ExperiencePost
import com.hustomorrow.app.data.ExperienceRequest
import com.hustomorrow.app.data.PlayerResume
import com.hustomorrow.app.data.PlayerResumeRequest
import com.hustomorrow.app.data.ResumeInvitation
import com.hustomorrow.app.data.ResumeInvitationRequest
import com.hustomorrow.app.data.TeamRecruitment
import com.hustomorrow.app.data.TeamRecruitmentRequest
import com.hustomorrow.app.data.TeamContact
import com.hustomorrow.app.data.TeamCreateRequest
import com.hustomorrow.app.data.TeamInfo
import com.hustomorrow.app.data.TeamResponseCreate
import com.hustomorrow.app.data.TeamResponseItem
import com.hustomorrow.app.data.TeamRoleRequest
import com.hustomorrow.app.data.TeamUpdateRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TeamBoardFilter(val label: String) {
    All("全部"),
    Recruiting("招募中"),
    Applied("已回应"),
    Mine("我发布的"),
}

data class NewTeamDraft(
    val competitionId: Long,
    val teamId: Long? = null,
    val competition: String,
    val teamName: String,
    val contactType: String,
    val contactValue: String,
    val contacts: List<TeamContact> = emptyList(),
    val selfIntro: String,
    val roles: List<NewTeamRoleDraft>,
    val commitmentHours: Int?,
    val collaborationMode: String?,
    val existingMembers: Int,
    val recruitmentDeadline: String,
    val saveAsDraft: Boolean = false,
)

data class NewTeamRoleDraft(
    val key: String?,
    val name: String,
    val requiredCount: Int,
)

data class NewResumeDraft(
    val competitionId: Long,
    val competition: String,
    val personalInfo: String,
    val contactType: String,
    val contactValue: String,
    val contacts: List<TeamContact> = emptyList(),
    val selfIntro: String,
    val availableTime: String,
    val skills: List<String>,
    val status: String = "open",
    val saveAsDraft: Boolean = false,
)

data class TeamBoardState(
    val discoverySection: String = "teams",
    val mineSection: String = "teams",
    val listIndex: Int = 0,
    val listOffset: Int = 0,
    val mineScroll: Int = 0,
    val items: List<TeamRecruitment> = emptyList(),
    val query: String = "",
    val filter: TeamBoardFilter = TeamBoardFilter.All,
    val loading: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
    val actionBusy: Boolean = false,
    val detailId: Long? = null,
    val detail: TeamRecruitment? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,
    val resumes: List<PlayerResume> = emptyList(),
    val resumeQuery: String = "",
    val resumesLoading: Boolean = false,
    val resumesError: String? = null,
    val resumesLoaded: Boolean = false,
    val resumeActionBusy: Boolean = false,
    val myResumes: List<PlayerResume> = emptyList(),
    val resumeInvitations: List<ResumeInvitation> = emptyList(),
    val incomingApplications: List<IncomingTeamApplication> = emptyList(),
    val mineLoading: Boolean = false,
    val mineError: String? = null,
    val mineLoaded: Boolean = false,
    val responseListTeamId: Long? = null,
    val responses: List<TeamResponseItem> = emptyList(),
    val responsesLoading: Boolean = false,
    val responsesError: String? = null,
    val busyResponseId: Long? = null,
    val experiences: List<ExperiencePost> = emptyList(),
    val experiencesLoading: Boolean = false,
    val experiencesLoaded: Boolean = false,
    val experiencesError: String? = null,
    val experienceActionBusy: Boolean = false,
    val experienceLikeBusyId: Long? = null,
    val myExperiences: List<ExperiencePost> = emptyList(),
    val teams: List<TeamInfo> = emptyList(),
    val teamsLoading: Boolean = false,
    val teamsLoaded: Boolean = false,
    val teamsError: String? = null,
    val teamDashboard: TeamInfo? = null,
    val teamDashboardId: Long? = null,
    val teamDashboardLoading: Boolean = false,
    val teamDashboardError: String? = null,
    val teamActionBusy: Boolean = false,
)

class TeamBoardViewModel(
    private val repository: AppRepository,
    private val notify: (String) -> Unit,
) : ViewModel() {
    private val mutableState = MutableStateFlow(TeamBoardState())
    val state = mutableState.asStateFlow()
    private var myExperiencesRefreshing = false

    fun ensureLoaded() {
        val current = mutableState.value
        if (current.loading || current.loaded) return
        load()
    }

    fun refresh() = load()

    private fun load() {
        if (mutableState.value.loading) return
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val page = repository.teamRecruitments()
                mutableState.update {
                    it.copy(items = page.items, loading = false, error = null, loaded = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(loading = false, error = e.userMessage(), loaded = true)
                }
            }
        }
    }

    fun search(query: String) {
        mutableState.update { it.copy(query = query) }
    }

    fun selectDiscoverySection(section: String) {
        mutableState.update { it.copy(discoverySection = section) }
    }

    fun saveListPosition(index: Int, offset: Int) {
        mutableState.update { it.copy(listIndex = index, listOffset = offset) }
    }

    fun saveMineScroll(value: Int) {
        mutableState.update { it.copy(mineScroll = value) }
    }

    fun selectMineSection(section: String) {
        mutableState.update { it.copy(mineSection = section) }
    }

    fun searchResumes(query: String) {
        mutableState.update { it.copy(resumeQuery = query) }
    }

    fun filter(filter: TeamBoardFilter) {
        mutableState.update { it.copy(filter = filter) }
    }

    fun save(draft: NewTeamDraft, teamId: Long?, onDone: (Boolean) -> Unit) {
        if (mutableState.value.actionBusy) return
        mutableState.update { it.copy(actionBusy = true) }
        viewModelScope.launch {
            try {
                val request = TeamRecruitmentRequest(
                    competition_id = draft.competitionId,
                    team_id = draft.teamId,
                    team_name = draft.teamName,
                    contact_type = draft.contactType,
                    contact_value = draft.contactValue,
                    contacts = draft.contacts.ifEmpty {
                        listOf(TeamContact(draft.contactType, draft.contactValue))
                    },
                    team_size = draft.roles.sumOf { it.requiredCount } + draft.existingMembers,
                    expected_recruits = draft.roles.sumOf { it.requiredCount },
                    existing_members = draft.existingMembers,
                    recruitment_deadline = draft.recruitmentDeadline,
                    roles = draft.roles.map { role ->
                        TeamRoleRequest(
                            key = role.key,
                            name = role.name,
                            required_count = role.requiredCount,
                        )
                    },
                    self_intro = draft.selfIntro,
                    missing_roles = draft.roles.map { it.name },
                    commitment_hours = draft.commitmentHours,
                    collaboration_mode = draft.collaborationMode,
                    save_as_draft = draft.saveAsDraft,
                )
                val saved = if (teamId == null) {
                    repository.createTeamRecruitment(request)
                } else {
                    repository.updateTeamRecruitment(teamId, request)
                }
                mutableState.update { current ->
                    val items = if (teamId == null) {
                        listOf(saved) + current.items
                    } else {
                        current.items.map { if (it.id == saved.id) saved else it }
                    }
                    current.copy(items = items, filter = TeamBoardFilter.Mine, actionBusy = false)
                }
                notify(
                    when {
                        draft.saveAsDraft -> "组队草稿已保存"
                        teamId == null -> "组队邀请已发布"
                        else -> "组队邀请已更新"
                    }
                )
                onDone(teamId != null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun updateTeamDashboard(
        post: TeamRecruitment,
        selfIntro: String? = null,
        contacts: List<TeamContact>? = null,
    ) {
        if (mutableState.value.actionBusy) return
        mutableState.update { it.copy(actionBusy = true) }
        viewModelScope.launch {
            try {
                val saved = repository.updateTeamDashboard(
                    post.id,
                    selfIntro?.trim(),
                    contacts?.map { it.copy(value = it.value.trim()) },
                )
                replace(saved)
                mutableState.update { it.copy(actionBusy = false) }
                notify("队伍看板已更新")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun removeTeamMember(post: TeamRecruitment, memberId: Long) {
        if (mutableState.value.actionBusy) return
        mutableState.update { it.copy(actionBusy = true) }
        viewModelScope.launch {
            try {
                val saved = repository.removeTeamMember(post.id, memberId)
                replace(saved)
                mutableState.update { it.copy(actionBusy = false) }
                notify("队员已移出队伍")
                refreshMine()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun respond(post: TeamRecruitment, body: TeamResponseCreate, onDone: () -> Unit) {
        if (mutableState.value.actionBusy) return
        mutableState.update { it.copy(actionBusy = true) }
        viewModelScope.launch {
            try {
                val updated = repository.respondToTeam(post.id, body)
                replace(updated)
                mutableState.update { it.copy(actionBusy = false) }
                notify("已提交回应")
                onDone()
                loadMine()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun updateResponse(post: TeamRecruitment, body: TeamResponseCreate, onDone: () -> Unit) {
        if (mutableState.value.actionBusy) return
        mutableState.update { it.copy(actionBusy = true) }
        viewModelScope.launch {
            try {
                val updated = repository.updateMyTeamResponse(post.id, body)
                replace(updated)
                mutableState.update { it.copy(actionBusy = false) }
                notify("申请已更新")
                onDone()
                loadMine()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun loadDetail(id: Long) {
        mutableState.update {
            it.copy(
                detailId = id,
                detail = it.detail?.takeIf { current -> current.id == id },
                detailLoading = true,
                detailError = null,
            )
        }
        viewModelScope.launch {
            try {
                val detail = repository.teamRecruitment(id)
                mutableState.update {
                    if (it.detailId != id) it
                    else it.copy(detail = detail, detailLoading = false, detailError = null)
                }
                replace(detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    if (it.detailId != id) it
                    else it.copy(detailLoading = false, detailError = e.userMessage())
                }
            }
        }
    }

    fun ensureResumesLoaded() {
        val current = mutableState.value
        if (current.resumesLoading || current.resumesLoaded) return
        loadResumes()
    }

    fun refreshResumes() = loadResumes()

    fun ensureExperiencesLoaded() {
        val current = mutableState.value
        if (current.experiencesLoading || current.experiencesLoaded) return
        loadExperiences()
    }

    fun refreshExperiences() = loadExperiences()

    private fun loadExperiences() {
        if (mutableState.value.experiencesLoading) return
        mutableState.update { it.copy(experiencesLoading = true, experiencesError = null) }
        viewModelScope.launch {
            try {
                val page = repository.experiences()
                mutableState.update {
                    it.copy(
                        experiences = page.items,
                        experiencesLoading = false,
                        experiencesLoaded = true,
                        experiencesError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        experiencesLoading = false,
                        experiencesLoaded = true,
                        experiencesError = e.userMessage(),
                    )
                }
            }
        }
    }

    fun saveExperience(
        postId: Long?,
        title: String,
        content: String,
        tags: List<String>,
        saveAsDraft: Boolean,
        onDone: () -> Unit,
    ) {
        if (mutableState.value.experienceActionBusy) return
        mutableState.update { it.copy(experienceActionBusy = true) }
        viewModelScope.launch {
            try {
                val request = ExperienceRequest(
                    title = title.trim(),
                    content = content.trim(),
                    tags = tags,
                    save_as_draft = saveAsDraft,
                )
                val saved = if (postId == null) {
                    repository.createExperience(request)
                } else {
                    repository.updateExperience(postId, request)
                }
                mutableState.update { current ->
                    current.copy(
                        myExperiences = listOf(saved) + current.myExperiences.filter { it.id != saved.id },
                        experiences = if (saved.status == "published") {
                            listOf(saved) + current.experiences.filter { it.id != saved.id }
                        } else {
                            current.experiences.filter { it.id != saved.id }
                        },
                        experienceActionBusy = false,
                    )
                }
                notify(if (saveAsDraft) "经验草稿已保存" else "经验已提交审核")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(experienceActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun deleteExperience(postId: Long, onDone: () -> Unit) {
        if (mutableState.value.experienceActionBusy) return
        mutableState.update { it.copy(experienceActionBusy = true) }
        viewModelScope.launch {
            try {
                repository.deleteExperience(postId)
                mutableState.update {
                    it.copy(
                        experiences = it.experiences.filterNot { post -> post.id == postId },
                        myExperiences = it.myExperiences.filterNot { post -> post.id == postId },
                        experienceActionBusy = false,
                    )
                }
                notify("经验分享已删除")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(experienceActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun toggleExperienceLike(postId: Long) {
        if (mutableState.value.experienceLikeBusyId != null) return
        mutableState.update { it.copy(experienceLikeBusyId = postId) }
        viewModelScope.launch {
            try {
                val result = repository.toggleExperienceLike(postId)
                mutableState.update { current ->
                    current.copy(
                        experiences = current.experiences.map {
                            if (it.id == postId) {
                                it.copy(liked = result.liked, like_count = result.like_count)
                            } else it
                        },
                        experienceLikeBusyId = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(experienceLikeBusyId = null) }
                notify(e.userMessage())
            }
        }
    }

    private fun loadResumes() {
        if (mutableState.value.resumesLoading) return
        mutableState.update { it.copy(resumesLoading = true, resumesError = null) }
        viewModelScope.launch {
            try {
                val page = repository.playerResumes()
                mutableState.update {
                    it.copy(
                        resumes = page.items,
                        resumesLoading = false,
                        resumesLoaded = true,
                        resumesError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        resumesLoading = false,
                        resumesLoaded = true,
                        resumesError = e.userMessage(),
                    )
                }
            }
        }
    }

    fun saveResume(draft: NewResumeDraft, resumeId: Long?, onDone: (Boolean) -> Unit) {
        if (mutableState.value.resumeActionBusy) return
        mutableState.update { it.copy(resumeActionBusy = true) }
        viewModelScope.launch {
            try {
                val request = PlayerResumeRequest(
                    competition_id = draft.competitionId,
                    personal_info = draft.personalInfo,
                    contact_type = draft.contactType,
                    contact_value = draft.contactValue,
                    contacts = draft.contacts.ifEmpty {
                        listOf(TeamContact(draft.contactType, draft.contactValue))
                    },
                    self_intro = draft.selfIntro,
                    available_time = draft.availableTime,
                    skills = draft.skills,
                    status = draft.status,
                    save_as_draft = draft.saveAsDraft,
                )
                val saved = if (resumeId == null) {
                    repository.createPlayerResume(request)
                } else {
                    repository.updatePlayerResume(resumeId, request)
                }
                mutableState.update { current ->
                    current.copy(
                        resumes = listOf(saved) + current.resumes.filter { it.id != saved.id },
                        myResumes = listOf(saved) + current.myResumes.filter { it.id != saved.id },
                        resumeActionBusy = false,
                    )
                }
                notify(
                    when {
                        draft.saveAsDraft -> "简历草稿已保存"
                        resumeId == null -> "个人简历已发布"
                        else -> "个人简历已更新"
                    }
                )
                onDone(resumeId != null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(resumeActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun ensureMineLoaded() {
        val current = mutableState.value
        if (current.mineLoading || current.mineLoaded) return
        loadMine()
    }

    fun refreshMine() = loadMine()

    fun ensureTeamsLoaded() {
        val current = mutableState.value
        if (current.teamsLoading || current.teamsLoaded) return
        loadTeams()
    }

    fun refreshTeams() = loadTeams()

    private fun loadTeams() {
        if (mutableState.value.teamsLoading) return
        mutableState.update { it.copy(teamsLoading = true, teamsError = null) }
        viewModelScope.launch {
            try {
                val teams = repository.myTeams()
                mutableState.update {
                    it.copy(
                        teams = teams,
                        teamsLoading = false,
                        teamsLoaded = true,
                        teamsError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        teamsLoading = false,
                        teamsLoaded = true,
                        teamsError = e.userMessage(),
                    )
                }
            }
        }
    }

    fun loadTeamDashboard(teamId: Long) {
        mutableState.update {
            it.copy(
                teamDashboardId = teamId,
                teamDashboard = it.teamDashboard?.takeIf { team -> team.id == teamId },
                teamDashboardLoading = true,
                teamDashboardError = null,
            )
        }
        viewModelScope.launch {
            try {
                val team = repository.teamDashboard(teamId)
                mutableState.update {
                    if (it.teamDashboardId != teamId) it
                    else it.copy(
                        teamDashboard = team,
                        teamDashboardLoading = false,
                        teamDashboardError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    if (it.teamDashboardId != teamId) it
                    else it.copy(
                        teamDashboardLoading = false,
                        teamDashboardError = e.userMessage(),
                    )
                }
            }
        }
    }

    fun createTeam(body: TeamCreateRequest, onDone: (TeamInfo) -> Unit) {
        if (mutableState.value.teamActionBusy) return
        mutableState.update { it.copy(teamActionBusy = true) }
        viewModelScope.launch {
            try {
                val team = repository.createTeam(body)
                mutableState.update {
                    it.copy(
                        teams = listOf(team) + it.teams.filterNot { item -> item.id == team.id },
                        teamActionBusy = false,
                    )
                }
                notify("队伍已创建")
                onDone(team)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(teamActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun updateTeamWorkspace(
        teamId: Long,
        body: TeamUpdateRequest,
    ) {
        if (mutableState.value.teamActionBusy) return
        mutableState.update { it.copy(teamActionBusy = true) }
        viewModelScope.launch {
            try {
                val team = repository.updateTeam(teamId, body)
                mutableState.update {
                    it.copy(
                        teams = it.teams.map { item -> if (item.id == team.id) team else item },
                        teamDashboard = if (it.teamDashboardId == team.id) team else it.teamDashboard,
                        teamActionBusy = false,
                    )
                }
                notify("队伍信息已更新")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(teamActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun dissolveTeam(teamId: Long, onDone: () -> Unit) {
        if (mutableState.value.teamActionBusy) return
        mutableState.update { it.copy(teamActionBusy = true) }
        viewModelScope.launch {
            try {
                repository.dissolveTeam(teamId)
                mutableState.update {
                    it.copy(
                        teams = it.teams.filterNot { team -> team.id == teamId },
                        teamDashboard = it.teamDashboard?.takeUnless { team -> team.id == teamId },
                        teamDashboardId = it.teamDashboardId.takeUnless { id -> id == teamId },
                        teamActionBusy = false,
                    )
                }
                notify("队伍已解散")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(teamActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun removeWorkspaceMember(teamId: Long, memberId: Long) {
        if (mutableState.value.teamActionBusy) return
        mutableState.update { it.copy(teamActionBusy = true) }
        viewModelScope.launch {
            try {
                val team = repository.removeTeamWorkspaceMember(teamId, memberId)
                mutableState.update {
                    it.copy(
                        teams = it.teams.map { item -> if (item.id == team.id) team else item },
                        teamDashboard = if (it.teamDashboardId == team.id) team else it.teamDashboard,
                        teamActionBusy = false,
                    )
                }
                notify("队员已移出队伍")
                refreshMyExperiences()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(teamActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun leaveTeam(teamId: Long, onDone: () -> Unit) {
        if (mutableState.value.teamActionBusy) return
        mutableState.update { it.copy(teamActionBusy = true) }
        viewModelScope.launch {
            try {
                repository.leaveTeam(teamId)
                mutableState.update {
                    it.copy(
                        teams = it.teams.filterNot { team -> team.id == teamId },
                        teamDashboard = it.teamDashboard?.takeUnless { team -> team.id == teamId },
                        teamDashboardId = it.teamDashboardId.takeUnless { id -> id == teamId },
                        teamActionBusy = false,
                    )
                }
                notify("已退出队伍")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(teamActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun refreshMyExperiences() {
        if (myExperiencesRefreshing) return
        myExperiencesRefreshing = true
        viewModelScope.launch {
            try {
                val items = repository.myExperiences().items
                mutableState.update { it.copy(myExperiences = items) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the last known review state; the next refresh will retry quietly.
            } finally {
                myExperiencesRefreshing = false
            }
        }
    }

    fun loadMine() {
        if (mutableState.value.mineLoading) return
        mutableState.update { it.copy(mineLoading = true, mineError = null) }
        viewModelScope.launch {
            try {
                val resumes = repository.myPlayerResumes().items
                val invitations = repository.myResumeInvitations().items
                val incoming = repository.incomingTeamApplications().items
                val myExperienceItems = repository.myExperiences().items
                mutableState.update {
                    it.copy(
                        myResumes = resumes,
                        resumeInvitations = invitations,
                        incomingApplications = incoming,
                        myExperiences = myExperienceItems,
                        mineLoading = false,
                        mineError = null,
                        mineLoaded = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        mineLoading = false,
                        mineError = e.userMessage(),
                        mineLoaded = true,
                    )
                }
            }
        }
    }

    fun inviteResume(
        resume: PlayerResume,
        teamId: Long,
        roleKey: String,
        message: String?,
        onDone: () -> Unit,
    ) {
        if (mutableState.value.resumeActionBusy) return
        mutableState.update { it.copy(resumeActionBusy = true) }
        viewModelScope.launch {
            try {
                val invitation = repository.invitePlayerResume(
                    resume.id,
                    ResumeInvitationRequest(teamId, roleKey, message),
                )
                mutableState.update { current ->
                    current.copy(
                        resumes = current.resumes.map {
                            if (it.id == resume.id) {
                                it.copy(sent_invitation_status = invitation.status)
                            } else {
                                it
                            }
                        },
                        resumeActionBusy = false,
                    )
                }
                notify("邀请已发送")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(resumeActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun handleInvitation(invitation: ResumeInvitation, accept: Boolean) {
        if (mutableState.value.resumeActionBusy) return
        mutableState.update { it.copy(resumeActionBusy = true) }
        viewModelScope.launch {
            try {
                if (accept) repository.acceptResumeInvitation(invitation.id)
                else repository.rejectResumeInvitation(invitation.id)
                mutableState.update { current ->
                    current.copy(
                        resumeInvitations = current.resumeInvitations.map {
                            if (it.id == invitation.id) {
                                it.copy(status = if (accept) "accepted" else "rejected")
                            } else it
                        },
                        resumeActionBusy = false,
                    )
                }
                notify(if (accept) "已接受队伍邀请" else "已拒绝队伍邀请")
                if (accept) {
                    refresh()
                    refreshTeams()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(resumeActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun deleteTeam(teamId: Long, onDone: () -> Unit) {
        if (mutableState.value.actionBusy) return
        mutableState.update { it.copy(actionBusy = true) }
        viewModelScope.launch {
            try {
                repository.deleteTeamRecruitment(teamId)
                mutableState.update {
                    it.copy(
                        items = it.items.filterNot { team -> team.id == teamId },
                        detail = it.detail?.takeUnless { team -> team.id == teamId },
                        detailId = it.detailId.takeUnless { id -> id == teamId },
                        actionBusy = false,
                    )
                }
                notify("招募已删除")
                refreshTeams()
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun deleteResume(resumeId: Long, onDone: () -> Unit) {
        if (mutableState.value.resumeActionBusy) return
        mutableState.update { it.copy(resumeActionBusy = true) }
        viewModelScope.launch {
            try {
                repository.deletePlayerResume(resumeId)
                mutableState.update {
                    it.copy(
                        resumes = it.resumes.filterNot { resume -> resume.id == resumeId },
                        myResumes = it.myResumes.filterNot { resume -> resume.id == resumeId },
                        resumeActionBusy = false,
                    )
                }
                notify("简历已删除")
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(resumeActionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun withdraw(post: TeamRecruitment) {
        val responseId = post.my_response_id ?: return
        if (mutableState.value.actionBusy) return
        mutableState.update { it.copy(actionBusy = true) }
        viewModelScope.launch {
            try {
                repository.withdrawTeamResponse(responseId)
                val current = mutableState.value.items.firstOrNull { it.id == post.id }
                if (current != null) {
                    replace(current.copy(my_response_id = null, my_response_status = "withdrawn"))
                }
                mutableState.update { it.copy(actionBusy = false) }
                notify("已取消回应")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionBusy = false) }
                notify(e.userMessage())
            }
        }
    }

    fun loadResponses(teamId: Long) {
        mutableState.update {
            it.copy(
                responseListTeamId = teamId,
                responses = emptyList(),
                responsesLoading = true,
                responsesError = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = repository.teamResponses(teamId)
                mutableState.update {
                    if (it.responseListTeamId != teamId) it
                    else it.copy(responses = result.items, responsesLoading = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    if (it.responseListTeamId != teamId) it
                    else it.copy(responsesLoading = false, responsesError = e.userMessage())
                }
            }
        }
    }

    fun closeResponses() {
        mutableState.update {
            it.copy(
                responseListTeamId = null,
                responses = emptyList(),
                responsesError = null,
                busyResponseId = null,
            )
        }
    }

    fun accept(post: TeamRecruitment, response: TeamResponseItem) {
        actionOnResponse(post, response) {
            val updated = repository.acceptTeamResponse(post.id, response.id)
            replace(updated)
            mutableState.update { current ->
                current.copy(
                    responses = current.responses.map {
                        if (it.id == response.id) it.copy(status = "accepted") else it
                    },
                    incomingApplications = current.incomingApplications.map {
                        if (it.id == response.id) it.copy(status = "accepted") else it
                    }
                )
            }
            notify("已邀请 ${response.applicant.nickname ?: "该同学"} 入队")
            refreshTeams()
        }
    }

    fun reject(post: TeamRecruitment, response: TeamResponseItem) {
        actionOnResponse(post, response) {
            repository.rejectTeamResponse(post.id, response.id)
            mutableState.update { current ->
                current.copy(
                    responses = current.responses.map {
                        if (it.id == response.id) it.copy(status = "rejected") else it
                    },
                    incomingApplications = current.incomingApplications.map {
                        if (it.id == response.id) it.copy(status = "rejected") else it
                    }
                )
            }
            notify("已拒绝该回应")
            refresh()
        }
    }

    private fun actionOnResponse(
        post: TeamRecruitment,
        response: TeamResponseItem,
        action: suspend () -> Unit,
    ) {
        if (mutableState.value.busyResponseId != null) return
        mutableState.update { it.copy(busyResponseId = response.id) }
        viewModelScope.launch {
            try {
                action()
                mutableState.update { it.copy(busyResponseId = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(busyResponseId = null) }
                notify(e.userMessage())
            }
        }
    }

    fun acceptIncoming(application: IncomingTeamApplication) {
        val post = incomingTeam(application)
        accept(post, application.asResponseItem())
    }

    fun rejectIncoming(application: IncomingTeamApplication) {
        val post = incomingTeam(application)
        reject(post, application.asResponseItem())
    }

    private fun incomingTeam(application: IncomingTeamApplication): TeamRecruitment =
        mutableState.value.items.firstOrNull { it.id == application.recruitment_id }
            ?: TeamRecruitment(
                id = application.recruitment_id,
                competition_title = application.competition_title,
                team_name = application.team_name,
            )

    private fun replace(post: TeamRecruitment) {
        mutableState.update { current ->
            current.copy(
                items = current.items.map { if (it.id == post.id) post else it },
                detail = if (current.detailId == post.id) post else current.detail,
            )
        }
    }
}

private fun IncomingTeamApplication.asResponseItem() = TeamResponseItem(
    id = id,
    recruitment_id = recruitment_id,
    applicant = applicant,
    role_key = role_key,
    role_name = role_name,
    resume_id = resume_id,
    resume = resume,
    personal_info = personal_info,
    contact_type = contact_type,
    contact_value = contact_value,
    status = status,
    created_at = created_at,
    updated_at = updated_at,
)
