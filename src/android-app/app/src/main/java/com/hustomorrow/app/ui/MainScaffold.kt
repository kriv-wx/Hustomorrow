package com.hustomorrow.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.Mentor
import com.hustomorrow.app.ui.theme.AccentPale
import com.hustomorrow.app.ui.theme.AccentSoft
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Line
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.Paper
import com.hustomorrow.app.ui.theme.WarmBrown
import kotlinx.coroutines.delay

private data class MainTab(
    val label: String,
    val icon: ImageVector,
)

private val tabs = listOf(
    MainTab("首页", Icons.Rounded.Home),
    MainTab("发现", Icons.Rounded.Search),
    MainTab("导师", Icons.Rounded.School),
    MainTab("团队", Icons.Rounded.Groups),
    MainTab("我的", Icons.Rounded.Person),
)

@Composable
fun MainScaffold(vm: AppViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    var detailId by remember { mutableStateOf<Long?>(null) }
    var mentorDetail by remember { mutableStateOf<Mentor?>(null) }
    var clubDetail by remember { mutableStateOf<com.hustomorrow.app.data.Club?>(null) }

    when {
        detailId != null -> {
            CompetitionDetailScreen(
                vm = vm,
                id = detailId!!,
                onBack = { detailId = null },
            )
            return
        }

        mentorDetail != null -> {
            MentorDetailScreen(
                mentor = mentorDetail!!,
                onBack = { mentorDetail = null },
            )
            return
        }

        clubDetail != null -> {
            ClubDetailScreen(
                club = clubDetail!!,
                onBack = { clubDetail = null },
            )
            return
        }
    }

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            Surface(
                color = Paper,
                border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
            ) {
                NavigationBar(
                    containerColor = Paper,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(21.dp),
                                )
                            },
                            label = {
                                Text(
                                    item.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Ink,
                                selectedTextColor = Ink,
                                indicatorColor = AccentSoft,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        when (tab) {
            0 -> HomeTab(
                vm = vm,
                padding = padding,
                onOpenCompetition = { detailId = it },
                onOpenDiscover = { tab = 1 },
            )

            1 -> DiscoverTab(
                vm = vm,
                padding = padding,
                onOpenCompetition = { detailId = it },
            )

            2 -> MentorTab(
                vm = vm,
                padding = padding,
                onOpenMentor = { mentorDetail = it },
            )

            3 -> ClubsTab(
                vm = vm,
                padding = padding,
                onOpenClub = { clubDetail = it },
            )
            else -> ProfileTab(vm, padding)
        }
    }
}

@Composable
private fun HomeTab(
    vm: AppViewModel,
    padding: PaddingValues,
    onOpenCompetition: (Long) -> Unit,
    onOpenDiscover: () -> Unit,
) {
    val college = vm.currentUser?.college ?: vm.selectedCollege
    val recommended = remember(vm.allCompetitions, college) {
        val matched = vm.allCompetitions.filter {
            college == null || it.target_colleges.isEmpty() || college in it.target_colleges
        }
        (matched.ifEmpty { vm.allCompetitions }).take(4)
    }

    LaunchedEffect(Unit) {
        vm.loadSubscribed()
        if (vm.allCompetitions.isEmpty()) vm.loadAll()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BrandHeader(college = college) }
        item {
            Column(Modifier.padding(top = 18.dp, bottom = 2.dp)) {
                Text("我的赛事", style = MaterialTheme.typography.headlineLarge, color = Ink)
                Text(
                    "已订阅 ${vm.subscribedCompetitions.size} 项 · 按截止时间排序",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
        if (vm.loading && vm.subscribedCompetitions.isEmpty()) {
            item { LoadingView(label = "正在整理你的赛事") }
        } else if (vm.subscribedCompetitions.isEmpty()) {
            item {
                Surface(
                    color = AccentPale,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    EmptyView(
                        text = "还没有订阅赛事。先去发现页找到感兴趣的机会。",
                        action = "去发现赛事",
                        onAction = onOpenDiscover,
                    )
                }
            }
        } else {
            val hero = vm.subscribedCompetitions.first()
            item {
                HeroCompetitionCard(
                    competition = hero,
                    onClick = { onOpenCompetition(hero.id) },
                )
            }
            if (vm.subscribedCompetitions.size > 1) {
                items(vm.subscribedCompetitions.drop(1), key = { it.id }) { competition ->
                    CompetitionCard(
                        competition = competition,
                        onClick = { onOpenCompetition(competition.id) },
                    )
                }
            }
        }
        item {
            SectionHeading(
                title = "学院推荐",
                modifier = Modifier.padding(top = 8.dp),
                action = "查看全部",
                onAction = onOpenDiscover,
            )
        }
        if (vm.loading && recommended.isEmpty()) {
            item { LoadingView(label = "正在匹配学院赛事") }
        } else {
            items(recommended, key = { "recommended-${it.id}" }) { competition ->
                CompetitionCard(
                    competition = competition,
                    onClick = { onOpenCompetition(competition.id) },
                )
            }
        }
    }
}

@Composable
private fun DiscoverTab(
    vm: AppViewModel,
    padding: PaddingValues,
    onOpenCompetition: (Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf<String?>(null) }
    var includeExpired by remember { mutableStateOf(true) }
    val visible = remember(vm.allCompetitions, includeExpired) {
        if (includeExpired) vm.allCompetitions
        else vm.allCompetitions.filter { it.deadline_status != "expired" }
    }

    LaunchedEffect(query, eventType) {
        delay(250)
        vm.loadAll(query = query.ifBlank { null }, eventType = eventType)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item {
            BrandHeader(college = vm.currentUser?.college ?: vm.selectedCollege)
        }
        item {
            Text(
                "发现赛事",
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
            )
            Text(
                "按类型、截止状态查找新的校园机会。",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
        }
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索赛事、考试或关键词",
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill("全部", eventType == null) { eventType = null }
                FilterPill("竞赛", eventType == "competition") { eventType = "competition" }
                FilterPill("考试", eventType == "exam") { eventType = "exam" }
                FilterPill(if (includeExpired) "含已截止" else "仅可报名", true) {
                    includeExpired = !includeExpired
                }
            }
        }
        item {
            SectionHeading(
                title = "全部结果",
                modifier = Modifier.padding(top = 6.dp),
                action = "${visible.size} 项",
            )
        }
        if (vm.loading) {
            item { LoadingView(label = "正在筛选赛事") }
        } else if (visible.isEmpty()) {
            item { EmptyView("没有找到匹配的赛事，换个关键词试试。") }
        } else {
            items(visible, key = { it.id }) { competition ->
                CompetitionCard(
                    competition = competition,
                    onClick = { onOpenCompetition(competition.id) },
                )
            }
        }
    }
}

@Composable
private fun MentorTab(
    vm: AppViewModel,
    padding: PaddingValues,
    onOpenMentor: (Mentor) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var college by remember { mutableStateOf<String?>(null) }
    val colleges = remember(vm.options?.colleges) { vm.options?.colleges.orEmpty().take(2) }

    LaunchedEffect(query, college) {
        delay(250)
        if (vm.mentors.isEmpty() || query.isNotBlank() || college != null) {
            vm.loadMentors(query = query.ifBlank { null }, college = college)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        BrandHeader(college = vm.currentUser?.college ?: vm.selectedCollege)
        Text(
            "找导师",
            modifier = Modifier.padding(top = 18.dp),
            style = MaterialTheme.typography.headlineLarge,
            color = Ink,
        )
        Text(
            "按姓名、研究方向或学院查找。",
            modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "输入研究方向或导师姓名",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill("全部学院", college == null) { college = null }
            colleges.forEach { name ->
                FilterPill(name.replace("学院", ""), college == name) { college = name }
            }
        }
        when {
            vm.loading -> LoadingView(label = "正在检索导师")
            vm.mentors.isEmpty() -> EmptyView("没有找到匹配的导师。")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp),
            ) {
                item {
                    SectionHeading(title = "搜索结果", action = "${vm.mentors.size} 位")
                }
                items(vm.mentors, key = { it.id }) { mentor ->
                    MentorCard(
                        mentor = mentor,
                        onClick = { onOpenMentor(mentor) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClubsTab(
    vm: AppViewModel,
    padding: PaddingValues,
    onOpenClub: (com.hustomorrow.app.data.Club) -> Unit,
) {
    LaunchedEffect(Unit) {
        if (vm.clubs.isEmpty()) vm.loadClubs()
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item { BrandHeader(college = vm.currentUser?.college ?: vm.selectedCollege) }
        item {
            Text(
                "创新团队与社团",
                modifier = Modifier.padding(top = 18.dp),
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
            )
            Text(
                "聚合启明学院等公开团队资料，点击查看团队介绍。",
                modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
        }
        if (vm.loading) {
            item { LoadingView(label = "正在加载社团") }
        } else if (vm.clubs.isEmpty()) {
            item { EmptyView("暂时没有公开团队或社团。") }
        } else {
            items(vm.clubs, key = { it.id }) { club ->
                ClubCard(
                    club = club,
                    onClick = { onOpenClub(club) },
                )
            }
        }
    }
}

@Composable
private fun ProfileTab(vm: AppViewModel, padding: PaddingValues) {
    val user = vm.currentUser
    val college = user?.college ?: vm.selectedCollege
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Text("我的", style = MaterialTheme.typography.headlineLarge, color = Ink)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
            shape = RoundedCornerShape(26.dp),
            color = AccentSoft,
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(65.dp)
                        .background(Paper, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (user?.nickname ?: "游").take(1),
                        style = MaterialTheme.typography.headlineMedium,
                        color = WarmBrown,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        user?.nickname ?: "游客同学",
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink,
                    )
                    Text(
                        college ?: "学院待设置",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmBrown,
                    )
                    Pill(
                        text = "设备绑定游客",
                        modifier = Modifier.padding(top = 8.dp),
                        container = Paper.copy(alpha = 0.72f),
                    )
                }
            }
        }
        Text(
            "当前账号的数据仅保存在当前设备和后端测试库中。",
            modifier = Modifier.padding(top = 18.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
        ProfileAction("重新设置学院与订阅", Icons.Rounded.Refresh, vm::reopenOnboarding)
        ProfileAction("回到欢迎页", Icons.Rounded.Person, vm::resetSession)
        Spacer(Modifier.weight(1f))
        Text(
            "Hustomorrow 0.1 · 校园赛事与导师信息平台",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
    }
}

@Composable
private fun ProfileAction(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .height(50.dp),
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Paper,
            contentColor = Ink,
        ),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = WarmBrown)
        Text(
            title,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
