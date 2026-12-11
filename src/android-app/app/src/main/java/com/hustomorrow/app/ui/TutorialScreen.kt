package com.hustomorrow.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import com.hustomorrow.app.R
import com.hustomorrow.app.ui.theme.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private enum class TutorialArt { Discover, Subscribe, Team, Share, Finish }

private data class TutorialChapter(
    val title: String,
    val description: String,
    val art: TutorialArt,
)

private val TutorialChapters = listOf(
    TutorialChapter(
        title = "发现机会",
        description = "把赛事、导师和组织汇聚在一处，快速找到适合你的方向。",
        art = TutorialArt.Discover,
    ),
    TutorialChapter(
        title = "订阅提醒",
        description = "订阅感兴趣的赛事，重要截止时间会自动提醒。",
        art = TutorialArt.Subscribe,
    ),
    TutorialChapter(
        title = "组队协作",
        description = "发布队伍招募或队友自荐，让合适的人主动找到你。",
        art = TutorialArt.Team,
    ),
    TutorialChapter(
        title = "经验分享",
        description = "记录比赛经验、收藏灵感，也让成长被更多同学看见。",
        art = TutorialArt.Share,
    ),
    TutorialChapter(
        title = "让我们开始吧",
        description = "你的校园机会地图已经准备好。",
        art = TutorialArt.Finish,
    ),
)

@Composable
internal fun TutorialScreen(
    onFinish: () -> Unit,
    reviewMode: Boolean = false,
) {
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(PaleGold.copy(alpha = 0.58f), Cream, Cream))
        )
    ) {
        val compact = maxHeight < 720.dp
        Column(
            Modifier.fillMaxSize()
                .padding(horizontal = 22.dp)
                .padding(top = if (compact) 10.dp else 16.dp, bottom = 10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().height(50.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("新手教程", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${selectedIndex + 1} / ${TutorialChapters.size}",
                        color = Muted,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onFinish) {
                    Text(
                        if (reviewMode) "关闭" else "跳过",
                        color = Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            AnimatedContent(
                targetState = selectedIndex,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (
                        fadeIn(tween(280)) +
                            slideInHorizontally(tween(380, easing = FastOutSlowInEasing)) {
                                direction * it / 7
                            }
                        ).togetherWith(
                        fadeOut(tween(180)) +
                            slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) {
                                -direction * it / 10
                            }
                    )
                },
                label = "Tutorial preview",
            ) { index ->
                TutorialPreview(TutorialChapters[index], compact)
            }
            ArcChapterList(
                chapters = TutorialChapters,
                selectedIndex = selectedIndex,
                onSelect = { selectedIndex = it },
                onFinish = onFinish,
                modifier = Modifier.fillMaxWidth().height(if (compact) 158.dp else 184.dp),
            )
        }
    }
}

@Composable
private fun TutorialPreview(chapter: TutorialChapter, compact: Boolean) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().weight(1f)
                .shadow(10.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFE7A2),
                            Color(0xFFFFF4D6),
                            Paper,
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(30.dp))
        ) {
            TutorialDotField(Modifier.matchParentSize())
            Box(
                Modifier.fillMaxSize().padding(
                    horizontal = if (compact) 16.dp else 22.dp,
                    vertical = if (compact) 14.dp else 20.dp,
                ),
                contentAlignment = Alignment.Center,
            ) {
                when (chapter.art) {
                    TutorialArt.Finish -> TutorialFinishArtwork(Modifier.fillMaxSize())
                    else -> TutorialPhoneArtwork(chapter.art, Modifier.fillMaxSize())
                }
            }
        }
        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        Text(
            chapter.description,
            Modifier.fillMaxWidth(0.9f),
            color = Muted,
            fontSize = if (compact) 12.sp else 13.sp,
            lineHeight = if (compact) 18.sp else 20.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (compact) 2.dp else 5.dp))
    }
}

