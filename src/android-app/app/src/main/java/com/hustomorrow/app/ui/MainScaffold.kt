package com.hustomorrow.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.hustomorrow.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.EventFilter
import com.hustomorrow.app.data.Options
import com.hustomorrow.app.ui.navigation.Screen
import com.hustomorrow.app.ui.navigation.Tab
import com.hustomorrow.app.ui.viewmodel.*
import com.hustomorrow.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun AppNavigation(tab: Tab, onSelect: (Tab) -> Unit) {
    Column {
        HorizontalDivider(color = Edge)
        Surface(color = Paper, shadowElevation = 10.dp) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tab.entries.forEach { target ->
                    if (target == Tab.Explore) {
                        CenterPrimaryItem(
                            selected = tab == target,
                            onClick = { onSelect(target) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    } else {
                        StandardTabItem(
                            target = target,
                            icon = when (target) {
                                Tab.Discover -> if (tab == target) Icons.Rounded.EmojiEvents else Icons.Outlined.EmojiEvents
                                Tab.Mentors -> if (tab == target) Icons.Rounded.School else Icons.Outlined.School
                                Tab.Clubs -> if (tab == target) Icons.Rounded.AccountBalance else Icons.Outlined.AccountBalance
                                Tab.Explore -> if (tab == target) Icons.Rounded.Explore else Icons.Outlined.Explore
                                Tab.Home -> if (tab == target) Icons.Rounded.AccountCircle else Icons.Outlined.PersonOutline
                            },
                            selected = tab == target,
                            onClick = { onSelect(target) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandardTabItem(
    target: Tab,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 3.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(28.dp).background(if (selected) PaleGold else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = target.label,
                modifier = Modifier.size(19.dp),
                tint = if (selected) Brown else Muted,
            )
        }
        Text(
            target.label,
            Modifier.padding(top = 2.dp),
            color = if (selected) Ink else Muted,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
        val bar by animateDpAsState(if (selected) 16.dp else 0.dp, tween(180), label = "Tab mark")
        Box(
            Modifier.padding(top = 3.dp).width(bar).height(3.dp).background(Gold, CircleShape),
        )
    }
}

@Composable
private fun CenterPrimaryItem(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gold = Gold
    val heroGold = HeroGold
    val breathing = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (!selected) {
            breathing.snapTo(1f)
            return@LaunchedEffect
        }
        while (true) {
            breathing.animateTo(1.03f, tween(1600, easing = FastOutSlowInEasing))
            breathing.animateTo(0.985f, tween(1600, easing = FastOutSlowInEasing))
        }
    }
    val selectedScale by animateFloatAsState(
        if (selected) 1.04f else 1f,
        animationSpec = tween(320),
        label = "Home selected scale",
    )

    val spin = rememberInfiniteTransition(label = "home ring")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "home ring angle",
    )
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 1.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .scale(selectedScale * breathing.value)
                .shadow(if (selected) 6.dp else 2.dp, CircleShape, clip = false)
                .background(
                    if (selected) {
                        Brush.radialGradient(listOf(Color(0xFFFFF6D0), Gold, Color(0xFFF0BE3A)))
                    } else {
                        Brush.radialGradient(listOf(Paper, PaleGold))
                    },
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    if (selected) Color.White.copy(alpha = 0.55f) else gold.copy(alpha = 0.45f),
                    0f,
                    360f,
                    false,
                    style = stroke,
                )
                rotate(angle) {
                    drawArc(if (selected) Color.White else gold, -8f, 64f, false, style = stroke)
                }
                rotate(-angle * 1.25f) {
                    drawArc(
                        if (selected) Color(0xFFFFF8DE) else heroGold,
                        120f,
                        28f,
                        false,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            Icon(
                painterResource(R.drawable.ic_stat_ginkgo),
                "发现",
                Modifier.size(20.dp),
                tint = if (selected) OnGold else Brown,
            )
        }
        Text(
            "发现",
            Modifier.padding(top = 1.dp),
            color = Ink,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun MainScreen(
    tab: Tab,
    account: AccountState,
    competitions: CompetitionViewModel,
    mentors: MentorViewModel,
    clubs: ClubViewModel,
    teamBoard: TeamBoardViewModel,
    onTab: (Tab) -> Unit,
    onOpen: (Screen) -> Unit,
    onCreateTeam: () -> Unit,
    onCreateTeamWorkspace: () -> Unit,
    onCreateResume: () -> Unit,
    onEditTeam: (Long) -> Unit,
    onOpenTeamDashboard: (Long) -> Unit,
    onOpenTeamDetail: (Long) -> Unit,
    onOpenResumeDetail: (Long) -> Unit,
    onOpenDiscoveryMine: () -> Unit,
    onTeamEmailRequired: () -> Unit,
    onWriteExperience: (Long?) -> Unit,
    openProfile: () -> Unit,
    onToggleSubscription: (Long) -> Unit,
    onToggleMentorFollow: (Long) -> Unit,
    onToggleClubFollow: (Long) -> Unit,
    onCheckIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var anyFilterVisible by remember { mutableStateOf(false) }
    val statusBarHeight = with(LocalDensity.current) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().height(232.dp).background(
                Brush.verticalGradient(
                    0f to SoftGold,
                    0.72f to SoftGold,
                    1f to Cream,
                ),
            ),
        ) {
            DotRippleBackground(Modifier.matchParentSize())
        }
        if (anyFilterVisible) {
            Box(
                Modifier.align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarHeight)
                    .background(Color.Black.copy(alpha = 0.20f))
                    .zIndex(12f)
            )
        }
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = { pageTransition(targetState.ordinal > initialState.ordinal, tab = true) },
                label = "Bottom navigation",
            ) { page ->
                CompositionLocalProvider(LocalCardRevealNamespace provides page.name) {
                    Box(Modifier.fillMaxSize().activePage(page == tab)) {
                    when (page) {
                        Tab.Home -> HomeScreen(
                            vm = competitions,
                            account = account,
                            discover = { onTab(Tab.Discover) },
                            openEvent = { onOpen(Screen.Event(it)) },
                            openClub = { onOpen(Screen.ClubInfo(it)) },
                            openMentor = { onOpen(Screen.MentorInfo(it.id)) },
                            manageTeams = { onTab(Tab.Clubs) },
                            browseTeams = { onTab(Tab.Explore) },
                            createTeamWorkspace = onCreateTeamWorkspace,
                            manageMentors = { onTab(Tab.Mentors) },
                            toggleClubFollow = onToggleClubFollow,
                            toggleMentorFollow = onToggleMentorFollow,
                            openProfile = openProfile,
                            checkIn = onCheckIn,
                            teamBoard = teamBoard,
                            openTeam = onOpenTeamDashboard,
                            openPendingTasks = {
                                teamBoard.selectMineSection("incoming")
                                onOpenDiscoveryMine()
                            },
                        )
                        Tab.Discover -> DiscoverScreen(
                            competitions,
                            account,
                            openProfile,
                            { onOpen(Screen.Event(it)) },
                            onToggleSubscription,
                            onFilterVisibilityChange = { anyFilterVisible = it },
                        )
                        Tab.Mentors -> MentorSearchScreen(
                            mentors,
                            account,
                            onToggleMentorFollow,
                            openProfile,
                            open = { onOpen(Screen.MentorInfo(it)) },
                            onFilterVisibilityChange = { anyFilterVisible = it },
                        )
                        Tab.Clubs -> ClubsScreen(
                            clubs,
                            account,
                            onToggleClubFollow,
                            openProfile,
                            open = { onOpen(Screen.ClubInfo(it)) },
                            onFilterVisibilityChange = { anyFilterVisible = it },
                        )
                        Tab.Explore -> TeamBoardScreen(
                            vm = teamBoard,
                            account = account,
                            openProfile = openProfile,
                            createTeam = onCreateTeam,
                            createResume = onCreateResume,
                            editTeam = onEditTeam,
                            openTeamDetail = onOpenTeamDetail,
                            openResumeDetail = onOpenResumeDetail,
                            openMine = onOpenDiscoveryMine,
                            onEmailRequired = onTeamEmailRequired,
                            openExperience = { onOpen(Screen.ExperienceDetail(it)) },
                            writeExperience = onWriteExperience,
                            onFilterVisibilityChange = { anyFilterVisible = it },
                        )
                    }
                    }
                }
            }
            AppNavigation(tab, onTab)
        }
    }
}

private val ListPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 24.dp, bottom = 18.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    vm: CompetitionViewModel,
    account: AccountState,
    discover: () -> Unit,
    openEvent: (Long) -> Unit,
    openClub: (com.hustomorrow.app.data.Club) -> Unit,
    openMentor: (com.hustomorrow.app.data.Mentor) -> Unit,
    manageTeams: () -> Unit,
    browseTeams: () -> Unit,
    createTeamWorkspace: () -> Unit,
    manageMentors: () -> Unit,
    toggleClubFollow: (Long) -> Unit,
    toggleMentorFollow: (Long) -> Unit,
    openProfile: () -> Unit,
    checkIn: () -> Unit,
    teamBoard: TeamBoardViewModel,
    openTeam: (Long) -> Unit,
    openPendingTasks: () -> Unit,
) {
    val list by vm.homeEvents.collectAsStateWithLifecycle()
    val savedScroll by vm.homeScroll.collectAsStateWithLifecycle()
    val teamBoardState by teamBoard.state.collectAsStateWithLifecycle()
    val myTeams = teamBoardState.teams
    val profileName = account.user?.nickname?.takeIf { it.isNotBlank() }
        ?: account.user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        ?: "Hustomorrow 用户"
    val listState = rememberLazyListState(savedScroll.first, savedScroll.second)
    LaunchedEffect(Unit) {
        teamBoard.refresh()
        teamBoard.refreshMine()
        teamBoard.refreshTeams()
    }
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().collect { (index, offset) -> vm.saveHomeScroll(index, offset) }
    }
    val featured = list.items.firstOrNull { it.deadline_status == "upcoming" && it.deadlineDate() != null }
    val showEmpty = list.items.isEmpty() && !list.loading && list.error == null
    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = list.refreshing || teamBoardState.mineLoading,
            onRefresh = {
                vm.refreshHome()
                teamBoard.refresh()
                teamBoard.refreshMine()
                teamBoard.refreshTeams()
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = ListPadding,
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProfileAvatarButton(account, openProfile, size = 58.dp)
                Column(Modifier.weight(1f)) {
                    Header(
                        profileName,
                        "${account.subscriptions.size} 个赛事 · ${account.followedClubs.size} 个组织 · ${account.followedMentors.size} 位导师",
                    )
                }
            }
            DailyCheckInCard(account, checkIn, Modifier.padding(top = 14.dp))
            HomePendingTasksCard(teamBoardState, openPendingTasks)
        }
        item { SectionHeaderAction("我的队伍", "创建", createTeamWorkspace) }
        if (teamBoardState.teamsLoading && teamBoardState.teams.isEmpty()) {
            item { Loading() }
        } else if (teamBoardState.teamsError != null && teamBoardState.teams.isEmpty()) {
            item { InlineState(teamBoardState.teamsError!!, teamBoard::refreshTeams) }
        } else if (myTeams.isEmpty()) {
            item {
                Panel(Modifier.reveal()) {
                    HomeEmpty(
                        "暂无队伍",
                        "申请加入或被邀请加入队伍后，会在这里显示。",
                        "去发现队伍",
                        browseTeams,
                    )
                }
            }
        } else {
            itemsIndexed(myTeams, key = { _, team -> "my-team-${team.id}" }) { index, team ->
                HomeTeamSummaryCard(
                    team = team,
                    onOpen = { openTeam(team.id) },
                    modifier = Modifier.animateItem()
                        .staggeredReveal(index, team.id),
                )
            }
        }
        item { SectionTitle("订阅的赛事") }
        if (showEmpty) item {
            Panel(Modifier.reveal()) {
                HomeEmpty("还没有订阅赛事", "浏览校园赛事，订阅感兴趣的机会。", "去赛事页", discover)
            }
        }
        if (featured != null) item {
            FeaturedEvent(featured) { openEvent(featured.id) }
        }
        itemsIndexed(
            list.items.filter { it.id != featured?.id },
            key = { _, event -> "subscribed-${event.id}" },
        ) { index, event ->
            EventRow(
                event,
                event.deadlineLabel(),
                Modifier.animateItem().staggeredReveal(index, event.id),
            ) { openEvent(event.id) }
        }
        pageFooter(list, "", listState, vm::moreHome, showEndHint = false)
        item {
            SectionHeaderAction("关注的组织", "查看全部", manageTeams)
        }
        if (account.followedClubs.isEmpty()) item {
            Panel(Modifier.reveal()) {
                HomeEmpty("还没有关注组织", "到组织页查看校园创新组织和研究方向。", "浏览组织", manageTeams)
            }
        } else {
            itemsIndexed(
                account.followedClubs.take(3),
                key = { _, club -> "followed-club-${club.id}" },
            ) { index, club ->
                RowCard(
                    club.name,
                    "${club.category} · ${club.college}",
                    { IconTile(Icons.Rounded.Groups) },
                    { openClub(club) },
                    modifier = Modifier.animateItem()
                        .staggeredReveal(index, club.id),
                    bookmark = {
                        BookmarkToggle(
                            checked = true,
                            onCheckedChange = { toggleClubFollow(club.id) },
                            iconSize = 20.dp,
                            touchSize = 38.dp,
                            description = "取消关注 ${club.name}",
                            enabled = !account.busy,
                        )
                    },
                )
            }
        }
        item {
            SectionHeaderAction("关注的导师", "查看全部", manageMentors)
        }
        if (account.followedMentors.isEmpty()) item {
            Panel(Modifier.reveal()) {
                HomeEmpty("还没有关注导师", "按姓名、研究方向或学院找到适合的老师。", "去找导师", manageMentors)
            }
        } else {
            itemsIndexed(
                account.followedMentors.take(3),
                key = { _, mentor -> "followed-mentor-${mentor.id}" },
            ) { index, mentor ->
                RowCard(
                    mentor.name,
                    listOfNotNull(
                        mentor.college,
                        mentor.research_direction?.takeIf { it.isNotBlank() },
                    ).joinToString("\n"),
                    { MentorAvatar(mentor.name, 50.dp) },
                    { openMentor(mentor) },
                    modifier = Modifier.animateItem()
                        .staggeredReveal(index, mentor.id),
                    bookmark = {
                        BookmarkToggle(
                            checked = true,
                            onCheckedChange = { toggleMentorFollow(mentor.id) },
                            iconSize = 20.dp,
                            touchSize = 38.dp,
                            description = "取消关注 ${mentor.name}",
                            enabled = !account.busy,
                        )
                    },
                )
            }
        }
        item {
            Text(
                "校园应用要让人知道。",
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
            )
        }
            }
        }
        ScrollToTopButton(
            state = listState,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun HomeTeamSummaryCard(
    team: com.hustomorrow.app.data.TeamInfo,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val countdown = competitionCountdown(team.competition_deadline)
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                team.competition_title,
                color = Brown,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                team.name,
                color = Ink,
                fontSize = 19.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Groups, null, Modifier.size(16.dp), tint = Muted)
                    Text(
                        "${team.members.size} 名成员",
                        color = Muted,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp), tint = Muted)
                    Text(
                        countdown,
                        color = if (countdown == "赛事已截止") {
                            Muted
                        } else {
                            Brown
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    "查看队伍",
                    Modifier.size(17.dp),
                    tint = Brown,
                )
            }
        }
    }
}

