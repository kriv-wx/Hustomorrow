package com.hustomorrow.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.R
import com.hustomorrow.app.ui.viewmodel.AccountState
import com.hustomorrow.app.ui.viewmodel.ListState
import com.hustomorrow.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val ScreenPadding = 24.dp
val CardShape = RoundedCornerShape(20.dp)
enum class NotificationKind { Event, Team, Experience }
sealed interface NotificationTarget {
    data class Event(val id: Long) : NotificationTarget
    data class Team(val id: Long) : NotificationTarget
    data class TeamDashboard(val id: Long) : NotificationTarget
    data class Experience(val id: Long) : NotificationTarget
}
data class AppNotification(
    val key: String,
    val title: String,
    val body: String,
    val kind: NotificationKind,
    val target: NotificationTarget,
)
val LocalAvatarNotificationDot = staticCompositionLocalOf { false }

@Composable
fun Title(text: String, size: Int = 32) {
    Text(text, color = Ink, fontSize = size.sp, lineHeight = (size + 9).sp, fontWeight = FontWeight.Bold)
}

@Composable
fun Caption(text: String) {
    Text(text, color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
}

@Composable
fun SectionTitle(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        Box(
            Modifier.offset(x = -ScreenPadding)
                .width(108.dp + ScreenPadding)
                .height(1.dp)
                .background(Edge)
        )
    }
}

@Composable
fun Header(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Title(title)
        Caption(subtitle)
    }
}

@Composable
fun BackUTurnIcon(modifier: Modifier = Modifier) {
    val ink = Ink
    Canvas(modifier.semantics { contentDescription = "返回" }) {
        val stroke = 2.4.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.32f, size.height * 0.28f)
            lineTo(size.width * 0.60f, size.height * 0.28f)
            cubicTo(
                size.width * 0.82f,
                size.height * 0.28f,
                size.width * 0.82f,
                size.height * 0.72f,
                size.width * 0.60f,
                size.height * 0.72f,
            )
            lineTo(size.width * 0.27f, size.height * 0.72f)
        }
        drawPath(
            path,
            color = ink,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = ink,
            start = Offset(size.width * 0.27f, size.height * 0.28f),
            end = Offset(size.width * 0.44f, size.height * 0.17f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = ink,
            start = Offset(size.width * 0.27f, size.height * 0.28f),
            end = Offset(size.width * 0.44f, size.height * 0.39f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun DetailBar(title: String, onBack: () -> Unit, refresh: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
            BackUTurnIcon(Modifier.size(26.dp))
        }
        Spacer(Modifier.width(4.dp))
        Text(title, Modifier.weight(1f), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (refresh != null) IconButton(onClick = refresh) {
            Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
        }
    }
}

@Composable
fun Ginkgo(size: Dp) {
    Image(painterResource(R.drawable.ginkgo), null, Modifier.size(size).clip(CircleShape))
}

@Composable
fun ProfileAvatarButton(
    account: AccountState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
) {
    val label = account.user?.nickname?.takeIf { it.isNotBlank() }
        ?: account.user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        ?: "Hustomorrow 用户"
    val initial = label.firstOrNull()?.uppercaseChar()?.toString() ?: "H"
    Box(
        modifier.size(size).clip(CircleShape)
            .border(1.dp, Edge, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "打开我的侧边栏" },
        contentAlignment = Alignment.Center,
    ) {
        UserAvatar(
            avatarData = account.user?.avatar_data,
            fallbackText = initial,
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            fontSize = (size.value * 0.39f).sp,
        )
        if (LocalAvatarNotificationDot.current) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 1.dp, y = (-1).dp)
                    .size(11.dp).background(MaterialTheme.colorScheme.error, CircleShape)
                    .border(2.dp, Paper, CircleShape),
            )
        }
    }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = Paper,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val bordered = if (color == Paper) BorderStroke(1.dp, Edge) else null
    if (onClick == null) {
        Surface(modifier = modifier.fillMaxWidth(), color = color, shape = CardShape, border = bordered, content = content)
    } else {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), color = color, shape = CardShape, border = bordered, content = content)
    }
}

