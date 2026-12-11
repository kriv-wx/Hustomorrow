package com.hustomorrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.data.TeamContact
import com.hustomorrow.app.data.TeamCreateRequest
import com.hustomorrow.app.data.TeamInfo
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.CompetitionViewModel
import com.hustomorrow.app.ui.viewmodel.TeamBoardViewModel

@Composable
fun TeamCreateScreen(
    vm: TeamBoardViewModel,
    competitions: CompetitionViewModel,
    back: () -> Unit,
    onSaved: (TeamInfo) -> Unit,
    onPublishRecruitment: (Long) -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val library by competitions.competitionLibrary.collectAsStateWithLifecycle()
    var competitionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var competitionTitle by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var declaration by rememberSaveable { mutableStateOf("") }
    val contacts = remember {
        mutableStateListOf(TeamContact("qq", ""))
    }
    var chooseCompetition by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val available = library.items.filter { it.event_type == "competition" }

    LaunchedEffect(Unit) { competitions.ensureCompetitionLibrary() }

    fun create(publishRecruitment: Boolean) {
        error = when {
            competitionId == null || competitionTitle.isBlank() -> "请选择赛事"
            name.trim().length < 2 -> "队伍名称至少填写 2 个字"
            declaration.trim().length < 2 -> "请填写队伍宣言"
            contacts.isEmpty() -> "请填写队群信息"
            contacts.any { it.value.isBlank() } -> "请填写完整的队群联系方式"
            else -> null
        }
        if (error != null) return
        vm.createTeam(
            TeamCreateRequest(
                competition_id = competitionId ?: return,
                name = name.trim(),
                declaration = declaration.trim(),
                contacts = contacts.map { it.copy(value = it.value.trim()) },
            ),
        ) { team ->
            if (publishRecruitment) onPublishRecruitment(team.id) else onSaved(team)
        }
    }

    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar("创建队伍", back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(top = 8.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RowCard(
                title = "参赛赛事",
                subtitle = competitionTitle.ifBlank { "从赛事库选择" },
                leading = { IconTile(Icons.Rounded.School) },
                onClick = { chooseCompetition = true },
                minHeight = 70.dp,
            )
            OutlinedTextField(
                name,
                { name = it.take(50) },
                Modifier.fillMaxWidth(),
                label = { Text("队伍名称") },
                singleLine = true,
            )
            OutlinedTextField(
                declaration,
                { declaration = it.take(1000) },
                Modifier.fillMaxWidth(),
                label = { Text("队伍宣言") },
                placeholder = { Text("介绍团队定位、目标和期待的合作方式") },
                minLines = 5,
                maxLines = 9,
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FormTitle("队群")
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        if (contacts.size < 8) contacts.add(TeamContact("qq", ""))
                    },
                    enabled = contacts.size < 8,
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                    Text("添加联系方式")
                }
            }
            contacts.forEachIndexed { index, contact ->
                Surface(color = PaleGold, shape = RoundedCornerShape(13.dp)) {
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
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            ActionButton(
                "保存队伍",
                { create(false) },
                Modifier.weight(1f),
                primary = false,
                enabled = !board.teamActionBusy,
            )
            ActionButton(
                "发布招募",
                { create(true) },
                Modifier.weight(1.25f),
                enabled = !board.teamActionBusy,
                arrow = true,
            )
        }
    }

    if (chooseCompetition) {
        CompetitionPickerDialog(
            competitions = available,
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
