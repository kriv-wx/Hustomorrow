package com.hustomorrow.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.AccountState
import com.hustomorrow.app.ui.viewmodel.ClubViewModel
import com.hustomorrow.app.ui.viewmodel.MentorViewModel

private val DirectoryPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 24.dp, bottom = 18.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MentorSearchScreen(
    vm: MentorViewModel,
    account: AccountState,
    toggleFollow: (Long) -> Unit,
    openProfile: () -> Unit,
    open: (Long) -> Unit,
    onFilterVisibilityChange: (Boolean) -> Unit = {},
) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val list by vm.mentors.collectAsStateWithLifecycle()
    val savedScroll by vm.scroll.collectAsStateWithLifecycle()
    val listState = rememberLazyListState(savedScroll.first, savedScroll.second)
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().collect { (index, offset) -> vm.saveScroll(index, offset) }
    }
    var showCollegeFilter by rememberSaveable { mutableStateOf(false) }
    var egg by remember { mutableStateOf(false) }
    ReportFilterVisibility(showCollegeFilter, onFilterVisibilityChange)
    LaunchedEffect(filter.query) {
        if (filter.query.trim() == "尤政") egg = true
    }
    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = list.refreshing,
            onRefresh = vm::refreshList,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = DirectoryPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                ProfileAvatarButton(account, openProfile)
                SearchFilterBar(
                    query = filter.query,
                    placeholder = if (filter.college == null) "先选择学院，再搜索导师" else "输入姓名或研究方向",
                    onQueryChange = { vm.search(query = it) },
                    filterActive = filter.college != null,
                    onFilterClick = { showCollegeFilter = !showCollegeFilter },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (filter.college == null) {
            item { SectionTitle("选择学院") }
            item {
                Text(
                    "选择学院后展示该学院的导师名片。",
                    color = Muted,
                    fontSize = 12.sp,
                )
            }
            itemsIndexed(
                account.options.colleges,
                key = { _, college -> "college-$college" },
            ) { index, college ->
                Box(Modifier.staggeredReveal(index, college)) {
                    CollegeChoiceRow(college) {
                        vm.search(query = "", college = college)
                    }
                }
            }
            item(key = "college-end") { EndOfListHint() }
        } else {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = {
                        vm.search(query = "", college = null)
                    }) {
                        BackUTurnIcon(Modifier.size(18.dp))
                        Text("更换学院", fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(filter.college.orEmpty(), color = Brown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            itemsIndexed(list.items, key = { _, mentor -> mentor.id }) { index, mentor ->
                RowCard(
                    mentor.name, listOfNotNull(mentor.college, mentor.research_direction?.takeIf { it.isNotBlank() }).joinToString("\n"),
                    leading = { MentorAvatar(mentor.name, 50.dp) },
                    onClick = { open(mentor.id) }, minHeight = 106.dp,
                    modifier = Modifier.animateItem()
                        .staggeredReveal(index, mentor.id),
                    bookmark = {
                        BookmarkToggle(
                            checked = mentor.id in account.followedMentorIds,
                            onCheckedChange = { toggleFollow(mentor.id) },
                            iconSize = 20.dp,
                            touchSize = 38.dp,
                            description = if (mentor.id in account.followedMentorIds) {
                                "取消关注 ${mentor.name}"
                            } else {
                                "关注 ${mentor.name}"
                            },
                            enabled = !account.busy,
                        )
                    },
                )
            }
            pageFooter(list, "该学院暂无导师资料", listState, vm::more)
        }
            }
        }
        ScrollToTopButton(
            listState,
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
        FilterDropdownOverlay(
            visible = showCollegeFilter,
            onDismiss = { showCollegeFilter = false },
            topPadding = 82.dp,
            toggleTopPadding = 33.dp,
            toggleEndPadding = 32.dp,
        ) {
            var selectedCollege by remember(filter.college) { mutableStateOf(filter.college) }
            CompactFilterPanel(
                sortOptions = emptyList(),
                selectedSort = "",
                onSort = {},
                sections = listOf(
                    FilterMenuSection(
                        title = "导师学院",
                        options = listOf("" to "全部学院") +
                            account.options.colleges.map { it to it },
                        selected = setOf(selectedCollege.orEmpty()),
                        multiSelect = false,
                        onToggle = { selectedCollege = it.ifBlank { null } },
                        onClear = { selectedCollege = null },
                    ),
                ),
                onReset = { selectedCollege = null },
                onApply = {
                    vm.search(query = filter.query, college = selectedCollege)
                    showCollegeFilter = false
                },
            )
        }
    }
    if (egg) YouZhengEgg { egg = false }
}

