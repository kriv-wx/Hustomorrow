package com.hustomorrow.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.ui.theme.Brown
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Muted

@Composable
fun SplashScreen() {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(520),
        label = "Splash alpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.82f,
        animationSpec = tween(700),
        label = "Splash scale",
    )

    val halo = rememberGoldSweep(reverse = true, millis = 2800)
    val orbit = rememberGoldSweep(millis = 5200)
    val brown = Brown
    Box(
        Modifier.fillMaxSize().background(Cream).graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(188.dp).graphicsLayer {
                    val breathe = 0.9f + halo * 0.1f
                    scaleX = breathe
                    scaleY = breathe
                }) {
                    drawCircle(brown, style = Stroke(width = 3.dp.toPx()))
                    drawCircle(brown.copy(alpha = 0.7f), radius = size.minDimension * 0.40f, style = Stroke(width = 2.dp.toPx()))
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension / 2f - 1.5.dp.toPx()
                    val angle = orbit * (Math.PI * 2).toFloat()
                    repeat(3) { index ->
                        val theta = angle + index * (Math.PI * 2 / 3).toFloat()
                        drawCircle(
                            brown,
                            radius = 5.dp.toPx(),
                            center = Offset(center.x + cos(theta) * radius, center.y + sin(theta) * radius),
                        )
                    }
                }
                Box(Modifier.scale(scale)) { Ginkgo(136.dp) }
            }
            Text(
                "发现校园里的\n下一个机会",
                color = Ink,
                fontSize = 34.sp,
                lineHeight = 43.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Text("赛事 · 导师 · 组织", color = Brown, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("连接信息，也连接行动", color = Muted, fontSize = 12.sp)
        }
    }
}