internal fun competitionCountdown(raw: String?): String {
    if (raw.isNullOrBlank()) return "赛事时间待确认"
    val deadline = runCatching { OffsetDateTime.parse(raw) }.getOrNull()
        ?: return "赛事时间待确认"
    val now = java.time.ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))
    val target = deadline.atZoneSameInstant(now.zone)
    if (!target.isAfter(now)) return "赛事报名已截止"
    val days = ChronoUnit.DAYS.between(now.toLocalDate(), target.toLocalDate())
    return when {
        days == 0L -> "赛事报名今天截止"
        days == 1L -> "赛事报名还剩 1 天"
        else -> "赛事报名还剩 $days 天"
    }
}

/*
From Uiverse.io by joe-watson-sbf - https://uiverse.io/joe-watson-sbf/little-goat-24
MIT License, Copyright (c) joe-watson-sbf (Joseph Watzson)
*/
@Composable
private fun DailyCheckInCard(
    account: AccountState,
    onCheckIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.of("Asia/Shanghai") }
    var today by remember { mutableStateOf(LocalDate.now(zone)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            today = LocalDate.now(zone)
        }
    }
    val checkedIn = account.lastCheckInDate == today.toString()
    val rotation by animateFloatAsState(
        targetValue = if (checkedIn) 180f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "Daily check-in flip",
    )
    val dateText = remember(today) {
        today.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE))
    }
    val shape = RoundedCornerShape(22.dp)
    val coral = Color(0xFFE8896C)
    val frontBrush = Brush.linearGradient(
        listOf(PaleGold, Color(0xFFFFF3DF), Peach, SoftGold),
    )
    val backBrush = Brush.linearGradient(
        listOf(Color(0xFFF6B18E), HeroGold, PaleGold, Color(0xFFFFDAA7)),
    )

    Box(
        modifier
            .fillMaxWidth()
            .height(116.dp)
            .clip(shape)
            .clickable(enabled = !checkedIn && !account.busy, onClick = onCheckIn),
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                rotationY = rotation
                cameraDistance = 16f * density
            },
        ) {
            CheckInFace(
                date = dateText,
                title = "每日打卡",
                action = "点击打卡",
                brush = frontBrush,
                shape = shape,
                borderColor = coral,
                icon = Icons.Rounded.CalendarMonth,
                modifier = Modifier.matchParentSize().graphicsLayer {
                    alpha = if (rotation < 90f) 1f else 0f
                },
            )
            CheckInFace(
                date = "今天 · $dateText",
                title = "已连续打卡 ${account.checkInStreak} 天",
                action = "明天再来续上",
                brush = backBrush,
                shape = shape,
                borderColor = Color.White.copy(alpha = 0.55f),
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.matchParentSize().graphicsLayer {
                    rotationY = 180f
                    alpha = if (rotation >= 90f) 1f else 0f
                },
            )
        }
    }
}

