package com.hustomorrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.TeamBoardViewModel

@Composable
fun ExperienceEditorScreen(
    vm: TeamBoardViewModel,
    postId: Long?,
    back: () -> Unit,
    onSaved: () -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    val existing = board.myExperiences.firstOrNull { it.id == postId }
    var title by rememberSaveable(postId) { mutableStateOf(existing?.title.orEmpty()) }
    var content by rememberSaveable(postId) { mutableStateOf(existing?.content.orEmpty()) }
    val tags = remember(postId) {
        mutableStateListOf<String>().apply { addAll(existing?.tags.orEmpty()) }
    }
    var customTag by rememberSaveable(postId) { mutableStateOf("") }
    var error by rememberSaveable(postId) { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.ensureMineLoaded() }
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar(if (postId == null) "写经验分享" else "编辑经验分享", back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(top = 8.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("提交后会先进入管理端审核，审核结果会通过通知发送。", color = Muted, fontSize = 12.sp)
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
                minLines = 10,
                maxLines = 20,
                supportingText = { Text("${content.length} / 5000") },
            )
            Text("标签", color = Ink, fontSize = 14.sp)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                listOf("杂谈", "创新创业", "电子", "设计", "医学", "学科竞赛").forEach { tag ->
                    Chip(tag, tag in tags) {
                        if (tag in tags) tags.remove(tag)
                        else if (tags.size < 8) tags.add(tag)
                    }
                }
            }
            OutlinedTextField(
                customTag,
                { customTag = it.take(20) },
                Modifier.fillMaxWidth(),
                label = { Text("自定义标签") },
                singleLine = true,
                trailingIcon = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            val value = customTag.trim()
                            if (value.isNotBlank() && value !in tags && tags.size < 8) tags.add(value)
                            customTag = ""
                        },
                        enabled = customTag.isNotBlank() && tags.size < 8,
                    ) { Text("添加") }
                },
            )
            error?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            ActionButton(
                "存草稿",
                {
                    error = validate(title, content)
                    if (error == null) vm.saveExperience(postId, title, content, tags.toList(), true) { onSaved() }
                },
                Modifier.weight(1f),
                primary = false,
                enabled = !board.experienceActionBusy,
            )
            ActionButton(
                if (existing?.status == "pending") "重新提交" else "提交审核",
                {
                    error = validate(title, content)
                    if (error == null) vm.saveExperience(postId, title, content, tags.toList(), false) { onSaved() }
                },
                Modifier.weight(1.4f),
                enabled = !board.experienceActionBusy,
            )
        }
    }
}

@Composable
fun ExperienceDetailScreen(
    vm: TeamBoardViewModel,
    postId: Long,
    back: () -> Unit,
    edit: () -> Unit,
) {
    val board by vm.state.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable(postId) { mutableStateOf(false) }
    LaunchedEffect(postId) {
        vm.refreshMine()
        vm.ensureExperiencesLoaded()
    }
    val post = (board.myExperiences + board.experiences)
        .distinctBy { it.id }
        .firstOrNull { it.id == postId }

    Column(Modifier.fillMaxSize().background(Cream)) {
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(SoftGold, Cream))
                )
                .statusBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            DetailBar("经验分享", back)
            post?.let {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = ScreenPadding),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        it.title,
                        Modifier.weight(1f),
                        color = Ink,
                        fontSize = 26.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    ExperienceStatusPill(it.status)
                }
            }
        }
        when {
            post == null && (board.mineLoading || board.experiencesLoading) -> {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Loading()
                }
            }
            post == null -> InlineState("经验不存在或已被删除")
            else -> {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = ScreenPadding).padding(top = 8.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        UserAvatar(
                            avatarData = post.author.avatar_data,
                            fallbackText = post.author.nickname?.firstOrNull()?.toString() ?: "同",
                            modifier = Modifier.size(38.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                post.author.nickname ?: "同学",
                                color = Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                post.author.college ?: "学院未填写",
                                color = Muted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    if (post.tags.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            post.tags.forEach { tag ->
                                Text(
                                    tag,
                                    Modifier.background(PaleGold, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    color = Brown,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = Edge)
                    Text(
                        post.content,
                        color = Ink,
                        fontSize = 15.sp,
                        lineHeight = 25.sp,
                    )
                    if (post.is_owner) {
                        post.review_note?.takeIf { it.isNotBlank() }?.let { note ->
                            ReviewResultCard(
                                status = post.status,
                                note = note,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (post.status == "published") {
                            HeartLikeButton(
                                liked = post.liked,
                                count = post.like_count,
                                enabled = board.experienceLikeBusyId != post.id,
                                onToggle = { vm.toggleExperienceLike(post.id) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (post.is_owner) {
                            TextButton(onClick = edit) {
                                Icon(Icons.Rounded.Edit, null, Modifier.size(17.dp))
                                Text("编辑")
                            }
                            TextButton(onClick = { confirmDelete = true }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    null,
                                    Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Text("删除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmDelete && post != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除经验分享？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        vm.deleteExperience(post.id) { back() }
                    },
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun ReviewResultCard(status: String, note: String) {
    val approved = status == "published"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (approved) androidx.compose.ui.graphics.Color(0xFFE4F4E9)
        else androidx.compose.ui.graphics.Color(0xFFFBE8E4),
        shape = RoundedCornerShape(15.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                if (approved) "审核已通过" else "审核未通过",
                color = if (approved) androidx.compose.ui.graphics.Color(0xFF267A45)
                else androidx.compose.ui.graphics.Color(0xFFB13D32),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(note, color = Ink, fontSize = 12.sp, lineHeight = 19.sp)
        }
    }
}

private fun validate(title: String, content: String): String? = when {
    title.trim().length < 2 -> "标题至少填写 2 个字"
    content.trim().length < 10 -> "正文至少填写 10 个字"
    else -> null
}
