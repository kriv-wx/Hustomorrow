package com.hustomorrow.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    val icons = listOf(Icons.Rounded.Home, Icons.Rounded.Explore, Icons.Rounded.School, Icons.Rounded.Groups, Icons.Rounded.Person)
    Column {
        HorizontalDivider(color = Edge)
        NavigationBar(containerColor = Color.White, tonalElevation = 0.dp, modifier = Modifier.heightIn(min = 68.dp)) {
            Tab.entries.forEachIndexed { index, target ->
                NavigationBarItem(
                    selected = tab == target, onClick = { onSelect(target) },
                    icon = { Icon(icons[index], null, Modifier.size(22.dp)) },
                    label = { Text(target.label, fontSize = 11.sp, lineHeight = 14.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = PaleGold, selectedIconColor = Brown, selectedTextColor = Ink,
                        unselectedIconColor = Muted, unselectedTextColor = Muted,
                    ),
                )
            }
        }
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
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { pageTransition(targetState.ordinal > initialState.ordinal, tab = true) },
            label = "Bottom navigation",
        ) { page ->
            Box(Modifier.fillMaxSize().activePage(page == tab)) {
                when (page) {
                    Tab.Home -> HomeScreen(competitions, account, { onTab(Tab.Discover) }) { onOpen(Screen.Event(it)) }
                    Tab.Discover -> DiscoverScreen(competitions, account.options) { onOpen(Screen.Event(it)) }
                    Tab.Mentors -> MentorSearchScreen(mentors, account) { onOpen(Screen.MentorInfo(it)) }
                    Tab.Clubs -> ClubsScreen(clubs, account.options.club_categories) { onOpen(Screen.ClubInfo(it)) }
                    Tab.Profile -> ProfileScreen(account, { onOpen(Screen.ProfileEdit) }, onManageSubscriptions, onLogout)
                }
            }
        }
        AppNavigation(tab, onTab)
    }
}

private val ListPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 24.dp, bottom = 18.dp)

@Composable
private fun HomeScreen(vm: CompetitionViewModel, account: AccountState, discover: () -> Unit, open: (Long) -> Unit) {
    val list by vm.homeEvents.collectAsStateWithLifecycle()
    val recommended by vm.recommendations.collectAsStateWithLifecycle()
    val featured = list.items.firstOrNull { it.deadline_status == "upcoming" && it.deadlineDate() != null }
    val showEmpty = list.items.isEmpty() && !list.loading && list.error == null
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        if (!showEmpty) item {
            Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Ginkgo(34.dp)
                Text("Hustomorrow", Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                account.user?.college?.let { Badge(shortCollege(it)) }
            }
        }
        item {
            Header(
                "我的赛事",
                if (showEmpty) "订阅的赛事会在这里显示。" else "已订阅 ${account.subscriptions.size} 项 · 按截止时间排序",
            )
        }
        if (showEmpty) item {
            Panel(Modifier.reveal()) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 355.dp).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                ) {
                    IconTile(Icons.Rounded.BookmarkBorder, size = 78.dp)
                    SectionTitle("还没有订阅赛事")
                    Text("浏览校园赛事，订阅你感兴趣的活动。", color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                    ActionButton("去发现赛事", discover, arrow = true)
                }
            }
        }
        if (featured != null) item {
            FeaturedEvent(featured) { open(featured.id) }
        }
        items(list.items.filter { it.id != featured?.id }, key = { "subscribed-${it.id}" }) {
            EventRow(it, "已订阅 · ${it.deadlineLabel()}", Modifier.animateItem()) { open(it.id) }
        }
        pageFooter(list, "", vm::moreHome)
        if (!showEmpty) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SectionTitle("学院推荐") }
                    TextButton(onClick = discover) {
                        Text("看全部")
                        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp))
                    }
                }
            }
            when {
                recommended.loading -> item { Loading() }
                recommended.error != null -> item { InlineState(recommended.error.orEmpty(), vm::loadRecommendations) }
                else -> {
                    val recommendations = recommended.items.filter { it.id !in account.subscriptions }
                    items(recommendations, key = { "recommended-${it.id}" }) {
                        EventRow(it, "${it.category} · ${it.audience()}", Modifier.animateItem()) { open(it.id) }
                    }
                    if (recommendations.isEmpty()) item { InlineState("暂无其他推荐赛事") }
                }
            }
        }
    }
}

