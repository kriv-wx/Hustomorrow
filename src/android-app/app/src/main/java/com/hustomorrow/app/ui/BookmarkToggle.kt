/*
From Uiverse.io by Galahhad - https://uiverse.io/Galahhad/mighty-warthog-42
MIT License, Copyright (c) Galahhad (Galahad)
*/

package com.hustomorrow.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.ui.theme.Gold
import com.hustomorrow.app.ui.theme.Muted
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun BookmarkToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    touchSize: Dp = 48.dp,
    description: String = "订阅",
    enabled: Boolean = true,
) {
    val gold = Gold
    val muted = Muted
    val fill by animateColorAsState(
        targetValue = when {
            checked -> gold
            else -> muted
        },
        animationSpec = tween(durationMillis = 240, delayMillis = if (checked) 260 else 0),
        label = "Bookmark fill",
    )
    val bookmarkScaleY = remember { Animatable(1f) }
    val ring = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    var previousChecked by remember { mutableStateOf(checked) }

    LaunchedEffect(checked) {
        val changed = checked != previousChecked
        previousChecked = checked
        if (checked && changed) {
            coroutineScope {
                launch {
                    bookmarkScaleY.animateTo(0.6f, tween(150, easing = FastOutSlowInEasing))
                    bookmarkScaleY.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
                }
                launch {
                    ring.snapTo(0f)
                    ring.animateTo(1f, tween(340, delayMillis = 250, easing = FastOutSlowInEasing))
                }
                launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(330, delayMillis = 250, easing = FastOutSlowInEasing))
                }
            }
        } else {
            bookmarkScaleY.snapTo(1f)
            ring.snapTo(0f)
            burst.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .size(touchSize)
            .semantics { contentDescription = description }
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                enabled = enabled,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(54.dp)) {
            if (ring.value > 0f) {
                drawCircle(
                    color = gold.copy(alpha = (1f - ring.value).coerceIn(0f, 1f)),
                    radius = 17.5.dp.toPx() * ring.value.coerceAtLeast(0.01f),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            if (burst.value > 0f) {
                val visible = if (burst.value < 0.55f) {
                    burst.value / 0.55f
                } else {
                    (1f - burst.value) / 0.45f
                }.coerceIn(0f, 1f)
                val distance = 17.dp.toPx() * burst.value
                val dotRadius = 2.1.dp.toPx()
                repeat(8) { index ->
                    val angle = Math.toRadians((index * 45).toDouble()).toFloat()
                    drawCircle(
                        color = gold.copy(alpha = visible),
                        radius = dotRadius,
                        center = center + Offset(
                            x = kotlin.math.cos(angle) * distance,
                            y = kotlin.math.sin(angle) * distance,
                        ),
                    )
                }
            }
        }
        Canvas(
            Modifier
                .size(iconSize)
                .graphicsLayer { scaleY = bookmarkScaleY.value },
        ) {
            val unit = size.minDimension / 32f
            val path = Path().apply {
                moveTo(27f * unit, 4f * unit)
                lineTo(27f * unit, 31f * unit)
                cubicTo(
                    27f * unit, 31.9f * unit,
                    26.1f * unit, 32.5f * unit,
                    25.375f * unit, 31.781f * unit,
                )
                lineTo(16f * unit, 24.281f * unit)
                lineTo(6.625f * unit, 31.781f * unit)
                cubicTo(
                    6.25f * unit, 32.1f * unit,
                    5.75f * unit, 32.25f * unit,
                    5f * unit, 31f * unit,
                )
                lineTo(5f * unit, 4f * unit)
                cubicTo(
                    5f * unit, 1.8f * unit,
                    6.8f * unit, 0f,
                    9f * unit, 0f,
                )
                lineTo(23f * unit, 0f)
                cubicTo(
                    25.2f * unit, 0f,
                    27f * unit, 1.8f * unit,
                    27f * unit, 4f * unit,
                )
                close()
            }
            drawPath(path, color = if (checked) fill else muted)
        }
    }
}
