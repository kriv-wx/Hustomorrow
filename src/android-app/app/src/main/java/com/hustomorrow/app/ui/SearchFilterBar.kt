/*
Filter chip layout adapted from Uiverse.io by Pankaj-Meharchandani.
Colors follow the app's cream and gold palette.
MIT License, Copyright (c) Lakshay-art (Lakshay Gupta), Pankaj-Meharchandani (Pankaj Meharchandani)
*/

package com.hustomorrow.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.ui.theme.Edge
import com.hustomorrow.app.ui.theme.Gold
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.OnGold
import com.hustomorrow.app.ui.theme.PaleGold
import com.hustomorrow.app.ui.theme.Paper

@Composable
fun SearchFilterBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    filterActive: Boolean,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) Gold else Edge,
        animationSpec = tween(240),
        label = "Search border",
    )
    val filterColor by animateColorAsState(
        targetValue = if (filterActive) Gold else PaleGold,
        animationSpec = tween(220),
        label = "Filter button",
    )
    val pulse = rememberGoldSweep(millis = 1400)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Paper, RoundedCornerShape(16.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                if (focused) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .scale(0.72f + pulse * 0.28f)
                            .background(PaleGold.copy(alpha = 0.85f * (1f - pulse * 0.45f)), CircleShape),
                    )
                }
                Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = if (focused) Ink else Muted)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(placeholder, color = Muted, fontSize = 14.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    interactionSource = interaction,
                    textStyle = TextStyle(color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(Gold),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(filterColor, RoundedCornerShape(12.dp))
                    .clickable(onClick = onFilterClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.FilterAlt,
                    contentDescription = if (filterActive) "筛选已启用" else "筛选",
                    modifier = Modifier.size(20.dp),
                    tint = if (filterActive) OnGold else Ink,
                )
            }
        }
    }
}
