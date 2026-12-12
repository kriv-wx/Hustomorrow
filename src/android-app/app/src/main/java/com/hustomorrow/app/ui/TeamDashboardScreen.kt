package com.hustomorrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.data.TeamContact
import com.hustomorrow.app.data.TeamMember
import com.hustomorrow.app.data.TeamUpdateRequest
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.TeamBoardViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDashboardScreen(
    vm: TeamBoardViewModel,
    teamId: Long,
    back: () -> Unit,
    createRecruitment: (Long) -> Unit,
    openRecruitment: (Long) -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    var editingDeclaration by rememberSaveable(teamId) { mutableStateOf(false) }
    var editingGroup by rememberSaveable(teamId) { mutableStateOf(false) }
    var showManageMenu by rememberSaveable(teamId) { mutableStateOf(false) }
    var showMemberManagement by rememberSaveable(teamId) { mutableStateOf(false) }
    var confirmDissolve by rememberSaveable(teamId) { mutableStateOf(false) }
    var confirmLeave by rememberSaveable(teamId) { mutableStateOf(false) }
    var chooseEndDate by rememberSaveable(teamId) { mutableStateOf(false) }
    var memberToRemove by remember(teamId) { mutableStateOf<TeamMember?>(null) }
    LaunchedEffect(teamId) { vm.loadTeamDashboard(teamId) }
    val team = board.teamDashboard?.takeIf { it.id == teamId }
        ?: board.teams.firstOrNull { it.id == teamId }

    Column(Modifier.fillMaxSize().background(Cream)) {
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(SoftGold, Cream))
                )
                .statusBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            DetailBar("队伍看板", back)
            team?.let {
                Text(
                    it.competition_title,
                    Modifier.padding(horizontal = ScreenPadding),
                    color = Brown,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        when {
            team == null && board.teamDashboardLoading -> {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Loading()
                }
            }
            team == null && board.teamDashboardError != null -> {
                InlineState(board.teamDashboardError!!) { vm.loadTeamDashboard(teamId) }
            }
            team == null -> InlineState("队伍不存在或已被删除")
            else -> {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = ScreenPadding).padding(top = 6.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            team.name,
                            Modifier.weight(1f),
                            color = Ink,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (team.is_owner) {
                            OutlinedButton(onClick = { showManageMenu = true }) {
                                Text("管理")
                            }
                        }
                    }
                    val myRole = team.my_role_name
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = PaleGold,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    null,
                                    Modifier.size(15.dp),
                                    tint = Brown,
                                )
                                Text(
                                    competitionCountdown(team.competition_deadline),
                                    color = Brown,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (!myRole.isNullOrBlank()) {
                            Text(
                                "我的岗位 · $myRole",
                                Modifier.weight(1f, fill = false)
                                    .background(
                                        if (team.is_owner) Gold else PaleGold,
                                        RoundedCornerShape(9.dp),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                color = if (team.is_owner) OnGold else Brown,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                    DashboardTextSection("队伍宣言") {
                        Text(
                            team.declaration.ifBlank { "队长还没有填写队伍宣言" },
                            color = Ink,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                        )
                    }
                    DashboardTextSection("队群") {
                        if (team.contacts.isEmpty()) {
                            Text("队长暂未填写队群信息", color = Muted, fontSize = 12.sp)
                        } else {
                            ContactCapsules(
                                values = team.contacts,
                                fallbackType = "qq",
                                fallbackValue = "",
                            )
                        }
                    }
                    if (team.is_owner) {
                        DashboardTextSection("赛后解散提醒") {
                            Text(
                                team.competition_end_date?.let { "比赛结束日期 $it，次日 09:00 提醒" }
                                    ?: "设置比赛结束日期后，次日上午提醒队长。",
                                color = Muted,
                                fontSize = 12.sp,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { chooseEndDate = true },
                                    enabled = !board.teamActionBusy,
                                    modifier = Modifier.heightIn(min = 34.dp),
                                    shape = RoundedCornerShape(9.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        Brown.copy(alpha = 0.55f),
                                    ),
                                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        if (team.competition_end_date == null) "设置结束日期" else "修改日期",
                                        color = Brown,
                                        fontSize = 11.sp,
                                    )
                                }
                                if (team.competition_end_date != null) {
                                    TextButton(
                                        onClick = {
                                            vm.updateTeamWorkspace(
                                                team.id,
                                                TeamUpdateRequest(clear_competition_end_date = true),
                                            )
                                        },
                                        enabled = !board.teamActionBusy,
                                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp),
                                    ) {
                                        Text("关闭提醒", color = Muted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("队伍成员")
                        Spacer(Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Groups, null, Modifier.size(16.dp), tint = Muted)
                            Text(
                                "${team.members.size} 人",
                                color = Muted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    team.members.ifEmpty {
                        listOf(
                            TeamMember(
                                id = team.owner.id,
                                nickname = team.owner.nickname,
                                college = team.owner.college,
                                student_id = team.owner.student_id,
                                avatar_data = team.owner.avatar_data,
                                name_card_style = team.owner.name_card_style,
                                role_name = "队长",
                                is_leader = true,
                            )
                        )
                    }.forEach { member ->
                        TeamMemberRow(
                            member = member,
                            isLeader = member.id == team.owner.id,
                            canRemove = false,
                            removeBusy = board.teamActionBusy,
                            onRemove = null,
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    val recruitmentId = team.recruitment_id
                    if (recruitmentId != null) {
                        ActionButton(
                            "查看招募详情",
                            { openRecruitment(recruitmentId) },
                            Modifier.weight(1f),
                            arrow = true,
                        )
                    } else if (team.is_owner) {
                        ActionButton(
                            "发布招募",
                            { createRecruitment(team.id) },
                            Modifier.weight(1f),
                            arrow = true,
                        )
                    }
                    if (team.is_owner) {
                        OutlinedButton(
                            onClick = { confirmDissolve = true },
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Text(
                                "解散队伍",
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { confirmLeave = true },
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Text("退出队伍", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (team != null && showManageMenu) {
        AlertDialog(
            onDismissRequest = { showManageMenu = false },
            title = { Text("管理队伍") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(
                        "编辑队伍宣言",
                        {
                            showManageMenu = false
                            editingDeclaration = true
                        },
                        Modifier.fillMaxWidth(),
                        arrow = true,
                    )
                    ActionButton(
                        "管理队群",
                        {
                            showManageMenu = false
                            editingGroup = true
                        },
                        Modifier.fillMaxWidth(),
                        primary = false,
                        arrow = true,
                    )
                    ActionButton(
                        "管理队员",
                        {
                            showManageMenu = false
                            showMemberManagement = true
                        },
                        Modifier.fillMaxWidth(),
                        primary = false,
                        arrow = true,
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showManageMenu = false }) { Text("关闭") }
            },
        )
    }

    if (team != null && showMemberManagement) {
        val removable = team.members.filterNot { it.id == team.owner.id }
        AlertDialog(
            onDismissRequest = { showMemberManagement = false },
            title = { Text("管理队员") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (removable.isEmpty()) {
                        Text("队伍里暂时没有其他成员", color = Muted, fontSize = 12.sp)
                    } else {
                        removable.forEach { member ->
                            TeamMemberRow(
                                member = member,
                                isLeader = false,
                                canRemove = true,
                                removeBusy = board.teamActionBusy,
                                onRemove = {
                                    showMemberManagement = false
                                    memberToRemove = member
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMemberManagement = false }) { Text("关闭") }
            },
        )
    }

    if (team != null && editingDeclaration) {
        var draft by remember(team.id) { mutableStateOf(team.declaration) }
        var error by remember(team.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editingDeclaration = false },
            title = { Text("编辑队伍宣言") },
            text = {
                OutlinedTextField(
                    draft,
                    { draft = it.take(1000) },
                    Modifier.fillMaxWidth(),
                    minLines = 5,
                    label = { Text("队伍宣言") },
                    supportingText = error?.let { message -> { Text(message) } },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        error = if (draft.trim().length < 2) "队伍宣言至少填写 2 个字" else null
                        if (error == null) {
                            vm.updateTeamWorkspace(
                                team.id,
                                TeamUpdateRequest(declaration = draft.trim()),
                            )
                            editingDeclaration = false
                        }
                    },
                    enabled = !board.teamActionBusy,
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingDeclaration = false }) { Text("取消") }
            },
        )
    }

    if (team != null && editingGroup) {
        val contacts = remember(team.id, editingGroup) {
            mutableStateListOf<TeamContact>().apply {
                addAll(team.contacts)
            }
        }
        var error by remember(team.id, editingGroup) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editingGroup = false },
            title = { Text("管理队群") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text("填写队伍群号、账号或其他联系入口。", color = Muted, fontSize = 12.sp)
                    contacts.forEachIndexed { index, contact ->
                        Surface(color = PaleGold, shape = RoundedCornerShape(12.dp)) {
                            Column(
                                Modifier.fillMaxWidth().padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf("qq" to "QQ", "wechat" to "微信", "other" to "其他")
                                            .forEach { (type, label) ->
                                                Chip(label, contact.type == type) {
                                                    contacts[index] = contact.copy(type = type)
                                                }
                                            }
                                    }
                                    if (contacts.size > 1) {
                                        IconButton(onClick = { contacts.removeAt(index) }) {
                                            Icon(
                                                Icons.Rounded.Remove,
                                                "删除队群联系方式",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    contact.value,
                                    { contacts[index] = contact.copy(value = it.take(100)) },
                                    Modifier.fillMaxWidth(),
                                    label = { Text("群号或账号") },
                                    singleLine = true,
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            if (contacts.size < 8) contacts.add(TeamContact("qq", ""))
                        },
                        enabled = contacts.size < 8,
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                        Text("添加队群联系")
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        error = when {
                            contacts.isEmpty() -> "至少填写一种队群联系"
                            contacts.any { it.value.isBlank() } -> "请填写完整的队群联系方式"
                            else -> null
                        }
                        if (error == null) {
                            vm.updateTeamWorkspace(
                                team.id,
                                TeamUpdateRequest(
                                    contacts = contacts.map { it.copy(value = it.value.trim()) },
                                ),
                            )
                            editingGroup = false
                        }
                    },
                    enabled = !board.teamActionBusy,
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingGroup = false }) { Text("取消") }
            },
        )
    }

    if (team != null && memberToRemove != null) {
        val member = memberToRemove!!
        AlertDialog(
            onDismissRequest = { memberToRemove = null },
            title = { Text("移出 ${member.nickname ?: "该队员"}？") },
            text = {
                Text("移出后，其岗位名额会释放；如果队伍原本已满员，会恢复为招募中。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.removeWorkspaceMember(team.id, member.id)
                        memberToRemove = null
                    },
                    enabled = !board.teamActionBusy,
                ) {
                    Text("移出队伍", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToRemove = null }) { Text("取消") }
            },
        )
    }

    if (chooseEndDate && team?.is_owner == true) {
        val initial = team.competition_end_date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { chooseEndDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate().toString()
                        vm.updateTeamWorkspace(team.id, TeamUpdateRequest(competition_end_date = date))
                    }
                    chooseEndDate = false
                }, enabled = picker.selectedDateMillis != null) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { chooseEndDate = false }) { Text("取消") } },
        ) { DatePicker(state = picker) }
    }
    if (team != null && confirmDissolve) {
        AlertDialog(
            onDismissRequest = { confirmDissolve = false },
            title = { Text("解散“${team.name}”？") },
            text = { Text("解散后队伍、成员关系以及绑定的招募都会永久删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDissolve = false
                        vm.dissolveTeam(team.id) { back() }
                    },
                    enabled = !board.teamActionBusy,
                ) {
                    Text("确认解散", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDissolve = false }) { Text("取消") }
            },
        )
    }

    if (team != null && confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("退出“${team.name}”？") },
            text = { Text("退出后你的岗位名额会释放，需要时可重新申请加入。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        vm.leaveTeam(team.id) { back() }
                    },
                    enabled = !board.teamActionBusy,
                ) {
                    Text("确认退出", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DashboardTextSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FormTitle(title)
        content()
    }
}
