package com.hustomorrow.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hustomorrow.app.R
import com.hustomorrow.app.ui.navigation.Screen
import com.hustomorrow.app.ui.theme.*
import com.hustomorrow.app.ui.viewmodel.AccountState
import com.hustomorrow.app.ui.viewmodel.AccountViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun WelcomeScreen(
    busy: Boolean,
    onEmailLogin: () -> Unit,
    onGuestEnter: () -> Unit,
) {
    DarkImmersiveSystemBars()
    BoxWithConstraints(Modifier.fillMaxSize().background(CircuitBlack)) {
        val compact = maxHeight < 720.dp
        val scan = rememberGoldSweep(millis = 11_000)
        val ecgScan = rememberGoldSweep(millis = 6_000)
        val pulse = rememberGoldSweep(reverse = true, millis = 2_400)
        var trackedPoint by remember { mutableStateOf<Offset?>(null) }
        val displayFont = remember {
            FontFamily(Font(R.font.zcool_qingke_huangyou, weight = FontWeight.Normal))
        }

        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull()?.position?.let { trackedPoint = it }
                    }
                }
            }
        ) {
            drawCircuitFlashField(scan, ecgScan, pulse, trackedPoint)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.50f to Color.Transparent,
                    0.78f to CircuitBlack.copy(alpha = 0.48f),
                    1f to CircuitBlack.copy(alpha = 0.94f),
                )
            )
        )
        Column(
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = ScreenPadding)
                .padding(top = if (compact) 28.dp else 42.dp, bottom = 26.dp),
        ) {
            Spacer(Modifier.weight(if (compact) 0.5f else 0.72f))
            Column(
                verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 2.dp),
            ) {
                CipherRevealText(
                    target = "发现校园里的",
                    color = CircuitIvory,
                    fontFamily = displayFont,
                    fontSize = if (compact) 41.sp else 52.sp,
                    lineHeight = if (compact) 50.sp else 62.sp,
                    startDelayMillis = 140,
                    durationMillis = 2_200,
                )
                CipherRevealText(
                    target = "下一个机会",
                    color = CircuitGold,
                    fontFamily = displayFont,
                    fontSize = if (compact) 42.sp else 53.sp,
                    lineHeight = if (compact) 50.sp else 62.sp,
                    startDelayMillis = 850,
                    durationMillis = 2_000,
                )
            }
            Spacer(Modifier.weight(1f))
            CircuitWelcomeButton(
                text = if (busy) "正在登录…" else "使用邮箱登录",
                onClick = onEmailLogin,
                enabled = !busy,
                primary = true,
            )
            Spacer(Modifier.height(11.dp))
            CircuitWelcomeButton(
                text = if (busy) "正在进入…" else "游客先看看",
                onClick = onGuestEnter,
                enabled = !busy,
                primary = false,
            )
        }
    }
}

private val CircuitBlack = Color(0xFF080806)
private val CircuitGold = Color(0xFFFFD34E)
private val CircuitIvory = Color(0xFFFFF8E9)
private const val CipherGlyphs = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789#$%&*+/<>[]{}?@!=-_"
private val EcgWaveX = floatArrayOf(
    0f,
    0.10f,
    0.155f,
    0.20f,
    0.245f,
    0.29f,
    0.315f,
    0.338f,
    0.36f,
    0.42f,
    0.48f,
    0.53f,
    0.58f,
    0.64f,
    0.68f,
    0.78f,
    0.805f,
    0.828f,
    0.85f,
    1f,
)
private val EcgWaveY = floatArrayOf(
    0f,
    0f,
    -0.12f,
    0.12f,
    0f,
    -0.22f,
    -2.20f,
    0.90f,
    0f,
    0f,
    -0.20f,
    0.12f,
    0f,
    -0.10f,
    0f,
    -0.20f,
    -1.55f,
    0.70f,
    0f,
    0f,
)

@Composable
private fun CipherRevealText(
    target: String,
    color: Color,
    fontFamily: FontFamily,
    fontSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    startDelayMillis: Int,
    durationMillis: Int,
) {
    val settlePoints = remember(target) {
        List(target.length) { index ->
            val leftToRight = if (target.isEmpty()) 0f else index.toFloat() / target.length
            val jitter = Random(target.hashCode() + index).nextFloat() * 0.16f
            (0.06f + leftToRight * 0.74f + jitter).coerceAtMost(0.96f)
        }
    }
    var visibleText by remember(target) {
        mutableStateOf(scrambleCipherText(target, 0, settlePoints, 0f))
    }

    LaunchedEffect(target, startDelayMillis, durationMillis) {
        delay(startDelayMillis.toLong())
        val startedAt = withFrameMillis { it }
        var elapsed = 0L
        while (elapsed < durationMillis) {
            elapsed = withFrameMillis { it - startedAt }
            val progress = (elapsed.toFloat() / durationMillis).coerceIn(0f, 1f)
            visibleText = scrambleCipherText(target, elapsed.toInt(), settlePoints, progress)
        }
        visibleText = target
    }

    Text(
        text = visibleText,
        color = color,
        fontFamily = fontFamily,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.4.sp,
        maxLines = 1,
        softWrap = false,
    )
}