@Composable
private fun CheckInFace(
    date: String,
    title: String,
    action: String,
    brush: Brush,
    shape: RoundedCornerShape,
    borderColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .shadow(10.dp, shape)
            .background(brush, shape)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 19.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(54.dp).background(Color.White.copy(alpha = 0.52f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(27.dp), tint = Brown)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                date,
                color = Brown,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title,
                color = Ink,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                action,
                color = Ink.copy(alpha = 0.72f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            null,
            Modifier.size(20.dp),
            tint = Ink.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun HomePendingTasksCard(
    state: TeamBoardState,
    onClick: () -> Unit,
) {
    val applicationCount = state.incomingApplications.count { it.status == "pending" }
    val invitationCount = state.resumeInvitations.count { it.status == "pending" }
    if (applicationCount == 0 && invitationCount == 0) return
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.TaskAlt, PaleGold, 38.dp)
                Spacer(Modifier.width(10.dp))
                Text("待处理事务", Modifier.weight(1f), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp), tint = Brown)
            }
            if (applicationCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(6.dp).background(Brown, CircleShape))
                    Text("$applicationCount 份入队申请等待处理", color = Ink, fontSize = 13.sp)
                }
            }
            if (invitationCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(6.dp).background(Brown, CircleShape))
                    Text("$invitationCount 个队伍邀请等待回应", color = Ink, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderAction(title: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SectionTitle(title) }
        TextButton(onClick = onClick) {
            Text(action)
            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp))
        }
    }
}

