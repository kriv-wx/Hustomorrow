package com.hustomorrow.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class NameCardStyle(
    val key: String,
    val label: String,
    val description: String,
) {
    Solid("solid", "暖金纯色", "默认样式，干净克制的暖黄色"),
    GoldenOrbit("golden_orbit", "金色轨迹", "旋转的环形轨迹与放射光晕"),
    Sunburst("sunburst", "晨曦放射", "像清晨阳光一样展开的细线"),
    GinkgoWave("ginkgo_wave", "银杏浪潮", "层叠起伏的银杏色曲线"),
    HexagonalVault("hexagonal_vault", "六棱微光", "六边形网格与跟随指尖的柔光"),
    ;

    companion object {
        fun fromKey(value: String): NameCardStyle = when (value) {
            GoldenOrbit.key -> GoldenOrbit
            Sunburst.key -> Sunburst
            GinkgoWave.key -> GinkgoWave
            HexagonalVault.key -> HexagonalVault
            else -> Solid
        }
    }
}

@Composable
fun NameCardBackground(
    style: NameCardStyle,
    modifier: Modifier = Modifier,
) {
    when (style) {
        NameCardStyle.Solid -> Box(modifier)
        NameCardStyle.GoldenOrbit -> GoldenOrbitBackground(modifier)
        NameCardStyle.Sunburst -> SunburstBackground(modifier)
        NameCardStyle.GinkgoWave -> GinkgoWaveBackground(modifier)
        NameCardStyle.HexagonalVault -> HexagonalVaultBackground(modifier)
    }
}

@Composable
private fun HexagonalVaultBackground(modifier: Modifier) {
    val brown = Brown
    val gold = Gold
    var lightPosition by remember { mutableStateOf<Offset?>(null) }
    val motion = rememberInfiniteTransition(label = "Hexagonal vault edge light")
    val flow by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "Hexagonal vault light flow",
    )
    Canvas(
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    event.changes.firstOrNull()?.position?.let { lightPosition = it }
                }
            }
        },
    ) {
        val cellRadius = 30.dp.toPx()
        val stepX = cellRadius * 1.5f
        val stepY = sqrt(3f) * cellRadius
        val lightCenter = lightPosition ?: Offset(size.width * 0.82f, size.height * 0.18f)
        val glowRadius = maxOf(size.minDimension * 0.9f, 150.dp.toPx())

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.3f),
                    gold.copy(alpha = 0.2f),
                    Color.Transparent,
                ),
                center = lightCenter,
                radius = glowRadius,
            ),
        )

        var column = 0
        var centerX = -cellRadius
        while (centerX <= size.width + cellRadius) {
            var centerY = if (column % 2 == 0) 0f else stepY / 2f
            var row = 0
            while (centerY <= size.height + cellRadius) {
                val hexagon = Path()
                val vertices = (0..5).map { index ->
                    val angle = PI.toFloat() / 3f * index
                    Offset(
                        centerX + cellRadius * cos(angle),
                        centerY + cellRadius * sin(angle),
                    )
                }
                vertices.forEachIndexed { index, point ->
                    if (index == 0) hexagon.moveTo(point.x, point.y)
                    else hexagon.lineTo(point.x, point.y)
                }
                hexagon.close()
                val dx = centerX - lightCenter.x
                val dy = centerY - lightCenter.y
                val distance = sqrt(dx * dx + dy * dy)
                val glow = (1f - distance / (cellRadius * 4.4f)).coerceIn(0f, 1f)
                if (glow > 0f) {
                    drawPath(hexagon, gold.copy(alpha = 0.05f + glow * 0.15f))
                }
                drawPath(
                    hexagon,
                    brown.copy(alpha = 0.1f + glow * 0.34f),
                    style = Stroke(1.dp.toPx() + glow * 0.55.dp.toPx()),
                )
                val stagger = (column * 0.17f + row * 0.11f) % 1f
                val perimeter = (flow + stagger) % 1f
                val edgeIndex = (perimeter * 6f).toInt().coerceIn(0, 5)
                val edgeProgress = perimeter * 6f - edgeIndex
                val start = vertices[edgeIndex]
                val end = vertices[(edgeIndex + 1) % 6]
                fun pointAt(value: Float) = Offset(
                    start.x + (end.x - start.x) * value,
                    start.y + (end.y - start.y) * value,
                )
                val head = pointAt(edgeProgress)
                val tail = pointAt((edgeProgress - 0.3f).coerceAtLeast(0f))
                drawLine(
                    color = Color.White.copy(alpha = 0.72f),
                    start = tail,
                    end = head,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            gold.copy(alpha = 0.52f),
                            Color.Transparent,
                        ),
                        center = head,
                        radius = 9.dp.toPx(),
                    ),
                    radius = 9.dp.toPx(),
                    center = head,
                )
                centerY += stepY
                row += 1
            }
            centerX += stepX
            column += 1
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.34f),
                    gold.copy(alpha = 0.15f),
                    Color.Transparent,
                ),
                center = lightCenter,
                radius = cellRadius * 4.2f,
            ),
            radius = cellRadius * 4.2f,
            center = lightCenter,
        )
    }
}