@Composable
private fun YouZhengEgg(onDismiss: () -> Unit) {
    val sweep = rememberGoldSweep(millis = 7200)
    val pop = remember { Animatable(0.86f) }
    val gold = Gold
    val brown = Brown
    LaunchedEffect(Unit) { pop.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            Modifier.graphicsLayer {
                val scale = pop.value
                scaleX = scale
                scaleY = scale
                alpha = ((scale - 0.86f) / 0.14f).coerceIn(0f, 1f)
            },
            shape = RoundedCornerShape(22.dp),
            color = Cream,
            shadowElevation = 16.dp,
        ) {
            Column(
                Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension * 0.36f
                        drawCircle(gold.copy(alpha = 0.55f), radius, center, style = Stroke(2.4.dp.toPx()))
                        repeat(3) { index ->
                            val angle = sweep * (PI.toFloat() * 2f) + index * 2.1f
                            drawCircle(
                                if (index == 0) brown else gold,
                                4.2.dp.toPx(),
                                Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius),
                            )
                        }
                    }
                    Box(
                        Modifier.size(68.dp).background(Gold, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("院士", color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("尤政", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "同学，我是机器学院 1981 级的。\n目前是中国工程院院士，\n华中科技大学校长，党委副书记。",
                    Modifier.widthIn(max = 260.dp),
                    color = Muted,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) {
                    Text("知道了", color = Brown, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CollegeChoiceRow(
    college: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.School, null, Modifier.size(21.dp), tint = Brown)
            Spacer(Modifier.width(11.dp))
            Text(college, Modifier.weight(1f), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.ChevronRight, "查看导师", Modifier.size(20.dp), tint = Brown)
        }
    }
}

@Composable
fun MentorAvatar(name: String, size: Dp) {
    Box(Modifier.size(size).background(PaleGold, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.take(1), color = Brown, fontSize = (size.value * 0.37f).sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubsScreen(
    vm: ClubViewModel,
    account: AccountState,
    toggleFollow: (Long) -> Unit,
    openProfile: () -> Unit,
    open: (Club) -> Unit,
    onFilterVisibilityChange: (Boolean) -> Unit = {},
) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val list by vm.clubs.collectAsStateWithLifecycle()
    val savedScroll by vm.scroll.collectAsStateWithLifecycle()
    val categories = account.options.club_categories
    val listState = rememberLazyListState(savedScroll.first, savedScroll.second)
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().collect { (index, offset) -> vm.saveScroll(index, offset) }
    }
    var showClubFilter by rememberSaveable { mutableStateOf(false) }
    ReportFilterVisibility(showClubFilter, onFilterVisibilityChange)
    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = list.refreshing,
            onRefresh = vm::refreshList,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = DirectoryPadding,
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
                    placeholder = "搜索组织名称或研究方向",
                    onQueryChange = { vm.search(it) },
                    filterActive = filter.category != null || filter.college != null,
                    onFilterClick = { showClubFilter = !showClubFilter },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        itemsIndexed(list.items, key = { _, club -> club.id }) { index, club ->
            RowCard(
                club.name, "${club.category} · ${club.college}", { ClubLogo(club, load = vm::loadLogo) }, { open(club) },
                modifier = Modifier.animateItem()
                    .staggeredReveal(index, club.id),
                bookmark = {
                    BookmarkToggle(
                        checked = club.id in account.followedClubIds,
                        onCheckedChange = { toggleFollow(club.id) },
                        iconSize = 20.dp,
                        touchSize = 38.dp,
                        description = if (club.id in account.followedClubIds) {
                            "取消关注 ${club.name}"
                        } else {
                            "关注 ${club.name}"
                        },
                        enabled = !account.busy,
                    )
                },
            )
        }
            pageFooter(list, if (filter.category == null && filter.college == null) "暂无已发布的组织" else "没有符合筛选条件的组织", listState, vm::more)
            }
        }
        ScrollToTopButton(
            listState,
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
        FilterDropdownOverlay(
            visible = showClubFilter,
            onDismiss = { showClubFilter = false },
            topPadding = 82.dp,
            toggleTopPadding = 33.dp,
            toggleEndPadding = 32.dp,
        ) {
            var selectedCategory by remember(filter.category) { mutableStateOf(filter.category) }
            var selectedCollege by remember(filter.college) { mutableStateOf(filter.college) }
            CompactFilterPanel(
                sortOptions = emptyList(),
                selectedSort = "",
                onSort = {},
                sections = listOf(
                    FilterMenuSection(
                        title = "组织类别",
                        options = listOf("" to "全部类别") + categories.map { it to it },
                        selected = setOf(selectedCategory.orEmpty()),
                        multiSelect = false,
                        onToggle = { selectedCategory = it.ifBlank { null } },
                        onClear = { selectedCategory = null },
                    ),
                    FilterMenuSection(
                        title = "所属学院",
                        options = listOf("" to "全部学院") +
                            account.options.club_colleges.map { it to it },
                        selected = setOf(selectedCollege.orEmpty()),
                        multiSelect = false,
                        onToggle = { selectedCollege = it.ifBlank { null } },
                        onClear = { selectedCollege = null },
                    ),
                ),
                onReset = {
                    selectedCategory = null
                    selectedCollege = null
                },
                onApply = {
                    vm.updateFilter(
                        filter.copy(category = selectedCategory, college = selectedCollege)
                    )
                    showClubFilter = false
                },
            )
        }
    }
}

@Composable
fun ClubLogo(club: Club, size: Dp = 45.dp, load: suspend (String?) -> Bitmap?) {
    val bitmap by produceState<ImageBitmap?>(null, club.logo_url) {
        value = null
        value = load(club.logo_url)?.asImageBitmap()
    }
    val image = bitmap
    if (image == null) {
        IconTile(Icons.Rounded.Groups, PaleGold, size)
    } else {
        Image(image, null, Modifier.size(size).clip(RoundedCornerShape(13.dp)), contentScale = ContentScale.Crop)
    }
}

@Composable
fun ProfileScreen(
    account: AccountState,
    editProfile: () -> Unit,
    onBindEmail: () -> Unit,
    showNotificationDot: Boolean,
    openNotifications: () -> Unit,
    showAnnouncementDot: Boolean,
    openAnnouncements: () -> Unit,
    openSettings: () -> Unit,
    logout: () -> Unit,
    nameCardStyle: NameCardStyle,
    openNameCards: () -> Unit,
) {
    val name = account.user?.nickname?.takeIf { it.isNotBlank() }
        ?: account.user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        ?: "Hustomorrow 用户"
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "H"
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Cream),
    ) {
        Box(
            Modifier.fillMaxWidth().background(SoftGold).clipToBounds(),
        ) {
            NameCardBackground(nameCardStyle, Modifier.matchParentSize())
            Row(
                Modifier.fillMaxWidth().statusBarsPadding()
                    .padding(horizontal = ScreenPadding, vertical = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Box(
                    Modifier.size(52.dp),
                ) {
                    UserAvatar(
                        avatarData = account.user?.avatar_data,
                        fallbackText = initial,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(16.dp),
                        fontSize = 22.sp,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(name, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(
                        account.user?.college ?: "尚未设置学院",
                        color = Muted,
                        fontSize = 13.sp,
                    )
                }
                IconButton(onClick = openNameCards) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        "切换名片",
                        Modifier.size(22.dp),
                        tint = Ink,
                    )
                }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(start = ScreenPadding, end = ScreenPadding, top = 4.dp, bottom = 20.dp),
        ) {
            ProfileSectionLabel("账号")
            ProfileMenuRow(
                icon = Icons.Rounded.PersonOutline,
                title = "编辑资料",
                onClick = editProfile,
            )
            ProfileMenuRow(
                icon = Icons.Rounded.Email,
                title = "绑定邮箱",
                onClick = onBindEmail,
            )
            SectionDivider()
            ProfileMenuRow(
                icon = Icons.Rounded.Notifications,
                title = "通知",
                showDot = showNotificationDot,
                onClick = openNotifications,
            )
            ProfileMenuRow(
                icon = Icons.Rounded.Campaign,
                title = "公告",
                showDot = showAnnouncementDot,
                onClick = openAnnouncements,
            )
            SectionDivider()
            ProfileMenuRow(
                icon = Icons.Rounded.Settings,
                title = "设置",
                onClick = openSettings,
            )
            SectionDivider()
            ProfileMenuRow(
                icon = Icons.AutoMirrored.Rounded.Logout,
                title = "退出账号",
                danger = true,
                enabled = !account.busy,
                onClick = { confirmLogout = true },
            )
        }
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("退出当前账号？") },
            text = {
                Text(
                    if (account.user?.email.isNullOrBlank())
                        "再次以游客身份进入时，将继续使用当前设备账号。"
                    else "本机将清除登录状态，订阅和关注仍保存在账号中。"
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; logout() }) {
                    Text("退出", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("取消") } },
        )
    }
}

