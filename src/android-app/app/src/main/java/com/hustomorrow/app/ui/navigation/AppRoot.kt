package com.hustomorrow.app.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hustomorrow.app.AppContainer
import com.hustomorrow.app.reminder.SignupReminders
import com.hustomorrow.app.ui.*
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.WelcomeCream
import com.hustomorrow.app.ui.viewmodel.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
    val context = LocalContext.current
    var sessionSeen by remember { mutableStateOf(false) }
    var askedNotification by remember { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(
        screen,
        accountState.user,
        accountState.subscriptions,
        accountState.subscriptionRevision,
        accountState.reminderLeadDays,
        accountState.reminderOverrides,
    ) {
        if (accountState.user == null) {
            if (sessionSeen) SignupReminders.cancelAll(context)
            return@LaunchedEffect
        }
        sessionSeen = true
        if (
            screen == Screen.Main &&
            !askedNotification &&
            accountState.reminderLeadDays >= 0 &&
            !SignupReminders.canNotify(context)
        ) {
            askedNotification = true
            if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val allowed = accountState.subscriptions
        val events = runCatching { competitions.upcomingSubscribed() }.getOrDefault(emptyList())
            .filter { it.id in allowed }
        SignupReminders.sync(context, events, accountState.reminderLeadDays, accountState.reminderOverrides)
    }

    fun enter(onFinished: () -> Unit = {}) = account.enter { onboarded ->
        if (onboarded) navigation.main(Tab.Home) else navigation.show(Screen.Setup(1))
        onFinished()
    }

    suspend fun revealAfterEnter() {
        val started = android.os.SystemClock.elapsedRealtime()
        val ready = CompletableDeferred<Unit>()
        enter { ready.complete(Unit) }
        withTimeoutOrNull(8_000) { ready.await() }
        val remain = 500 - (android.os.SystemClock.elapsedRealtime() - started)
        if (remain > 0) delay(remain)
        splashVisible = false
    }

    fun enterFromWelcome() {
        if (accountState.busy) return
        splashVisible = true
        uiScope.launch { revealAfterEnter() }
    }

    fun unavailable(page: Screen, message: String) {
        if (navigation.state.value.screen != page) return
        container.notify(message)
        navigation.main()
    }

    fun loadTab(tab: Tab, force: Boolean) {
        when (tab) {
            Tab.Home -> if (force) competitions.refreshHome() else competitions.ensureHome()
            Tab.Discover -> if (force) competitions.refreshDiscovery() else competitions.ensureDiscovery()
            Tab.Mentors -> if (force) mentors.refreshList() else mentors.ensureList()
            Tab.Clubs -> if (force) clubs.refreshList() else clubs.ensureList()
            Tab.Profile -> Unit
        }
    }

    fun back() {
        if (!busy) navigation.back()
    }

    LaunchedEffect(Unit) {
        if (account.hasSession) {
            revealAfterEnter()
        } else {
            delay(600)
            splashVisible = false
        }
    }
    LaunchedEffect(screen, state.tab) {
        focus.clearFocus()
        when (screen) {
            Screen.Main -> loadTab(state.tab, force = false)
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
            modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets),
            transitionSpec = { pageTransition(targetState.depth >= initialState.depth) },
            label = "Screen navigation",
        ) { page ->
            val modifier = Modifier.fillMaxSize().activePage(page == screen)
            when (page) {
                Screen.Main -> MainScreen(
                    state.tab, accountState, competitions, mentors, clubs,
                    onTab = { if (it == state.tab) loadTab(it, force = true) else navigation.main(it) },
                    onOpen = navigation::show,
                    onManageSubscriptions = {
                        account.resetSetup()
                        navigation.show(Screen.Setup(if (accountState.user?.college == null) 1 else 2, editing = true))
                    },
                    onToggleSubscription = { id ->
                        val subscribing = id !in accountState.subscriptions
                        if (!subscribing) competitions.dropHome(id)
                        account.toggleSubscription(id) { ok ->
                            if (ok && subscribing) competitions.refreshHome()
                            if (!ok) competitions.refreshHome()
                        }
                    },
                    onToggleMentorFollow = account::toggleMentorFollow,
                    onToggleClubFollow = account::toggleClubFollow,
                    onLogout = { account.logout { navigation.show(Screen.Welcome) } },
                    onReminderDays = account::setReminderLeadDays,
                    modifier = modifier,
                )
                else -> Box(modifier.navigationBarsPadding().imePadding()) {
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
                                reminderDays = accountState.reminderOverrides[page.id] ?: accountState.reminderLeadDays,
                                reminderFollowsDefault = page.id !in accountState.reminderOverrides,
                                onReminderDays = { account.setReminderOverride(page.id, it) },
                                onUseDefaultReminder = { account.setReminderOverride(page.id, null) },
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
