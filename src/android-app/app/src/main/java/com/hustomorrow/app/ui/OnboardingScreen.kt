package com.hustomorrow.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** 引导页：①选学院 → ②勾选订阅赛事 → 提交。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(vm: AppViewModel) {
    var step by remember { mutableIntStateOf(1) }
    val colleges = vm.options?.colleges ?: emptyList()
    val competitions = vm.allCompetitions

    LaunchedEffect(Unit) {
        vm.loadOptions()
        vm.loadAll()
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("欢迎使用 Hustomorrow") }) },
    ) { padding ->
        when (step) {
            1 -> Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("第 1 步：选择你的学院", style = MaterialTheme.typography.titleLarge)
                LazyColumn(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(colleges) { college ->
                        FilterChip(
                            selected = vm.selectedCollege == college,
                            onClick = { vm.selectCollege(college) },
                            label = { Text(college) },
                        )
                    }
                }
                Button(
                    onClick = { step = 2 },
                    enabled = vm.selectedCollege != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("下一步") }
            }

            2 -> LazyColumn(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text("第 2 步：勾选你关注的赛事", style = MaterialTheme.typography.titleLarge)
                }
                items(competitions) { c ->
                    Card(
                        onClick = { vm.toggleCompetition(c.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(c.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    deadlineLabel(c.deadline, c.deadline_status),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Text(
                                if (c.id in vm.selectedIds) "已订阅 ✓" else "＋ 订阅",
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(onClick = { step = 1 }, modifier = Modifier.weight(1f)) { Text("上一步") }
                        Button(
                            onClick = { vm.submitOnboarding() },
                            enabled = vm.selectedIds.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) { Text("完成") }
                    }
                }
            }
        }
    }
}
