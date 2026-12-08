package com.hustomorrow.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.data.Competition

@Composable
fun MainScaffold(vm: AppViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    var detailId by remember { mutableStateOf<Long?>(null) }

    if (detailId != null) {
        val id = detailId!!
        CompetitionDetailScreen(vm, id, onBack = { detailId = null })
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                    label = { Text("我的赛事") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("全部") },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("导师") },
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    label = { Text("我的") },
                )
            }
        },
    ) { padding ->
        when (tab) {
            0 -> SubscribedTab(vm, padding, onClick = { detailId = it })
            1 -> AllTab(vm, padding, onClick = { detailId = it })
            2 -> MentorTab(vm, padding)
            3 -> ProfileTab(vm, padding)
        }
    }
}

@Composable
private fun SubscribedTab(vm: AppViewModel, padding: PaddingValues, onClick: (Long) -> Unit) {
    LaunchedEffect(Unit) { vm.loadSubscribed() }
    Column(Modifier.fillMaxSize().padding(padding)) {
        Text("我的赛事", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
        if (vm.loading) {
            LoadingView()
        } else if (vm.subscribedCompetitions.isEmpty()) {
            EmptyView("还没有订阅赛事，去「全部」里挑几个吧")
        } else {
            CompetitionList(vm.subscribedCompetitions, onClick)
        }
    }
}

@Composable
private fun AllTab(vm: AppViewModel, padding: PaddingValues, onClick: (Long) -> Unit) {
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.loadAll() }
    Column(Modifier.fillMaxSize().padding(padding)) {
        Text("全部赛事", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                vm.loadAll(it.ifBlank { null })
            },
            label = { Text("搜索标题 / 摘要") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (vm.loading) {
            LoadingView()
        } else {
            CompetitionList(vm.allCompetitions, onClick)
        }
    }
}

@Composable
private fun MentorTab(vm: AppViewModel, padding: PaddingValues) {
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.loadMentors() }
    Column(Modifier.fillMaxSize().padding(padding)) {
        Text("导师库", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                vm.loadMentors(it.ifBlank { null })
            },
            label = { Text("搜索姓名 / 研究方向") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (vm.loading) {
            LoadingView()
        } else if (vm.mentors.isEmpty()) {
            EmptyView("没有找到匹配的导师")
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                items(vm.mentors, key = { it.id }) { MentorCard(it) }
            }
        }
    }
}

@Composable
private fun ProfileTab(vm: AppViewModel, padding: PaddingValues) {
    val college = vm.selectedCollege
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
        Text("我的", style = MaterialTheme.typography.titleLarge)
        Text("学院：${college ?: "未设置"}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 16.dp))
        Text("账号：游客（设备绑定）", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 4.dp))
        Button(onClick = { vm.reopenOnboarding() }, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Text("重新设置学院与订阅")
        }
        Button(onClick = { vm.resetSession() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("重新登录（游客）")
        }
    }
}

@Composable
private fun CompetitionList(competitions: List<Competition>, onClick: (Long) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
    ) {
        items(competitions, key = { it.id }) { c ->
            CompetitionCard(c, onClick = { onClick(c.id) })
        }
    }
}