@Composable
private fun GoldenOrbitBackground(modifier: Modifier) {
    val motion = rememberInfiniteTransition(label = "Golden card orbit")
    val angle by motion.animateFloat(
        0f,
        360f,
        infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "Golden card orbit angle",
    )
    val brown = Brown
    val gold = Gold
    Canvas(modifier) {
        val center = Offset(size.width * 0.84f, size.height * 0.34f)
        repeat(5) { index ->
            drawCircle(
                brown.copy(alpha = 0.08f + index * 0.025f),
                radius = size.minDimension * (0.16f + index * 0.11f),
                center = center,
                style = Stroke(1.3.dp.toPx()),
            )
        }
        rotate(angle, center) {
            repeat(3) { index ->
                drawCircle(
                    if (index == 0) brown.copy(alpha = 0.65f) else gold.copy(alpha = 0.7f),
                    radius = 3.2.dp.toPx(),
                    center = Offset(
                        center.x + cos((index * 2.1f)).toFloat() * (48 + index * 28).dp.toPx(),
                        center.y + sin((index * 2.1f)).toFloat() * (48 + index * 28).dp.toPx(),
                    ),
                )
            }
        }
    }
}

@Composable
private fun SunburstBackground(modifier: Modifier) {
    val brown = Brown
    val gold = Gold
    val motion = rememberInfiniteTransition(label = "Golden card sunburst")
    val phase by motion.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(7600, easing = LinearEasing)),
        label = "Golden card sunburst phase",
    )
    Canvas(modifier) {
        val origin = Offset(size.width * 0.18f, size.height * 1.05f)
        rotate(phase * 16f, origin) {
            repeat(18) { index ->
                val angle = index * (PI.toFloat() * 2f / 18f)
                val inner = 22.dp.toPx()
                val outer = size.maxDimension * 0.82f
                drawLine(
                    brown.copy(alpha = if (index % 2 == 0) 0.18f else 0.08f),
                    Offset(origin.x + cos(angle) * inner, origin.y + sin(angle) * inner),
                    Offset(origin.x + cos(angle) * outer, origin.y + sin(angle) * outer),
                    strokeWidth = if (index % 3 == 0) 2.dp.toPx() else 1.dp.toPx(),
                )
            }
        }
        drawCircle(
            brush = Brush.radialGradient(
                listOf(gold.copy(alpha = 0.55f), Color.Transparent),
                center = origin,
                radius = size.maxDimension * 0.65f,
            ),
            radius = size.maxDimension * 0.65f,
            center = origin,
        )
    }
}

@Composable
private fun GinkgoWaveBackground(modifier: Modifier) {
    val brown = Brown
    val motion = rememberInfiniteTransition(label = "Golden card ginkgo waves")
    val phase by motion.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(6200, easing = LinearEasing)),
        label = "Golden card ginkgo wave phase",
    )
    Canvas(modifier) {
        val cycle = phase * (PI * 2).toFloat()
        repeat(5) { index ->
            val baseline = size.height * (0.15f + index * 0.19f)
            val path = Path()
            path.moveTo(-20.dp.toPx(), baseline)
            var x = -20.dp.toPx()
            while (x <= size.width + 20.dp.toPx()) {
                val y = baseline + sin(x / (46.dp.toPx()) + cycle + index * 0.7f) * 9.dp.toPx()
                path.lineTo(x, y)
                x += 8.dp.toPx()
            }
            drawPath(
                path,
                brown.copy(alpha = 0.07f + index * 0.025f),
                style = Stroke(if (index == 2) 2.dp.toPx() else 1.2.dp.toPx()),
            )
        }
    }
}

@Composable
fun NameCardSettingsScreen(
    selected: NameCardStyle,
    onSelect: (NameCardStyle) -> Unit,
    back: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar("切换名片", back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("选择一种名片背景，当前选择会同步到账号。", color = Muted, fontSize = 13.sp)
            NameCardStyle.entries.forEach { style ->
                Surface(
                    onClick = { onSelect(style) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Paper,
                    border = androidx.compose.foundation.BorderStroke(
                        if (style == selected) 2.dp else 1.dp,
                        if (style == selected) Gold else Edge,
                    ),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(
                            Modifier.fillMaxWidth().height(112.dp)
                                .background(SoftGold, RoundedCornerShape(14.dp))
                                .clipToBounds(),
                        ) {
                            NameCardBackground(style, Modifier.matchParentSize())
                            Row(
                                Modifier.fillMaxSize().padding(horizontal = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp),
                            ) {
                                Box(
                                    Modifier.size(44.dp).background(Paper, RoundedCornerShape(13.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("H", color = Brown, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("你的名字", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Text("学院 · 校园机会探索者", color = Muted, fontSize = 11.sp)
                                }
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    null,
                                    Modifier.size(19.dp),
                                    tint = Ink,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(style.label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(style.description, color = Muted, fontSize = 11.sp)
                            }
                            if (style == selected) {
                                Text(
                                    "使用中",
                                    Modifier.background(Gold, CircleShape)
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    color = OnGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
