package com.hustomorrow.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.zIndex
import com.hustomorrow.app.ui.theme.Edge
import com.hustomorrow.app.ui.theme.Gold
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.OnGold
import com.hustomorrow.app.ui.theme.PaleGold
import com.hustomorrow.app.ui.theme.Paper

internal data class FilterMenuSection(
    val title: String,
    val options: List<Pair<String, String>>,
    val selected: Set<String>,
    val multiSelect: Boolean = true,
    val onToggle: (String) -> Unit,
    val onClear: () -> Unit,
)

@Composable
internal fun FilterDropdownOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    topPadding: Dp,
    toggleTopPadding: Dp,
    toggleEndPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val statusBarHeight = with(density) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    BoxWithConstraints(modifier.fillMaxSize().zIndex(20f)) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(120)),
        ) {
            Box(
                Modifier.offset(y = -statusBarHeight)
                    .width(maxWidth)
                    .height(maxHeight + statusBarHeight)
                    .background(Color.Black.copy(alpha = 0.20f))
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(100)),
        ) {
            Box(
                Modifier.fillMaxSize().clickable(onClick = onDismiss)
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.TopCenter)
                .padding(top = topPadding, start = 12.dp, end = 12.dp),
            enter = expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = tween(240),
            ) + fadeIn(tween(160)),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = tween(180),
            ) + fadeOut(tween(120)),
        ) {
            content()
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.TopEnd)
                .padding(top = toggleTopPadding, end = toggleEndPadding)
                .zIndex(30f),
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(100)),
        ) {
            Box(
                Modifier.size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Gold)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.FilterAlt,
                    contentDescription = "收起筛选",
                    Modifier.size(20.dp),
                    tint = OnGold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompactFilterPanel(
    sortOptions: List<Pair<String, String>>,
    selectedSort: String,
    onSort: (String) -> Unit,
    sections: List<FilterMenuSection>,
    onReset: () -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().height(380.dp)
            .shadow(16.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(16.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
    ) {
        Column(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (sortOptions.isNotEmpty()) {
                    FilterMenuGroup(
                        title = "排序依据",
                        options = sortOptions,
                        selected = setOf(selectedSort),
                        multiSelect = false,
                        onToggle = onSort,
                        onClear = {},
                    )
                }
                sections.forEach { section ->
                    FilterMenuGroup(
                        title = section.title,
                        options = section.options,
                        selected = section.selected,
                        multiSelect = section.multiSelect,
                        onToggle = section.onToggle,
                        onClear = section.onClear,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    Modifier.weight(1f).height(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Edge.copy(alpha = 0.52f))
                        .clickable(onClick = onReset),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("重置选项", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    Modifier.weight(1f).height(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Gold)
                        .clickable(onClick = onApply),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("查看结果", color = OnGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterMenuGroup(
    title: String,
    options: List<Pair<String, String>>,
    selected: Set<String>,
    multiSelect: Boolean,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(title, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (multiSelect) {
                CompactFilterPill("不限", selected.isEmpty()) { onClear() }
            }
            options.forEach { (key, label) ->
                CompactFilterPill(label, key in selected) { onToggle(key) }
            }
        }
    }
}

@Composable
private fun CompactFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp))
            .background(if (selected) Gold else PaleGold.copy(alpha = 0.42f))
            .border(
                1.dp,
                if (selected) Gold else Edge.copy(alpha = 0.65f),
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) OnGold else Muted,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

internal fun List<String>.toggleFilterValue(value: String): List<String> =
    if (value in this) filterNot { it == value } else this + value

@Composable
internal fun ReportFilterVisibility(
    visible: Boolean,
    onVisibilityChange: (Boolean) -> Unit,
) {
    LaunchedEffect(visible) { onVisibilityChange(visible) }
    DisposableEffect(Unit) {
        onDispose { onVisibilityChange(false) }
    }
}
