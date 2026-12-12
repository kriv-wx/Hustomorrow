package com.hustomorrow.app.ui

/*
From Uiverse.io by reglobby - https://uiverse.io/reglobby/rude-walrus-96
MIT License, Copyright (c) reglobby (murphyy)
*/

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.IncomingTeamApplication
import com.hustomorrow.app.data.ExperiencePost
import com.hustomorrow.app.data.PlayerResume
import com.hustomorrow.app.data.ResumeInvitation
import com.hustomorrow.app.data.TeamRecruitment
import com.hustomorrow.app.data.TeamResponseCreate
import com.hustomorrow.app.data.TeamResponseItem
import com.hustomorrow.app.data.TeamApplicationResume
import com.hustomorrow.app.data.TeamContact
import com.hustomorrow.app.data.TeamInfo
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.AccountState
import com.hustomorrow.app.ui.viewmodel.CompetitionViewModel
import com.hustomorrow.app.ui.viewmodel.NewTeamDraft
import com.hustomorrow.app.ui.viewmodel.NewResumeDraft
import com.hustomorrow.app.ui.viewmodel.NewTeamRoleDraft
import com.hustomorrow.app.ui.viewmodel.TeamBoardViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import android.widget.Toast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamBoardScreen(
    vm: TeamBoardViewModel,
    account: AccountState,
    openProfile: () -> Unit,
    createTeam: () -> Unit,
    createResume: () -> Unit,
    editTeam: (Long) -> Unit,
    openTeamDetail: (Long) -> Unit,
    openResumeDetail: (Long) -> Unit,
    openMine: () -> Unit,
    onEmailRequired: () -> Unit,
    openExperience: (Long) -> Unit,
    writeExperience: (Long?) -> Unit,
    onFilterVisibilityChange: (Boolean) -> Unit = {},
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = board.listIndex,
        initialFirstVisibleItemScrollOffset = board.listOffset,
    )
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().collect { (index, offset) ->
            vm.saveListPosition(index, offset)
        }
    }
    val section = board.discoverySection
    var publishChoice by rememberSaveable { mutableStateOf(false) }
    val publishScope = rememberCoroutineScope()
    fun completePublish(action: () -> Unit) {
        publishChoice = false
        publishScope.launch {
            delay(300)
            action()
        }
    }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    var categoryFilters by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var teamStatusFilters by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var resumeStatusFilters by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var experienceTagFilters by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var teamSort by rememberSaveable { mutableStateOf(TeamRecruitmentSort.Latest) }
    var experienceSort by rememberSaveable { mutableStateOf(ExperienceSort.Latest) }
    ReportFilterVisibility(showFilter, onFilterVisibilityChange)
    val visible = sortTeamRecruitments(
        board.items.filter { post ->
            val categoryMatches = categoryFilters.isEmpty() ||
                post.competition_category in categoryFilters
            val statusMatches = teamStatusFilters.isEmpty() || teamStatusFilters.any { filter ->
                when (filter) {
                    "recruiting" -> post.status == "open" && !post.is_full && !post.is_expired
                    "full" -> post.status == "full" || post.is_full
                    "closed" -> post.status == "closed" || post.is_expired
                    else -> false
                }
            }
            categoryMatches && statusMatches
        },
        teamSort,
    )
    val visibleResumes = board.resumes.filter { resume ->
        val categoryMatches = categoryFilters.isEmpty() ||
            resume.competition_category in categoryFilters
        val statusMatches = resumeStatusFilters.isEmpty() ||
            resume.status in resumeStatusFilters
        categoryMatches && statusMatches
    }
    val visibleExperiences = sortExperiences(
        board.experiences.filter { post ->
            experienceTagFilters.isEmpty() || post.tags.any { it in experienceTagFilters }
        },
        experienceSort,
    )
    LaunchedEffect(section) {
        showFilter = false
        if (section == "resumes") vm.ensureResumesLoaded()
        if (section == "experience") vm.ensureExperiencesLoaded()
    }
    PullToRefreshBox(
        isRefreshing = when (section) {
            "teams" -> board.loading && board.loaded
            "resumes" -> board.resumesLoading && board.resumesLoaded
            else -> board.experiencesLoading && board.experiencesLoaded
        },
        onRefresh = when (section) {
            "teams" -> vm::refresh
            "resumes" -> vm::refreshResumes
            else -> vm::refreshExperiences
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(top = 20.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            item {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileAvatarButton(account, openProfile)
                        Spacer(Modifier.weight(1f))
                        Box {
                            PublishFlyButton(
                                enabled = !board.actionBusy && !board.resumeActionBusy,
                                expanded = publishChoice,
                                onClick = {
                                    if (section != "experience" && account.user?.email.isNullOrBlank()) {
                                        onEmailRequired()
                                    } else {
                                        publishChoice = true
                                    }
                                },
                            )
                            DropdownMenu(
                                expanded = publishChoice,
                                onDismissRequest = { publishChoice = false },
                                containerColor = Paper,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                DropdownMenuItem(
                                    text = { Text("发布队伍招募", fontSize = 13.sp) },
                                    onClick = { completePublish(createTeam) },
                                )
                                DropdownMenuItem(
                                    text = { Text("发布队友自荐", fontSize = 13.sp) },
                                    onClick = { completePublish(createResume) },
                                )
                                DropdownMenuItem(
                                    text = { Text("发布经验分享", fontSize = 13.sp) },
                                    onClick = { completePublish { writeExperience(null) } },
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = openMine,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text("我的", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    WarmRadioTabs(
                        options = listOf(
                            "teams" to "队伍招募",
                            "resumes" to "队友自荐",
                            "experience" to "经验分享",
                        ),
                        selected = section,
                        onSelect = vm::selectDiscoverySection,
                    )
                }
            }
                if (section == "teams") {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${visible.size} 支队伍", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            if (board.actionBusy) CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                            DiscoveryFilterButton(
                                active = categoryFilters.isNotEmpty() ||
                                    teamStatusFilters.isNotEmpty() ||
                                    teamSort != TeamRecruitmentSort.Latest,
                                onClick = { showFilter = !showFilter },
                            )
                        }
                    }
                    if (board.error != null && board.items.isEmpty()) {
                        item { InlineState(board.error!!, vm::refresh) }
                    } else if (board.loading && board.items.isEmpty()) {
                        item { Loading() }
                    } else if (visible.isEmpty()) {
                        item { InlineState("没有符合条件的队伍") }
                    } else {
                        itemsIndexed(visible, key = { _, post -> "team-${post.id}" }) { index, post ->
                            TeamRecruitmentCard(
                                post = post,
                                onOpen = { openTeamDetail(post.id) },
                                modifier = Modifier.padding(horizontal = ScreenPadding)
                                    .animateItem()
                                    .staggeredReveal(index, post.id),
                            )
                        }
                    }
                } else if (section == "resumes") {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${visibleResumes.size} 份简历", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            if (board.resumeActionBusy) CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                            DiscoveryFilterButton(
                                active = categoryFilters.isNotEmpty() ||
                                    resumeStatusFilters.isNotEmpty(),
                                onClick = { showFilter = !showFilter },
                            )
                        }
                    }
                    if (board.resumesError != null && board.resumes.isEmpty()) {
                        item { InlineState(board.resumesError!!, vm::refreshResumes) }
                    } else if (board.resumesLoading && board.resumes.isEmpty()) {
                        item { Loading() }
                    } else if (visibleResumes.isEmpty()) {
                        item { InlineState("暂时没有公开简历") }
                    } else {
                        itemsIndexed(
                            visibleResumes,
                            key = { _, resume -> "resume-${resume.id}" },
                        ) { index, resume ->
                            ResumeSummaryCard(
                                resume = resume,
                                onOpen = { openResumeDetail(resume.id) },
                                modifier = Modifier.padding(horizontal = ScreenPadding)
                                    .animateItem()
                                    .staggeredReveal(index, resume.id),
                            )
                        }
                    }
                } else {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${visibleExperiences.size} 篇经验", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            DiscoveryFilterButton(
                                active = experienceTagFilters.isNotEmpty() ||
                                    experienceSort != ExperienceSort.Latest,
                                onClick = { showFilter = !showFilter },
                            )
                        }
                    }
                    if (board.experiencesError != null && board.experiences.isEmpty()) {
                        item { InlineState(board.experiencesError!!, vm::refreshExperiences) }
                    } else if (board.experiencesLoading && board.experiences.isEmpty()) {
                        item { Loading() }
                    } else if (visibleExperiences.isEmpty()) {
                        item { InlineState("还没有经验分享") }
                    } else {
                        itemsIndexed(
                            visibleExperiences,
                            key = { _, post -> "experience-${post.id}" },
                        ) { index, post ->
                            ExperienceCard(
                                post = post,
                                likeBusy = board.experienceLikeBusyId == post.id,
                                open = { openExperience(post.id) },
                                toggleLike = { vm.toggleExperienceLike(post.id) },
                                modifier = Modifier.padding(horizontal = ScreenPadding)
                                    .animateItem()
                                    .staggeredReveal(index, post.id),
                            )
                        }
                    }
                }
                val sectionLoading = when (section) {
                    "teams" -> board.loading
                    "resumes" -> board.resumesLoading
                    else -> board.experiencesLoading
                }
                val sectionHasItems = when (section) {
                    "teams" -> visible.isNotEmpty()
                    "resumes" -> visibleResumes.isNotEmpty()
                    else -> visibleExperiences.isNotEmpty()
                }
                if (!sectionLoading && sectionHasItems) {
                    item(key = "discovery-end") { EndOfListHint() }
                }
            }
            ScrollToTopButton(
                state = listState,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
        FilterDropdownOverlay(
            visible = showFilter,
            onDismiss = { showFilter = false },
            topPadding = 200.dp,
            toggleTopPadding = 154.dp,
            toggleEndPadding = ScreenPadding,
        ) {
            when (section) {
                "teams" -> CompactFilterPanel(
                    sortOptions = TeamRecruitmentSort.entries.map { it.key to it.label },
                    selectedSort = teamSort.key,
                    onSort = { teamSort = TeamRecruitmentSort.fromKey(it) },
                    sections = listOf(
                        FilterMenuSection(
                            title = "赛事类别",
                            options = account.options.competition_categories.map { it to it },
                            selected = categoryFilters.toSet(),
                            onToggle = {
                                categoryFilters = categoryFilters.toggleFilterValue(it)
                            },
                            onClear = { categoryFilters = emptyList() },
                        ),
                        FilterMenuSection(
                            title = "招募状态",
                            options = listOf(
                                "recruiting" to "招募中",
                                "full" to "已满员",
                                "closed" to "已截止",
                            ),
                            selected = teamStatusFilters.toSet(),
                            onToggle = {
                                teamStatusFilters = teamStatusFilters.toggleFilterValue(it)
                            },
                            onClear = { teamStatusFilters = emptyList() },
                        ),
                    ),
                    onReset = {
                        teamSort = TeamRecruitmentSort.Latest
                        categoryFilters = emptyList()
                        teamStatusFilters = emptyList()
                    },
                    onApply = { showFilter = false },
                )
                "resumes" -> CompactFilterPanel(
                    sortOptions = emptyList(),
                    selectedSort = "",
                    onSort = {},
                    sections = listOf(
                        FilterMenuSection(
                            title = "赛事类别",
                            options = account.options.competition_categories.map { it to it },
                            selected = categoryFilters.toSet(),
                            onToggle = {
                                categoryFilters = categoryFilters.toggleFilterValue(it)
                            },
                            onClear = { categoryFilters = emptyList() },
                        ),
                        FilterMenuSection(
                            title = "简历状态",
                            options = listOf("open" to "公开", "closed" to "已关闭"),
                            selected = resumeStatusFilters.toSet(),
                            onToggle = {
                                resumeStatusFilters = resumeStatusFilters.toggleFilterValue(it)
                            },
                            onClear = { resumeStatusFilters = emptyList() },
                        ),
                    ),
                    onReset = {
                        categoryFilters = emptyList()
                        resumeStatusFilters = emptyList()
                    },
                    onApply = { showFilter = false },
                )
                else -> {
                    val tags = (
                        listOf("杂谈") +
                            account.options.competition_categories +
                            board.experiences.flatMap { it.tags }
                        ).distinct()
                    CompactFilterPanel(
                        sortOptions = ExperienceSort.entries.map { it.key to it.label },
                        selectedSort = experienceSort.key,
                        onSort = { experienceSort = ExperienceSort.fromKey(it) },
                        sections = listOf(
                            FilterMenuSection(
                                title = "经验标签",
                                options = tags.map { it to it },
                                selected = experienceTagFilters.toSet(),
                                onToggle = {
                                    experienceTagFilters = experienceTagFilters.toggleFilterValue(it)
                                },
                                onClear = { experienceTagFilters = emptyList() },
                            ),
                        ),
                        onReset = {
                            experienceSort = ExperienceSort.Latest
                            experienceTagFilters = emptyList()
                        },
                        onApply = { showFilter = false },
                    )
                }
            }
        }
    }
}