@Composable
internal fun DotRippleBackground(modifier: Modifier = Modifier) {
    val motion = rememberInfiniteTransition(label = "Profile dot ripples")
    val phase by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "Profile dot ripple phase",
    )
    val dotColor = Brown
    Canvas(modifier) {
        val spacing = 13.dp.toPx()
        val baseRadius = 0.65.dp.toPx()
        val pulseRadius = 1.7.dp.toPx()
        val wavelength = 31.dp.toPx()
        val horizontalDrift = 7.dp.toPx()
        val verticalDrift = 5.dp.toPx()
        val radialDrift = 4.5.dp.toPx()
        val centers = listOf(
            Offset(size.width * 0.18f, size.height * 0.82f),
            Offset(size.width * 0.78f, size.height * 0.18f),
        )
        var row = 0
        var y = spacing / 2f
        while (y < size.height) {
            var x = spacing / 2f + if (row % 2 == 0) 0f else spacing / 2f
            while (x < size.width) {
                val angle = phase * (PI * 2).toFloat()
                var px = x + sin(y / (44.dp.toPx()) + angle) * horizontalDrift +
                    cos((x + y) / (92.dp.toPx()) - angle) * horizontalDrift * 0.45f
                var py = y + cos(x / (58.dp.toPx()) - angle) * verticalDrift +
                    sin((x - y) / (82.dp.toPx()) + angle) * verticalDrift * 0.55f
                val firstDx = px - centers[0].x
                val firstDy = py - centers[0].y
                val secondDx = px - centers[1].x
                val secondDy = py - centers[1].y
                val firstDistance = hypot(firstDx, firstDy).coerceAtLeast(0.001f)
                val secondDistance = hypot(secondDx, secondDy).coerceAtLeast(0.001f)
                val firstWave = sin(firstDistance / wavelength - angle)
                val secondWave = sin(secondDistance / (wavelength * 1.18f) - angle + 1.7f)
                px += (firstDx / firstDistance * firstWave + secondDx / secondDistance * secondWave * 0.7f) * radialDrift
                py += (firstDy / firstDistance * firstWave + secondDy / secondDistance * secondWave * 0.7f) * radialDrift
                val point = Offset(px, py)
                val first = (firstWave + 1f) / 2f
                val second = (secondWave + 1f) / 2f
                val strength = max(first, second * 0.9f)
                val emphasized = strength * strength * strength
                drawCircle(
                    color = dotColor.copy(alpha = 0.08f + emphasized * 0.36f),
                    radius = baseRadius + pulseRadius * emphasized,
                    center = point,
                )
                x += spacing
            }
            row++
            y += spacing
        }
    }
}