@Composable
private fun HomeEmpty(title: String, subtitle: String, action: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionTitle(title)
        Text(subtitle, color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        ActionButton(action, onClick, arrow = true)
    }
}

@Composable
private fun FeaturedEvent(event: Competition, onClick: () -> Unit) {
    val sweep = rememberGoldSweep(reverse = true)
    val brown = Brown
    Panel(Modifier.reveal(), color = HeroGold, onClick = onClick) {
        Box {
            Canvas(Modifier.align(Alignment.TopEnd).size(142.dp, 102.dp).graphicsLayer { rotationZ = (sweep - 0.5f) * 28f }) {
                val center = Offset(size.width * 0.56f, size.height * 0.45f)
                repeat(7) { index ->
                    val radius = (17 + index * 6).dp.toPx()
                    drawOval(brown.copy(alpha = 0.20f), Offset(center.x - radius, center.y - radius / 2),
                        androidx.compose.ui.geometry.Size(radius * 2, radius), style = Stroke(1.dp.toPx()))
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(end = 34.dp, top = 25.dp)) {
                IconTile(Icons.Rounded.Event, Gold, 43.dp)
            }
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Badge("最近报名截止", WelcomeCream)
                Title(event.title, 23)
                Caption(event.deadlineLabel())
                HorizontalDivider(color = Brown.copy(alpha = 0.40f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("查看赛事详情", color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(19.dp), tint = Ink)
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: Competition, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    RowCard(event.title, subtitle, {
        IconTile(if (event.event_type == "exam") Icons.AutoMirrored.Rounded.Assignment else Icons.Rounded.CalendarMonth,
            if (event.deadline_status == "unknown") Peach else PaleGold)
    }, onClick, modifier = modifier)
}

@Composable
private fun SubscribableEventRow(
    event: Competition,
    subscribed: Boolean,
    onToggleSubscription: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    RowCard(
        title = event.title,
        subtitle = "${event.category} · ${event.deadlineLabel()}",
        leading = {
            IconTile(
                if (event.event_type == "exam") Icons.AutoMirrored.Rounded.Assignment else Icons.Rounded.CalendarMonth,
                if (event.deadline_status == "unknown") Peach else PaleGold,
            )
        },
        onClick = onClick,
        minHeight = 96.dp,
        modifier = modifier,
        bookmark = {
            BookmarkToggle(
                checked = subscribed,
                onCheckedChange = { onToggleSubscription() },
                iconSize = 20.dp,
                touchSize = 38.dp,
                description = if (subscribed) "取消订阅 ${event.title}" else "订阅 ${event.title}",
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverScreen(
    vm: CompetitionViewModel,
    account: AccountState,
    openProfile: () -> Unit,
    open: (Long) -> Unit,
    toggleSubscription: (Long) -> Unit,
    onFilterVisibilityChange: (Boolean) -> Unit = {},
) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val discovery by vm.discovery.collectAsStateWithLifecycle()
    val savedScroll by vm.discoveryScroll.collectAsStateWithLifecycle()
    val listState = rememberLazyListState(savedScroll.first, savedScroll.second)
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().collect { (index, offset) -> vm.saveDiscoveryScroll(index, offset) }
    }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    ReportFilterVisibility(showFilters, onFilterVisibilityChange)
    val active = listOfNotNull(filter.type, filter.college, filter.category, filter.deadline).size +
        if (filter.sort == "latest") 1 else 0
    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = discovery.refreshing,
            onRefresh = vm::refreshDiscovery,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = ListPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileAvatarButton(account, openProfile)
                SearchFilterBar(
                    query = filter.query,
                    placeholder = "搜索赛事名称或摘要",
                    onQueryChange = { vm.updateFilter(filter.copy(query = it)) },
                    filterActive = active > 0,
                    onFilterClick = { showFilters = !showFilters },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        itemsIndexed(discovery.items, key = { _, event -> event.id }) { index, event ->
            SubscribableEventRow(
                event = event,
                subscribed = event.id in account.subscriptions,
                onToggleSubscription = { toggleSubscription(event.id) },
                modifier = Modifier.animateItem()
                    .staggeredReveal(index, event.id),
            ) { open(event.id) }
        }
            pageFooter(discovery, "没有符合条件的赛事", listState, vm::moreDiscovery)
            }
        }
        ScrollToTopButton(
            state = listState,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
        FilterDropdownOverlay(
            visible = showFilters,
            onDismiss = { showFilters = false },
            topPadding = 82.dp,
            toggleTopPadding = 33.dp,
            toggleEndPadding = 32.dp,
        ) {
            EventFilterDropdown(
                options = account.options,
                filter = filter,
                close = { showFilters = false },
                apply = vm::updateFilter,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventFilterDropdown(options: Options, filter: EventFilter, close: () -> Unit, apply: (EventFilter) -> Unit) {
    var type by remember { mutableStateOf(filter.type) }
    var college by remember { mutableStateOf(filter.college) }
    var category by remember { mutableStateOf(filter.category) }
    var deadline by remember { mutableStateOf(filter.deadline) }
    var sort by remember { mutableStateOf(filter.sort) }
    CompactFilterPanel(
        sortOptions = listOf("deadline" to "截止时间", "latest" to "最新发布"),
        selectedSort = sort,
        onSort = { sort = it },
        sections = listOf(
            FilterMenuSection(
                title = "赛事类型",
                options = listOf("" to "全部", "competition" to "竞赛", "exam" to "考试"),
                selected = setOf(type.orEmpty()),
                multiSelect = false,
                onToggle = { type = it.ifBlank { null } },
                onClear = { type = null },
            ),
            FilterMenuSection(
                title = "适用学院",
                options = listOf("" to "全部学院") + options.colleges.map { it to it },
                selected = setOf(college.orEmpty()),
                multiSelect = false,
                onToggle = { college = it.ifBlank { null } },
                onClear = { college = null },
            ),
            FilterMenuSection(
                title = "赛事类别",
                options = listOf("" to "全部类别") + options.competition_categories.map { it to it },
                selected = setOf(category.orEmpty()),
                multiSelect = false,
                onToggle = { category = it.ifBlank { null } },
                onClear = { category = null },
            ),
            FilterMenuSection(
                title = "截止状态",
                options = listOf(
                    "" to "全部状态",
                    "upcoming" to "未截止",
                    "expired" to "已截止",
                    "unknown" to "待确认",
                ),
                selected = setOf(deadline.orEmpty()),
                multiSelect = false,
                onToggle = { deadline = it.ifBlank { null } },
                onClear = { deadline = null },
            ),
        ),
        onReset = {
            type = null
            college = null
            category = null
            deadline = null
            sort = "deadline"
        },
        onApply = {
            apply(
                filter.copy(
                    type = type,
                    college = college,
                    category = category,
                    deadline = deadline,
                    sort = sort,
                )
            )
            close()
        },
    )
}

@Composable
fun SelectionDialog(
    title: String,
    values: List<String>,
    selected: String?,
    emptyLabel: String?,
    close: () -> Unit,
    choose: (String?) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close, title = { Text(title) }, containerColor = Cream,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (values.size > 8) SearchField(query, "搜索选项") { query = it }
                LazyColumn(Modifier.heightIn(max = 310.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (emptyLabel != null && query.isBlank()) item {
                        ChoiceCard(emptyLabel, null, selected == null) { choose(null) }
                    }
                    val matches = values.filter { it.contains(query.trim(), ignoreCase = true) }
                    items(matches, key = { it }) { value ->
                        ChoiceCard(value, null, selected == value, Modifier.animateItem()) { choose(value) }
                    }
                    if (matches.isEmpty()) item { InlineState("没有匹配的选项") }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("取消") } },
    )
}
