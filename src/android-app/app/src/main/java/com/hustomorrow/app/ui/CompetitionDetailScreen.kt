package com.hustomorrow.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.data.Competition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionDetailScreen(vm: AppViewModel, id: Long, onBack: () -> Unit) {
    var competition by remember { mutableStateOf<Competition?>(null) }
    var reason by remember { mutableStateOf("other") }
    var detail by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(id) {
        competition = vm.getCompetition(id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("赛事详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        val c = competition
        if (c == null) {
            LoadingView()
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(c.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "【${c.category}】 ${deadlineLabel(c.deadline, c.deadline_status)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (c.tags.isNotEmpty()) {
                    Text(c.tags.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline)
                }
                Text(c.summary, style = MaterialTheme.typography.bodyLarge)

                if (c.source_url.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.source_url)))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("打开官网原文") }
                }

                if (!submitted) {
                    Text("发现信息有误？提交纠错", style = MaterialTheme.typography.titleMedium)
                    ReasonDropdown(vm, reason) { reason = it }
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { detail = it },
                        label = { Text("补充说明（可选）") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            vm.submitFeedback(c.id, reason, detail.ifBlank { null }) { ok ->
                                submitted = ok
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("提交纠错") }
                } else {
                    Card(Modifier.fillMaxWidth()) {
                        Text("已收到你的反馈，我们会尽快核实 ✅", Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReasonDropdown(vm: AppViewModel, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val reasons = vm.options?.feedback_reasons ?: emptyList()
    val label = reasons.firstOrNull { it.code == selected }?.label ?: selected

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            readOnly = true,
            label = { Text("反馈原因") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            reasons.forEach { r ->
                DropdownMenuItem(text = { Text(r.label) }, onClick = {
                    onSelect(r.code)
                    expanded = false
                })
            }
        }
    }
}