@Composable
fun SettingsScreen(
    account: AccountState,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onReminderDays: (Int) -> Unit,
    back: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar("设置", back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(start = ScreenPadding, end = ScreenPadding, top = 4.dp, bottom = 20.dp),
        ) {
            ProfileSectionLabel("外观")
            SettingSwitchRow(
                icon = Icons.Rounded.DarkMode,
                title = "深色模式",
                checked = darkMode,
                onCheckedChange = onDarkModeChange,
            )
            SectionDivider()
            ProfileSectionLabel("订阅后默认提醒时长")
            ReminderLeadPicker(account.reminderLeadDays, onReminderDays)
            SectionDivider()
            ProfileSectionLabel("账号")
            ProfileMenuRow(
                icon = Icons.Rounded.AccountCircle,
                title = "当前账号",
                value = account.user?.email ?: "游客",
                onClick = null,
            )
        }
    }
}

@Composable
private fun ProfileSectionLabel(text: String) {
    Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
        Text(
            text,
            color = Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.offset(x = -ScreenPadding)
                .width(96.dp + ScreenPadding)
                .height(1.dp)
                .background(Edge)
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String? = null,
    showDot: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)?,
) {
    val contentColor = when {
        !enabled -> Muted.copy(alpha = 0.5f)
        danger -> MaterialTheme.colorScheme.error
        else -> Ink
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (danger) contentColor else Brown)
        Text(
            title,
            Modifier.weight(1f),
            color = contentColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        if (value != null) {
            Text(
                value,
                Modifier.widthIn(max = 170.dp),
                color = Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        if (showDot) {
            Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape))
        }
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(19.dp), tint = Muted)
    }
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(7.dp))
    HorizontalDivider(color = Edge)
    Spacer(Modifier.height(2.dp))
}

