package com.hustomorrow.app.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hustomorrow.app.AppContainer
import com.hustomorrow.app.reminder.SignupReminders
import com.hustomorrow.app.reminder.dissolutionReminderAt
import com.hustomorrow.app.reminder.dissolutionReminderKey
import com.hustomorrow.app.ui.*
import com.hustomorrow.app.ui.theme.Cream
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
    emailAuth: EmailAuthViewModel = viewModel(factory = container.viewModelFactory),
    competitions: CompetitionViewModel = viewModel(factory = container.viewModelFactory),
    mentors: MentorViewModel = viewModel(factory = container.viewModelFactory),
    clubs: ClubViewModel = viewModel(factory = container.viewModelFactory),
    teamBoard: TeamBoardViewModel = viewModel(factory = container.viewModelFactory),
    announcementsVm: AnnouncementViewModel = viewModel(factory = container.viewModelFactory),
) {
    val state by navigation.state.collectAsStateWithLifecycle()
    val accountState by account.account.collectAsStateWithLifecycle()
    val feedbackBusy by competitions.feedbackBusy.collectAsStateWithLifecycle()
    val message by container.message.collectAsStateWithLifecycle()
    val darkMode by container.darkMode.collectAsStateWithLifecycle()
    val nameCardStyleKey by container.nameCardStyle.collectAsStateWithLifecycle()
    val nameCardStyle = NameCardStyle.fromKey(
        accountState.user?.name_card_style ?: nameCardStyleKey
    )
    val teamBoardState by teamBoard.state.collectAsStateWithLifecycle()
    val readNotificationKeys by container.readNotificationKeys.collectAsStateWithLifecycle()
    val deliveredNotificationKeys by container.deliveredNotificationKeys.collectAsStateWithLifecycle()
    val announcementState by announcementsVm.state.collectAsStateWithLifecycle()
    val readAnnouncementIds by container.readAnnouncementIds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val cardRevealHistory = remember { CardRevealHistory() }
    val focus = LocalFocusManager.current
    val busy = accountState.busy || feedbackBusy
    val screen = state.screen
    var splashVisible by remember { mutableStateOf(true) }
    val uiScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val context = LocalContext.current
    var sessionSeen by remember { mutableStateOf(false) }
    var askedNotification by remember { mutableStateOf(false) }
    var showTeamEmailPrompt by rememberSaveable { mutableStateOf(false) }
    var reminderNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val ownedTeams = teamBoardState.teams.filter {
        it.is_owner && it.owner.id == accountState.user?.id && !accountState.user?.email.isNullOrBlank()
    }
    var sidebarReturnPending by remember { mutableStateOf(false) }
    var tutorialTargetOnboarded by rememberSaveable { mutableStateOf(false) }
    var upcomingEvents by remember {
        mutableStateOf(emptyList<com.hustomorrow.app.data.Competition>())
    }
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
            upcomingEvents = emptyList()
            return@LaunchedEffect
        }
        sessionSeen = true
        teamBoard.ensureLoaded()
        teamBoard.ensureMineLoaded()
        teamBoard.ensureTeamsLoaded()
        announcementsVm.ensureLoaded()
        val allowed = accountState.subscriptions
        val events = runCatching { competitions.upcomingSubscribed() }.getOrDefault(emptyList())
            .filter { it.id in allowed }
        upcomingEvents = events.filter { it.deadline_status == "upcoming" }
    }
    val teamsForReminders = when {
        accountState.user?.email.isNullOrBlank() -> emptyList()
        !teamBoardState.teamsLoaded || teamBoardState.teamsError != null -> null
        else -> ownedTeams
    }
    val reminderOwnerId = accountState.user?.takeUnless { it.email.isNullOrBlank() }?.id
    val remindersEnabled = accountState.reminderLeadDays >= 0 || ownedTeams.any { it.competition_end_date != null }
    LaunchedEffect(screen, accountState.user?.id, remindersEnabled) {
        if (
            accountState.user != null && (screen == Screen.Main || screen is Screen.TeamDashboard) &&
            remindersEnabled && !askedNotification && !SignupReminders.canNotify(context) &&
            Build.VERSION.SDK_INT >= 33
        ) {
            askedNotification = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(accountState.user?.id, upcomingEvents, accountState.reminderLeadDays, accountState.reminderOverrides, teamsForReminders, reminderOwnerId) {
        if (accountState.user != null) SignupReminders.sync(
            context, upcomingEvents, accountState.reminderLeadDays, accountState.reminderOverrides,
            teamsForReminders, reminderOwnerId,
        )
    }

    fun openTeamFeature(page: Screen) {
        if (accountState.user?.email.isNullOrBlank()) showTeamEmailPrompt = true
        else navigation.show(page)
    }

    fun enter(
        targetTab: Tab = Tab.Home,
        showTutorial: Boolean = true,
        onFinished: () -> Unit = {},
    ) = account.enter { onboarded ->
        if (showTutorial && !container.hasSeenTutorial()) {
            tutorialTargetOnboarded = onboarded
            navigation.reset(Screen.Tutorial)
        } else if (onboarded) {
            navigation.main(targetTab)
        } else {
            navigation.show(Screen.Setup(1))
        }
        onFinished()
    }

    suspend fun revealAfterEnter(targetTab: Tab = Tab.Home, showTutorial: Boolean = true) {
        val started = android.os.SystemClock.elapsedRealtime()
        val ready = CompletableDeferred<Unit>()
        enter(targetTab, showTutorial) { ready.complete(Unit) }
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

    fun revealAfterEmailLogin(returnToProfile: Boolean) {
        splashVisible = true
        uiScope.launch {
            revealAfterEnter(Tab.Home, showTutorial = !returnToProfile)
            if (returnToProfile) {
                sidebarReturnPending = false
                drawerState.open()
            }
        }
    }

    fun finishTutorial() {
        container.finishTutorial()
        if (tutorialTargetOnboarded) navigation.main()
        else navigation.replace(Screen.Setup(1))
    }

    fun openProfileDrawer() {
        sidebarReturnPending = false
        uiScope.launch { drawerState.open() }
    }

    fun closeDrawerThen(action: () -> Unit) {
        uiScope.launch {
            drawerState.close()
            action()
        }
    }

    fun openDrawerChild(action: () -> Unit) {
        sidebarReturnPending = true
        closeDrawerThen(action)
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
            Tab.Explore -> if (force) {
                competitions.refreshCompetitionLibrary()
                teamBoard.refresh()
            } else {
                competitions.ensureCompetitionLibrary()
                teamBoard.ensureLoaded()
            }
        }
    }

    fun back() {
        if (busy) return
        val navigationState = navigation.state.value
        val firstSetupAfterTutorial = navigationState.screen is Screen.Setup &&
            !navigationState.screen.editing &&
            navigationState.screen.step == 1 &&
            navigationState.backStack.isEmpty()
        if (firstSetupAfterTutorial) return
        val returnsToMain = navigationState.backStack.lastOrNull() == Screen.Main
        if (sidebarReturnPending && returnsToMain) {
            sidebarReturnPending = false
            navigation.back()
            uiScope.launch { drawerState.open() }
        } else {
            navigation.back()
        }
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
    LaunchedEffect(accountState.user?.id) {
        if (accountState.user == null) return@LaunchedEffect
        teamBoard.refreshTeams()
        while (true) {
            reminderNow = System.currentTimeMillis()
            delay(60_000)
            teamBoard.refreshMyExperiences()
            teamBoard.refresh()
            teamBoard.refreshMine()
            teamBoard.refreshTeams()
        }
    }
    LaunchedEffect(screen) {
        if (screen == Screen.Notifications) {
            teamBoard.refreshMyExperiences()
            teamBoard.refresh()
            teamBoard.refreshMine()
            teamBoard.refreshTeams()
        }
    }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            container.dismissMessage(it)
        }
    }
    val notifications = buildList {
        ownedTeams.filter { (it.dissolutionReminderAt() ?: Long.MAX_VALUE) <= reminderNow }.forEach { team ->
            add(AppNotification(
                key = team.dissolutionReminderKey(),
                title = "赛后队伍管理提醒",
                body = "「${team.name}」的比赛已结束。可在队伍看板确认是否解散。",
                kind = NotificationKind.Team,
                target = NotificationTarget.TeamDashboard(team.id),
            ))
        }
        if (accountState.reminderLeadDays >= 0) {
            upcomingEvents.forEach { event ->
                add(
                    AppNotification(
                        key = "event-${event.id}-${event.deadline}",
                        title = "赛事即将截止",
                        body = "你订阅的「${event.title}」即将截止，请及时查看。",
                        kind = NotificationKind.Event,
                        target = NotificationTarget.Event(event.id),
                    )
                )
            }
        }
        teamBoardState.incomingApplications
            .filter { it.status == "pending" }
            .forEach { application ->
            add(
                AppNotification(
                    key = "team-apply-${application.id}-${application.updated_at}",
                    title = "收到新的组队申请",
                    body = "${application.applicant.nickname ?: "同学"} 申请加入「${application.team_name}」的${application.role_name ?: "招募岗位"}。",
                    kind = NotificationKind.Team,
                    target = NotificationTarget.Team(application.recruitment_id),
                )
            )
        }
        teamBoardState.items
            .filter {
                it.my_response_id != null &&
                    (it.my_response_status == "accepted" || it.my_response_status == "rejected")
            }
            .forEach { team ->
                val accepted = team.my_response_status == "accepted"
                add(
                    AppNotification(
                        key = "team-response-${team.my_response_id}-${team.my_response_status}-${team.updated_at}",
                        title = if (accepted) "组队申请已通过" else "组队申请被拒绝",
                        body = if (accepted) {
                            "你已加入「${team.team_name}」，岗位：${team.my_response_role_name ?: "待分配"}。"
                        } else {
                            "「${team.team_name}」未通过你的申请。"
                        },
                        kind = NotificationKind.Team,
                        target = if (accepted) {
                            NotificationTarget.TeamDashboard(team.team_id)
                        } else {
                            NotificationTarget.Team(team.id)
                        },
                    )
                )
            }
        teamBoardState.myExperiences
            .filter { it.status == "published" || it.status == "rejected" }
            .forEach { post ->
                add(
                    AppNotification(
                        key = "experience-${post.id}-${post.status}-${post.updated_at}",
                        title = if (post.status == "published") "经验分享审核通过" else "经验分享未通过",
                        body = buildString {
                            append("「${post.title}」")
                            append(if (post.status == "published") "已审核通过，点击查看审核意见。" else "未通过审核，点击查看审核意见。")
                        },
                        kind = NotificationKind.Experience,
                        target = NotificationTarget.Experience(post.id),
                    )
                )
            }
    }
    val unreadNotifications = notifications.filter { it.key !in readNotificationKeys }
    val unreadAnnouncements = announcementState.items.filter {
        it.id.toString() !in readAnnouncementIds
    }
    LaunchedEffect(notifications.map { it.key }, deliveredNotificationKeys) {
        notifications.filter { it.key !in deliveredNotificationKeys }.forEach { item ->
            if (item.kind == NotificationKind.Team && !item.key.startsWith("team-end:")) {
                SignupReminders.show(
                    context,
                    item.key.hashCode(),
                    item.title,
                    item.body,
                )
            }
            container.markNotificationDelivered(item.key)
        }
    }
    LaunchedEffect(screen, notifications.map { it.key }) {
        if (screen == Screen.Notifications) {
            container.markNotificationsRead(notifications.map { it.key }.toSet())
        }
    }
    LaunchedEffect(screen, announcementState.items.map { it.id }) {
        if (screen == Screen.Announcements) {
            container.markAnnouncementsRead(
                announcementState.items.map { it.id.toString() }.toSet()
            )
        }
    }
    BackHandler(screen !in setOf(Screen.Welcome, Screen.Tutorial, Screen.Main) || busy) { back() }

    if (splashVisible) {
        SplashScreen()
        return
    }

    if (showTeamEmailPrompt) {
        AlertDialog(
            onDismissRequest = { showTeamEmailPrompt = false },
            title = { Text("请先完成邮箱认证") },
            text = { Text("注册邮箱并完成验证后，即可发布招募、查看队伍名片和申请加入队伍。") },
            confirmButton = {
                TextButton(onClick = {
                    showTeamEmailPrompt = false
                    emailAuth.prepare()
                    navigation.show(Screen.EmailLogin(returnToProfile = false))
                }) { Text("去邮箱认证") }
            },
            dismissButton = {
                TextButton(onClick = { showTeamEmailPrompt = false }) { Text("取消") }
            },
        )
    }

    CompositionLocalProvider(
        LocalAvatarNotificationDot provides unreadNotifications.isNotEmpty(),
        LocalCardRevealHistory provides cardRevealHistory,
    ) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = screen == Screen.Main && !busy,
        drawerContent = {
            BoxWithConstraints {
                val drawerWidth = minOf(maxWidth * 0.9f, 360.dp)
                ModalDrawerSheet(
                    modifier = Modifier.width(drawerWidth).fillMaxHeight(),
                    drawerShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
                    drawerContainerColor = Cream,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                ) {
                    ProfileScreen(
                        account = accountState,
                        editProfile = {
                            openDrawerChild { navigation.show(Screen.ProfileEdit) }
                        },
                        onBindEmail = {
                            emailAuth.prepare(accountState.user?.email)
                            openDrawerChild {
                                navigation.show(Screen.EmailLogin(returnToProfile = true))
                            }
                        },
                        openSettings = {
                            openDrawerChild { navigation.show(Screen.Settings) }
                        },
                        showNotificationDot = unreadNotifications.isNotEmpty(),
                        openNotifications = {
                            openDrawerChild { navigation.show(Screen.Notifications) }
                        },
                        showAnnouncementDot = unreadAnnouncements.isNotEmpty(),
                        openAnnouncements = {
                            openDrawerChild { navigation.show(Screen.Announcements) }
                        },
                        logout = {
                            sidebarReturnPending = false
                            closeDrawerThen {
                                account.logout { navigation.reset(Screen.Welcome) }
                            }
                        },
                        nameCardStyle = nameCardStyle,
                        openNameCards = {
                            openDrawerChild { navigation.show(Screen.NameCards) }
                        },
                    )
                }
            }
        },
    ) {
        Scaffold(
            containerColor = if (screen == Screen.Welcome) Color(0xFF080806) else Cream,
            contentWindowInsets = if (
                screen == Screen.Welcome ||
                screen == Screen.Main ||
                screen is Screen.TeamDashboard ||
                screen is Screen.TeamDetail ||
                screen is Screen.ResumeDetail ||
                screen is Screen.ExperienceDetail
            ) {
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
            } else {
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            },
            snackbarHost = {
                SnackbarHost(
                    snackbar,
                    Modifier.imePadding().navigationBarsPadding()
                        .padding(bottom = if (screen == Screen.Main) 80.dp else 0.dp),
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
                    state.tab, accountState, competitions, mentors, clubs, teamBoard,
                    onTab = { if (it == state.tab) loadTab(it, force = true) else navigation.main(it) },
                    onOpen = navigation::show,
                    onCreateTeam = { openTeamFeature(Screen.TeamEditor()) },
                    onCreateTeamWorkspace = { openTeamFeature(Screen.TeamCreate) },
                    onCreateResume = { openTeamFeature(Screen.ResumeEditor()) },
                    onEditTeam = { openTeamFeature(Screen.TeamEditor(it)) },
                    onOpenTeamDashboard = { openTeamFeature(Screen.TeamDashboard(it)) },
                    onOpenTeamDetail = { openTeamFeature(Screen.TeamDetail(it)) },
                    onOpenResumeDetail = { openTeamFeature(Screen.ResumeDetail(it)) },
                    onOpenDiscoveryMine = { openTeamFeature(Screen.DiscoveryMine) },
                    onTeamEmailRequired = { showTeamEmailPrompt = true },
                    onWriteExperience = { navigation.show(Screen.ExperienceEditor(it)) },
                    openProfile = ::openProfileDrawer,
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
                    onCheckIn = account::checkIn,
                    modifier = modifier,
                )
                else -> Box(modifier.navigationBarsPadding()) {
                    when (page) {
                        Screen.Welcome -> WelcomeScreen(
                            busy = busy,
                            onEmailLogin = {
                                emailAuth.prepare()
                                navigation.show(Screen.EmailLogin(returnToProfile = false))
                            },
                            onGuestEnter = ::enterFromWelcome,
                        )
                        Screen.Tutorial -> TutorialScreen(::finishTutorial)
                        Screen.TutorialReview -> TutorialScreen(
                            onFinish = ::back,
                            reviewMode = true,
                        )
                        is Screen.Setup -> SetupScreen(
                            account, accountState, page, ::back,
                            next = {
                                if (account.setup.value.college != null) navigation.show(page.copy(step = 2))
                            },
                            finish = {
                                account.finishSetup {
                                    navigation.main(Tab.Home)
                                    if (page.editing) openProfileDrawer()
                                }
                            },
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
                                onDone = { navigation.replace(Screen.Event(page.event.id)) },
                                onMissing = { navigation.main() },
                            )
                        }
                        Screen.TeamCreate -> TeamCreateScreen(
                            vm = teamBoard,
                            competitions = competitions,
                            back = ::back,
                            onSaved = { team ->
                                navigation.replace(Screen.TeamDashboard(team.id))
                            },
                            onPublishRecruitment = { teamId ->
                                navigation.replace(Screen.TeamEditor(presetTeamId = teamId))
                            },
                        )
                        is Screen.TeamEditor -> CreateTeamScreen(
                            vm = teamBoard,
                            competitions = competitions,
                            teamId = page.teamId,
                            presetTeamId = page.presetTeamId,
                            nameCardStyle = nameCardStyle,
                            ownerName = accountState.user?.nickname.orEmpty(),
                            ownerCollege = accountState.user?.college.orEmpty(),
                            back = ::back,
                        ) { edited ->
                            teamBoard.refreshTeams()
                            navigation.main(Tab.Explore)
                            container.notify(if (edited) "组队信息已更新" else "组队信息已发布")
                        }
                        is Screen.TeamDashboard -> TeamDashboardScreen(
                            vm = teamBoard,
                            teamId = page.teamId,
                            back = ::back,
                            createRecruitment = { teamId ->
                                navigation.show(Screen.TeamEditor(presetTeamId = teamId))
                            },
                            openRecruitment = { recruitmentId ->
                                navigation.show(Screen.TeamDetail(recruitmentId))
                            },
                        )
                        is Screen.TeamDetail -> TeamDetailScreen(
                            vm = teamBoard,
                            teamId = page.teamId,
                            back = ::back,
                            editTeam = { navigation.show(Screen.TeamEditor(page.teamId)) },
                        )
                        is Screen.ResumeEditor -> ResumeEditorScreen(
                            vm = teamBoard,
                            competitions = competitions,
                            resumeId = page.resumeId,
                            nameCardStyle = nameCardStyle,
                            ownerName = accountState.user?.nickname.orEmpty(),
                            ownerCollege = accountState.user?.college.orEmpty(),
                            back = ::back,
                        ) {
                            navigation.main(Tab.Explore)
                        }
                        is Screen.ResumeDetail -> ResumeDetailScreen(
                            vm = teamBoard,
                            resumeId = page.resumeId,
                            back = ::back,
                            editResume = { navigation.show(Screen.ResumeEditor(page.resumeId)) },
                        )
                        Screen.DiscoveryMine -> DiscoveryMineScreen(
                            vm = teamBoard,
                            back = ::back,
                            openTeam = { navigation.show(Screen.TeamDetail(it)) },
                            openResume = { navigation.show(Screen.ResumeDetail(it)) },
                            editResume = { navigation.show(Screen.ResumeEditor(it)) },
                            editTeam = { navigation.show(Screen.TeamEditor(it)) },
                            openExperience = { navigation.show(Screen.ExperienceDetail(it)) },
                        )
                        is Screen.ExperienceDetail -> ExperienceDetailScreen(
                            vm = teamBoard,
                            postId = page.postId,
                            back = ::back,
                            edit = { navigation.show(Screen.ExperienceEditor(page.postId)) },
                        )
                        is Screen.ExperienceEditor -> ExperienceEditorScreen(
                            vm = teamBoard,
                            postId = page.postId,
                            back = ::back,
                            onSaved = { navigation.main(Tab.Explore) },
                        )
                        Screen.ProfileEdit -> ProfileEditScreen(accountState, ::back) { nickname, id, college, avatarData ->
                            account.saveProfile(nickname, id, college, avatarData) {
                                navigation.main(Tab.Home)
                                openProfileDrawer()
                            }
                        }
                        Screen.Settings -> SettingsScreen(
                            account = accountState,
                            darkMode = darkMode,
                            onDarkModeChange = container::setDarkMode,
                            onReminderDays = account::setReminderLeadDays,
                            back = ::back,
                        )
                        Screen.Notifications -> NotificationCenterScreen(
                            items = notifications,
                            back = ::back,
                            open = { item ->
                                when (val target = item.target) {
                                    is NotificationTarget.Event -> navigation.show(Screen.Event(target.id))
                                    is NotificationTarget.Team -> openTeamFeature(Screen.TeamDetail(target.id))
                                    is NotificationTarget.TeamDashboard -> openTeamFeature(
                                        Screen.TeamDashboard(target.id)
                                    )
                                    is NotificationTarget.Experience -> navigation.show(
                                        Screen.ExperienceDetail(target.id)
                                    )
                                }
                            },
                        )
                        Screen.Announcements -> AnnouncementCenterScreen(
                            items = announcementState.items,
                            loading = announcementState.loading,
                            error = announcementState.error,
                            retry = announcementsVm::refresh,
                            back = ::back,
                            open = { navigation.show(Screen.AnnouncementDetail(it)) },
                            openTutorial = { navigation.show(Screen.TutorialReview) },
                        )
                        Screen.NameCards -> NameCardSettingsScreen(
                            selected = nameCardStyle,
                            onSelect = {
                                container.setNameCardStyle(it.key)
                                account.saveNameCardStyle(it.key) {}
                            },
                            back = ::back,
                        )
                        is Screen.AnnouncementDetail -> {
                            val announcement = announcementState.items.firstOrNull { it.id == page.id }
                            if (announcement == null) {
                                unavailable(page, "公告不存在或已下架")
                            } else {
                                AnnouncementDetailScreen(announcement, ::back)
                            }
                        }
                        is Screen.EmailLogin -> EmailLoginScreen(
                            vm = emailAuth,
                            back = ::back,
                            onCodeSent = {
                                navigation.show(
                                    Screen.EmailCode(
                                        email = emailAuth.email,
                                        returnToProfile = page.returnToProfile,
                                    )
                                )
                            },
                        )
                        is Screen.EmailCode -> EmailCodeScreen(
                            vm = emailAuth,
                            back = ::back,
                            onVerified = {
                                revealAfterEmailLogin(page.returnToProfile)
                            },
                        )
                        Screen.Main -> Unit
                    }
                }
            }
        }
    }
}
}
}
