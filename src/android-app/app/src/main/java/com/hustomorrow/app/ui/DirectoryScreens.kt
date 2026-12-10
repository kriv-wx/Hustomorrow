package com.hustomorrow.app.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.AccountState
import com.hustomorrow.app.ui.viewmodel.ClubViewModel
import com.hustomorrow.app.ui.viewmodel.MentorViewModel

private val DirectoryPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 24.dp, bottom = 18.dp)

@Composable
fun MentorSearchScreen(
    vm: MentorViewModel,
    account: AccountState,
    toggleFollow: (Long) -> Unit,
    open: (Long) -> Unit,
) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val list by vm.mentors.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var choose by rememberSaveable { mutableStateOf(false) }
    var egg by remember { mutableStateOf(false) }
    LaunchedEffect(filter.query) {
        if (filter.query.trim() == "尤政") egg = true
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = DirectoryPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item {
            SearchFilterBar(
                query = filter.query,
                placeholder = "输入姓名或研究方向",
                onQueryChange = { vm.search(query = it) },
                filterActive = filter.college != null,
                onFilterClick = { choose = true },
            )
        }
        items(list.items, key = { it.id }) { mentor ->
            RowCard(
                mentor.name, listOfNotNull(mentor.college, mentor.research_direction?.takeIf { it.isNotBlank() }).joinToString("\n"),
                leading = { MentorAvatar(mentor.name, 50.dp) },
                onClick = { open(mentor.id) }, minHeight = 106.dp,
                modifier = Modifier.animateItem(),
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
            pageFooter(list, "没有符合条件的导师", listState, vm::more)
        }
        ScrollToTopButton(
            listState,
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (choose) {
        SelectionDialog("按学院筛选导师", account.options.colleges, filter.college, "全部学院", { choose = false }) {
            vm.search(college = it)
            choose = false
        }
    }
    if (egg) YouZhengEgg { egg = false }
}

@Composable
private fun YouZhengEgg(onDismiss: () -> Unit) {
    val sweep = rememberGoldSweep(millis = 7200)
    val pop = remember { Animatable(0.86f) }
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
                        drawCircle(Gold.copy(alpha = 0.55f), radius, center, style = Stroke(2.4.dp.toPx()))
                        repeat(3) { index ->
                            val angle = sweep * (PI.toFloat() * 2f) + index * 2.1f
                            drawCircle(
                                if (index == 0) Brown else Gold,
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
fun MentorAvatar(name: String, size: Dp) {
    Box(Modifier.size(size).background(PaleGold, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.take(1), color = Brown, fontSize = (size.value * 0.37f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ClubsScreen(
    vm: ClubViewModel,
    account: AccountState,
    toggleFollow: (Long) -> Unit,
    open: (Club) -> Unit,
) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val list by vm.clubs.collectAsStateWithLifecycle()
    val categories = account.options.club_categories
    val listState = rememberLazyListState()
    var choose by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = DirectoryPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item {
            SearchFilterBar(
                query = filter.query,
                placeholder = "搜索团队名称或研究方向",
                onQueryChange = { vm.search(it) },
                filterActive = filter.category != null,
                onFilterClick = { choose = true },
            )
        }
        items(list.items, key = { it.id }) { club ->
            RowCard(
                club.name, "${club.category} · ${club.college}", { ClubLogo(club, load = vm::loadLogo) }, { open(club) },
                modifier = Modifier.animateItem(),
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
            pageFooter(list, if (filter.category == null) "暂无已发布的团队或社团" else "该类别暂无已发布的团队或社团", listState, vm::more)
        }
        ScrollToTopButton(
            listState,
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (choose) {
        SelectionDialog("按类别筛选团队", categories, filter.category, "全部类别", { choose = false }) {
            vm.filterCategory(it)
            choose = false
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
    manageSubscriptions: () -> Unit,
    logout: () -> Unit,
    onReminderDays: (Int) -> Unit,
) {
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(DirectoryPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header("我的", "管理个人资料与赛事订阅。")
        Panel(Modifier.reveal(), color = SoftGold) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Badge("游客账号", WelcomeCream)
                account.user?.nickname?.takeIf { it.isNotBlank() }?.let { SectionTitle(it) }
                Title(account.user?.college ?: "尚未设置学院", 23)
                Caption("当前设备保存你的学院与赛事订阅")
            }
        }
        Panel(Modifier.reveal(), color = PaleGold) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("提醒报名")
                Caption("订阅的赛事按这个提前量响。没有确定截止时间的，不排闹钟。单场可以在详情里改。")
                ReminderLeadPicker(account.reminderLeadDays, onReminderDays)
            }
        }
        Spacer(Modifier.height(2.dp))
        SectionTitle("偏好设置")
        RowCard("编辑个人资料", "昵称、学号与学院", { IconTile(Icons.Rounded.PersonOutline) }, editProfile)
        RowCard("管理赛事订阅", "已订阅 ${account.subscriptions.size} 项", { IconTile(Icons.Rounded.BookmarkBorder) }, manageSubscriptions)
        Spacer(Modifier.height(10.dp))
        ActionButton("退出当前会话", { confirmLogout = true }, Modifier.fillMaxWidth(), primary = false, enabled = !account.busy)
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false }, title = { Text("退出当前会话？") },
            text = { Text("再次以游客身份进入时，将继续使用当前设备账号。") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; logout() }) { Text("退出") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("取消") } },
        )
    }
}

@Composable
fun ProfileEditScreen(account: AccountState, back: () -> Unit, save: (String, String, String?) -> Unit) {
    var nickname by rememberSaveable { mutableStateOf(account.user?.nickname.orEmpty()) }
    var studentId by rememberSaveable { mutableStateOf(account.user?.student_id.orEmpty()) }
    var college by rememberSaveable { mutableStateOf(account.user?.college) }
    var choose by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        DetailBar("编辑个人资料", back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(ScreenPadding).reveal(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                nickname, { if (it.length <= 50) nickname = it }, Modifier.fillMaxWidth(), label = { Text("昵称") }, singleLine = true,
            )
            OutlinedTextField(
                studentId, { if (it.length <= 50) studentId = it }, Modifier.fillMaxWidth(), label = { Text("学号") }, singleLine = true,
            )
            RowCard("学院", college ?: "选择学院", { IconTile(Icons.Rounded.School) }, { choose = true }, 70.dp)
        }
        ActionButton(
            if (account.busy) "正在保存…" else "保存资料", { save(nickname, studentId, college) },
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
