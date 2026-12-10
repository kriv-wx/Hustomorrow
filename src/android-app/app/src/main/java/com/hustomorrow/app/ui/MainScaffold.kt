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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import com.hustomorrow.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.EventFilter
import com.hustomorrow.app.data.Options
import com.hustomorrow.app.ui.navigation.Screen
import com.hustomorrow.app.ui.navigation.Tab
import com.hustomorrow.app.ui.viewmodel.*
import com.hustomorrow.app.ui.theme.*

@Composable
fun AppNavigation(tab: Tab, onSelect: (Tab) -> Unit) {
    val icons = listOf(
        Icons.Rounded.EmojiEvents,
        Icons.Rounded.School,
        Icons.Rounded.Home,
        Icons.Rounded.Groups,
        Icons.Rounded.Person,
    )
    Column {
        HorizontalDivider(color = Edge)
        Surface(color = Color.White, shadowElevation = 10.dp) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tab.entries.forEachIndexed { index, target ->
                    if (target == Tab.Home) {
                        CenterHomeItem(
                            selected = tab == target,
                            onClick = { onSelect(target) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    } else {
                        StandardTabItem(
                            target = target,
                            icon = icons[index],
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
private fun CenterHomeItem(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                        Brush.radialGradient(listOf(Color.White, PaleGold))
                    },
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    if (selected) Color.White.copy(alpha = 0.55f) else Gold.copy(alpha = 0.45f),
                    0f,
                    360f,
                    false,
                    style = stroke,
                )
                rotate(angle) {
                    drawArc(if (selected) Color.White else Gold, -8f, 64f, false, style = stroke)
                }
                rotate(-angle * 1.25f) {
                    drawArc(
                        if (selected) Color(0xFFFFF8DE) else HeroGold,
                        120f,
                        28f,
                        false,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            Icon(
                painterResource(R.drawable.ic_stat_ginkgo),
                "首页",
                Modifier.size(20.dp),
                tint = if (selected) Ink else Brown,
            )
        }
        Text(
            "首页",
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
    onTab: (Tab) -> Unit,
    onOpen: (Screen) -> Unit,
    onManageSubscriptions: () -> Unit,
    onToggleSubscription: (Long) -> Unit,
    onToggleMentorFollow: (Long) -> Unit,
    onToggleClubFollow: (Long) -> Unit,
    onLogout: () -> Unit,
    onReminderDays: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
            transitionSpec = { pageTransition(targetState.ordinal > initialState.ordinal, tab = true) },
            label = "Bottom navigation",
        ) { page ->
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
                        manageMentors = { onTab(Tab.Mentors) },
                        toggleClubFollow = onToggleClubFollow,
                        toggleMentorFollow = onToggleMentorFollow,
                    )
                    Tab.Discover -> DiscoverScreen(competitions, account, { onOpen(Screen.Event(it)) }, onToggleSubscription)
                    Tab.Mentors -> MentorSearchScreen(mentors, account, onToggleMentorFollow) { onOpen(Screen.MentorInfo(it)) }
                    Tab.Clubs -> ClubsScreen(clubs, account, onToggleClubFollow) { onOpen(Screen.ClubInfo(it)) }
                    Tab.Profile -> ProfileScreen(
                        account,
                        { onOpen(Screen.ProfileEdit) },
                        onManageSubscriptions,
                        onLogout,
                        onReminderDays,
                    )
                }
            }
        }
        AppNavigation(tab, onTab)
    }
}

private val ListPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 24.dp, bottom = 18.dp)

@Composable
private fun HomeScreen(
    vm: CompetitionViewModel,
    account: AccountState,
    discover: () -> Unit,
    openEvent: (Long) -> Unit,
    openClub: (com.hustomorrow.app.data.Club) -> Unit,
    openMentor: (com.hustomorrow.app.data.Mentor) -> Unit,
    manageTeams: () -> Unit,
    manageMentors: () -> Unit,
    toggleClubFollow: (Long) -> Unit,
    toggleMentorFollow: (Long) -> Unit,
) {
    val list by vm.homeEvents.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val featured = list.items.firstOrNull { it.deadline_status == "upcoming" && it.deadlineDate() != null }
    val showEmpty = list.items.isEmpty() && !list.loading && list.error == null
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = ListPadding,
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
        item {
            Header(
                "我的关注",
                "${account.subscriptions.size} 个赛事 · ${account.followedClubs.size} 个团队 · ${account.followedMentors.size} 位导师",
            )
            if (account.subscriptions.isNotEmpty() && account.reminderLeadDays >= 0) {
                Text(
                    reminderLeadLabel(account.reminderLeadDays),
                    Modifier.padding(top = 8.dp),
                    color = Brown,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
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
        items(list.items.filter { it.id != featured?.id }, key = { "subscribed-${it.id}" }) {
            EventRow(it, it.deadlineLabel(), Modifier.animateItem()) { openEvent(it.id) }
        }
        pageFooter(list, "", listState, vm::moreHome)
        item {
            SectionHeaderAction("关注的团队", "查看全部", manageTeams)
        }
        if (account.followedClubs.isEmpty()) item {
            Panel(Modifier.reveal()) {
                HomeEmpty("还没有关注团队", "到团队页查看创新团队和研究方向。", "浏览团队", manageTeams)
            }
        } else {
            items(account.followedClubs.take(3), key = { "followed-club-${it.id}" }) { club ->
                RowCard(
                    club.name,
                    "${club.category} · ${club.college}",
                    { IconTile(Icons.Rounded.Groups) },
                    { openClub(club) },
                    modifier = Modifier.animateItem(),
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
            items(account.followedMentors.take(3), key = { "followed-mentor-${it.id}" }) { mentor ->
                RowCard(
                    mentor.name,
                    listOfNotNull(
                        mentor.college,
                        mentor.research_direction?.takeIf { it.isNotBlank() },
                    ).joinToString("\n"),
                    { MentorAvatar(mentor.name, 50.dp) },
                    { openMentor(mentor) },
                    modifier = Modifier.animateItem(),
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
        ScrollToTopButton(
            state = listState,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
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
    Panel(Modifier.reveal(), color = Color(0xFFFFD75F), onClick = onClick) {
        Box {
            Canvas(Modifier.align(Alignment.TopEnd).size(142.dp, 102.dp).graphicsLayer { rotationZ = (sweep - 0.5f) * 28f }) {
                val center = Offset(size.width * 0.56f, size.height * 0.45f)
                repeat(7) { index ->
                    val radius = (17 + index * 6).dp.toPx()
                    drawOval(Brown.copy(alpha = 0.20f), Offset(center.x - radius, center.y - radius / 2),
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

@Composable
private fun DiscoverScreen(
    vm: CompetitionViewModel,
    account: AccountState,
    open: (Long) -> Unit,
    toggleSubscription: (Long) -> Unit,
) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val discovery by vm.discovery.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val active = listOfNotNull(filter.type, filter.college, filter.category, filter.deadline).size +
        if (filter.sort == "latest") 1 else 0
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = ListPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item {
            SearchFilterBar(
                query = filter.query,
                placeholder = "搜索赛事名称或摘要",
                onQueryChange = { vm.updateFilter(filter.copy(query = it)) },
                filterActive = active > 0,
                onFilterClick = { showFilters = true },
            )
        }
        items(discovery.items, key = { it.id }) { event ->
            SubscribableEventRow(
                event = event,
                subscribed = event.id in account.subscriptions,
                onToggleSubscription = { toggleSubscription(event.id) },
                modifier = Modifier.animateItem(),
            ) { open(event.id) }
        }
            pageFooter(discovery, "没有符合条件的赛事", listState, vm::moreDiscovery)
        }
        ScrollToTopButton(
            state = listState,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (showFilters) FilterSheet(account.options, filter, { showFilters = false }, vm::updateFilter)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(options: Options, filter: EventFilter, close: () -> Unit, apply: (EventFilter) -> Unit) {
    var type by remember { mutableStateOf(filter.type) }
    var college by remember { mutableStateOf(filter.college) }
    var category by remember { mutableStateOf(filter.category) }
    var deadline by remember { mutableStateOf(filter.deadline) }
    var sort by remember { mutableStateOf(filter.sort) }
    var pick by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = close, containerColor = Cream) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("筛选赛事")
            Caption("赛事类型")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null to "全部", "competition" to "竞赛", "exam" to "考试").forEach { (value, label) ->
                    Chip(label, type == value) { type = value }
                }
            }
            RowCard("适用学院", college ?: "全部学院", { IconTile(Icons.Rounded.School) }, { pick = "college" }, 66.dp)
            RowCard("赛事类别", category ?: "全部类别", { IconTile(Icons.Rounded.Category) }, { pick = "category" }, 66.dp)
            Caption("截止状态")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null to "全部", "upcoming" to "未截止", "expired" to "已截止", "unknown" to "待确认").forEach { (value, label) ->
                    Chip(label, deadline == value) { deadline = value }
                }
            }
            Caption("排序方式")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("截止时间", sort == "deadline") { sort = "deadline" }
                Chip("最新发布", sort == "latest") { sort = "latest" }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("重置", {
                    type = null
                    college = null
                    category = null
                    deadline = null
                    sort = "deadline"
                }, Modifier.weight(1f), primary = false)
                ActionButton("应用筛选", {
                    apply(filter.copy(
                        type = type,
                        college = college,
                        category = category,
                        deadline = deadline,
                        sort = sort,
                    ))
                    close()
                }, Modifier.weight(2f))
            }
        }
    }
    when (pick) {
        "college" -> SelectionDialog("选择学院", options.colleges, college, "全部学院", { pick = "" }) { college = it; pick = "" }
        "category" -> SelectionDialog("选择类别", options.competition_categories, category, "全部类别", { pick = "" }) { category = it; pick = "" }
    }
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