@Composable
fun Badge(text: String, color: Color = PaleGold) {
    Text(text, Modifier.background(color, CircleShape).padding(horizontal = 13.dp, vertical = 6.dp),
        color = Brown, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "Chip selection")
    Box(
        Modifier.heightIn(min = 44.dp).clip(CircleShape).selectable(selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, Modifier.background(lerp(Paper, SoftGold, selection), CircleShape)
                .border(1.dp, lerp(Edge, SoftGold, selection), CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
            color = lerp(Muted, Ink, selection), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
        )
    }
}

@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    arrow: Boolean = false,
) {
    val shape = RoundedCornerShape(16.dp)
    val sheen = primary && enabled
    val sweep = rememberButtonSheen()
    Button(
        onClick,
        modifier.heightIn(min = 52.dp).then(
            if (sheen) Modifier.shadow(5.dp, shape).goldSheen(sweep, shape, Gold) else Modifier,
        ),
        enabled = enabled,
        shape = shape,
        border = if (primary) null else BorderStroke(1.dp, Edge),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (sheen) Color.Transparent else if (primary) Gold else Paper,
            contentColor = if (primary) OnGold else Ink,
            disabledContainerColor = Edge,
            disabledContentColor = Muted,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (arrow) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp))
        }
    }
}

@Composable
private fun rememberButtonSheen(): Float {
    val transition = rememberInfiniteTransition(label = "Button sheen")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 2800
                0f at 0 using LinearEasing
                1f at 1600 using LinearEasing
                1f at 2800
            },
        ),
        label = "Button sheen value",
    )
    return sweep
}

private fun Modifier.goldSheen(sweep: Float, shape: Shape, gold: Color): Modifier = clip(shape).drawBehind {
    drawRect(Brush.horizontalGradient(listOf(Color(0xFFFFE08A), gold, Color(0xFFFFC53A))))
    val stripe = size.width * 0.32f
    val left = -stripe + sweep * (size.width + stripe)
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color(0xFFFFF8DE), Color.Transparent),
            startX = left,
            endX = left + stripe,
        ),
        topLeft = Offset(left, 0f),
        size = Size(stripe, size.height),
    )
}

@Composable
fun SearchField(query: String, placeholder: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    BasicTextField(
        value = query, onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        singleLine = true, textStyle = TextStyle(color = Ink, fontSize = 14.sp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        cursorBrush = SolidColor(Gold),
        decorationBox = { inner ->
            Row(
                Modifier.background(Paper, RoundedCornerShape(14.dp))
                    .border(1.dp, Edge, RoundedCornerShape(14.dp)).heightIn(min = 48.dp)
                    .padding(start = 14.dp, end = if (query.isEmpty()) 14.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, Modifier.size(21.dp), tint = Gold)
                Spacer(Modifier.width(9.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(placeholder, color = Muted, fontSize = 12.sp)
                    inner()
                }
                if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Rounded.Close, "清除搜索", Modifier.size(19.dp), tint = Muted)
                }
            }
        },
    )
}

@Composable
fun ChoiceCard(
    title: String,
    subtitle: String?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "Card selection")
    Surface(
        modifier = modifier.fillMaxWidth().clip(CardShape).selectable(selected, role = Role.Checkbox, onClick = onClick),
        shape = CardShape,
        color = lerp(Paper, PaleGold, selection),
        border = BorderStroke(1.dp, lerp(Edge, PaleGold, selection)),
    ) {
        Row(
            Modifier.heightIn(min = 65.dp).padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                if (!subtitle.isNullOrBlank()) Text(subtitle, fontSize = 12.sp, lineHeight = 17.sp, color = Muted)
            }
            val shape = RoundedCornerShape(7.dp)
            Box(
                Modifier.size(23.dp).background(lerp(Paper, Gold, selection), shape).border(1.dp, Edge, shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check, null, Modifier.size(16.dp).graphicsLayer {
                        alpha = selection
                        scaleX = 0.7f + 0.3f * selection
                        scaleY = scaleX
                    }, tint = OnGold,
                )
            }
        }
    }
}

@Composable
fun SubscriptionChoiceCard(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = if (checked) PaleGold else Paper,
        border = BorderStroke(1.dp, if (checked) Gold else Edge),
    ) {
        Row(
            Modifier.heightIn(min = 70.dp).padding(start = 15.dp, end = 7.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink, lineHeight = 21.sp)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, fontSize = 12.sp, lineHeight = 17.sp, color = Muted)
                }
            }
            BookmarkToggle(
                checked = checked,
                onCheckedChange = onCheckedChange,
                iconSize = 22.dp,
                description = if (checked) "取消订阅 $title" else "订阅 $title",
            )
        }
    }
}

