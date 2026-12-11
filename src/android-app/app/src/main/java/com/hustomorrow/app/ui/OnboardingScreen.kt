package com.hustomorrow.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.ui.navigation.Screen
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.AccountState
import com.hustomorrow.app.ui.viewmodel.AccountViewModel

@Composable
fun WelcomeScreen(
    busy: Boolean,
    onEmailLogin: () -> Unit,
    onGuestEnter: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val short = maxHeight < 760.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(horizontal = ScreenPadding, vertical = 20.dp),
        ) {
            val orbit = rememberGoldSweep(millis = 9000)
            val gold = Gold
            val brown = Brown
            Panel(Modifier.reveal(), color = gold) {
                BoxWithConstraints(Modifier.fillMaxWidth().height(if (short) 235.dp else 300.dp)) {
                    Canvas(Modifier.matchParentSize()) {
                        val r = size.minDimension / 2f
                        val origin = Offset(size.width / 2, size.height * 0.47f)
                        listOf(0.70f, 0.81f, 0.92f).forEach {
                            drawCircle(brown, radius = r * it, center = origin, style = Stroke(2.5.dp.toPx()))
                        }
                        val angle = orbit * (Math.PI * 2).toFloat()
                        listOf(0.70f to 0f, 0.81f to 2.1f, 0.92f to 4.2f).forEach { (scale, shift) ->
                            val theta = angle + shift
                            val radius = r * scale
                            drawCircle(
                                Color.White,
                                radius = 5.5.dp.toPx(),
                                center = Offset(origin.x + cos(theta) * radius, origin.y + sin(theta) * radius),
                            )
                        }
                    }
                    val logoSize = minOf(maxWidth * 0.64f, maxHeight * 0.73f)
                    Box(Modifier.align(Alignment.Center).offset(y = (-8).dp)) {
                        Ginkgo(logoSize)
                    }
                    Text("赛事 · 导师 · 组织", Modifier.align(Alignment.BottomStart).padding(18.dp),
                        fontSize = 13.sp, color = Brown, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(if (short) 20.dp else 29.dp))
            Column(Modifier.reveal(delayMillis = 60), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Title("发现校园里的\n下一个机会", if (short) 36 else 42)
                Caption("订阅感兴趣的赛事，查找导师，\n探索华科校园创新组织。")
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(20.dp))
            ActionButton(
                "使用邮箱登录",
                onEmailLogin,
                Modifier.fillMaxWidth(),
                enabled = !busy,
                arrow = true,
            )
            Spacer(Modifier.height(9.dp))
            ActionButton(
                if (busy) "正在进入…" else "游客先看看",
                onGuestEnter,
                Modifier.fillMaxWidth(),
                primary = false,
                enabled = !busy,
            )
            Spacer(Modifier.height(11.dp))
            Text("邮箱登录可跨设备恢复订阅；游客数据绑定邮箱后保留", Modifier.fillMaxWidth(), color = Muted,
                fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun SetupScreen(
    vm: AccountViewModel,
    account: AccountState,
    setup: Screen.Setup,
    back: () -> Unit,
    next: () -> Unit,
    finish: () -> Unit,
) {
    val selection by vm.setup.collectAsStateWithLifecycle()
    val events by vm.setupEvents.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val selectingCollege = setup.step == 1
    Column(Modifier.fillMaxSize()) {
        DetailBar(if (setup.editing) "管理赛事订阅" else "首次设置", back)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding).padding(top = 12.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!setup.editing) Badge("第 ${setup.step} 步 / 共 2 步")
            if (selectingCollege) {
                Header("选择你的学院", "我们会优先推荐与你学院相关的赛事。")
                Spacer(Modifier.height(3.dp))
                SearchField(query, "搜索学院") { query = it }
            } else {
                Header("订阅感兴趣的赛事", "订阅后可以在首页「我的赛事」查看。")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("学院推荐", selection.recommendedOnly) { vm.selectSetupScope(true) }
                    Chip("全部赛事", !selection.recommendedOnly) { vm.selectSetupScope(false) }
                }
            }
        }
        key(setup.step, selection.recommendedOnly) {
            val listState = rememberLazyListState()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                if (selectingCollege) {
                    val colleges = account.options.colleges.filter { it.contains(query.trim(), ignoreCase = true) }
                    items(colleges, key = { it }) { college ->
                        ChoiceCard(college, null, selection.college == college, Modifier.animateItem()) {
                            vm.selectCollege(college)
                        }
                    }
                    if (colleges.isEmpty()) item { InlineState("没有匹配的学院") }
                } else {
                    items(events.items, key = { it.id }) { event ->
                        SubscriptionChoiceCard(
                            title = event.title,
                            subtitle = "${event.category} · ${event.audience()}",
                            checked = event.id in selection.selectedEvents,
                            onCheckedChange = { vm.toggleSetupEvent(event.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    pageFooter(events, "当前没有可订阅的赛事", listState, vm::moreSetupEvents)
                }
                }
                ScrollToTopButton(
                    listState,
                    Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            if (!selectingCollege) Caption("已选 ${selection.selectedEvents.size} 项，可随时在「我的」侧边栏修改")
            ActionButton(
                text = when {
                    account.busy -> "正在保存…"
                    selectingCollege -> "下一步"
                    setup.editing -> "保存订阅"
                    else -> "完成设置"
                },
                onClick = if (selectingCollege) next else finish,
                modifier = Modifier.fillMaxWidth(), enabled = selection.college != null && !account.busy, arrow = true,
            )
        }
    }
}
