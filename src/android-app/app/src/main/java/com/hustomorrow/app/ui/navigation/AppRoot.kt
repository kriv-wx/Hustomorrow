package com.hustomorrow.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hustomorrow.app.AppContainer
import com.hustomorrow.app.ui.*
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.WelcomeCream
import com.hustomorrow.app.ui.viewmodel.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun AppRoot(
    container: AppContainer,
    navigation: NavigationViewModel = viewModel(),
    account: AccountViewModel = viewModel(factory = container.viewModelFactory),
    competitions: CompetitionViewModel = viewModel(factory = container.viewModelFactory),
    mentors: MentorViewModel = viewModel(factory = container.viewModelFactory),
    clubs: ClubViewModel = viewModel(factory = container.viewModelFactory),
) {
    val state by navigation.state.collectAsStateWithLifecycle()
    val accountState by account.account.collectAsStateWithLifecycle()
    val feedbackBusy by competitions.feedbackBusy.collectAsStateWithLifecycle()
    val message by container.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val focus = LocalFocusManager.current
    val busy = accountState.busy || feedbackBusy
    val screen = state.screen
    var splashVisible by remember { mutableStateOf(true) }
    val uiScope = rememberCoroutineScope()

    fun enter(onFinished: () -> Unit = {}) = account.enter { onboarded ->
        if (onboarded) navigation.main(Tab.Home) else navigation.show(Screen.Setup(1))
        onFinished()
    }

    fun enterFromWelcome() {
        if (accountState.busy) return
        splashVisible = true
        uiScope.launch {
            delay(700)
            enter { splashVisible = false }
            delay(3000)
            splashVisible = false
        }
    }

    fun unavailable(page: Screen, message: String) {
        if (navigation.state.value.screen != page) return
        container.notify(message)
        navigation.main()
    }

    fun loadTab(tab: Tab) {
        when (tab) {
            Tab.Home -> competitions.loadHome()
            Tab.Discover -> competitions.loadDiscovery()
            Tab.Mentors -> mentors.loadList()
            Tab.Clubs -> clubs.loadList()
            Tab.Profile -> Unit
        }
    }

    fun back() {
        if (!busy) navigation.back()
    }

    LaunchedEffect(Unit) {
        delay(1150)
        if (account.hasSession) {
            enter { splashVisible = false }
            delay(3000)
            splashVisible = false
        } else {
            splashVisible = false
        }
    }
    LaunchedEffect(screen, state.tab) {
        focus.clearFocus()
        when (screen) {
            Screen.Main -> loadTab(state.tab)
            is Screen.Setup -> if (screen.step == 2) account.loadSetupEvents()
            is Screen.Event -> competitions.loadDetail(screen.id, force = true) { unavailable(screen, "赛事不存在或已下架") }
            is Screen.MentorInfo -> mentors.loadDetail(screen.id, force = true) { unavailable(screen, "导师资料已下架") }
            else -> Unit
        }
    }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            container.dismissMessage(it)
        }
    }
    BackHandler(screen !in setOf(Screen.Welcome, Screen.Main) || busy) { back() }

    if (splashVisible) {
        SplashScreen()
        return
    }

    Scaffold(
        containerColor = if (screen == Screen.Welcome) WelcomeCream else Cream,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = {
            SnackbarHost(
                snackbar,
                Modifier.imePadding().navigationBarsPadding().padding(bottom = if (screen == Screen.Main) 80.dp else 0.dp),
            )
        },
    ) { insets ->
        AnimatedContent(
            targetState = screen,
            modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding(),
            transitionSpec = { pageTransition(targetState.depth >= initialState.depth) },
            label = "Screen navigation",
        ) { page ->
            val modifier = Modifier.fillMaxSize().activePage(page == screen)
            when (page) {
                Screen.Main -> MainScreen(
                    state.tab, accountState, competitions, mentors, clubs,
                    onTab = { if (it == state.tab) loadTab(it) else navigation.main(it) },
                    onOpen = navigation::show,
                    onManageSubscriptions = {
                        account.resetSetup()
                        navigation.show(Screen.Setup(if (accountState.user?.college == null) 1 else 2, editing = true))
                    },
                    onToggleSubscription = account::toggleSubscription,
                    onToggleMentorFollow = account::toggleMentorFollow,
                    onToggleClubFollow = account::toggleClubFollow,
                    onLogout = { account.logout { navigation.show(Screen.Welcome) } },
                    modifier = modifier,
                )
                else -> Box(modifier.navigationBarsPadding()) {
                    when (page) {
                        Screen.Welcome -> WelcomeScreen(busy, ::enterFromWelcome)
                        is Screen.Setup -> SetupScreen(
                            account, accountState, page, ::back,
                            next = {
                                if (account.setup.value.college != null) navigation.show(page.copy(step = 2))
                            },
                            finish = { account.finishSetup { navigation.main(if (page.editing) Tab.Profile else Tab.Home) } },
                        )
                        is Screen.Event -> {
                            val detail by competitions.detail.collectAsStateWithLifecycle()
                            val current = detail.takeIf { it.id == page.id }
                            EventDetailScreen(
                                current?.value, current?.error, page.id in accountState.subscriptions, busy, ::back,
                                refresh = {
                                    competitions.loadDetail(page.id, force = true) { unavailable(page, "赛事不存在或已下架") }
                                },
                                toggleSubscription = { account.toggleSubscription(page.id) },
                                feedback = { navigation.show(Screen.Feedback(it)) },
                                notify = container::notify,
                            )
                        }
                        is Screen.MentorInfo -> {
                            val detail by mentors.detail.collectAsStateWithLifecycle()
                            val current = detail.takeIf { it.id == page.id }
                            MentorDetailScreen(current?.value, current?.error, ::back, {
                                mentors.loadDetail(page.id, force = true) { unavailable(page, "导师资料已下架") }
                            }, container::notify, page.id in accountState.followedMentorIds, busy) {
                                account.toggleMentorFollow(page.id)
                            }
                        }
                        is Screen.ClubInfo -> ClubDetailScreen(
                            page.club,
                            ::back,
                            container::notify,
                            clubs::loadLogo,
                            page.club.id in accountState.followedClubIds,
                            busy,
                            { account.toggleClubFollow(page.club.id) },
                        )
                        is Screen.Feedback -> FeedbackScreen(page.event, accountState.options.feedback_reasons, busy, ::back) { reason, detail ->
                            competitions.submitFeedback(
                                page.event.id, reason, detail,
                                onDone = { navigation.show(Screen.Event(page.event.id)) },
                                onMissing = { navigation.main() },
                            )
                        }
                        Screen.ProfileEdit -> ProfileEditScreen(accountState, ::back) { nickname, id, college ->
                            account.saveProfile(nickname, id, college) { navigation.main(Tab.Profile) }
                        }
                        Screen.Main -> Unit
                    }
                }
            }
        }
    }
}