@Composable
fun RowCard(
    title: String,
    subtitle: String?,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    minHeight: Dp = 95.dp,
    modifier: Modifier = Modifier,
    bookmark: (@Composable () -> Unit)? = null,
) {
    Panel(modifier, onClick = onClick) {
        Box(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = minHeight)
                    .padding(start = 13.dp, end = if (bookmark == null) 7.dp else 45.dp, top = 13.dp, bottom = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(3.dp).height(22.dp).background(Gold, CircleShape))
                leading()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
                    if (!subtitle.isNullOrBlank()) {
                        Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                            maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (bookmark != null) {
                Box(Modifier.align(Alignment.TopEnd)) { bookmark() }
                Icon(
                    Icons.Rounded.ChevronRight,
                    null,
                    Modifier.align(Alignment.BottomEnd).padding(end = 9.dp, bottom = 9.dp).size(18.dp),
                    tint = Brown,
                )
            } else {
                Icon(
                    Icons.Rounded.ChevronRight,
                    null,
                    Modifier.align(Alignment.CenterEnd).padding(end = 9.dp).size(18.dp),
                    tint = Brown,
                )
            }
        }
    }
}

@Composable
fun IconTile(icon: ImageVector, color: Color = PaleGold, size: Dp = 45.dp) {
    Box(Modifier.size(size).background(color, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.49f), tint = Brown)
    }
}

@Composable
fun InlineState(text: String, retry: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Caption(text)
        if (retry != null) TextButton(onClick = retry) { Text("重试") }
    }
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(24.dp), color = Brown, strokeWidth = 2.dp)
    }
}

@Composable
fun ScrollToTopButton(
    state: LazyListState,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val visible by remember(state) {
        derivedStateOf {
            state.firstVisibleItemIndex >= 2 || state.firstVisibleItemScrollOffset > 360
        }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(160)) + scaleIn(tween(180), initialScale = 0.78f),
        exit = fadeOut(tween(130)) + scaleOut(tween(150), targetScale = 0.82f),
    ) {
        Surface(
            onClick = { scope.launch { state.animateScrollToItem(0) } },
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = Gold,
            contentColor = OnGold,
            shadowElevation = 8.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.KeyboardArrowUp, "返回顶端", Modifier.size(25.dp))
            }
        }
    }
}

fun LazyListScope.pageFooter(
    list: ListState<*>,
    empty: String,
    state: LazyListState,
    more: () -> Unit,
    showEndHint: Boolean = true,
) {
    val showFooter = list.loading || list.error != null || list.hasMore ||
        (empty.isNotBlank() && !list.loading) ||
        (showEndHint && !list.hasMore && list.items.isNotEmpty() && !list.loading)
    if (!showFooter) return
    item(key = "page-footer") {
        var lastAutoLoadSize by remember { mutableIntStateOf(-1) }
        val atEnd by remember {
            derivedStateOf {
                val info = state.layoutInfo
                val footerVisible = info.visibleItemsInfo.any { it.key == "page-footer" }
                val scrolled = state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 24
                footerVisible && scrolled
            }
        }
        LaunchedEffect(atEnd, list.loading, list.hasMore, list.items.size, list.error) {
            if (!atEnd || list.loading || list.error != null || !list.hasMore || list.items.isEmpty()) {
                return@LaunchedEffect
            }
            if (lastAutoLoadSize == list.items.size) return@LaunchedEffect
            lastAutoLoadSize = list.items.size
            delay(700)
            more()
        }
        when {
            list.error != null -> InlineState(list.error, more)
            list.loading && list.items.isNotEmpty() -> LoadingDots()
            list.loading -> Loading()
            list.items.isEmpty() && empty.isNotBlank() -> InlineState(empty)
            list.items.isNotEmpty() && !list.hasMore -> {
                if (showEndHint) EndOfListHint()
            }
        }
    }
}

@Composable
internal fun EndOfListHint() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f), color = Edge)
        Text(
            "已经到底了",
            color = Muted,
            fontSize = 10.sp,
        )
        HorizontalDivider(Modifier.weight(1f), color = Edge)
    }
}

@Composable
private fun LoadingDots() {
    val transition = rememberInfiniteTransition(label = "Loading dots")
    val tick by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "Loading dots tick",
    )
    Row(
        Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        repeat(3) { index ->
            val distance = kotlin.math.abs(tick - index).let { raw -> minOf(raw, 3f - raw) }
            val scale = 0.55f + (1f - (distance / 1.5f).coerceIn(0f, 1f)) * 0.7f
            Box(Modifier.size(9.dp).scale(scale).background(Brown, CircleShape))
        }
    }
}
