package com.hustomorrow.app.ui

import android.graphics.Bitmap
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = DirectoryPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item { SearchField(filter.query, "输入姓名或研究方向") { vm.search(query = it) } }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("全部学院", filter.college == null) { vm.search(college = null) }
                account.user?.college?.takeIf { it != filter.college }?.let { college ->
                    Chip("我的学院", false) { vm.search(college = college) }
                }
                Chip(filter.college ?: "选择学院", filter.college != null) { choose = true }
            }
        }
        item { SectionTitle("搜索结果") }
        items(list.items, key = { it.id }) { mentor ->
            RowCard(
                mentor.name, listOfNotNull(mentor.college, mentor.research_direction?.takeIf { it.isNotBlank() }).joinToString("\n"),
                leading = { MentorAvatar(mentor.name, 50.dp) },
                onClick = { open(mentor.id) }, minHeight = 106.dp,
                modifier = Modifier.animateItem(),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BookmarkToggle(
                            checked = mentor.id in account.followedMentorIds,
                            onCheckedChange = { toggleFollow(mentor.id) },
                            iconSize = 21.dp,
                            description = if (mentor.id in account.followedMentorIds) {
                                "取消关注 ${mentor.name}"
                            } else {
                                "关注 ${mentor.name}"
                            },
                            enabled = !account.busy,
                        )
                        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = Brown)
                    }
                },
            )
        }
            pageFooter(list, "没有符合条件的导师", vm::more)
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
    val selectedCategory by vm.category.collectAsStateWithLifecycle()
    val list by vm.clubs.collectAsStateWithLifecycle()
    val categories = account.options.club_categories
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = DirectoryPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item { Header("创新团队与社团", "按类别浏览已发布的团队与社团。") }
        item {
            Panel(Modifier.reveal(), color = SoftGold) {
                Box {
                    Canvas(Modifier.align(Alignment.CenterEnd).size(144.dp, 142.dp)) {
                        val center = Offset(size.width * 0.58f, size.height * 0.43f)
                        repeat(4) { index ->
                            drawCircle(Brown.copy(alpha = 0.18f), (34 + index * 10).dp.toPx(), center, style = Stroke(1.dp.toPx()))
                        }
                    }
                    Box(Modifier.align(Alignment.CenterEnd).padding(end = 28.dp)) {
                        IconTile(Icons.Rounded.Groups, Gold, 66.dp)
                    }
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Badge("从兴趣出发", WelcomeCream)
                        Title("认识校园里的\n同好与团队", 24)
                    }
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("全部", selectedCategory == null) { vm.filter(null) }
                categories.forEach { category ->
                    Chip(category, selectedCategory == category) { vm.filter(category) }
                }
            }
        }
        item { SectionTitle("浏览社团") }
        items(list.items, key = { it.id }) { club ->
            RowCard(
                club.name, "${club.category} · ${club.college}", { ClubLogo(club, load = vm::loadLogo) }, { open(club) },
                modifier = Modifier.animateItem(),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BookmarkToggle(
                            checked = club.id in account.followedClubIds,
                            onCheckedChange = { toggleFollow(club.id) },
                            iconSize = 21.dp,
                            description = if (club.id in account.followedClubIds) {
                                "取消关注 ${club.name}"
                            } else {
                                "关注 ${club.name}"
                            },
                            enabled = !account.busy,
                        )
                        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = Brown)
                    }
                },
            )
        }
            pageFooter(list, if (selectedCategory == null) "暂无已发布的社团" else "该类别暂无已发布的社团", vm::more)
        }
        ScrollToTopButton(
            listState,
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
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
fun ProfileScreen(account: AccountState, editProfile: () -> Unit, manageSubscriptions: () -> Unit, logout: () -> Unit) {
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
