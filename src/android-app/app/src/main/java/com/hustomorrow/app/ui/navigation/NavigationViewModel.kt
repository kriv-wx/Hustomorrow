package com.hustomorrow.app.ui.navigation

import androidx.lifecycle.ViewModel
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.data.Competition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class Tab(val label: String) {
    Discover("赛事"), Mentors("导师"), Home("首页"), Clubs("团队"), Profile("我的"),
}

sealed interface Screen {
    data object Welcome : Screen
    data object Main : Screen
    data class Setup(val step: Int, val editing: Boolean = false) : Screen
    data class Event(val id: Long) : Screen
    data class MentorInfo(val id: Long) : Screen
    data class ClubInfo(val club: Club) : Screen
    data class Feedback(val event: Competition) : Screen
    data object ProfileEdit : Screen
}

data class NavigationState(val screen: Screen = Screen.Welcome, val tab: Tab = Tab.Home)

class NavigationViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(NavigationState())
    val state = mutableState.asStateFlow()

    fun show(screen: Screen) = mutableState.update { it.copy(screen = screen) }

    fun main(tab: Tab = state.value.tab) {
        mutableState.value = NavigationState(Screen.Main, tab)
    }

    fun back() {
        val previous = when (val current = state.value.screen) {
            is Screen.Setup -> when {
                current.editing -> Screen.Main
                current.step == 2 -> current.copy(step = 1)
                else -> Screen.Welcome
            }
            is Screen.Feedback -> Screen.Event(current.event.id)
            Screen.Welcome, Screen.Main -> current
            else -> Screen.Main
        }
        show(previous)
    }
}