/*
From Uiverse.io by Yaya12085 - https://uiverse.io/Yaya12085/rude-mouse-79
MIT License, Copyright (c) Yaya12085 (Yaya Mohamed)
*/
@Composable
private fun WarmRadioTabs(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 6.dp)
            .background(Color(0xFFF3EBDD), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0x12000000), RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val active = selected == value
            val background by animateColorAsState(
                targetValue = if (active) Paper else Color.Transparent,
                animationSpec = tween(150),
                label = "Warm radio background",
            )
            val foreground by animateColorAsState(
                targetValue = if (active) Ink else Muted,
                animationSpec = tween(150),
                label = "Warm radio foreground",
            )
            val scale by animateFloatAsState(
                targetValue = if (active) 1f else 0.98f,
                animationSpec = tween(150),
                label = "Warm radio scale",
            )
            Box(
                Modifier.weight(1f).height(40.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(background, RoundedCornerShape(9.dp))
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = foreground,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ExperienceCard(
    post: ExperiencePost,
    likeBusy: Boolean,
    open: () -> Unit,
    toggleLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = open,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    post.title,
                    Modifier.weight(1f),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (post.status != "published") ExperienceStatusPill(post.status)
            }
            Text(
                post.content,
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (post.tags.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    post.tags.forEach { tag ->
                        Text(
                            tag,
                            Modifier.background(PaleGold, RoundedCornerShape(7.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            color = Brown,
                            fontSize = 10.sp,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    post.author.nickname ?: "同学",
                    color = Brown,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    " · ${post.author.college ?: "学院未填写"}",
                    Modifier.weight(1f),
                    color = Muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
                if (post.status == "published") {
                    HeartLikeButton(
                        liked = post.liked,
                        count = post.like_count,
                        enabled = !likeBusy,
                        onToggle = toggleLike,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    "查看经验",
                    Modifier.size(17.dp),
                    tint = Brown,
                )
            }
        }
    }
}

@Composable
internal fun ExperienceStatusPill(status: String) {
    val spec = when (status) {
        "pending" -> "待审核" to (Color(0xFFFBE7D7) to Color(0xFFA14F20))
        "published" -> "已发布" to (Color(0xFFE4F4E9) to Color(0xFF267A45))
        "rejected" -> "未通过" to (Color(0xFFFBE8E4) to Color(0xFFB13D32))
        else -> "草稿" to (Color(0xFFF0EBE2) to Color(0xFF625748))
    }
    Text(
        spec.first,
        Modifier.background(spec.second.first, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        color = spec.second.second,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
    )
}

/*
From Uiverse.io by catraco - https://uiverse.io/catraco/plastic-moth-91
MIT License, Copyright (c) catraco (Catraco)
*/
@Composable
internal fun HeartLikeButton(
    liked: Boolean,
    count: Int,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val heartColor = Color(0xFFFF5B89)
    val fillScale = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) }
    var previousLiked by remember { mutableStateOf(liked) }
    LaunchedEffect(liked) {
        if (liked && !previousLiked) {
            kotlinx.coroutines.coroutineScope {
                launch {
                    fillScale.snapTo(0f)
                    fillScale.animateTo(1.2f, tween(220))
                    fillScale.animateTo(1f, tween(360))
                }
                launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(520))
                }
            }
        }
        previousLiked = liked
    }
    Row(
        Modifier.height(38.dp).clickable(enabled = enabled, onClick = onToggle).padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                if (burst.value < 1f) {
                    val progress = burst.value
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val starts = listOf(
                        0.1f to 0.12f, 0.1f to 0.5f, 0.2f to 0.8f,
                        0.9f to 0.12f, 0.9f to 0.5f, 0.8f to 0.8f,
                    )
                    starts.forEachIndexed { index, (sx, sy) ->
                        val start = Offset(size.width * sx, size.height * sy)
                        val direction = start - center
                        val end = center + direction * (0.7f + progress * 0.9f)
                        drawLine(
                            heartColor.copy(alpha = (1f - progress).coerceIn(0f, 1f)),
                            start,
                            end,
                            strokeWidth = (1.8f + (index % 2) * 0.8f).dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
            Icon(
                Icons.Rounded.FavoriteBorder,
                if (liked) "取消点赞" else "点赞",
                Modifier.size(22.dp),
                tint = heartColor.copy(alpha = 0.72f),
            )
            if (liked) {
                Icon(
                    Icons.Rounded.Favorite,
                    null,
                    Modifier.size(22.dp).graphicsLayer {
                        scaleX = fillScale.value
                        scaleY = fillScale.value
                    },
                    tint = heartColor,
                )
            }
        }
        Text(
            "$count",
            color = if (liked) heartColor else Muted,
            fontSize = 11.sp,
            fontWeight = if (liked) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExperienceEditorSheet(
    existing: ExperiencePost?,
    busy: Boolean,
    close: () -> Unit,
    save: (String, String, Boolean, () -> Unit) -> Unit,
) {
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var content by rememberSaveable(existing?.id) { mutableStateOf(existing?.content.orEmpty()) }
    var error by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = close, containerColor = Cream) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text(
                if (existing == null) "写经验分享" else "编辑经验分享",
                color = Ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text("发布后会先进入管理端审核，审核通过后其他人才能看到。", color = Muted, fontSize = 12.sp)
            OutlinedTextField(
                title,
                { title = it.take(100) },
                Modifier.fillMaxWidth(),
                label = { Text("标题") },
                singleLine = true,
            )
            OutlinedTextField(
                content,
                { content = it.take(5000) },
                Modifier.fillMaxWidth(),
                label = { Text("正文") },
                placeholder = { Text("记录比赛准备、组队协作、避坑建议或复盘……") },
                minLines = 8,
                maxLines = 16,
                supportingText = { Text("${content.length} / 5000") },
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ActionButton(
                    "存草稿",
                    {
                        error = validateExperience(title, content)
                        if (error == null) save(title, content, true) {}
                    },
                    Modifier.weight(1f),
                    primary = false,
                    enabled = !busy,
                )
                ActionButton(
                    if (existing?.status == "pending") "重新提交" else "提交审核",
                    {
                        error = validateExperience(title, content)
                        if (error == null) save(title, content, false) {}
                    },
                    Modifier.weight(1.4f),
                    enabled = !busy,
                )
            }
        }
    }
}

private fun validateExperience(title: String, content: String): String? = when {
    title.trim().length < 2 -> "标题至少填写 2 个字"
    content.trim().length < 10 -> "正文至少填写 10 个字"
    else -> null
}

/*
From Uiverse.io by adamgiebl - https://uiverse.io/adamgiebl/smart-moth-68
MIT License, Copyright (c) adamgiebl (Adam Giebl)
*/
@Composable
private fun PublishFlyButton(
    enabled: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val iconOffset by animateDpAsState(
        targetValue = if (expanded) 30.dp else 0.dp,
        animationSpec = tween(280),
        label = "Publish icon offset",
    )
    val labelOffset by animateDpAsState(
        targetValue = if (expanded) 78.dp else 0.dp,
        animationSpec = tween(300),
        label = "Publish label offset",
    )
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = tween(300),
        label = "Publish icon rotation",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (expanded) 1.1f else 1f,
        animationSpec = tween(300),
        label = "Publish icon scale",
    )

    Box(
        Modifier.height(42.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) Gold else Edge)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.offset(x = iconOffset)
                    .graphicsLayer {
                        rotationZ = rotation
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "发布",
                    Modifier.size(18.dp),
                    tint = if (enabled) Ink else Muted,
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                "发布",
                Modifier.offset(x = labelOffset),
                color = if (enabled) Ink else Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun DiscoveryFilterButton(active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(start = 7.dp).size(38.dp)
            .background(if (active) Gold else PaleGold, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.FilterAlt,
            "筛选",
            Modifier.size(19.dp),
            tint = if (active) OnGold else Brown,
        )
    }
}

private enum class TeamRecruitmentSort(val key: String, val label: String) {
    Latest("latest", "发布时间"),
    Deadline("deadline", "剩余截止日期"),
    Openings("openings", "剩余空位");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: Latest
    }
}

private enum class ExperienceSort(val key: String, val label: String) {
    Latest("latest", "发布时间"),
    Likes("likes", "最多点赞");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: Latest
    }
}

private fun sortTeamRecruitments(
    items: List<TeamRecruitment>,
    sort: TeamRecruitmentSort,
): List<TeamRecruitment> = when (sort) {
    TeamRecruitmentSort.Latest -> items.sortedWith(
        compareByDescending<TeamRecruitment> { parseTimeMillis(it.created_at) }
            .thenByDescending { it.id },
    )
    TeamRecruitmentSort.Deadline -> items.sortedWith(
        compareBy<TeamRecruitment> { it.is_expired }
            .thenBy {
                if (it.is_expired) Long.MAX_VALUE
                else parseTimeMillis(it.recruitment_deadline).takeIf { value -> value != Long.MIN_VALUE }
                    ?: Long.MAX_VALUE
            }
            .thenByDescending { parseTimeMillis(it.created_at) },
    )
    TeamRecruitmentSort.Openings -> items.sortedWith(
        compareBy<TeamRecruitment> { it.is_expired }
            .thenBy { remainingOpenings(it) }
            .thenByDescending { parseTimeMillis(it.created_at) },
    )
}

private fun remainingOpenings(team: TeamRecruitment): Int =
    (team.expected_recruits - team.accepted_count).coerceAtLeast(0)

private fun sortExperiences(
    items: List<ExperiencePost>,
    sort: ExperienceSort,
): List<ExperiencePost> = when (sort) {
    ExperienceSort.Latest -> items.sortedWith(
        compareByDescending<ExperiencePost> { parseTimeMillis(it.created_at) }
            .thenByDescending { it.id },
    )
    ExperienceSort.Likes -> items.sortedWith(
        compareByDescending<ExperiencePost> { it.like_count }
            .thenByDescending { parseTimeMillis(it.created_at) }
            .thenByDescending { it.id },
    )
}

private fun parseTimeMillis(raw: String): Long {
    if (raw.isBlank()) return Long.MIN_VALUE
    return runCatching { Instant.parse(raw).toEpochMilli() }.getOrElse {
        runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
            .getOrDefault(Long.MIN_VALUE)
    }
}

@Composable
private fun ResumeSummaryCard(
    resume: PlayerResume,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    resume.competition_title,
                    Modifier.weight(1f),
                    color = Brown,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPill(
                    when (resume.status) {
                        "draft" -> "草稿"
                        "open" -> "公开"
                        else -> "已关闭"
                    },
                    resume.status == "open",
                )
            }
            Text(
                resumeDisplayText(resume),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 19.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                resume.skills.take(6).forEach { skill ->
                    Text(
                        skill,
                        Modifier.background(PaleGold, RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        color = Brown,
                        fontSize = 10.sp,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(resume.owner.nickname ?: "同学", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    " · ${resume.owner.college ?: "学院未填写"}",
                    Modifier.weight(1f),
                    color = Muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    "查看简历",
                    Modifier.size(17.dp),
                    tint = Brown,
                )
            }
        }
    }
}

@Composable
internal fun TeamRecruitmentCard(
    post: TeamRecruitment,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = teamCardStatus(post)
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    post.competition_title,
                    Modifier.weight(1f),
                    color = Brown,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPill(status.label, status.background, status.foreground)
                Spacer(Modifier.width(7.dp))
                Text(
                    "${post.occupied_count}/${post.team_size}",
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                post.team_name,
                color = Ink,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                post.roles.forEach { role ->
                    Text(
                        "${role.name} ${role.accepted_count}/${role.required_count}",
                        Modifier.background(PaleGold, RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        color = Brown,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                MetaItem(Icons.Rounded.CalendarMonth, deadlineLabel(post.recruitment_deadline, post.is_expired))
                MetaItem(Icons.Rounded.Schedule, commitmentLabel(post.commitment_hours))
                MetaItem(Icons.Rounded.LocationOn, post.collaboration_mode?.takeIf { it.isNotBlank() } ?: "未定")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(post.owner.nickname ?: "发布者", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    " · ${post.owner.college ?: "学院未填写"}",
                    Modifier.weight(1f),
                    color = Muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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

@Composable
private fun TeamInfoSummaryCard(
    team: TeamInfo,
    onOpen: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        color = Paper,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                team.competition_title,
                color = Brown,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                team.name,
                color = Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${team.members.size} 名成员", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    if (team.recruitment_id == null) "未发布招募" else "查看招募",
                    color = Brown,
                    fontSize = 11.sp,
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    "打开队伍看板",
                    Modifier.size(17.dp),
                    tint = Brown,
                )
            }
        }
    }
}

@Composable
private fun MetaItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, Modifier.size(15.dp), tint = Muted)
        Text(text, color = Muted, fontSize = 10.sp, maxLines = 1)
    }
}

private fun commitmentLabel(hours: Int?): String =
    hours?.let { "每周 ${it}h" } ?: "未定"

private fun deadlineLabel(raw: String, expired: Boolean): String {
    if (raw.isBlank()) return "请选择截止时间"
    if (expired) return "招募已截止"
    val deadline = runCatching { OffsetDateTime.parse(raw) }.getOrNull() ?: return "截止时间待确认"
    val zone = ZoneId.of("Asia/Shanghai")
    val days = ChronoUnit.DAYS.between(LocalDate.now(zone), deadline.atZoneSameInstant(zone).toLocalDate())
        .coerceAtLeast(0)
    return if (days == 0L) "今天截止" else "还剩 $days 天"
}

private fun deadlineDateLabel(raw: String): String {
    if (raw.isBlank()) return "请选择截止时间"
    val deadline = runCatching { OffsetDateTime.parse(raw) }.getOrNull() ?: return "截止时间待确认"
    val date = deadline.atZoneSameInstant(ZoneId.of("Asia/Shanghai"))
    return "截止 %02d-%02d".format(date.monthValue, date.dayOfMonth)
}

private fun resumeDisplayText(resume: PlayerResume): String =
    if (resume.self_intro.isBlank() || resume.self_intro == resume.personal_info) {
        resume.personal_info
    } else {
        "${resume.personal_info}\n\n${resume.self_intro}"
    }

private fun contactLabel(type: String): String = when (type) {
    "qq" -> "QQ"
    "wechat" -> "微信"
    else -> "联系方式"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TeamResponseDialog(
    post: TeamRecruitment,
    resumes: List<PlayerResume>,
    resumesLoading: Boolean,
    resumesError: String?,
    retryResumes: () -> Unit,
    close: () -> Unit,
    submit: (TeamResponseCreate, () -> Unit) -> Unit,
) {
    val availableRoles = post.roles.filterNot { it.is_full }
    val eligibleResumes = resumes.filter {
        it.competition_id == post.competition_id && it.status in setOf("open", "draft")
    }
    val scrollState = rememberScrollState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val imeVisible = WindowInsets.isImeVisible
    var scrollBeforeIme by remember { mutableIntStateOf(0) }
    var imeWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            scrollBeforeIme = scrollState.value
        } else if (imeWasVisible) {
            delay(160)
            scrollState.scrollTo(scrollBeforeIme.coerceAtMost(scrollState.maxValue))
        }
        imeWasVisible = imeVisible
    }
    var selectedRoleKey by rememberSaveable {
        mutableStateOf(availableRoles.firstOrNull()?.key.orEmpty())
    }
    var resumeMode by rememberSaveable(post.id) { mutableStateOf("existing") }
    var selectedResumeId by rememberSaveable(post.id) { mutableStateOf<Long?>(null) }
    var profileText by rememberSaveable(post.id) { mutableStateOf("") }
    var availableTime by rememberSaveable(post.id) { mutableStateOf("") }
    var contactType by rememberSaveable { mutableStateOf("qq") }
    var contactValue by rememberSaveable { mutableStateOf("") }
    var publishResume by rememberSaveable { mutableStateOf(false) }
    var customSkill by rememberSaveable { mutableStateOf("") }
    val skills = remember(post.id) { mutableStateListOf<String>() }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(eligibleResumes.map { it.id }) {
        if (eligibleResumes.isEmpty()) {
            resumeMode = "new"
            selectedResumeId = null
        } else if (eligibleResumes.none { it.id == selectedResumeId }) {
            selectedResumeId = eligibleResumes.first().id
            if (profileText.isBlank()) resumeMode = "existing"
        }
    }
    fun addSkill() {
        val value = customSkill.trim().take(24)
        if (value.isNotBlank() && value !in skills && skills.size < 20) skills.add(value)
        if (value.isNotBlank()) customSkill = ""
    }
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = sheetState,
        containerColor = Cream,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(scrollState)
                .padding(horizontal = ScreenPadding).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text("申请加入队伍", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(post.competition_title, color = Brown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("申请时必须随申请发送一份与该赛事相关的个人简历。", color = Muted, fontSize = 12.sp)
            Text("申请岗位", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (availableRoles.isEmpty()) {
                Text("所有岗位均已招满", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            } else {
                ChoiceRow(
                    options = availableRoles.map { "${it.name} ${it.accepted_count}/${it.required_count}" },
                    selected = availableRoles.firstOrNull { it.key == selectedRoleKey }
                        ?.let { "${it.name} ${it.accepted_count}/${it.required_count}" }
                        .orEmpty(),
                ) { label ->
                    selectedRoleKey = availableRoles.firstOrNull {
                        "${it.name} ${it.accepted_count}/${it.required_count}" == label
                    }?.key.orEmpty()
                }
            }
            FormTitle("随申请发送的简历")
            ChoiceRow(
                options = listOf("选择已有简历", "新建简历"),
                selected = if (resumeMode == "existing") "选择已有简历" else "新建简历",
                onSelect = {
                    resumeMode = if (it == "选择已有简历") "existing" else "new"
                    error = null
                },
            )
            when {
                resumeMode == "existing" && resumesLoading -> Loading()
                resumeMode == "existing" && resumesError != null -> InlineState(resumesError, retryResumes)
                resumeMode == "existing" && eligibleResumes.isEmpty() -> {
                    Panel(color = PaleGold) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("还没有与该赛事匹配的开放简历", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { resumeMode = "new" }) { Text("现在新建一份简历") }
                        }
                    }
                }
                resumeMode == "existing" -> eligibleResumes.forEach { resume ->
                    ChoiceCard(
                        title = "简历 #${resume.id}",
                        subtitle = buildString {
                            if (resume.status == "draft") append("草稿 · ")
                            append(resume.personal_info)
                        },
                        selected = resume.id == selectedResumeId,
                    ) {
                        selectedResumeId = resume.id
                    }
                }
                else -> {
                    OutlinedTextField(
                        profileText,
                        { profileText = it.take(1000) },
                        Modifier.fillMaxWidth(),
                        label = { Text("个人信息、技能经历与自我介绍") },
                        minLines = 3,
                        maxLines = 5,
                    )
                    OutlinedTextField(
                        availableTime,
                        { availableTime = it.take(200) },
                        Modifier.fillMaxWidth(),
                        label = { Text("可投入时间") },
                        placeholder = { Text("例如：每周 10 小时，周末可线下") },
                        singleLine = true,
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        skills.forEach { skill ->
                            AssistChip(
                                onClick = { skills.remove(skill) },
                                label = { Text("$skill ×") },
                            )
                        }
                    }
                    OutlinedTextField(
                        customSkill,
                        { customSkill = it.take(24) },
                        Modifier.fillMaxWidth(),
                        label = { Text("添加技能（选填）") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = ::addSkill, enabled = customSkill.isNotBlank()) {
                                Icon(Icons.Rounded.Add, "添加技能")
                            }
                        },
                    )
                    ChoiceRow(
                        options = listOf("QQ", "微信", "其他"),
                        selected = when (contactType) {
                            "wechat" -> "微信"
                            "other" -> "其他"
                            else -> "QQ"
                        },
                    ) {
                        contactType = when (it) {
                            "微信" -> "wechat"
                            "其他" -> "other"
                            else -> "qq"
                        }
                    }
                    OutlinedTextField(
                        contactValue,
                        { contactValue = it.take(100) },
                        Modifier.fillMaxWidth(),
                        label = { Text("联系方式") },
                        singleLine = true,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("同步上传到“队友自荐”", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("默认存为草稿，仅随本次申请发送", color = Muted, fontSize = 11.sp)
                        }
                        Switch(checked = publishResume, onCheckedChange = { publishResume = it })
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                OutlinedButton(onClick = close, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        error = when {
                            selectedRoleKey.isBlank() -> "请选择申请岗位"
                            resumeMode == "existing" && selectedResumeId == null -> "请选择一份个人简历"
                            resumeMode == "new" && profileText.trim().length < 2 -> "请填写个人信息、技能经历与自我介绍"
                            resumeMode == "new" && availableTime.isBlank() -> "请填写可投入时间"
                            resumeMode == "new" && contactValue.trim().length < 2 -> "请填写联系方式"
                            else -> null
                        }
                        if (error == null) {
                            val body = if (resumeMode == "existing") {
                                TeamResponseCreate(
                                    role_key = selectedRoleKey,
                                    resume_id = selectedResumeId,
                                )
                            } else {
                                TeamResponseCreate(
                                    role_key = selectedRoleKey,
                                    resume = TeamApplicationResume(
                                        personal_info = profileText.trim(),
                                        contact_type = contactType,
                                        contact_value = contactValue.trim(),
                                        self_intro = profileText.trim(),
                                        available_time = normalizeAvailableTime(availableTime),
                                        skills = skills.toList(),
                                    ),
                                    publish_resume = publishResume,
                                )
                            }
                            submit(body, close)
                        }
                    },
                    modifier = Modifier.weight(2f),
                    enabled = availableRoles.isNotEmpty(),
                ) {
                    Text("发送简历并申请")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeamResponsesSheet(
    post: TeamRecruitment,
    responses: List<TeamResponseItem>,
    loading: Boolean,
    error: String?,
    busyResponseId: Long?,
    close: () -> Unit,
    retry: () -> Unit,
    accept: (TeamResponseItem) -> Unit,
    reject: (TeamResponseItem) -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = responses.firstOrNull { it.id == selectedId }
    ModalBottomSheet(onDismissRequest = close, containerColor = Cream) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("回应邀请的同学", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "${post.competition_title} · 已有 ${post.existing_members} 人 · 预计招 ${post.expected_recruits} 人",
                color = Muted,
                fontSize = 12.sp,
            )
            if (post.is_full) {
                Text("队伍已满，不能继续邀请。", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            when {
                loading -> Loading()
                error != null -> InlineState(error, retry)
                responses.isEmpty() -> InlineState("还没有人回应")
                else -> responses.forEach { response ->
                    ResponseListCard(
                        response = response,
                        busy = busyResponseId == response.id,
                        openDetail = { selectedId = response.id },
                    )
                }
            }
        }
    }
    if (selected != null) {
        AlertDialog(
            onDismissRequest = { selectedId = null },
            title = { Text(selected.applicant.nickname ?: "回应详情") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(
                        selected.applicant.college ?: "学院未填写",
                        color = Muted,
                        fontSize = 12.sp,
                    )
                    selected.applicant.student_id?.let {
                        Text("学号：$it", color = Muted, fontSize = 12.sp)
                    }
                    selected.role_name?.let {
                        Text("申请岗位：$it", color = Brown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    val applicationResume = selected.resume
                    Text("随申请发送的简历", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        applicationResume?.personal_info ?: selected.personal_info,
                        color = Ink,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                    applicationResume?.self_intro
                        ?.takeIf { it.isNotBlank() && it != applicationResume.personal_info }
                        ?.let {
                            Text("自我介绍", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(it, color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                    applicationResume?.available_time?.takeIf { it.isNotBlank() }?.let {
                        Text("可投入时间：$it", color = Muted, fontSize = 12.sp)
                    }
                    val resumeSkills = applicationResume?.skills.orEmpty()
                    if (resumeSkills.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            resumeSkills.forEach { skill ->
                                Text(
                                    skill,
                                    Modifier.background(PaleGold, RoundedCornerShape(7.dp))
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                    color = Brown,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }
                    Text("联系方式", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${contactLabel(applicationResume?.contact_type ?: selected.contact_type)}：" +
                            (applicationResume?.contact_value ?: selected.contact_value),
                        color = Brown,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "建议先通过 QQ 沟通确认分工，再邀请入队。",
                        color = Muted,
                        fontSize = 11.sp,
                    )
                }
            },
            confirmButton = {
                if (selected.status == "pending") {
                    TextButton(
                        onClick = { accept(selected); selectedId = null },
                        enabled = !post.is_full && busyResponseId == null,
                    ) { Text("邀请入队") }
                }
            },
            dismissButton = {
                Row {
                    if (selected.status == "pending") {
                        TextButton(
                            onClick = { reject(selected); selectedId = null },
                            enabled = busyResponseId == null,
                        ) { Text("暂不邀请") }
                    }
                    TextButton(onClick = { selectedId = null }) { Text("关闭") }
                }
            },
        )
    }
}

@Composable
private fun ResponseListCard(
    response: TeamResponseItem,
    busy: Boolean,
    openDetail: () -> Unit,
) {
    Surface(
        onClick = openDetail,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).background(PaleGold, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    response.applicant.nickname?.firstOrNull()?.toString() ?: "同",
                    color = Brown,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(response.applicant.nickname ?: "同学", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${response.role_name ?: "岗位未指定"} · ${response.personal_info}",
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                ResponseStatusLabel(response.status)
            }
        }
    }
}

@Composable
private fun ResponseStatusLabel(status: String) {
    val text = when (status) {
        "accepted" -> "已入队"
        "rejected" -> "未邀请"
        "withdrawn" -> "已撤回"
        else -> "待处理"
    }
    Text(
        text,
        Modifier.background(PaleGold, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        color = Brown,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
    )
}

private data class TeamCardStatus(
    val label: String,
    val background: Color,
    val foreground: Color,
)

private fun teamCardStatus(post: TeamRecruitment): TeamCardStatus = when (post.my_response_status) {
    "accepted" -> TeamCardStatus(
        "已通过",
        Color(0xFFE4F4E9),
        Color(0xFF267A45),
    )
    "rejected" -> TeamCardStatus(
        "已拒绝",
        Color(0xFFFBE8E4),
        Color(0xFFB13D32),
    )
    "pending" -> TeamCardStatus(
        "待审核",
        Color(0xFFFBE7D7),
        Color(0xFFA14F20),
    )
    else -> when {
        post.status == "draft" -> TeamCardStatus(
            "草稿",
            Color(0xFFF0EBE2),
            Color(0xFF625748),
        )
        post.is_expired || post.status == "closed" -> TeamCardStatus(
            "已截止",
            Color(0xFFF0EBE2),
            Color(0xFF625748),
        )
        post.is_full || post.status == "full" -> TeamCardStatus(
            "已满员",
            Color(0xFFF6E6D4),
            Color(0xFF8A4C17),
        )
        else -> TeamCardStatus(
            "招募中",
            Color(0xFFFFF1CC),
            Color(0xFF77521B),
        )
    }
}

@Composable
private fun StatusPill(text: String, active: Boolean) {
    StatusPill(
        text = text,
        background = if (active) PaleGold else Peach,
        foreground = if (active) Brown else Muted,
    )
}

@Composable
private fun StatusPill(text: String, background: Color, foreground: Color) {
    Text(
        text,
        Modifier.background(background, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = foreground,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun TeamDetailScreen(
    vm: TeamBoardViewModel,
    teamId: Long,
    back: () -> Unit,
    editTeam: () -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareNotice: (String) -> Unit = {
        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
    }
    var responding by rememberSaveable { mutableStateOf(false) }
    var viewingApplication by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(teamId) { vm.loadDetail(teamId) }
    val post = board.detail?.takeIf { it.id == teamId }
        ?: board.items.firstOrNull { it.id == teamId }
    val responseTeam = board.responseListTeamId?.let { id -> board.items.firstOrNull { it.id == id } }
    LaunchedEffect(responding, post?.competition_id) {
        if (responding) vm.loadMine()
    }
    Column(Modifier.fillMaxSize().background(Cream)) {
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(SoftGold, Cream))
                )
                .statusBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            DetailBar("招募详情", back)
            post?.let {
                TeamDetailHeader(
                    it,
                    modifier = Modifier.padding(horizontal = ScreenPadding),
                )
            }
        }
        when {
            post == null && board.detailLoading -> Box(Modifier.fillMaxWidth().padding(20.dp)) { Loading() }
            post == null && board.detailError != null -> InlineState(board.detailError!!) { vm.loadDetail(teamId) }
            post == null -> InlineState("组队邀请不存在")
            else -> {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = ScreenPadding).padding(top = 4.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TeamDetailDeadline(post)
                    TeamDetailOwner(post)
                    ContactCapsules(post.contacts, post.contact_type, post.contact_value)
                    SectionTitle("队伍介绍")
                    Text(post.self_intro, color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("招募岗位")
                        Spacer(Modifier.weight(1f))
                        Text(
                            "已有 ${post.existing_members} 人",
                            color = Muted,
                            fontSize = 11.sp,
                        )
                    }
                    post.roles.forEach { role ->
                        TeamRoleProgress(role)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        MetaItem(Icons.Rounded.Schedule, commitmentLabel(post.commitment_hours))
                        MetaItem(Icons.Rounded.LocationOn, post.collaboration_mode?.takeIf { it.isNotBlank() } ?: "未定")
                    }
                    HorizontalDivider(color = Edge)
                    if (post.is_owner) {
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                .widthIn(min = 148.dp)
                                .heightIn(min = 46.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.error,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                null,
                                Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("删除招募", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (post.is_owner) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { shareTeamImage(context, post, shareNotice) },
                            enabled = post.status != "draft",
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("分享")
                        }
                        OutlinedButton(
                            onClick = editTeam,
                            modifier = Modifier.width(72.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text("编辑", maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = { vm.loadResponses(post.id) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text("查看回应 ${post.pending_count}", maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { shareTeamImage(context, post, shareNotice) },
                            enabled = post.status != "draft",
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("分享")
                        }
                        Box(Modifier.weight(1f)) {
                            when (post.my_response_status) {
                            "pending" -> Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { vm.withdraw(post) },
                                    modifier = Modifier.weight(1f),
                                    enabled = !board.actionBusy,
                                ) { Text("取消申请") }
                                Button(
                                    onClick = { viewingApplication = true },
                                    modifier = Modifier.weight(1f),
                                ) { Text("查看申请") }
                            }
                            "accepted" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewingApplication = true },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("查看申请") }
                            }
                            "rejected" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewingApplication = true },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("查看申请") }
                            }
                            else -> Button(
                                onClick = { responding = true },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = post.status == "open" &&
                                    !post.is_full &&
                                    !post.is_expired &&
                                    !board.actionBusy,
                            ) {
                                Text(
                                    when {
                                        post.is_expired || post.status == "closed" -> "招募已截止"
                                        post.is_full -> "队伍已满员"
                                        else -> "申请加入"
                                    }
                                )
                            }
                            }
                        }
                    }
                }
            }
        }
    }
    if (post != null && responding) {
        TeamResponseDialog(
            post = post,
            resumes = board.myResumes,
            resumesLoading = board.mineLoading,
            resumesError = board.mineError,
            retryResumes = vm::loadMine,
            close = { responding = false },
            submit = { body, done -> vm.respond(post, body, done) },
        )
    }
    if (post != null && viewingApplication) {
        TeamApplicationSheet(
            post = post,
            close = { viewingApplication = false },
            save = { body, done -> vm.updateResponse(post, body, done) },
            busy = board.actionBusy,
        )
    }
    if (responseTeam != null) {
        TeamResponsesSheet(
            post = responseTeam,
            responses = board.responses,
            loading = board.responsesLoading,
            error = board.responsesError,
            busyResponseId = board.busyResponseId,
            close = vm::closeResponses,
            retry = { vm.loadResponses(responseTeam.id) },
            accept = { vm.accept(responseTeam, it) },
            reject = { vm.reject(responseTeam, it) },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这个招募？") },
            text = { Text("招募和收到的申请会被删除，队伍和现有成员会保留。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        vm.deleteTeam(teamId) { back() }
                    },
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun TeamApplicationResult(label: String, success: Boolean) {
    val background = if (success) Color(0xFFE4F4E9) else Color(0xFFFBE8E4)
    val foreground = if (success) Color(0xFF267A45) else Color(0xFFB13D32)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = background,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                if (success) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                null,
                Modifier.size(19.dp),
                tint = foreground,
            )
            Text(label, color = foreground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TeamApplicationSheet(
    post: TeamRecruitment,
    close: () -> Unit,
    save: (TeamResponseCreate, () -> Unit) -> Unit,
    busy: Boolean,
) {
    val application = post.my_response_resume
    val canEdit = post.my_response_status == "pending" &&
        post.my_response_resume_status == "draft"
    var resumeExpanded by rememberSaveable(post.id) { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val imeVisible = WindowInsets.isImeVisible
    var scrollBeforeIme by remember { mutableIntStateOf(0) }
    var imeWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            scrollBeforeIme = scrollState.value
        } else if (imeWasVisible) {
            delay(160)
            scrollState.scrollTo(scrollBeforeIme.coerceAtMost(scrollState.maxValue))
        }
        imeWasVisible = imeVisible
    }
    var editing by rememberSaveable(post.id) { mutableStateOf(false) }
    var selectedRoleKey by rememberSaveable(post.id) {
        mutableStateOf(post.my_response_role_key.orEmpty())
    }
    var profileText by rememberSaveable(post.id) {
        mutableStateOf(application?.personal_info.orEmpty())
    }
    var availableTime by rememberSaveable(post.id) {
        mutableStateOf(application?.available_time.orEmpty())
    }
    var contactType by rememberSaveable(post.id) {
        mutableStateOf(application?.contact_type ?: "qq")
    }
    var contactValue by rememberSaveable(post.id) {
        mutableStateOf(application?.contact_value.orEmpty())
    }
    var publishResume by rememberSaveable(post.id) { mutableStateOf(false) }
    var customSkill by rememberSaveable(post.id) { mutableStateOf("") }
    val skills = remember(post.id) {
        mutableStateListOf<String>().apply { addAll(application?.skills.orEmpty()) }
    }
    var error by rememberSaveable(post.id) { mutableStateOf<String?>(null) }
    fun addSkill() {
        val value = customSkill.trim().take(24)
        if (value.isNotBlank() && value !in skills && skills.size < 20) skills.add(value)
        if (value.isNotBlank()) customSkill = ""
    }
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = sheetState,
        containerColor = Cream,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(scrollState)
                .padding(horizontal = ScreenPadding).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("我的申请", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(post.competition_title, color = Brown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                "申请岗位：${post.my_response_role_name ?: "未指定"}",
                color = Muted,
                fontSize = 12.sp,
            )
            if (!editing) {
                if (application == null) {
                    InlineState("该申请没有附简历")
                } else {
                    Surface(
                        onClick = { resumeExpanded = !resumeExpanded },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(15.dp),
                        color = Paper,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            IconTile(Icons.Rounded.Description, size = 40.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("我的简历", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    if (post.my_response_resume_status == "draft") {
                                        "草稿 · 未同步到队友自荐"
                                    } else {
                                        "已同步到队友自荐"
                                    },
                                    color = Muted,
                                    fontSize = 11.sp,
                                )
                            }
                            Icon(
                                if (resumeExpanded) Icons.Rounded.KeyboardArrowUp
                                else Icons.Rounded.KeyboardArrowDown,
                                if (resumeExpanded) "收起简历" else "展开简历",
                                Modifier.size(22.dp),
                                tint = Brown,
                            )
                        }
                    }
                    AnimatedVisibility(visible = resumeExpanded) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(15.dp),
                            color = Paper,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("个人信息与经历", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(application.personal_info, color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
                                application.self_intro
                                    ?.takeIf { it.isNotBlank() && it != application.personal_info }
                                    ?.let {
                                        Text("自我介绍", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(it, color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
                                    }
                                Text("可投入时间", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(application.available_time, color = Ink, fontSize = 13.sp)
                                if (application.skills.isNotEmpty()) {
                                    Text("技能", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        application.skills.forEach { skill ->
                                            Text(
                                                skill,
                                                Modifier.background(PaleGold, RoundedCornerShape(7.dp))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                                color = Brown,
                                                fontSize = 10.sp,
                                            )
                                        }
                                    }
                                }
                                Text("联系方式", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${contactLabel(application.contact_type)}：${application.contact_value}",
                                    color = Brown,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    OutlinedButton(onClick = close, modifier = Modifier.weight(1f)) { Text("关闭") }
                    if (canEdit) {
                        Button(
                            onClick = { editing = true },
                            modifier = Modifier.weight(1f),
                        ) { Text("编辑申请") }
                    }
                }
            } else {
                Text("申请岗位", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                ChoiceRow(
                    options = post.roles.map { "${it.name} ${it.accepted_count}/${it.required_count}" },
                    selected = post.roles.firstOrNull { it.key == selectedRoleKey }
                        ?.let { "${it.name} ${it.accepted_count}/${it.required_count}" }
                        .orEmpty(),
                ) { label ->
                    selectedRoleKey = post.roles.firstOrNull {
                        "${it.name} ${it.accepted_count}/${it.required_count}" == label
                    }?.key.orEmpty()
                }
                OutlinedTextField(
                    profileText,
                    { profileText = it.take(1000) },
                    Modifier.fillMaxWidth(),
                    label = { Text("个人信息、技能经历与自我介绍") },
                    minLines = 3,
                    maxLines = 5,
                )
                OutlinedTextField(
                    availableTime,
                    { availableTime = it.take(200) },
                    Modifier.fillMaxWidth(),
                    label = { Text("可投入时间") },
                    singleLine = true,
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    skills.forEach { skill ->
                        AssistChip(
                            onClick = { skills.remove(skill) },
                            label = { Text("$skill ×") },
                        )
                    }
                }
                OutlinedTextField(
                    customSkill,
                    { customSkill = it.take(24) },
                    Modifier.fillMaxWidth(),
                    label = { Text("添加技能") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = ::addSkill, enabled = customSkill.isNotBlank()) {
                            Icon(Icons.Rounded.Add, "添加技能")
                        }
                    },
                )
                ChoiceRow(
                    options = listOf("QQ", "微信", "其他"),
                    selected = when (contactType) {
                        "wechat" -> "微信"
                        "other" -> "其他"
                        else -> "QQ"
                    },
                ) {
                    contactType = when (it) {
                        "微信" -> "wechat"
                        "其他" -> "other"
                        else -> "qq"
                    }
                }
                OutlinedTextField(
                    contactValue,
                    { contactValue = it.take(100) },
                    Modifier.fillMaxWidth(),
                    label = { Text("联系方式") },
                    singleLine = true,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("同步上传到“队友自荐”", Modifier.weight(1f), color = Ink, fontSize = 13.sp)
                    Switch(checked = publishResume, onCheckedChange = { publishResume = it })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    OutlinedButton(
                        onClick = { editing = false },
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                    ) { Text("取消") }
                    Button(
                        onClick = {
                            error = when {
                                selectedRoleKey.isBlank() -> "请选择申请岗位"
                                profileText.trim().length < 2 -> "请填写个人信息与经历"
                                availableTime.isBlank() -> "请填写可投入时间"
                                contactValue.trim().length < 2 -> "请填写联系方式"
                                else -> null
                            }
                            if (error == null) {
                                save(
                                    TeamResponseCreate(
                                        role_key = selectedRoleKey,
                                        resume = TeamApplicationResume(
                                            personal_info = profileText.trim(),
                                            contact_type = contactType,
                                            contact_value = contactValue.trim(),
                                            self_intro = profileText.trim(),
                                            available_time = normalizeAvailableTime(availableTime),
                                            skills = skills.toList(),
                                        ),
                                        publish_resume = publishResume,
                                    ),
                                ) { close() }
                            }
                        },
                        modifier = Modifier.weight(2f),
                        enabled = !busy,
                    ) { Text("保存申请") }
                }
            }
        }
    }
}

@Composable
private fun TeamDetailHeader(
    post: TeamRecruitment,
    modifier: Modifier = Modifier,
) {
    val applicationStatus = when (post.my_response_status) {
        "accepted" -> TeamCardStatus("已通过", Color(0xFFE4F4E9), Color(0xFF267A45))
        "rejected" -> TeamCardStatus("已拒绝", Color(0xFFFBE8E4), Color(0xFFB13D32))
        "pending" -> TeamCardStatus("待审核", Color(0xFFFBE7D7), Color(0xFFA14F20))
        else -> null
    }
    val recruitmentStatus = when {
        post.status == "draft" -> TeamCardStatus("草稿", Color(0xFFF0EBE2), Color(0xFF625748))
        post.is_expired || post.status == "closed" -> TeamCardStatus("已截止", Color(0xFFF0EBE2), Color(0xFF625748))
        post.is_full || post.status == "full" -> TeamCardStatus("已满员", Color(0xFFF6E6D4), Color(0xFF8A4C17))
        else -> TeamCardStatus("招募中", Color(0xFFFFF1CC), Color(0xFF77521B))
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    post.competition_title,
                    color = Brown,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    post.team_name,
                    color = Ink,
                    fontSize = 25.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.padding(horizontal = 9.dp).width(1.dp).heightIn(min = 76.dp)
                    .background(Edge)
            )
            Column(
                Modifier.widthIn(min = 88.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    recruitmentStatus.label,
                    Modifier.background(recruitmentStatus.background, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    color = recruitmentStatus.foreground,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                applicationStatus?.let {
                    Text(
                        it.label,
                        Modifier.background(it.background, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        color = it.foreground,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    "${post.occupied_count}/${post.team_size}",
                    color = Brown,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun TeamDetailDeadline(post: TeamRecruitment) {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(deadlineDateLabel(post.recruitment_deadline), color = Muted, fontSize = 12.sp)
        Text(
            deadlineLabel(post.recruitment_deadline, post.is_expired),
            color = if (post.is_expired) MaterialTheme.colorScheme.error else Brown,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun TeamDetailOwner(post: TeamRecruitment) {
    OwnerNameCard(
        nickname = post.owner.nickname ?: "发布者",
        college = post.owner.college ?: "学院未填写",
        style = NameCardStyle.fromKey(post.owner.name_card_style),
        avatarText = post.owner.nickname?.firstOrNull()?.toString() ?: "队",
        avatarData = post.owner.avatar_data,
    )
}

@Composable
internal fun TeamMemberRow(
    member: com.hustomorrow.app.data.TeamMember,
    isLeader: Boolean,
    canRemove: Boolean = false,
    removeBusy: Boolean = false,
    onRemove: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SoftGold,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Box(Modifier.clip(shape)) {
            NameCardBackground(
                NameCardStyle.fromKey(member.name_card_style),
                Modifier.matchParentSize(),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                UserAvatar(
                    avatarData = member.avatar_data,
                    fallbackText = member.nickname?.firstOrNull()?.toString() ?: "同",
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(11.dp),
                    fontSize = 14.sp,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        member.nickname ?: "未命名同学",
                        color = Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        member.college ?: "学院未填写",
                        color = Muted,
                        fontSize = 10.sp,
                    )
                }
                Text(
                    if (isLeader) "队长" else member.role_name.ifBlank { "成员" },
                    Modifier.background(if (isLeader) Gold else PaleGold, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    color = if (isLeader) OnGold else Brown,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (canRemove && !isLeader && onRemove != null) {
                    TextButton(onClick = onRemove, enabled = !removeBusy) {
                        Text("移除", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerNameCard(
    nickname: String,
    college: String,
    style: NameCardStyle,
    avatarText: String,
    avatarData: String? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SoftGold,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Box(Modifier.clip(shape)) {
            NameCardBackground(style, Modifier.matchParentSize())
            Row(
                Modifier.fillMaxWidth().padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            UserAvatar(
                avatarData = avatarData,
                fallbackText = avatarText,
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(11.dp),
                fontSize = 15.sp,
            )
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(nickname, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(college, color = Muted, fontSize = 11.sp)
            }
            }
        }
    }
}

@Composable
internal fun ContactCapsules(
    values: List<TeamContact>,
    fallbackType: String,
    fallbackValue: String,
) {
    val contacts = values.ifEmpty {
        listOf(TeamContact(fallbackType, fallbackValue))
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        contacts.forEach { contact ->
            val background = when (contact.type) {
                "qq" -> Color(0xFFE3EFFB)
                "wechat" -> Color(0xFFE1F4E7)
                else -> PaleGold
            }
            val foreground = when (contact.type) {
                "qq" -> Color(0xFF246AA3)
                "wechat" -> Color(0xFF247A45)
                else -> Brown
            }
            Text(
                "${contactLabel(contact.type)} ${contact.value}",
                Modifier.background(background, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                color = foreground,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun TeamRoleProgress(role: com.hustomorrow.app.data.TeamRole) {
    val fraction = if (role.required_count <= 0) 0f else
        (role.accepted_count.toFloat() / role.required_count).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(role.name, Modifier.weight(1f), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("${role.accepted_count}/${role.required_count}", color = Muted, fontSize = 11.sp)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).background(Edge, RoundedCornerShape(99.dp))) {
            Box(
                Modifier.fillMaxWidth(fraction).height(6.dp)
                    .background(if (role.is_full) Brown else Gold, RoundedCornerShape(99.dp)),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumeEditorScreen(
    vm: TeamBoardViewModel,
    competitions: CompetitionViewModel,
    resumeId: Long?,
    nameCardStyle: NameCardStyle,
    ownerName: String,
    ownerCollege: String,
    back: () -> Unit,
    onSaved: () -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val library by competitions.competitionLibrary.collectAsStateWithLifecycle()
    val existing = (board.myResumes + board.resumes).distinctBy { it.id }
        .firstOrNull { it.id == resumeId }
    val initialProfileText = existing?.let { resume ->
        if (resume.self_intro.isNotBlank() && resume.self_intro != resume.personal_info) {
            "${resume.personal_info}\n\n${resume.self_intro}"
        } else {
            resume.personal_info
        }
    }.orEmpty()
    var competitionId by rememberSaveable(existing?.id) { mutableStateOf(existing?.competition_id) }
    var competitionTitle by rememberSaveable(existing?.id) { mutableStateOf(existing?.competition_title.orEmpty()) }
    var profileText by rememberSaveable(existing?.id) { mutableStateOf(initialProfileText) }
    var availableTime by rememberSaveable(existing?.id) { mutableStateOf(existing?.available_time.orEmpty()) }
    val contactDrafts = remember(existing?.id) {
        mutableStateListOf<TeamContact>().apply {
            addAll(
                existing?.contacts?.takeIf { it.isNotEmpty() }
                    ?: listOf(
                        TeamContact(
                            existing?.contact_type ?: "qq",
                            existing?.contact_value.orEmpty(),
                        )
                    )
            )
        }
    }
    var customSkill by rememberSaveable { mutableStateOf("") }
    var chooseCompetition by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }
    var step by rememberSaveable(existing?.id) { mutableIntStateOf(0) }
    val skills = remember(existing?.id) {
        mutableStateListOf<String>().apply { addAll(existing?.skills.orEmpty()) }
    }
    val availableCompetitions = library.items.filter { it.event_type == "competition" }
    LaunchedEffect(resumeId) {
        if (resumeId != null && existing == null) vm.loadMine()
        competitions.ensureCompetitionLibrary()
    }
    fun addSkill() {
        val value = customSkill.trim().take(24)
        if (value.isNotBlank() && value !in skills && skills.size < 20) skills.add(value)
        if (value.isNotBlank()) customSkill = ""
    }
    fun overviewError(): String? = when {
        competitionId == null || competitionTitle.isBlank() -> "请从赛事库选择意愿赛事"
        profileText.isBlank() -> "请填写个人信息与自我介绍"
        availableTime.isBlank() -> "请填写可投入时间"
        else -> null
    }
    fun detailsError(): String? = when {
        contactDrafts.isEmpty() -> "请至少填写一种联系方式"
        contactDrafts.any { it.value.isBlank() } -> "请填写每种联系方式的号码或账号"
        else -> null
    }
    fun save(saveAsDraft: Boolean) {
        error = overviewError() ?: detailsError()
        if (error != null) return
        val normalizedContacts = contactDrafts.map { it.copy(value = it.value.trim()) }
        val firstContact = normalizedContacts.first()
        vm.saveResume(
            NewResumeDraft(
                competitionId = competitionId ?: return,
                competition = competitionTitle.trim(),
                personalInfo = profileText.trim(),
                contactType = firstContact.type,
                contactValue = firstContact.value,
                contacts = normalizedContacts,
                selfIntro = profileText.trim(),
                availableTime = normalizeAvailableTime(availableTime),
                skills = skills.toList(),
                saveAsDraft = saveAsDraft,
            ),
            resumeId = existing?.id,
        ) { onSaved() }
    }
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar(if (existing == null) "发布个人简历" else "编辑个人简历", back)
        StepProgress(
            labels = listOf("个人概况", "技能与联系", "简历预览"),
            current = step,
            modifier = Modifier.padding(horizontal = ScreenPadding),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(top = 8.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                0 -> {
                    FormTitle("个人概况")
                    RowCard(
                        title = "意愿赛事",
                        subtitle = competitionTitle.ifBlank { "从赛事库选择" },
                        leading = { IconTile(Icons.Rounded.School) },
                        onClick = { chooseCompetition = true },
                        minHeight = 70.dp,
                    )
                    OutlinedTextField(
                        profileText,
                        { profileText = it.take(1000) },
                        Modifier.fillMaxWidth(),
                        label = { Text("个人信息与自我介绍") },
                        placeholder = { Text("介绍你的经历、擅长方向和希望加入的团队") },
                        minLines = 5,
                        maxLines = 8,
                    )
                    OutlinedTextField(
                        availableTime,
                        { availableTime = it.take(200) },
                        Modifier.fillMaxWidth(),
                        label = { Text("可投入时间") },
                        placeholder = { Text("例如：每周 10 小时，周末可线下") },
                        singleLine = true,
                    )
                }
                1 -> {
                    FormTitle("技能标签")
                    Text("技能为选填，最多添加 20 个。", color = Muted, fontSize = 12.sp)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        skills.forEach { skill ->
                            AssistChip(
                                onClick = { skills.remove(skill) },
                                label = { Text("$skill ×") },
                            )
                        }
                    }
                    OutlinedTextField(
                        customSkill,
                        { customSkill = it.take(24) },
                        Modifier.fillMaxWidth(),
                        label = { Text("添加技能") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = ::addSkill, enabled = customSkill.isNotBlank()) {
                                Icon(Icons.Rounded.Add, "添加技能")
                            }
                        },
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        FormTitle("联系方式")
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                if (contactDrafts.size < 8) contactDrafts.add(TeamContact("qq", ""))
                            },
                            enabled = contactDrafts.size < 8,
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                            Text("添加联系方式")
                        }
                    }
                    contactDrafts.forEachIndexed { index, contact ->
                        Surface(color = PaleGold, shape = RoundedCornerShape(13.dp)) {
                            Column(
                                Modifier.fillMaxWidth().padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) {
                                        ChoiceRow(
                                            options = listOf("QQ", "微信", "其他"),
                                            selected = when (contact.type) {
                                                "wechat" -> "微信"
                                                "other" -> "其他"
                                                else -> "QQ"
                                            },
                                        ) { label ->
                                            contactDrafts[index] = contact.copy(
                                                type = when (label) {
                                                    "微信" -> "wechat"
                                                    "其他" -> "other"
                                                    else -> "qq"
                                                }
                                            )
                                        }
                                    }
                                    if (contactDrafts.size > 1) {
                                        IconButton(onClick = { contactDrafts.removeAt(index) }) {
                                            Icon(
                                                Icons.Rounded.Remove,
                                                "删除联系方式",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    contact.value,
                                    { contactDrafts[index] = contact.copy(value = it.take(100)) },
                                    Modifier.fillMaxWidth(),
                                    label = { Text("号码或账号") },
                                    singleLine = true,
                                )
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        "发布后，队友会在“队友自荐”中看到这份简历。",
                        color = Muted,
                        fontSize = 12.sp,
                    )
                    ResumeDraftPreview(
                        competitionTitle = competitionTitle,
                        profileText = profileText,
                        availableTime = normalizeAvailableTime(availableTime),
                        skills = skills.toList(),
                        contacts = contactDrafts.toList(),
                        ownerName = ownerName,
                        ownerCollege = ownerCollege,
                        nameCardStyle = nameCardStyle,
                    )
                }
            }
            error?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth().background(Peach, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                )
            }
        }
        FormNavigation(
            step = step,
            busy = board.resumeActionBusy,
            finalPrimaryText = if (existing == null) "发布" else "保存并发布",
            previous = {
                error = null
                step = (step - 1).coerceAtLeast(0)
            },
            next = {
                error = null
                if (step == 0) {
                    error = overviewError()
                    if (error == null) step = 1
                } else if (step == 1) {
                    error = detailsError()
                    if (error == null) step = 2
                }
            },
            publish = { save(saveAsDraft = false) },
            saveDraft = { save(saveAsDraft = true) },
        )
    }
    if (chooseCompetition) {
        CompetitionPickerDialog(
            competitions = availableCompetitions,
            selectedId = competitionId,
            loading = library.loading,
            error = library.error,
            hasMore = library.hasMore,
            retry = competitions::refreshCompetitionLibrary,
            loadMore = competitions::moreCompetitionLibrary,
            close = { chooseCompetition = false },
            choose = {
                competitionId = it.id
                competitionTitle = it.title
                chooseCompetition = false
            },
        )
    }
}

@Composable
fun ResumeDetailScreen(
    vm: TeamBoardViewModel,
    resumeId: Long,
    back: () -> Unit,
    editResume: () -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareNotice: (String) -> Unit = {
        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
    }
    var inviting by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(resumeId) {
        vm.refreshResumes()
        vm.refresh()
    }
    val resume = (board.resumes + board.myResumes).distinctBy { it.id }
        .firstOrNull { it.id == resumeId }
    LaunchedEffect(resume?.id, resume?.sent_invitation_status) {
        if (resume?.sent_invitation_status == "pending") {
            while (true) {
                delay(12_000)
                vm.refreshResumes()
            }
        }
    }
    val eligibleTeams = board.items.filter {
        it.is_owner &&
            it.competition_id == resume?.competition_id &&
            it.status == "open" &&
            !it.is_full &&
            !it.is_expired &&
            it.roles.any { role -> !role.is_full }
    }
    Column(Modifier.fillMaxSize().background(Cream)) {
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(SoftGold, Cream))
                )
                .statusBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            DetailBar("简历详情", back)
            resume?.let {
                Text(
                    it.competition_title,
                    Modifier.padding(horizontal = ScreenPadding),
                    color = Ink,
                    fontSize = 24.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (resume == null) {
            InlineState("简历不存在或已关闭")
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenPadding).padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                OwnerNameCard(
                    nickname = resume.owner.nickname ?: "同学",
                    college = resume.owner.college ?: "学院未填写",
                    style = NameCardStyle.fromKey(resume.owner.name_card_style),
                    avatarText = resume.owner.nickname?.firstOrNull()?.toString() ?: "同",
                    avatarData = resume.owner.avatar_data,
                )
                ContactCapsules(resume.contacts, resume.contact_type, resume.contact_value)
                FormTitle("个人信息")
                Text(resumeDisplayText(resume), color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                FormTitle("可投入时间")
                Text(resume.available_time, color = Ink, fontSize = 14.sp)
                if (resume.skills.isNotEmpty()) {
                    FormTitle("技能")
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        resume.skills.forEach { skill ->
                            Text(
                                skill,
                                Modifier.background(PaleGold, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                color = Brown,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { shareResumeImage(context, resume, shareNotice) },
                    enabled = resume.status != "draft",
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("分享")
                }
                Box(Modifier.weight(1f)) {
                    if (resume.is_owner) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            OutlinedButton(onClick = editResume, modifier = Modifier.weight(1f)) {
                                Text("编辑", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier.weight(1f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.72f),
                                ),
                            ) {
                                Text("删除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    } else {
                        when (resume.sent_invitation_status) {
                            "pending" -> InvitationStateButton(
                                text = "已邀请",
                                background = PaleGold,
                                foreground = Brown,
                            )
                            "accepted" -> InvitationStateButton(
                                text = "对方已接受",
                                background = Color(0xFFE4F4E9),
                                foreground = Color(0xFF267A45),
                            )
                            "rejected" -> InvitationStateButton(
                                text = "对方已拒绝",
                                background = Color(0xFFFBE8E4),
                                foreground = Color(0xFFB13D32),
                            )
                            "withdrawn" -> InvitationStateButton(
                                text = "邀请已撤回",
                                background = Peach,
                                foreground = Muted,
                            )
                            else -> Button(
                                onClick = { inviting = true },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = eligibleTeams.isNotEmpty() && !board.resumeActionBusy,
                            ) {
                                Text(
                                    if (eligibleTeams.isEmpty()) {
                                        "暂无可邀请的同赛事队伍"
                                    } else {
                                        "邀请加入我的队伍"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (inviting && resume != null) {
        ResumeInviteDialog(
            resume = resume,
            teams = eligibleTeams,
            close = { inviting = false },
            invite = { teamId, roleKey, message ->
                vm.inviteResume(resume, teamId, roleKey, message) { inviting = false }
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这份简历？") },
            text = { Text("简历和收到的队伍邀请都会被永久删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        vm.deleteResume(resumeId) { back() }
                    },
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun InvitationStateButton(
    text: String,
    background: Color,
    foreground: Color,
) {
    Box(
        Modifier.fillMaxWidth()
            .background(background, RoundedCornerShape(16.dp))
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = foreground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ResumeInviteDialog(
    resume: PlayerResume,
    teams: List<TeamRecruitment>,
    close: () -> Unit,
    invite: (Long, String, String?) -> Unit,
) {
    var teamId by rememberSaveable { mutableStateOf(teams.firstOrNull()?.id) }
    val selectedTeam = teams.firstOrNull { it.id == teamId }
    var roleKey by rememberSaveable {
        mutableStateOf(selectedTeam?.roles?.firstOrNull { !it.is_full }?.key.orEmpty())
    }
    var message by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("邀请 ${resume.owner.nickname ?: "同学"} 入队") },
        text = {
            Column(Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                teams.forEach { team ->
                    ChoiceCard(
                        title = team.competition_title,
                        subtitle = "已有 ${team.existing_members} 人 · 预计招 ${team.expected_recruits} 人",
                        selected = team.id == teamId,
                    ) {
                        teamId = team.id
                        roleKey = team.roles.firstOrNull { !it.is_full }?.key.orEmpty()
                    }
                }
                selectedTeam?.let { team ->
                    FormTitle("邀请岗位")
                    ChoiceRow(
                        options = team.roles.filterNot { it.is_full }.map { it.name },
                        selected = team.roles.firstOrNull { it.key == roleKey }?.name.orEmpty(),
                        onSelect = { name ->
                            roleKey = team.roles.firstOrNull { it.name == name }?.key.orEmpty()
                        },
                    )
                }
                OutlinedTextField(
                    message,
                    { message = it.take(500) },
                    Modifier.fillMaxWidth(),
                    label = { Text("邀请留言（选填）") },
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    teamId?.let { invite(it, roleKey, message.ifBlank { null }) }
                },
                enabled = teamId != null && roleKey.isNotBlank(),
            ) { Text("发送邀请") }
        },
        dismissButton = { TextButton(onClick = close) { Text("取消") } },
    )
}

/*
From Uiverse.io by srinivasaiml - https://uiverse.io/srinivasaiml/calm-parrot-39
MIT License, Copyright (c) srinivasaiml (Srinivas )
*/
@Composable
private fun MinePillRadio(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val indicator = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        indicator.animateTo(selectedIndex.toFloat(), animationSpec = tween(300))
    }
    val shape = RoundedCornerShape(14.dp)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(46.dp)
            .clip(shape)
            .background(Color(0xFFF0EADD), shape)
            .border(1.dp, Color(0x14000000), shape)
            .padding(4.dp)
    ) {
        val itemWidth = maxWidth / options.size
        Box(
            Modifier.align(Alignment.BottomStart)
                .offset(x = itemWidth * indicator.value)
                .width(itemWidth)
                .height(3.dp)
                .padding(horizontal = 10.dp)
                .background(
                    Brush.horizontalGradient(listOf(Gold, Brown.copy(alpha = 0.72f))),
                    CircleShape,
                )
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { (key, label) ->
                val active = key == selected
                val color by animateColorAsState(
                    targetValue = if (active) Brown else Muted,
                    animationSpec = tween(220),
                    label = "Mine pill radio color",
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = color,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun DiscoveryMineScreen(
    vm: TeamBoardViewModel,
    back: () -> Unit,
    openTeam: (Long) -> Unit,
    openResume: (Long) -> Unit,
    editResume: (Long) -> Unit,
    editTeam: (Long) -> Unit,
    openExperience: (Long) -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val mineScrollState = rememberScrollState(board.mineScroll)
    LaunchedEffect(mineScrollState) {
        snapshotFlow { mineScrollState.value }.distinctUntilChanged().collect(vm::saveMineScroll)
    }
    val section = board.mineSection
    var selectedApplicationId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) {
        vm.refresh()
        vm.loadMine()
        vm.refreshTeams()
    }
    val postedRecruitments = board.items.filter { it.is_owner }
    val appliedTeams = board.items.filter { it.my_response_id != null }
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar("我的发布", back)
        Column(
            Modifier.weight(1f).verticalScroll(mineScrollState)
                .padding(horizontal = ScreenPadding).padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            MinePillRadio(
                options = listOf(
                    "teams" to "招募",
                    "resumes" to "自荐",
                    "applied" to "申请",
                    "incoming" to "待处理",
                    "experience" to "经验",
                ),
                selected = section,
                onSelect = vm::selectMineSection,
            )
            when {
                board.mineLoading && section in listOf("resumes", "incoming") -> Loading()
                section == "teams" -> {
                    if (board.loading && postedRecruitments.isEmpty()) {
                        Loading()
                    } else {
                        postedRecruitments.forEachIndexed { index, recruitment ->
                            TeamRecruitmentCard(
                                recruitment,
                                { openTeam(recruitment.id) },
                                Modifier.staggeredReveal(index, recruitment.id),
                            )
                        }
                    }
                    if (postedRecruitments.isEmpty() && !board.loading) {
                        InlineState("还没有发布招募")
                    }
                }
                section == "resumes" -> {
                    board.myResumes.forEachIndexed { index, resume ->
                        Surface(
                            onClick = { openResume(resume.id) },
                            modifier = Modifier.fillMaxWidth()
                                .staggeredReveal(index, resume.id),
                            shape = RoundedCornerShape(14.dp),
                            color = Paper,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
                        ) {
                            Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                    Text(
                        resume.competition_title,
                        color = Brown,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                                    Text(resume.personal_info, color = Ink, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = { editResume(resume.id) }) { Text("编辑") }
                            }
                        }
                    }
                    if (board.myResumes.isEmpty()) InlineState("还没有发布简历")
                }
                section == "applied" -> {
                    appliedTeams.forEachIndexed { index, team ->
                        TeamRecruitmentCard(
                            team,
                            { openTeam(team.id) },
                            Modifier.staggeredReveal(index, team.id),
                        )
                    }
                    if (appliedTeams.isEmpty()) InlineState("还没有申请过队伍")
                }
                section == "experience" -> {
                    board.myExperiences.forEachIndexed { index, post ->
                        ExperienceCard(
                            post = post,
                            likeBusy = false,
                            open = { openExperience(post.id) },
                            toggleLike = {},
                            modifier = Modifier.staggeredReveal(index, post.id),
                        )
                    }
                    if (board.myExperiences.isEmpty()) {
                        InlineState("还没有写过经验分享")
                    }
                }
                else -> {
                    viewModelScopeInvitations(
                        board.resumeInvitations,
                        board.resumeActionBusy,
                        vm::handleInvitation,
                        openTeam,
                    )
                    board.incomingApplications.forEachIndexed { index, application ->
                        Box(Modifier.staggeredReveal(index, application.id)) {
                            IncomingApplicationCard(application) {
                                selectedApplicationId = application.id
                            }
                        }
                    }
                    if (
                        board.incomingApplications.isEmpty() &&
                        board.resumeInvitations.none { it.status == "pending" }
                    ) {
                        InlineState("暂时没有新的申请")
                    }
                }
            }
            if (section == "incoming" && board.mineError != null) {
                InlineState(board.mineError!!, vm::loadMine)
            }
        }
    }
    val selectedApplication = board.incomingApplications.firstOrNull {
        it.id == selectedApplicationId
    }
    if (selectedApplication != null) {
        IncomingApplicationDetailSheet(
            application = selectedApplication,
            busy = board.busyResponseId == selectedApplication.id,
            close = { selectedApplicationId = null },
            accept = { vm.acceptIncoming(selectedApplication) },
            reject = { vm.rejectIncoming(selectedApplication) },
        )
    }
}

@Composable
private fun IncomingApplicationCard(
    application: IncomingTeamApplication,
    open: () -> Unit,
) {
    val status = incomingStatus(application.status)
    Surface(
        onClick = open,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                Modifier.size(40.dp).background(PaleGold, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    application.applicant.nickname?.firstOrNull()?.toString() ?: "同",
                    color = Brown,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    application.applicant.nickname ?: "同学",
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${application.team_name} · ${application.role_name ?: "岗位未指定"}",
                    color = Brown,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    application.resume?.personal_info ?: application.personal_info,
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    status.label,
                    Modifier.background(status.background, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    color = status.foreground,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    "查看申请",
                    Modifier.size(17.dp),
                    tint = Brown,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IncomingApplicationDetailSheet(
    application: IncomingTeamApplication,
    busy: Boolean,
    close: () -> Unit,
    accept: () -> Unit,
    reject: () -> Unit,
) {
    val status = incomingStatus(application.status)
    val resume = application.resume
    ModalBottomSheet(onDismissRequest = close, containerColor = Cream) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(application.applicant.nickname ?: "收到的申请", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${application.team_name} · ${application.role_name ?: "岗位未指定"}", color = Brown, fontSize = 12.sp)
                }
                Text(
                    status.label,
                    Modifier.background(status.background, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    color = status.foreground,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(application.competition_title, color = Muted, fontSize = 12.sp)
            Text(application.applicant.college ?: "学院未填写", color = Muted, fontSize = 12.sp)
            application.applicant.student_id?.let {
                Text("学号：$it", color = Muted, fontSize = 12.sp)
            }
            HorizontalDivider(color = Edge)
            Text("申请简历", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                resume?.personal_info ?: application.personal_info,
                color = Ink,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
            resume?.self_intro
                ?.takeIf { it.isNotBlank() && it != resume.personal_info }
                ?.let {
                    Text("自我介绍", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(it, color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
                }
            resume?.available_time?.takeIf { it.isNotBlank() }?.let {
                Text("可投入时间：$it", color = Muted, fontSize = 12.sp)
            }
            val skills = resume?.skills.orEmpty()
            if (skills.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    skills.forEach { skill ->
                        Text(
                            skill,
                            Modifier.background(PaleGold, RoundedCornerShape(7.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            color = Brown,
                            fontSize = 10.sp,
                        )
                    }
                }
            }
            Text("联系方式", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                "${contactLabel(resume?.contact_type ?: application.contact_type)}：" +
                    (resume?.contact_value ?: application.contact_value),
                color = Brown,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            if (application.status == "pending") {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    OutlinedButton(
                        onClick = reject,
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                    ) { Text("拒绝") }
                    Button(
                        onClick = accept,
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                    ) { Text("同意加入") }
                }
            } else {
                Text(
                    "该申请已处理，状态会继续保留在发来的申请中。",
                    color = Muted,
                    fontSize = 11.sp,
                )
            }
            OutlinedButton(onClick = close, modifier = Modifier.fillMaxWidth()) {
                Text("关闭")
            }
        }
    }
}

private fun incomingStatus(status: String): TeamCardStatus = when (status) {
    "accepted" -> TeamCardStatus("已同意", Color(0xFFE4F4E9), Color(0xFF267A45))
    "rejected" -> TeamCardStatus("已拒绝", Color(0xFFFBE8E4), Color(0xFFB13D32))
    else -> TeamCardStatus("待处理", Color(0xFFFBE7D7), Color(0xFFA14F20))
}

@Composable
private fun viewModelScopeInvitations(
    invitations: List<ResumeInvitation>,
    busy: Boolean,
    handle: (ResumeInvitation, Boolean) -> Unit,
    openTeam: (Long) -> Unit,
) {
    invitations.filter { it.status == "pending" }.forEachIndexed { index, invitation ->
        Surface(
            modifier = Modifier.staggeredReveal(index, invitation.id),
            color = PaleGold,
            shape = RoundedCornerShape(14.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(invitation.competition_title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${invitation.inviter.nickname ?: "队长"} 邀请你加入 ${invitation.role_name}",
                    color = Muted,
                    fontSize = 11.sp,
                )
                invitation.message?.let { Text(it, color = Ink, fontSize = 12.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedButton(onClick = { openTeam(invitation.team_id) }, enabled = !busy) { Text("查看队伍") }
                    TextButton(onClick = { handle(invitation, false) }, enabled = !busy) { Text("拒绝") }
                    Button(onClick = { handle(invitation, true) }, enabled = !busy) { Text("接受") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTeamScreen(
    vm: TeamBoardViewModel,
    competitions: CompetitionViewModel,
    teamId: Long?,
    presetTeamId: Long? = null,
    nameCardStyle: NameCardStyle,
    ownerName: String,
    ownerCollege: String,
    back: () -> Unit,
    onSaved: (Boolean) -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val library by competitions.competitionLibrary.collectAsStateWithLifecycle()
    val existing = board.items.firstOrNull { it.id == teamId }
    val presetTeam = board.teams.firstOrNull { it.id == presetTeamId }
    val isEditing = existing != null
    var competitionId by rememberSaveable(existing?.id, presetTeam?.id) {
        mutableStateOf(existing?.competition_id ?: presetTeam?.competition_id)
    }
    var competitionTitle by rememberSaveable(existing?.id, presetTeam?.id) {
        mutableStateOf(existing?.competition_title ?: presetTeam?.competition_title.orEmpty())
    }
    var teamName by rememberSaveable(existing?.id, presetTeam?.id) {
        mutableStateOf(existing?.team_name ?: presetTeam?.name.orEmpty())
    }
    var selfIntro by rememberSaveable(existing?.id) { mutableStateOf(existing?.self_intro.orEmpty()) }
    var commitmentUndecided by rememberSaveable(existing?.id) { mutableStateOf(existing?.commitment_hours == null) }
    var weeklyHours by rememberSaveable(existing?.id) {
        mutableFloatStateOf(existing?.commitment_hours?.toFloat() ?: 8f)
    }
    var mode by rememberSaveable(existing?.id) { mutableStateOf(existing?.collaboration_mode ?: "未定") }
    var existingMembers by rememberSaveable(existing?.id, presetTeam?.id) {
        mutableIntStateOf(
            existing?.existing_members
                ?: presetTeam?.members?.size?.coerceAtLeast(1)
                ?: 1
        )
    }
    var recruitmentDeadline by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.recruitment_deadline.orEmpty())
    }
    val contactDrafts = remember(existing?.id) {
        mutableStateListOf<TeamContact>().apply {
            addAll(
                existing?.contacts?.takeIf { it.isNotEmpty() }
                    ?: listOf(
                        TeamContact(
                            existing?.contact_type ?: "qq",
                            existing?.contact_value.orEmpty(),
                        )
                    )
            )
        }
    }
    var error by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }
    var step by rememberSaveable(existing?.id) { mutableIntStateOf(0) }
    var chooseCompetition by rememberSaveable { mutableStateOf(false) }
    var chooseDeadline by rememberSaveable { mutableStateOf(false) }
    val roleDrafts = remember(existing?.id) {
        mutableStateListOf<NewTeamRoleDraft>().apply {
            addAll(
                existing?.roles?.map {
                    NewTeamRoleDraft(it.key, it.name, it.required_count)
                }.orEmpty()
            )
            if (isEmpty()) add(NewTeamRoleDraft(null, "", 1))
        }
    }
    val availableCompetitions = library.items.filter { it.event_type == "competition" }
    val expectedRecruits = roleDrafts.sumOf { it.requiredCount }
    fun normalizedRoles(): List<NewTeamRoleDraft> =
        roleDrafts.map { it.copy(name = it.name.trim()) }
    fun overviewError(): String? = when {
        competitionId == null || competitionTitle.isBlank() -> "请从赛事库选择赛事或项目"
        teamName.isBlank() -> "请填写队伍名称"
        selfIntro.isBlank() -> "请填写队伍介绍和组队期望"
        recruitmentDeadline.isBlank() -> "请选择招募截止时间"
        contactDrafts.isEmpty() -> "请至少填写一种联系方式"
        contactDrafts.any { it.value.isBlank() } -> "请填写每种联系方式的号码"
        else -> null
    }
    fun requirementsError(): String? {
        val normalizedRoles = normalizedRoles()
        val roleNames = normalizedRoles.map { it.name.lowercase() }
        return when {
            normalizedRoles.any { it.name.isBlank() } -> "请填写每个岗位名称"
            roleNames.size != roleNames.toSet().size -> "岗位名称不能重复"
            expectedRecruits < 1 -> "请至少设置一个招募岗位"
            existingMembers + expectedRecruits > 20 -> "队伍总人数不能超过 20 人"
            else -> null
        }
    }
    fun save(saveAsDraft: Boolean) {
        val normalizedRoles = normalizedRoles()
        val normalizedContacts = contactDrafts.map { it.copy(value = it.value.trim()) }
        error = overviewError() ?: requirementsError()
        if (error != null) return
        val firstContact = normalizedContacts.first()
        vm.save(
            NewTeamDraft(
                competitionId = competitionId ?: return,
                teamId = existing?.team_id ?: presetTeam?.id,
                competition = competitionTitle.trim(),
                teamName = teamName.trim(),
                contactType = firstContact.type,
                contactValue = firstContact.value,
                contacts = normalizedContacts,
                selfIntro = selfIntro.trim(),
                roles = normalizedRoles,
                commitmentHours = if (commitmentUndecided) null else weeklyHours.roundToInt(),
                collaborationMode = mode.takeUnless { it == "未定" },
                existingMembers = existingMembers,
                recruitmentDeadline = recruitmentDeadline,
                saveAsDraft = saveAsDraft,
            ),
            teamId = existing?.id,
        ) { edited -> onSaved(edited) }
    }
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar(if (isEditing) "编辑组队" else "发布组队", back)
        StepProgress(
            labels = listOf("队伍概况", "招募要求", "成果预览"),
            current = step,
            modifier = Modifier.padding(horizontal = ScreenPadding),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            if (step == 0) {
                FormTitle("队伍概况")
                Text(
                    "先确定赛事、队伍定位和招募节奏，下一步再填写岗位要求。",
                    color = Muted,
                    fontSize = 12.sp,
                )
                RowCard(
                    title = "赛事或项目",
                    subtitle = competitionTitle.ifBlank { "从现有赛事库选择" },
                    leading = { IconTile(Icons.Rounded.School) },
                    onClick = {
                        if (availableCompetitions.isEmpty() && !library.loading) {
                            competitions.ensureCompetitionLibrary()
                        }
                        chooseCompetition = true
                    },
                    minHeight = 72.dp,
                )
                OutlinedTextField(
                    teamName,
                    { teamName = it.take(50) },
                    Modifier.fillMaxWidth(),
                    label = { Text("队伍名称") },
                    singleLine = true,
                )
                OutlinedTextField(
                    selfIntro,
                    { selfIntro = it.take(1000) },
                    Modifier.fillMaxWidth(),
                    label = { Text("队伍介绍与组队期望") },
                    minLines = 4,
                    maxLines = 7,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                )
                RowCard(
                    title = "招募截止时间",
                    subtitle = deadlineDateLabel(recruitmentDeadline),
                    leading = { IconTile(Icons.Rounded.CalendarMonth) },
                    onClick = { chooseDeadline = true },
                    minHeight = 70.dp,
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    FormTitle("联系方式")
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            if (contactDrafts.size < 8) {
                                contactDrafts.add(TeamContact("qq", ""))
                            }
                        },
                        enabled = contactDrafts.size < 8,
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                        Text("添加联系方式")
                    }
                }
                contactDrafts.forEachIndexed { index, contactDraft ->
                    Surface(
                        color = PaleGold,
                        shape = RoundedCornerShape(13.dp),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    ChoiceRow(
                                        options = listOf("QQ", "微信", "其他"),
                                        selected = when (contactDraft.type) {
                                            "wechat" -> "微信"
                                            "other" -> "其他"
                                            else -> "QQ"
                                        },
                                        onSelect = { label ->
                                            contactDrafts[index] = contactDraft.copy(
                                                type = when (label) {
                                                    "微信" -> "wechat"
                                                    "其他" -> "other"
                                                    else -> "qq"
                                                }
                                            )
                                        },
                                    )
                                }
                                if (contactDrafts.size > 1) {
                                    IconButton(onClick = { contactDrafts.removeAt(index) }) {
                                        Icon(
                                            Icons.Rounded.Remove,
                                            "删除联系方式",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                contactDraft.value,
                                {
                                    contactDrafts[index] = contactDraft.copy(
                                        value = it.take(100)
                                    )
                                },
                                Modifier.fillMaxWidth(),
                                label = { Text("号码或账号") },
                                singleLine = true,
                            )
                        }
                    }
                }
                FormTitle("队伍已有人员")
                HeadcountStepper(
                    label = "当前已有成员",
                    value = existingMembers,
                    min = 1,
                    max = 19,
                    onChange = {
                        existingMembers = it
                    },
                )
            }
            if (step == 1) {
                FormTitle("招募要求")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FormTitle("招募岗位")
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        if (roleDrafts.size < 12) roleDrafts.add(NewTeamRoleDraft(null, "", 1))
                    },
                    enabled = roleDrafts.size < 12,
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                    Text("添加岗位")
                }
            }
            roleDrafts.forEachIndexed { index, role ->
                RoleEditor(
                    role = role,
                    onChange = { roleDrafts[index] = it },
                    remove = if (roleDrafts.size > 1) {
                        { roleDrafts.removeAt(index) }
                    } else null,
                )
            }
            FormTitle("预计每周投入")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Chip("未定", commitmentUndecided) { commitmentUndecided = true }
                Chip("按周投入", !commitmentUndecided) { commitmentUndecided = false }
            }
            Text(
                if (commitmentUndecided) "每周投入未定" else "每周约 ${weeklyHours.roundToInt()} 小时",
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Slider(
                value = weeklyHours,
                onValueChange = {
                    weeklyHours = it
                    commitmentUndecided = false
                },
                valueRange = 2f..30f,
                steps = 27,
                enabled = !commitmentUndecided,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("2 小时", color = Muted, fontSize = 10.sp)
                Text("30 小时", color = Muted, fontSize = 10.sp)
            }
            FormTitle("协作方式")
            ChoiceRow(
                options = listOf("未定", "线上为主", "线上线下结合", "线下讨论"),
                selected = mode,
                onSelect = { mode = it },
            )
            Text("预计招募 $expectedRecruits 人（按岗位需求自动合计）", color = Ink, fontSize = 13.sp)
            Text(
                "队伍总数 ${existingMembers + expectedRecruits} 人",
                color = Muted,
                fontSize = 11.sp,
            )
            }
            if (step == 2) {
                Text(
                    "这是发布后同学们看到的队伍卡片。确认信息无误后再发布。",
                    color = Muted,
                    fontSize = 12.sp,
                )
                TeamDraftPreview(
                    competitionTitle = competitionTitle,
                    teamName = teamName,
                    selfIntro = selfIntro,
                    deadline = recruitmentDeadline,
                    roles = normalizedRoles(),
                    existingMembers = existingMembers,
                    commitmentHours = if (commitmentUndecided) null else weeklyHours.roundToInt(),
                    collaborationMode = mode.takeUnless { it == "未定" },
                    contacts = contactDrafts.toList(),
                    ownerName = ownerName,
                    ownerCollege = ownerCollege,
                    nameCardStyle = nameCardStyle,
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        }
        FormNavigation(
            step = step,
            busy = board.actionBusy,
            finalPrimaryText = if (isEditing) "保存并发布" else "发布",
            previous = {
                error = null
                step = (step - 1).coerceAtLeast(0)
            },
            next = {
                error = null
                if (step == 0) {
                    error = overviewError()
                    if (error == null) step = 1
                } else if (step == 1) {
                    error = requirementsError()
                    if (error == null) step = 2
                }
            },
            publish = { save(saveAsDraft = false) },
            saveDraft = { save(saveAsDraft = true) },
        )
    }
    if (chooseCompetition) {
        CompetitionPickerDialog(
            competitions = availableCompetitions,
            selectedId = competitionId,
            loading = library.loading,
            error = library.error,
            hasMore = library.hasMore,
            retry = competitions::refreshCompetitionLibrary,
            loadMore = competitions::moreCompetitionLibrary,
            close = { chooseCompetition = false },
            choose = { competition ->
                competitionId = competition.id
                competitionTitle = competition.title
                chooseCompetition = false
            },
        )
    }
    if (chooseDeadline) {
        val initialMillis = runCatching {
            OffsetDateTime.parse(recruitmentDeadline).toInstant().toEpochMilli()
        }.getOrNull()
        val picker = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { chooseDeadline = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        picker.selectedDateMillis?.let { millis ->
                            recruitmentDeadline = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .atTime(23, 59, 59)
                                .atZone(ZoneId.of("Asia/Shanghai"))
                                .toOffsetDateTime()
                                .toString()
                        }
                        chooseDeadline = false
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { chooseDeadline = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = picker)
        }
    }
}

@Composable
private fun StepProgress(
    labels: List<String>,
    current: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        labels.forEachIndexed { index, label ->
            val completed = index < current
            val active = index <= current
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.weight(1f).height(2.dp)
                            .background(if (index <= current) Gold else Color.Transparent),
                    )
                    Box(
                        Modifier.size(27.dp)
                            .background(
                                when {
                                    completed -> Brown
                                    index == current -> Gold
                                    else -> Paper
                                },
                                CircleShape,
                            )
                            .border(
                                1.dp,
                                if (active) Color.Transparent else Edge,
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (completed) "✓" else "${index + 1}",
                            color = when {
                                completed -> Color.White
                                index == current -> OnGold
                                else -> Muted
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        Modifier.weight(1f).height(2.dp)
                            .background(if (index < current) Gold else Color.Transparent),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    label,
                    color = if (active) Ink else Muted,
                    fontSize = 11.sp,
                    fontWeight = if (index == current) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FormNavigation(
    step: Int,
    busy: Boolean,
    finalPrimaryText: String,
    previous: () -> Unit,
    next: () -> Unit,
    publish: () -> Unit,
    saveDraft: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (step < 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (step > 0) {
                    ActionButton(
                        "上一步",
                        previous,
                        Modifier.weight(1f),
                        primary = false,
                        enabled = !busy,
                    )
                }
                ActionButton(
                    "下一步",
                    next,
                    Modifier.weight(if (step > 0) 1.35f else 1f),
                    enabled = !busy,
                    arrow = true,
                )
            }
        } else {
            ActionButton(
                "上一步",
                previous,
                Modifier.fillMaxWidth(),
                primary = false,
                enabled = !busy,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ActionButton(
                    finalPrimaryText,
                    publish,
                    Modifier.weight(1.25f),
                    enabled = !busy,
                    arrow = true,
                )
                ActionButton(
                    "存草稿",
                    saveDraft,
                    Modifier.weight(1f),
                    primary = false,
                    enabled = !busy,
                )
            }
        }
    }
}

@Composable
private fun ResumeDraftPreview(
    competitionTitle: String,
    profileText: String,
    availableTime: String,
    skills: List<String>,
    contacts: List<TeamContact>,
    ownerName: String,
    ownerCollege: String,
    nameCardStyle: NameCardStyle,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Paper,
        shape = CardShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    competitionTitle.ifBlank { "意愿赛事" },
                    Modifier.weight(1f),
                    color = Brown,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                StatusPill("预览", true)
            }
            OwnerNameCard(
                nickname = ownerName.ifBlank { "你的昵称" },
                college = ownerCollege.ifBlank { "学院未填写" },
                style = nameCardStyle,
                avatarText = ownerName.firstOrNull()?.toString() ?: "我",
            )
            contacts.firstOrNull()?.let { first ->
                ContactCapsules(contacts, first.type, first.value)
            }
            FormTitle("个人信息与自我介绍")
            Text(
                profileText.ifBlank { "你的个人介绍会显示在这里。" },
                color = Ink,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
            FormTitle("可投入时间")
            Text(availableTime.ifBlank { "尚未填写" }, color = Ink, fontSize = 13.sp)
            if (skills.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    skills.forEach { skill ->
                        Text(
                            skill,
                            Modifier.background(PaleGold, RoundedCornerShape(7.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            color = Brown,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamDraftPreview(
    competitionTitle: String,
    teamName: String,
    selfIntro: String,
    deadline: String,
    roles: List<NewTeamRoleDraft>,
    existingMembers: Int,
    commitmentHours: Int?,
    collaborationMode: String?,
    contacts: List<TeamContact>,
    ownerName: String,
    ownerCollege: String,
    nameCardStyle: NameCardStyle,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Paper,
        shape = CardShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    competitionTitle.ifBlank { "赛事或项目" },
                    Modifier.weight(1f),
                    color = Brown,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                StatusPill("预览", true)
            }
            Text(
                teamName.ifBlank { "队伍名称" },
                color = Ink,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
            )
            OwnerNameCard(
                nickname = ownerName.ifBlank { "你的昵称" },
                college = ownerCollege.ifBlank { "学院未填写" },
                style = nameCardStyle,
                avatarText = ownerName.firstOrNull()?.toString() ?: "队",
            )
            Text(selfIntro.ifBlank { "队伍介绍会显示在这里。" }, color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FormTitle("招募岗位")
                Spacer(Modifier.weight(1f))
                Text(
                    "已有 $existingMembers 人 · 预计招 ${roles.sumOf { it.requiredCount }} 人",
                    color = Muted,
                    fontSize = 11.sp,
                )
            }
            roles.forEach { role ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            role.name.ifBlank { "待填写岗位" },
                            Modifier.weight(1f),
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("0/${role.requiredCount}", color = Muted, fontSize = 11.sp)
                    }
                    Box(
                        Modifier.fillMaxWidth().height(6.dp)
                            .background(Edge, RoundedCornerShape(99.dp)),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetaItem(Icons.Rounded.CalendarMonth, deadlineDateLabel(deadline))
                MetaItem(Icons.Rounded.Schedule, commitmentLabel(commitmentHours))
                MetaItem(Icons.Rounded.LocationOn, collaborationMode?.takeIf { it.isNotBlank() } ?: "未定")
            }
            if (contacts.isNotEmpty()) {
                ContactCapsules(contacts, contacts.first().type, contacts.first().value)
            }
        }
    }
}

@Composable
internal fun CompetitionPickerDialog(
    competitions: List<Competition>,
    selectedId: Long?,
    loading: Boolean,
    error: String?,
    hasMore: Boolean,
    retry: () -> Unit,
    loadMore: () -> Unit,
    close: () -> Unit,
    choose: (Competition) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = competitions.filter {
        query.isBlank() ||
            it.title.contains(query.trim(), true) ||
            it.category.contains(query.trim(), true)
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("选择赛事或项目") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SearchField(query, "搜索赛事名称或类别") { query = it }
                when {
                    error != null -> InlineState(error, retry)
                    loading && competitions.isEmpty() -> Loading()
                    matches.isEmpty() -> InlineState("没有匹配的赛事")
                    else -> LazyColumn(
                        Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        items(matches, key = { it.id }) { competition ->
                            ChoiceCard(
                                title = competition.title,
                                subtitle = "${competition.category} · ${competition.deadlineLabel()}",
                                selected = competition.id == selectedId,
                            ) { choose(competition) }
                        }
                        if (hasMore) item {
                            TextButton(onClick = loadMore, enabled = !loading) {
                                Text(if (loading) "正在加载…" else "加载更多赛事")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("取消") } },
    )
}

@Composable
private fun RoleEditor(
    role: NewTeamRoleDraft,
    onChange: (NewTeamRoleDraft) -> Unit,
    remove: (() -> Unit)?,
) {
    Surface(
        color = PaleGold,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    role.name,
                    { onChange(role.copy(name = it.take(30))) },
                    Modifier.weight(1f),
                    label = { Text("岗位名称") },
                    placeholder = { Text("例如：前端、美术") },
                    singleLine = true,
                )
                if (remove != null) {
                    IconButton(onClick = remove) {
                        Icon(Icons.Rounded.Remove, "删除岗位", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            HeadcountStepper(
                label = "该岗位需要",
                value = role.requiredCount,
                min = 1,
                max = 20,
                onChange = { onChange(role.copy(requiredCount = it)) },
            )
        }
    }
}

@Composable
internal fun FormTitle(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Box(
            Modifier.offset(x = -ScreenPadding)
                .width(96.dp + ScreenPadding)
                .height(1.dp)
                .background(Edge)
        )
    }
}

internal fun normalizeAvailableTime(raw: String): String {
    val value = raw.trim()
    return if (value.matches(Regex("^\\d+(\\.\\d+)?$"))) {
        "每周 $value 小时"
    } else {
        value
    }
}

@Composable
private fun HeadcountStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = Ink, fontSize = 13.sp)
        IconButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }, enabled = value > min) {
            Icon(Icons.Rounded.Remove, "减少$label", tint = Ink)
        }
        Text("$value 人", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        IconButton(onClick = { onChange((value + 1).coerceAtMost(max)) }, enabled = value < max) {
            Icon(Icons.Rounded.Add, "增加$label", tint = Ink)
        }
    }
}

@Composable
private fun ChoiceRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        options.forEach { option ->
            Chip(option, selected == option) { onSelect(option) }
        }
    }
}
