package com.hustomorrow.app.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.ui.navigation.Screen

internal val Screen.depth: Int
    get() = when (this) {
        Screen.Welcome -> 0
        Screen.Tutorial -> 1
        Screen.TutorialReview -> 4
        is Screen.Setup -> if (editing) 4 else step
        Screen.Main -> 3
        is Screen.Feedback -> 5
        is Screen.Event, is Screen.MentorInfo, is Screen.ClubInfo, Screen.ProfileEdit,
        Screen.Settings, Screen.Notifications, Screen.Announcements, Screen.NameCards,
        is Screen.ExperienceEditor, is Screen.AnnouncementDetail,
        Screen.TeamCreate, is Screen.TeamEditor, is Screen.EmailLogin -> 4
        is Screen.TeamDashboard, is Screen.TeamDetail -> 5
        is Screen.ExperienceDetail -> 5
        is Screen.ResumeEditor, Screen.DiscoveryMine -> 4
        is Screen.ResumeDetail -> 5
        is Screen.EmailCode -> 5
    }

internal fun pageTransition(forward: Boolean, tab: Boolean = false): ContentTransform {
    val direction = if (forward) 1 else -1
    val widthDivisor = if (tab) 4 else 10
    val enter = fadeIn(tween(if (tab) 420 else 180)) +
        slideInHorizontally(tween(if (tab) 640 else 260, easing = FastOutSlowInEasing)) { direction * it / widthDivisor }
    val exit = fadeOut(tween(if (tab) 360 else 150)) +
        slideOutHorizontally(tween(if (tab) 560 else 200, easing = FastOutSlowInEasing)) { -direction * it / widthDivisor }
    return enter togetherWith exit
}

// AnimatedContent keeps its outgoing page composed until the transition finishes.
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.activePage(active: Boolean): Modifier =
    if (active) this else clearAndSetSemantics { invisibleToUser() }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }

@Composable
internal fun rememberGoldSweep(reverse: Boolean = false, millis: Int = if (reverse) 3200 else 2400): Float {
    val transition = rememberInfiniteTransition(label = "Gold sweep")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(millis, easing = LinearEasing),
            repeatMode = if (reverse) RepeatMode.Reverse else RepeatMode.Restart,
        ),
        label = "Gold sweep value",
    )
    return sweep
}

@Composable
internal fun Modifier.reveal(delayMillis: Int = 0): Modifier {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(280, delayMillis = delayMillis, easing = FastOutSlowInEasing),
        label = "Content reveal",
    )
    return graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 16.dp.toPx()
        val scale = 0.95f + progress * 0.05f
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(0.5f, 0.15f)
    }
}

@Composable
internal fun Modifier.staggeredReveal(
    index: Int,
    key: Any? = null,
    delayStepMillis: Int = 28,
): Modifier {
    var visible by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { visible = true }
    val delay = minOf(index, 4) * delayStepMillis
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = 320,
            delayMillis = delay,
            easing = FastOutSlowInEasing,
        ),
        label = "Staggered card spread",
    )
    return graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 18.dp.toPx()
        val scale = 0.95f + progress * 0.05f
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(0.5f, 0.08f)
    }
}