@Composable
private fun TutorialDotField(modifier: Modifier) {
    val gold = Gold
    val sweep = rememberGoldSweep(millis = 7_200)
    val angle = sweep * (PI * 2).toFloat()
    Canvas(modifier) {
        val step = 24.dp.toPx()
        var column = 0
        var x = step / 2f
        while (x < size.width) {
            var row = 0
            var y = step / 2f
            while (y < size.height) {
                val wave = (sin(angle + column * 0.38f - row * 0.22f) + 1f) * 0.5f
                drawCircle(
                    color = gold.copy(alpha = 0.035f + wave * 0.10f),
                    radius = if ((column + row) % 6 == 0) 1.1.dp.toPx() else 0.65.dp.toPx(),
                    center = Offset(x, y),
                )
                y += step
                row += 1
            }
            x += step
            column += 1
        }
    }
}

@Composable
private fun TutorialPhoneArtwork(art: TutorialArt, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val dense = maxHeight < 285.dp
        val phoneWidth = minOf(maxWidth * 0.78f, 286.dp)
        val phoneHeight = minOf(maxHeight * 0.91f, 342.dp)
        Column(
            Modifier.width(phoneWidth).height(phoneHeight)
                .shadow(9.dp, RoundedCornerShape(25.dp))
                .clip(RoundedCornerShape(25.dp))
                .background(Paper)
                .border(1.dp, Edge, RoundedCornerShape(25.dp))
                .padding(if (dense) 12.dp else 15.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).background(Gold, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(
                    when (art) {
                        TutorialArt.Discover -> "HUSTOMORROW"
                        TutorialArt.Subscribe -> "我的订阅"
                        TutorialArt.Team -> "组队广场"
                        TutorialArt.Share -> "经验分享"
                        TutorialArt.Finish -> ""
                    },
                    color = Ink,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(7.dp).background(Edge, CircleShape))
            }
            Spacer(Modifier.height(if (dense) 8.dp else 11.dp))
            when (art) {
                TutorialArt.Discover -> DiscoverTutorialScene(dense)
                TutorialArt.Subscribe -> SubscribeTutorialScene(dense)
                TutorialArt.Team -> TeamTutorialScene(dense)
                TutorialArt.Share -> ShareTutorialScene(dense)
                TutorialArt.Finish -> Unit
            }
        }
    }
}

@Composable
private fun DiscoverTutorialScene(dense: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(if (dense) 32.dp else 38.dp)
            .background(Cream, RoundedCornerShape(12.dp))
            .border(1.dp, Edge, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.size(15.dp), tint = Gold)
        Spacer(Modifier.width(6.dp))
        Text("搜索赛事、导师或组织", color = Muted, fontSize = 9.sp)
    }
    Spacer(Modifier.height(if (dense) 8.dp else 11.dp))
    TutorialEventMiniCard("挑战杯", "创新创业 · 校级", Icons.Rounded.EmojiEvents, "热门")
    Spacer(Modifier.height(if (dense) 6.dp else 9.dp))
    TutorialEventMiniCard("互联网+", "团队竞赛 · 报名中", Icons.Rounded.CalendarMonth, "即将截止")
}

@Composable
private fun SubscribeTutorialScene(dense: Boolean) {
    Column(
        Modifier.fillMaxWidth().background(PaleGold.copy(alpha = 0.62f), RoundedCornerShape(18.dp))
            .border(1.dp, Gold.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
            .padding(if (dense) 10.dp else 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(if (dense) 32.dp else 38.dp)
                    .background(Gold, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(19.dp), tint = OnGold)
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("挑战杯", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("距离报名截止还有 12 天", color = Muted, fontSize = 8.sp)
            }
            Box(
                Modifier.size(28.dp).background(Paper, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp), tint = Gold)
            }
        }
        Spacer(Modifier.height(if (dense) 7.dp else 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TutorialTag("已订阅")
            TutorialTag("截止前提醒")
        }
    }
    Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
    Row(
        Modifier.fillMaxWidth().background(Cream, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = if (dense) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).background(SoftGold, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Notifications, null, Modifier.size(16.dp), tint = Brown)
        }
        Spacer(Modifier.width(8.dp))
        Text("重要节点，我们会在截止前提醒你", color = Muted, fontSize = 8.5.sp)
    }
}