private fun scrambleCipherText(
    target: String,
    frame: Int,
    settlePoints: List<Float>,
    progress: Float,
): String = buildString(target.length) {
    target.forEachIndexed { index, character ->
        if (character.isWhitespace()) {
            append(character)
        } else if (progress >= settlePoints[index]) {
            append(character)
        } else {
            val random = Random(target.hashCode() * 31 + frame * 17 + index)
            append(CipherGlyphs[random.nextInt(CipherGlyphs.length)])
        }
    }
}

@Composable
internal fun DarkImmersiveSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val controller = view.context.findActivity()?.window?.let {
            WindowCompat.getInsetsController(it, view)
        }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            previousStatus?.let { controller.isAppearanceLightStatusBars = it }
            previousNavigation?.let { controller.isAppearanceLightNavigationBars = it }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun CircuitWelcomeButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    primary: Boolean,
) {
    /*
    From Uiverse.io by adamgiebl - https://uiverse.io/adamgiebl/new-bird-34
    MIT License, Copyright (c) adamgiebl (Adam Giebl)
    */
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(15.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var activating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val textColor = when {
        !enabled -> Color(0xFF8E856E)
        primary -> Color(0xFF171208)
        else -> CircuitIvory
    }
    Button(
        onClick = {
            if (!enabled || activating) return@Button
            activating = true
            scope.launch {
                delay(320)
                onClick()
                activating = false
            }
        },
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        enabled = enabled,
        shape = shape,
        border = if (primary) null else BorderStroke(1.dp, CircuitGold.copy(alpha = 0.82f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = if (primary) Color(0xFF171208) else CircuitIvory,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color(0xFF8E856E),
        ),
        contentPadding = PaddingValues(0.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(if (primary) CircuitGold else Color.Transparent, shape)
                .then(
                    if (!enabled) Modifier.background(Color(0xFF272318), shape)
                    else Modifier
                )
        ) {
            Text(
                text,
                Modifier.align(Alignment.Center),
                color = textColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            val iconWidth by animateDpAsState(
                targetValue = if ((pressed || activating) && enabled) maxWidth - 8.dp else 42.dp,
                animationSpec = tween(durationMillis = 240),
                label = "Login button icon width",
            )
            Box(
                Modifier.align(Alignment.CenterEnd)
                    .padding(end = 5.dp)
                    .width(iconWidth)
                    .height(42.dp)
                    .background(
                        when {
                            !enabled -> Color(0xFF3A3428)
                            primary -> Color.White
                            else -> Color(0xE6111008)
                        },
                        androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    )
                    .then(
                        if (primary) Modifier
                        else Modifier.border(
                            1.dp,
                            CircuitGold.copy(alpha = 0.72f),
                            androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    Modifier.size(19.dp),
                    tint = when {
                        !enabled -> Color(0xFF77705E)
                        primary -> Color(0xFF77521B)
                        else -> CircuitGold
                    },
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCircuitFlashField(
    scan: Float,
    ecgScan: Float,
    pulse: Float,
    pointer: Offset?,
) {
    val gold = CircuitGold
    val angle = scan * (PI * 2).toFloat()
    val matrixStep = 24.dp.toPx()
    val beamPhases = listOf(scan, (scan + 0.5f) % 1f)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                gold.copy(alpha = 0.13f),
                Color(0xFF2E240D).copy(alpha = 0.30f),
                Color.Transparent,
            ),
            center = Offset(size.width * 0.30f, size.height * 0.24f),
            radius = size.maxDimension * 0.72f,
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(gold.copy(alpha = 0.08f), Color.Transparent),
            center = Offset(size.width * 0.82f, size.height * 0.52f),
            radius = size.width * 0.68f,
        ),
    )

    val movingOne = Offset(
        size.width * (0.20f + 0.075f * sin(angle + 0.5f)),
        size.height * (0.27f + 0.085f * cos(angle * 2f)),
    )
    val movingTwo = Offset(
        size.width * (0.72f + 0.10f * sin(angle * 2f + 2.2f)),
        size.height * (0.48f + 0.09f * cos(angle + 0.8f)),
    )
    val targets = buildList {
        add(movingOne)
        add(movingTwo)
        pointer?.let(::add)
    }
    var linkIndex = 0
    for (first in targets.indices) {
        for (second in first + 1 until targets.size) {
            drawCoordinateConnection(
                start = targets[first],
                end = targets[second],
                phase = (scan * 4f + linkIndex * 0.19f) % 1f,
                seed = linkIndex,
            )
            linkIndex += 1
        }
    }

    val tracePaths = listOf(
        listOf(
            Offset(size.width * 0.05f, size.height * 0.20f),
            Offset(size.width * 0.24f, size.height * 0.20f),
            Offset(size.width * 0.24f, size.height * 0.33f),
            Offset(size.width * 0.43f, size.height * 0.33f),
            Offset(size.width * 0.43f, size.height * 0.42f),
        ),
        listOf(
            Offset(size.width * 0.94f, size.height * 0.17f),
            Offset(size.width * 0.72f, size.height * 0.17f),
            Offset(size.width * 0.72f, size.height * 0.29f),
            Offset(size.width * 0.59f, size.height * 0.29f),
        ),
        listOf(
            Offset(size.width * 0.09f, size.height * 0.70f),
            Offset(size.width * 0.29f, size.height * 0.70f),
            Offset(size.width * 0.29f, size.height * 0.60f),
            Offset(size.width * 0.51f, size.height * 0.60f),
            Offset(size.width * 0.51f, size.height * 0.51f),
        ),
        listOf(
            Offset(size.width * 0.96f, size.height * 0.77f),
            Offset(size.width * 0.78f, size.height * 0.77f),
            Offset(size.width * 0.78f, size.height * 0.64f),
            Offset(size.width * 0.65f, size.height * 0.64f),
        ),
    )
    tracePaths.forEachIndexed { index, points ->
        points.zipWithNext().forEach { (start, end) ->
            drawLine(
                color = gold.copy(alpha = 0.10f),
                start = start,
                end = end,
                strokeWidth = 0.8.dp.toPx(),
            )
        }
        points.forEach { point ->
            drawCircle(gold.copy(alpha = 0.22f), 2.1.dp.toPx(), point)
            drawCircle(gold.copy(alpha = 0.055f), 7.dp.toPx(), point)
        }
        val progress = 0.5f + 0.5f * sin(angle * 2f + index * 1.4f)
        val head = pointAlongPolyline(points, progress)
        val tail = pointAlongPolyline(points, (progress - 0.08f).coerceAtLeast(0f))
        drawLine(Color.White.copy(alpha = 0.76f), tail, head, 1.8.dp.toPx())
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.95f), gold.copy(alpha = 0.48f), Color.Transparent),
                center = head,
                radius = 8.dp.toPx(),
            ),
            radius = 8.dp.toPx(),
            center = head,
        )
    }

    drawElectrocardiogramScan(
        progress = ecgScan,
        index = 0,
        angle = ecgScan * (PI * 2).toFloat(),
        pulse = pulse,
    )

    val columns = (size.width / matrixStep).toInt() + 2
    val rows = (size.height / matrixStep).toInt() + 2
    repeat(columns) { column ->
        repeat(rows) { row ->
            val x = column * matrixStep + matrixStep / 2f
            val y = row * matrixStep + matrixStep / 2f
            val diagonalWave = sin(angle + column * 0.43f - row * 0.24f)
            val scanGlow = beamPhases.maxOf { beamProgress ->
                val beamY = size.height * (0.04f + beamProgress * 0.92f)
                val distanceGlow = (1f - abs(y - beamY) / (48.dp.toPx())).coerceIn(0f, 1f)
                distanceGlow * sin((PI * beamProgress).toFloat()).coerceIn(0f, 1f)
            }
            val alpha = (0.10f + (diagonalWave + 1f) * 0.025f + scanGlow * 0.28f)
                .coerceIn(0.07f, 0.42f)
            val radius = if ((column + row) % 7 == 0) 1.35.dp.toPx() else 0.78.dp.toPx()
            drawCircle(gold.copy(alpha = alpha), radius, Offset(x, y))
        }
    }

    targets.forEachIndexed { index, target ->
        val targetPulse = (
            0.3f +
                0.4f * (0.5f + 0.5f * sin(angle * 3f + index)) +
                0.3f * pulse
            ).coerceIn(0.2f, 1f)
        drawTrackingTarget(target, targetPulse, index)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCoordinateConnection(
    start: Offset,
    end: Offset,
    phase: Float,
    seed: Int,
) {
    val delta = end - start
    if (delta.getDistance() < 12.dp.toPx()) return
    val gold = CircuitGold

    drawLine(
        color = gold.copy(alpha = 0.022f),
        start = start,
        end = end,
        strokeWidth = 2.4.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = gold.copy(alpha = 0.095f),
        start = start,
        end = end,
        strokeWidth = 0.55.dp.toPx(),
        cap = StrokeCap.Round,
    )

    repeat(3) { pulseIndex ->
        val progress = (phase + pulseIndex * 0.34f + seed * 0.07f) % 1f
        val fade = sin((PI * progress).toFloat()).coerceIn(0f, 1f)
        if (fade <= 0f) return@repeat
        val tailProgress = (progress - 0.10f).coerceAtLeast(0f)
        val tail = start + delta * tailProgress
        val head = start + delta * progress
        drawLine(
            color = gold.copy(alpha = 0.05f * fade),
            start = tail,
            end = head,
            strokeWidth = 2.1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.24f * fade),
            start = tail,
            end = head,
            strokeWidth = 0.7.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.54f * fade),
                    gold.copy(alpha = 0.20f * fade),
                    Color.Transparent,
                ),
                center = head,
                radius = 5.dp.toPx(),
            ),
            radius = 5.dp.toPx(),
            center = head,
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawElectrocardiogramScan(
    progress: Float,
    index: Int,
    angle: Float,
    pulse: Float,
) {
    val edgeFade = sin((PI * progress).toFloat()).coerceIn(0f, 1f)
    if (edgeFade <= 0f) return
    val baselineY = size.height * (0.04f + progress * 0.92f) +
        sin(angle * 3f + index * 1.1f) * 1.35.dp.toPx()
    val amplitude = 7.2.dp.toPx() * (0.82f + pulse * 0.18f) * if (index == 0) 1f else 0.78f
    val waveShift = (progress * 2f) % 1f
    val sampleCount = 168
    val wave = List(sampleCount + 1) { sample ->
        val x = sample.toFloat() / sampleCount
        val wavePhase = (x * 1.65f + waveShift) % 1f
        Offset(
            x = size.width * x,
            y = baselineY + ecgWaveValue(wavePhase) * amplitude,
        )
    }
    val path = Path().apply {
        wave.forEachIndexed { pointIndex, point ->
            if (pointIndex == 0) moveTo(point.x, point.y)
            else lineTo(point.x, point.y)
        }
    }

    drawPath(
        path = path,
        color = CircuitGold.copy(alpha = 0.045f * edgeFade),
        style = Stroke(width = 4.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = path,
        color = CircuitGold.copy(alpha = 0.27f * edgeFade),
        style = Stroke(width = 0.88.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.085f * edgeFade),
        style = Stroke(width = 0.34.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    repeat(2) { sparkIndex ->
        val sparkProgress = (
            progress * 3.0f +
                sparkIndex * 0.5f +
                index * 0.27f
            ) % 1f
        val sparkFade = sin((PI * sparkProgress).toFloat()).coerceIn(0f, 1f) * edgeFade
        if (sparkFade > 0f) {
            val spark = pointOnWaveAtX(wave, sparkProgress)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.90f * sparkFade),
                        CircuitGold.copy(alpha = 0.38f * sparkFade),
                        Color.Transparent,
                    ),
                    center = spark,
                    radius = 6.5.dp.toPx(),
                ),
                radius = 6.5.dp.toPx(),
                center = spark,
            )
        }
    }
}

private fun ecgWaveValue(phase: Float): Float {
    val value = phase.coerceIn(0f, 1f)
    for (index in 1 until EcgWaveX.size) {
        if (value <= EcgWaveX[index]) {
            val width = EcgWaveX[index] - EcgWaveX[index - 1]
            val fraction = if (width == 0f) 0f else (value - EcgWaveX[index - 1]) / width
            return EcgWaveY[index - 1] + (EcgWaveY[index] - EcgWaveY[index - 1]) * fraction
        }
    }
    return EcgWaveY.last()
}

private fun pointOnWaveAtX(points: List<Offset>, progress: Float): Offset {
    if (points.isEmpty()) return Offset.Zero
    if (points.size == 1) return points.first()
    val targetX = points.first().x + (points.last().x - points.first().x) * progress.coerceIn(0f, 1f)
    points.zipWithNext().forEach { (start, end) ->
        if (targetX <= end.x) {
            val width = end.x - start.x
            val fraction = if (width == 0f) 0f else ((targetX - start.x) / width).coerceIn(0f, 1f)
            return Offset(
                start.x + (end.x - start.x) * fraction,
                start.y + (end.y - start.y) * fraction,
            )
        }
    }
    return points.last()
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTrackingTarget(
    center: Offset,
    pulse: Float,
    index: Int,
) {
    val gold = CircuitGold
    val halfWidth = (27.dp.toPx() + pulse * 2.dp.toPx())
    val halfHeight = 18.dp.toPx()
    val corner = 7.dp.toPx()
    val left = (center.x - halfWidth).coerceIn(0f, size.width)
    val right = (center.x + halfWidth).coerceIn(0f, size.width)
    val top = (center.y - halfHeight).coerceIn(0f, size.height)
    val bottom = (center.y + halfHeight).coerceIn(0f, size.height)
    val rayAlpha = 0.16f + pulse * 0.16f
    val rayRadiusStart = 22.dp.toPx()
    val rayRadiusEnd = (42.dp.toPx() + pulse * 16.dp.toPx())

    repeat(12) { rayIndex ->
        val rayAngle = (rayIndex / 12f) * (PI * 2).toFloat() + index * 0.35f
        val direction = Offset(cos(rayAngle), sin(rayAngle))
        drawLine(
            color = gold.copy(alpha = if (rayIndex % 3 == 0) rayAlpha else rayAlpha * 0.42f),
            start = center + direction * rayRadiusStart,
            end = center + direction * rayRadiusEnd,
            strokeWidth = if (rayIndex % 3 == 0) 1.1.dp.toPx() else 0.65.dp.toPx(),
        )
    }

    drawRect(
        color = gold.copy(alpha = 0.08f),
        topLeft = Offset(left, top),
        size = Size(right - left, bottom - top),
        style = Stroke(0.65.dp.toPx()),
    )
    listOf(
        Offset(left, top) to Offset(left + corner, top),
        Offset(left, top) to Offset(left, top + corner),
        Offset(right, top) to Offset(right - corner, top),
        Offset(right, top) to Offset(right, top + corner),
        Offset(left, bottom) to Offset(left + corner, bottom),
        Offset(left, bottom) to Offset(left, bottom - corner),
        Offset(right, bottom) to Offset(right - corner, bottom),
        Offset(right, bottom) to Offset(right, bottom - corner),
    ).forEach { (start, end) ->
        drawLine(Color.White.copy(alpha = 0.76f), start, end, 1.25.dp.toPx())
    }
    drawLine(gold.copy(alpha = 0.32f), Offset(center.x - 5.dp.toPx(), center.y), Offset(center.x + 5.dp.toPx(), center.y), 0.8.dp.toPx())
    drawLine(gold.copy(alpha = 0.32f), Offset(center.x, center.y - 5.dp.toPx()), Offset(center.x, center.y + 5.dp.toPx()), 0.8.dp.toPx())
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.96f), gold.copy(alpha = 0.52f), Color.Transparent),
            center = center,
            radius = 10.dp.toPx(),
        ),
        radius = 10.dp.toPx(),
        center = center,
    )

    val xValue = ((center.x / size.width) * 99f).toInt().coerceIn(0, 99)
    val yValue = ((center.y / size.height) * 99f).toInt().coerceIn(0, 99)
    val paint = AndroidPaint().apply {
        isAntiAlias = true
        color = android.graphics.Color.argb(185, 255, 211, 78)
        textSize = 8.5.sp.toPx()
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        letterSpacing = 0.08f
    }
    val label = "X ${xValue.toString().padStart(2, '0')}  Y ${yValue.toString().padStart(2, '0')}"
    val labelX = (right - paint.measureText(label)).coerceAtLeast(ScreenPadding.toPx())
    val labelY = (bottom + 15.dp.toPx()).coerceAtMost(size.height - 4.dp.toPx())
    drawContext.canvas.nativeCanvas.drawText(label, labelX, labelY, paint)
}

private fun pointAlongPolyline(points: List<Offset>, progress: Float): Offset {
    if (points.isEmpty()) return Offset.Zero
    if (points.size == 1) return points.first()
    val lengths = points.zipWithNext().map { (start, end) -> (end - start).getDistance() }
    val total = lengths.sum().takeIf { it > 0f } ?: return points.first()
    var remaining = total * progress.coerceIn(0f, 1f)
    points.zipWithNext().forEachIndexed { index, (start, end) ->
        val length = lengths[index]
        if (remaining <= length) {
            val fraction = if (length == 0f) 0f else remaining / length
            return Offset(
                start.x + (end.x - start.x) * fraction,
                start.y + (end.y - start.y) * fraction,
            )
        }
        remaining -= length
    }
    return points.last()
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
                Header("订阅感兴趣的赛事", "订阅后可以在「我的」页面查看。")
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
