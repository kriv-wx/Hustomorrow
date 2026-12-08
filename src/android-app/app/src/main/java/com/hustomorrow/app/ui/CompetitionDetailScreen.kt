package com.hustomorrow.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.ui.theme.Accent
import com.hustomorrow.app.ui.theme.AccentPale
import com.hustomorrow.app.ui.theme.AccentSoft
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Danger
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Line
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.Paper
import com.hustomorrow.app.ui.theme.Success
import com.hustomorrow.app.ui.theme.WarmBrown

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionDetailScreen(vm: AppViewModel, id: Long, onBack: () -> Unit) {
    var competition by remember { mutableStateOf<Competition?>(null) }
    var reason by remember { mutableStateOf("other") }
    var detail by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(id) {
        competition = vm.getCompetition(id)
    }

    Scaffold(
        containerColor = Cream,
        topBar = {
            TopAppBar(
                title = { Text("赛事详情", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Cream,
                    titleContentColor = Ink,
                    navigationIconContentColor = Ink,
                ),
            )
        },
    ) { padding ->
        val value = competition
        if (value == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                LoadingView(label = "正在获取赛事详情")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Accent, AccentPale)),
                        RoundedCornerShape(27.dp),
                    )
                    .padding(22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill(
                            text = eventTypeLabel(value.event_type),
                            container = Ink.copy(alpha = 0.09f),
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .background(Paper.copy(alpha = 0.55f), RoundedCornerShape(15.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = WarmBrown)
                        }
                    }
                    Text(
                        value.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Ink,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Surface(
                        color = Paper.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (value.deadline_status == "expired") Danger else WarmBrown,
                            )
                            Text(
                                value.deadline?.let {
                                    deadlineLabel(it, value.deadline_status)
                                } ?: "截止时间待确认",
                                modifier = Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (value.deadline_status == "expired") Danger else Ink,
                            )
                        }
                    }
                }
            }

            DetailSectionTitle("赛事摘要")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Paper,
                shape = RoundedCornerShape(21.dp),
                border = BorderStroke(1.dp, Line),
            ) {
                Text(
                    text = value.summary,
                    modifier = Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink,
                )
            }

            if (value.tags.isNotEmpty() || value.target_colleges.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    value.tags.take(3).forEach { tag ->
                        Pill(tag, container = AccentSoft, content = WarmBrown)
                    }
                }
                if (value.target_colleges.isNotEmpty()) {
                    Text(
                        "适用学院：${value.target_colleges.joinToString("、")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }

            if (value.source_url.isNotBlank()) {
                Card(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(value.source_url)))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(19.dp),
                    colors = CardDefaults.cardColors(containerColor = Paper),
                    border = BorderStroke(1.dp, Line),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(AccentPale, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("原", style = MaterialTheme.typography.labelLarge, color = WarmBrown)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 11.dp),
                        ) {
                            Text("官网原文", style = MaterialTheme.typography.titleSmall, color = Ink)
                            Text(
                                "查看官方通知与附件",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = WarmBrown)
                    }
                }
            }

            HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 2.dp))
            DetailSectionTitle("发现信息有误？")
            if (submitted) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = AccentPale,
                    shape = RoundedCornerShape(19.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(17.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(27.dp)
                                .background(Success.copy(alpha = 0.15f), RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = null, tint = Success)
                        }
                        Text(
                            "反馈已收到，我们会尽快核实。",
                            modifier = Modifier.padding(start = 10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink,
                        )
                    }
                }
            } else {
                ReasonDropdown(vm, reason) { reason = it }
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("补充说明（可选）") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(17.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Paper,
                        unfocusedContainerColor = Paper,
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Line,
                    ),
                )
                Button(
                    onClick = {
                        submitting = true
                        vm.submitFeedback(value.id, reason, detail.ifBlank { null }) { ok ->
                            submitting = false
                            submitted = ok
                        }
                    },
                    enabled = !submitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(51.dp),
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Ink,
                    ),
                ) {
                    Text(if (submitting) "正在提交" else "提交纠错", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun DetailSectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = Ink,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReasonDropdown(vm: AppViewModel, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val reasons = vm.options?.feedback_reasons ?: emptyList()
    val label = reasons.firstOrNull { it.code == selected }?.label ?: selected

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            readOnly = true,
            label = { Text("反馈原因") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            shape = RoundedCornerShape(17.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Paper,
                unfocusedContainerColor = Paper,
                focusedBorderColor = Accent,
                unfocusedBorderColor = Line,
            ),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            reasons.forEach { reason ->
                DropdownMenuItem(
                    text = { Text(reason.label) },
                    onClick = {
                        onSelect(reason.code)
                        expanded = false
                    },
                )
            }
        }
    }
}