@Composable
private fun TeamTutorialScene(dense: Boolean) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("陈", "林", "周").forEachIndexed { index, initial ->
            Box(
                Modifier.offset(x = (index * 11).dp)
                    .size(if (dense) 38.dp else 44.dp)
                    .background(
                        listOf(Gold, SoftGold, PaleGold)[index],
                        CircleShape,
                    )
                    .border(2.dp, Paper, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(initial, color = Brown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text("队伍已集齐", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("4 / 4", color = Brown, fontSize = 10.sp)
        }
    }
    Spacer(Modifier.height(if (dense) 9.dp else 13.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TutorialTag("产品 × 1")
        TutorialTag("前端 × 2")
        TutorialTag("设计 × 1")
    }
    Spacer(Modifier.height(if (dense) 9.dp else 13.dp))
    Column(
        Modifier.fillMaxWidth().background(Cream, RoundedCornerShape(15.dp))
            .padding(if (dense) 9.dp else 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Groups, null, Modifier.size(17.dp), tint = Brown)
            Spacer(Modifier.width(7.dp))
            Text("正在寻找下一位队友", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("查看", color = Brown, fontSize = 9.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(4) { index ->
                Box(
                    Modifier.weight(1f).height(5.dp)
                        .background(if (index < 3) Gold else Edge, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun ShareTutorialScene(dense: Boolean) {
    Column(
        Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(18.dp))
            .border(1.dp, Edge, RoundedCornerShape(18.dp))
            .padding(if (dense) 11.dp else 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp), tint = Gold)
            Spacer(Modifier.width(7.dp))
            Text("第一次带队参赛，我学会了什么", color = Ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        repeat(3) { index ->
            Box(
                Modifier.fillMaxWidth(if (index == 2) 0.62f else 1f)
                    .height(5.dp).background(Edge.copy(alpha = 0.8f), CircleShape)
            )
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TutorialTag("竞赛复盘")
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.Favorite, null, Modifier.size(16.dp), tint = Color(0xFFE65B77))
            Spacer(Modifier.width(4.dp))
            Text("128", color = Muted, fontSize = 9.sp)
        }
    }
    Spacer(Modifier.height(if (dense) 8.dp else 11.dp))
    Row(
        Modifier.fillMaxWidth().background(PaleGold.copy(alpha = 0.55f), RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = if (dense) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("分享你的经验，帮助下一位出发的人", color = Brown, fontSize = 9.sp)
        Spacer(Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(15.dp), tint = Brown)
    }
}

@Composable
private fun TutorialEventMiniCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String,
) {
    Row(
        Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(15.dp))
            .border(1.dp, Edge, RoundedCornerShape(15.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).background(PaleGold, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = Brown)
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 8.sp)
        }
        Text(
            badge,
            Modifier.background(SoftGold.copy(alpha = 0.72f), CircleShape)
                .padding(horizontal = 7.dp, vertical = 4.dp),
            color = Brown,
            fontSize = 7.5.sp,
        )
    }
}

@Composable
private fun TutorialTag(text: String) {
    Text(
        text,
        Modifier.background(PaleGold, CircleShape).padding(horizontal = 7.dp, vertical = 4.dp),
        color = Brown,
        fontSize = 8.sp,
        maxLines = 1,
    )
}

@Composable
private fun TutorialFinishArtwork(modifier: Modifier) {
    val brown = Brown
    val orbit = rememberGoldSweep(millis = 5_600)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val logoSize = minOf(maxWidth * 0.50f, maxHeight * 0.62f, 190.dp)
        val angle = orbit * (PI * 2).toFloat()
        Canvas(Modifier.size(logoSize * 1.46f)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            listOf(0.34f, 0.43f, 0.50f).forEachIndexed { index, radiusScale ->
                drawCircle(
                    color = brown.copy(alpha = 0.13f + index * 0.035f),
                    radius = size.minDimension * radiusScale,
                    center = center,
                    style = Stroke(width = (1.1f - index * 0.12f).dp.toPx()),
                )
            }
            listOf(0.34f to 0f, 0.43f to 2.1f, 0.50f to 4.2f).forEach { (radiusScale, offset) ->
                val theta = angle + offset
                drawCircle(
                    color = Color.White,
                    radius = 3.6.dp.toPx(),
                    center = Offset(
                        center.x + cos(theta) * size.minDimension * radiusScale,
                        center.y + sin(theta) * size.minDimension * radiusScale,
                    ),
                )
            }
        }
        Box(
            Modifier.size(logoSize)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFFFF6D2), Gold, Color(0xFFF1BD35))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.82f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "Hustomorrow Logo",
                Modifier.fillMaxSize().padding(logoSize * 0.14f),
            )
        }
    }
}

@Composable
private fun ArcChapterList(
    chapters: List<TutorialChapter>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gold = Gold
    val brown = Brown
    val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        animatedIndex.animateTo(
            selectedIndex.toFloat(),
            animationSpec = tween(380, easing = FastOutSlowInEasing),
        )
    }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(
        modifier.clipToBounds().pointerInput(selectedIndex, chapters.size) {
            detectHorizontalDragGestures(
                onDragStart = { dragDistance = 0f },
                onDragCancel = { dragDistance = 0f },
                onDragEnd = {
                    val threshold = 34.dp.toPx()
                    when {
                        dragDistance < -threshold -> onSelect(minOf(selectedIndex + 1, chapters.lastIndex))
                        dragDistance > threshold -> onSelect(maxOf(selectedIndex - 1, 0))
                    }
                    dragDistance = 0f
                },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    dragDistance += amount
                },
            )
        }
    ) {
        val centerX = maxWidth / 2f
        val labelWidth = 154.dp
        Canvas(Modifier.fillMaxSize()) {
            val arc = Path().apply {
                moveTo(0f, size.height * 0.36f)
                quadraticTo(
                    size.width * 0.5f,
                    size.height * 1.05f,
                    size.width,
                    size.height * 0.36f,
                )
            }
            drawPath(
                arc,
                brown.copy(alpha = 0.14f),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
            )
            val glowArc = Path().apply {
                moveTo(size.width * 0.12f, size.height * 0.46f)
                quadraticTo(
                    size.width * 0.5f,
                    size.height * 0.92f,
                    size.width * 0.88f,
                    size.height * 0.46f,
                )
            }
            drawPath(
                glowArc,
                gold.copy(alpha = 0.10f),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
            )
            chapters.indices.forEach { index ->
                val offset = index - animatedIndex.value
                if (abs(offset) <= 2.2f) {
                    val x = size.width / 2f + offset * 88.dp.toPx()
                    val normalizedX = ((x - size.width / 2f) / (size.width / 2f)).coerceIn(-1f, 1f)
                    val y = size.height * 0.36f + (1f - normalizedX * normalizedX) * size.height * 0.255f
                    drawCircle(
                        color = if (index == selectedIndex) gold else brown.copy(alpha = 0.28f),
                        radius = if (index == selectedIndex) 3.5.dp.toPx() else 2.dp.toPx(),
                        center = Offset(x, y + 25.dp.toPx()),
                    )
                }
            }
        }

        chapters.forEachIndexed { index, chapter ->
            val offset = index - animatedIndex.value
            if (abs(offset) <= 2.15f) {
                val x = centerX + offset * 88.dp
                val normalizedX = ((x - centerX) / (maxWidth / 2f)).coerceIn(-1f, 1f)
                val y = maxHeight * 0.36f +
                    (1f - normalizedX * normalizedX) * maxHeight * 0.255f -
                    20.dp
                val selected = index == selectedIndex
                val distance = abs(offset)
                Box(
                    Modifier.width(labelWidth)
                        .offset(x = x - labelWidth / 2f, y = y)
                        .graphicsLayer {
                            alpha = (1f - distance * 0.27f).coerceIn(0.24f, 1f)
                            scaleX = (1f - distance * 0.06f).coerceAtLeast(0.84f)
                            scaleY = scaleX
                        }
                        .clip(CircleShape)
                        .background(if (selected) Gold.copy(alpha = 0.22f) else Color.Transparent)
                        .then(
                            if (selected) Modifier.border(
                                1.dp,
                                Gold.copy(alpha = 0.58f),
                                CircleShape,
                            ) else Modifier
                        )
                        .clickable(role = Role.Tab) {
                            when {
                                index != selectedIndex -> onSelect(index)
                                index == chapters.lastIndex -> onFinish()
                                else -> onSelect(minOf(index + 1, chapters.lastIndex))
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            chapter.title,
                            color = if (selected) Ink else Muted,
                            fontSize = if (selected) 15.sp else 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                        if (selected && index == chapters.lastIndex) {
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                Modifier.size(16.dp),
                                tint = Brown,
                            )
                        }
                    }
                }
            }
        }
    }
}
