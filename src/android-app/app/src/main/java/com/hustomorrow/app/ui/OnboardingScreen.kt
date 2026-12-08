package com.hustomorrow.app.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.ui.theme.Accent
import com.hustomorrow.app.ui.theme.AccentSoft
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Line
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.Paper
import com.hustomorrow.app.ui.theme.WarmBrown

/** 首次设置：选择学院 → 勾选关注赛事。 */
@Composable
fun OnboardingScreen(vm: AppViewModel) {
    var step by remember { mutableIntStateOf(1) }
    val colleges = vm.options?.colleges ?: emptyList()
    val competitions = vm.allCompetitions

    LaunchedEffect(Unit) {
        if (vm.options == null) vm.loadOptions()
        if (competitions.isEmpty()) vm.loadAll()
    }

    Scaffold(containerColor = Cream) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 22.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step == 2) {
                    IconButton(onClick = { step = 1 }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = Ink,
                        )
                    }
                } else {
                    BrandMark(size = 30.dp, showWordmark = false)
                }
                Text(
                    text = "首次设置",
                    modifier = Modifier.padding(start = 10.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                Spacer(Modifier.weight(1f))
                Pill("第 $step 步 / 共 2 步")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(Accent, RoundedCornerShape(4.dp)),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            if (step == 2) Accent else Line,
                            RoundedCornerShape(4.dp),
                        ),
                )
            }

            if (step == 1) {
                CollegeStep(
                    colleges = colleges,
                    selected = vm.selectedCollege,
                    loading = vm.loading,
                    onSelect = vm::selectCollege,
                    onNext = { step = 2 },
                    modifier = Modifier.weight(1f),
                )
            } else {
                SubscriptionStep(
                    vm = vm,
                    college = vm.selectedCollege,
                    competitions = competitions,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CollegeStep(
    colleges: List<String>,
    selected: String?,
    loading: Boolean,
    onSelect: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(colleges, query) {
        colleges.filter { query.isBlank() || it.contains(query, ignoreCase = true) }
    }

    Column(modifier.fillMaxWidth()) {
        Text(
            "选择你的学院",
            modifier = Modifier.padding(top = 24.dp),
            style = MaterialTheme.typography.headlineLarge,
            color = Ink,
        )
        Text(
            "我们会优先推荐与你学院相关的赛事。",
            modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "搜索学院",
        )
        Spacer(Modifier.height(14.dp))
        if (loading && colleges.isEmpty()) {
            LoadingView(label = "正在获取学院列表")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered) { college ->
                    val isSelected = selected == college
                    Card(
                        onClick = { onSelect(college) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) AccentSoft else Paper,
                        ),
                        border = BorderStroke(1.dp, if (isSelected) Accent else Line),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    college,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Ink,
                                )
                                Text(
                                    "查看学院相关赛事",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                            BooleanBadge(isSelected)
                        }
                    }
                }
                item { Spacer(Modifier.height(6.dp)) }
            }
        }
        PrimaryActionButton(
            text = "下一步",
            onClick = onNext,
            enabled = selected != null,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SubscriptionStep(
    vm: AppViewModel,
    college: String?,
    competitions: List<com.hustomorrow.app.data.Competition>,
    modifier: Modifier = Modifier,
) {
    var onlyCollege by remember { mutableStateOf(true) }
    val visible = remember(competitions, college, onlyCollege) {
        if (!onlyCollege || college == null) {
            competitions
        } else {
            competitions.filter {
                it.target_colleges.isEmpty() || college in it.target_colleges
            }
        }
    }

    Column(modifier.fillMaxWidth()) {
        Text(
            "订阅感兴趣的赛事",
            modifier = Modifier.padding(top = 24.dp),
            style = MaterialTheme.typography.headlineLarge,
            color = Ink,
        )
        Text(
            "订阅后可随时在「我的赛事」查看截止时间。",
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("学院推荐", onlyCollege) { onlyCollege = true }
            FilterPill("全部赛事", !onlyCollege) { onlyCollege = false }
        }
        Text(
            "已选择 ${vm.selectedIds.size} 项",
            modifier = Modifier.padding(top = 14.dp, bottom = 10.dp),
            style = MaterialTheme.typography.labelMedium,
            color = WarmBrown,
        )
        if (vm.loading && competitions.isEmpty()) {
            LoadingView(label = "正在获取赛事")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                items(visible, key = { it.id }) { competition ->
                    CompetitionSelectionCard(
                        competition = competition,
                        selected = competition.id in vm.selectedIds,
                        onClick = { vm.toggleCompetition(competition.id) },
                    )
                }
                item {
                    Text(
                        "可以先跳过，之后在发现页继续订阅。",
                        modifier = Modifier.padding(vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }
        PrimaryActionButton(
            text = "完成设置",
            onClick = vm::submitOnboarding,
            loading = vm.loading,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
