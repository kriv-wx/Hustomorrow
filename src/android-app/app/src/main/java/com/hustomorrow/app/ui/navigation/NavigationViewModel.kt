package com.hustomorrow.app.ui.navigation

import androidx.lifecycle.ViewModel
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.data.Competition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class Tab(val label: String) {
    Discover("赛事"), Mentors("导师"), Explore("发现"), Clubs("组织"), Home("我的"),
}

sealed interface Screen {
    data object Welcome : Screen
    data object Tutorial : Screen
    data object TutorialReview : Screen
    data object Main : Screen
    data class Setup(val step: Int, val editing: Boolean = false) : Screen
    data class Event(val id: Long) : Screen
    data class MentorInfo(val id: Long) : Screen
    data class ClubInfo(val club: Club) : Screen
    data class Feedback(val event: Competition) : Screen
    data object ProfileEdit : Screen
    data object Settings : Screen
    data object Notifications : Screen
    data object Announcements : Screen
    data object NameCards : Screen
    data class AnnouncementDetail(val id: Long) : Screen
    data class ExperienceEditor(val postId: Long? = null) : Screen
    data class ExperienceDetail(val postId: Long) : Screen
    data object TeamCreate : Screen
    data class TeamEditor(
        val teamId: Long? = null,
        val presetTeamId: Long? = null,
    ) : Screen
    data class TeamDashboard(val teamId: Long) : Screen
    data class TeamDetail(val teamId: Long) : Screen
    data class ResumeEditor(val resumeId: Long? = null) : Screen
    data class ResumeDetail(val resumeId: Long) : Screen
    data object DiscoveryMine : Screen
    data class EmailLogin(val returnToProfile: Boolean = false) : Screen
    data class EmailCode(val email: String, val returnToProfile: Boolean) : Screen
}

data class NavigationState(
    val screen: Screen = Screen.Welcome,
    val tab: Tab = Tab.Home,
    val backStack: List<Screen> = emptyList(),
)

class NavigationViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(NavigationState())
    val state = mutableState.asStateFlow()

    fun show(screen: Screen) = mutableState.update {
        if (it.screen == screen) it
        else it.copy(
            screen = screen,
            backStack = it.backStack + it.screen,
        )
    }

    fun replace(screen: Screen) = mutableState.update { it.copy(screen = screen) }

    fun main(tab: Tab = state.value.tab) {
        mutableState.value = NavigationState(Screen.Main, tab)
    }

    fun reset(screen: Screen, tab: Tab = state.value.tab) {
        mutableState.value = NavigationState(screen, tab)
    }

    fun back() {
        mutableState.update { current ->
            when {
                current.screen == Screen.Welcome || current.screen == Screen.Main -> current
                current.backStack.isNotEmpty() -> current.copy(
                    screen = current.backStack.last(),
                    backStack = current.backStack.dropLast(1),
                )
                else -> current.copy(screen = Screen.Main)
            }
        }
    }
}
