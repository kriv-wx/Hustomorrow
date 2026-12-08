package com.hustomorrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.ui.theme.Accent
import com.hustomorrow.app.ui.theme.AccentPale
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.Paper
import com.hustomorrow.app.ui.theme.WarmBrown

@Composable
fun WelcomeScreen(
    loading: Boolean,
    onEnter: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        BrandMark(size = 38.dp)
        Spacer(Modifier.weight(0.08f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(AccentPale, Accent),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
            ) {
                Text(
                    text = "HUST",
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmBrown.copy(alpha = 0.55f),
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(48.dp))
                            .background(Paper.copy(alpha = 0.88f))
                            .padding(14.dp),
                    ) {
                        BrandMark(showWordmark = false, size = 104.dp)
                    }
                    Text(
                        "赛事 · 导师 · 社团",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmBrown,
                    )
                }
                Text(
                    "从官网信息出发，连接校园里的机会。",
                    modifier = Modifier.align(Alignment.BottomStart),
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.copy(alpha = 0.55f),
                )
            }
        }
        Spacer(Modifier.weight(0.08f))
        Text(
            text = "发现校园里的\n下一个机会",
            style = MaterialTheme.typography.displayLarge,
            color = Ink,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "订阅正在报名的赛事，检索导师与社团，保存你的校园探索路线。",
            modifier = Modifier.padding(top = 12.dp, bottom = 22.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        PrimaryActionButton(
            text = "以游客身份进入",
            onClick = onEnter,
            loading = loading,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "无需注册，账户绑定在当前设备",
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
    }
}