@Composable
private fun FeaturedEvent(event: Competition, onClick: () -> Unit) {
    Panel(Modifier.reveal(), color = Color(0xFFFFD75F), onClick = onClick) {
        Box {
            Canvas(Modifier.align(Alignment.TopEnd).size(142.dp, 102.dp)) {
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
private fun DiscoverScreen(vm: CompetitionViewModel, options: Options, open: (Long) -> Unit) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val discovery by vm.discovery.collectAsStateWithLifecycle()
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    val active = listOfNotNull(filter.college, filter.category, filter.deadline).size
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Header("发现赛事", "按学院、类型和截止状态查找活动。") }
        item { SearchField(filter.query, "搜索赛事名称或摘要") { vm.updateFilter(filter.copy(query = it)) } }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(null to "全部", "competition" to "竞赛", "exam" to "考试").forEach { (value, label) ->
                        Chip(label, filter.type == value) { vm.updateFilter(filter.copy(type = value)) }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Chip(if (active == 0) "筛选" else "筛选 · $active", active > 0) { showFilters = true }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionTitle(if (active == 0 && filter.type == null && filter.query.isBlank()) "全部赛事" else "筛选结果") }
                Box {
                    TextButton(onClick = { showSort = true }) {
                        Text(if (filter.sort == "latest") "最新发布" else "截止时间")
                        Icon(Icons.Rounded.ExpandMore, null, Modifier.size(16.dp))
                    }
                    DropdownMenu(showSort, onDismissRequest = { showSort = false }) {
                        listOf("deadline" to "截止时间", "latest" to "最新发布").forEach { (value, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                showSort = false
                                vm.updateFilter(filter.copy(sort = value))
                            })
                        }
                    }
                }
            }
        }
        items(discovery.items, key = { it.id }) { event ->
            EventRow(event, "${event.category} · ${event.deadlineLabel()}", Modifier.animateItem()) { open(event.id) }
        }
        pageFooter(discovery, "没有符合条件的赛事", vm::moreDiscovery)
    }
    if (showFilters) FilterSheet(options, filter, { showFilters = false }, vm::updateFilter)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(options: Options, filter: EventFilter, close: () -> Unit, apply: (EventFilter) -> Unit) {
    var college by remember { mutableStateOf(filter.college) }
    var category by remember { mutableStateOf(filter.category) }
    var deadline by remember { mutableStateOf(filter.deadline) }
    var pick by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = close, containerColor = Cream) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("筛选赛事")
            RowCard("适用学院", college ?: "全部学院", { IconTile(Icons.Rounded.School) }, { pick = "college" }, 66.dp)
            RowCard("赛事类别", category ?: "全部类别", { IconTile(Icons.Rounded.Category) }, { pick = "category" }, 66.dp)
            Caption("截止状态")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null to "全部", "upcoming" to "未截止", "expired" to "已截止", "unknown" to "待确认").forEach { (value, label) ->
                    Chip(label, deadline == value) { deadline = value }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("重置", { college = null; category = null; deadline = null }, Modifier.weight(1f), primary = false)
                ActionButton("应用筛选", {
                    apply(filter.copy(college = college, category = category, deadline = deadline))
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

private fun shortCollege(value: String) = when (value) {
    "计算机科学与技术学院" -> "计算机学院"
    "机械科学与工程学院" -> "机械学院"
    else -> value.take(11)
}
