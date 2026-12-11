package com.hustomorrow.app.ui

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val SplashBlack = Color(0xFF070705)
private val SplashGold = Color(0xFFFFD34E)
private val SplashIvory = Color(0xFFFFF8E9)
private const val AsciiGlyphs = "01ABCDEFGHIJKLMNOPQRSTUVWXYZ<>[]{}/\\|=+-*#$%&@"

private data class AsciiRibbon(
    val x: Float,
    val amplitude: Float,
    val phase: Float,
    val cycles: Float,
    val speed: Float,
)

private val AsciiRibbons = listOf(
    AsciiRibbon(0.07f, 0.045f, 0.2f, 1.15f, 1f),
    AsciiRibbon(0.20f, 0.055f, 2.7f, 1.55f, 2f),
    AsciiRibbon(0.34f, 0.040f, 4.3f, 1.25f, 3f),
    AsciiRibbon(0.66f, 0.045f, 1.4f, 1.40f, 2f),
    AsciiRibbon(0.80f, 0.060f, 3.6f, 1.70f, 1f),
    AsciiRibbon(0.93f, 0.042f, 5.1f, 1.20f, 3f),
)

@Composable
fun SplashScreen() {
    DarkImmersiveSystemBars()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(460),
        label = "Splash alpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.84f,
        animationSpec = tween(700),
        label = "Splash scale",
    )
    val stream = rememberGoldSweep(millis = 6_200)
    val pulse = rememberGoldSweep(reverse = true, millis = 2_100)
    val orbit = rememberGoldSweep(millis = 5_200)

    Box(
        Modifier.fillMaxSize().background(SplashBlack).graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawAsciiStream(stream, pulse)
        }
        Column(
            Modifier.padding(horizontal = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(214.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                SplashGold.copy(alpha = 0.15f),
                                SplashGold.copy(alpha = 0.035f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = size.minDimension * 0.55f,
                        ),
                        radius = size.minDimension * 0.55f,
                        center = center,
                    )
                    drawCircle(
                        color = SplashGold.copy(alpha = 0.92f),
                        radius = size.minDimension * 0.49f,
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                    drawCircle(
                        color = SplashGold.copy(alpha = 0.30f),
                        radius = size.minDimension * 0.39f,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    val angle = orbit * (PI * 2).toFloat()
                    repeat(3) { index ->
                        val theta = angle + index * ((PI * 2 / 3).toFloat())
                        drawCircle(
                            color = if (index == 0) Color.White else SplashGold,
                            radius = 4.2.dp.toPx(),
                            center = Offset(
                                center.x + cos(theta) * size.minDimension * 0.49f,
                                center.y + sin(theta) * size.minDimension * 0.49f,
                            ),
                        )
                    }
                }
                Box(
                    Modifier.size(154.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFF2A210D),
                                    Color(0xFF151107),
                                    SplashBlack,
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = "Hustomorrow Logo",
                        Modifier.fillMaxSize().padding(24.dp),
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                "赛事 · 导师 · 组织",
                color = SplashGold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "连接信息，也连接行动",
                color = SplashIvory.copy(alpha = 0.76f),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun DrawScope.drawAsciiStream(flow: Float, pulse: Float) {
    val angle = flow * (PI * 2).toFloat()
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                SplashBlack,
                Color(0xFF141006),
                Color(0xFF0C0A06),
                SplashBlack,
            )
        ),
    )

    AsciiRibbons.forEachIndexed { ribbonIndex, ribbon ->
        val path = Path()
        val samples = 42
        repeat(samples + 1) { sample ->
            val y = size.height * sample / samples
            val x = ribbonX(ribbon, y, angle)
            if (sample == 0) path.moveTo(x, y)
            else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = SplashGold.copy(alpha = 0.028f + ribbonIndex % 2 * 0.008f),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = SplashGold.copy(alpha = 0.11f + ribbonIndex % 3 * 0.018f),
            style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.025f),
            style = Stroke(width = 0.26.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    val charBuffer = CharArray(1)
    val paint = AndroidPaint().apply {
        isAntiAlias = true
        textAlign = AndroidPaint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    AsciiRibbons.forEachIndexed { ribbonIndex, ribbon ->
        val spacing = (if (ribbonIndex % 2 == 0) 27.dp else 31.dp).toPx()
        val rowCount = (size.height / spacing).toInt() + 2
        val packetY = (flow * size.height * ribbon.speed + ribbon.phase * size.height) % size.height
        val packetX = ribbonX(ribbon, packetY, angle)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    Color.White.copy(alpha = 0.62f),
                    SplashGold.copy(alpha = 0.22f),
                    Color.Transparent,
                ),
                center = Offset(packetX, packetY),
                radius = 15.dp.toPx(),
            ),
            radius = 15.dp.toPx(),
            center = Offset(packetX, packetY),
        )

        paint.textSize = (8.4f + ribbonIndex % 3 * 0.75f).sp.toPx()
        repeat(rowCount) { row ->
            val y = (row * spacing + flow * size.height * ribbon.speed +
                ribbon.phase * size.height) % size.height
            val x = ribbonX(ribbon, y, angle)
            val charIndex = (
                row * 17 +
                    ribbonIndex * 11 +
                    (flow * 24).toInt() * 7
                ) % AsciiGlyphs.length
            charBuffer[0] = AsciiGlyphs[charIndex]
            val packetGlow = (
                1f - abs(y - packetY) / (size.height * 0.15f)
                ).coerceIn(0f, 1f)
            val centerProtection = (abs(x / size.width - 0.5f) * 2f).coerceIn(0f, 1f)
            val alpha = (
                32f +
                    pulse * 28f +
                    packetGlow * 128f
                ) * (0.55f + centerProtection * 0.45f)
            paint.color = if (packetGlow > 0.7f) {
                android.graphics.Color.argb(
                    alpha.toInt().coerceIn(0, 255),
                    255,
                    248,
                    233,
                )
            } else {
                android.graphics.Color.argb(
                    alpha.toInt().coerceIn(0, 255),
                    255,
                    211,
                    78,
                )
            }
            drawContext.canvas.nativeCanvas.drawText(charBuffer, 0, 1, x, y, paint)
        }
    }

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                SplashBlack.copy(alpha = 0.46f),
                SplashBlack.copy(alpha = 0.22f),
                Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.52f),
            radius = size.minDimension * 0.78f,
        ),
    )
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                SplashBlack.copy(alpha = 0.48f),
                Color.Transparent,
                Color.Transparent,
                SplashBlack.copy(alpha = 0.64f),
            ),
        ),
    )
}

private fun DrawScope.ribbonX(ribbon: AsciiRibbon, y: Float, angle: Float): Float {
    val verticalPhase = y / size.height * (PI * 2).toFloat()
    return size.width * ribbon.x +
        sin(verticalPhase * ribbon.cycles + angle * ribbon.speed + ribbon.phase) *
        size.width * ribbon.amplitude +
        sin(verticalPhase * 4.2f + angle * (ribbon.speed + 1f) + ribbon.phase * 0.7f) *
        size.width * ribbon.amplitude * 0.22f
}