@Composable
private fun SettingSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = Brown)
        Text(
            title,
            Modifier.weight(1f),
            color = Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnGold,
                checkedTrackColor = Gold,
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = PaleGold,
                uncheckedBorderColor = Edge,
            ),
        )
    }
}

@Composable
fun ProfileEditScreen(
    account: AccountState,
    back: () -> Unit,
    save: (String, String, String?, String?) -> Unit,
) {
    var nickname by rememberSaveable { mutableStateOf(account.user?.nickname.orEmpty()) }
    var studentId by rememberSaveable { mutableStateOf(account.user?.student_id.orEmpty()) }
    var college by rememberSaveable { mutableStateOf(account.user?.college) }
    var avatarData by rememberSaveable { mutableStateOf(account.user?.avatar_data) }
    var choose by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { selected -> avatarDataFromUri(context, selected)?.let { avatarData = it } }
    }
    val profileName = nickname.takeIf { it.isNotBlank() }
        ?: account.user?.email?.substringBefore("@")
        ?: "H"
    Column(Modifier.fillMaxSize()) {
        DetailBar("编辑资料", back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(ScreenPadding).reveal(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UserAvatar(
                    avatarData = avatarData,
                    fallbackText = profileName.firstOrNull()?.uppercaseChar()?.toString() ?: "H",
                    modifier = Modifier.size(96.dp),
                    shape = CircleShape,
                    fontSize = 34.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { avatarPicker.launch("image/*") }) {
                        Text("更换头像")
                    }
                    if (avatarData != null) {
                        TextButton(onClick = { avatarData = null }) {
                            Text("恢复默认")
                        }
                    }
                }
            }
            OutlinedTextField(
                nickname, { if (it.length <= 50) nickname = it }, Modifier.fillMaxWidth(), label = { Text("昵称") }, singleLine = true,
            )
            OutlinedTextField(
                studentId, { if (it.length <= 50) studentId = it }, Modifier.fillMaxWidth(), label = { Text("学号") }, singleLine = true,
            )
            RowCard("学院", college ?: "选择学院", { IconTile(Icons.Rounded.School) }, { choose = true }, 70.dp)
        }
        ActionButton(
            if (account.busy) "正在保存…" else "保存资料",
            { save(nickname, studentId, college, avatarData) },
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp), enabled = !account.busy,
        )
    }
    if (choose) {
        SelectionDialog("选择学院", account.options.colleges, college, null, { choose = false }) {
            college = it
            choose = false
        }
    }
}
