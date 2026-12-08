/*
From Uiverse.io by Pankaj-Meharchandani - https://uiverse.io/Pankaj-Meharchandani/tiny-puma-82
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.ui.theme.Brown
import com.hustomorrow.app.ui.theme.Gold
import com.hustomorrow.app.ui.theme.Muted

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
        targetValue = if (focused) Color(0xFFD16E5A) else Color(0xFF725D4A),
        animationSpec = tween(220),
        label = "Search border",
    )
    val filterColor by animateColorAsState(
        targetValue = if (filterActive) Color(0xFFD16E5A) else Color(0xFF846846),
        animationSpec = tween(220),
        label = "Filter button",
    )
    val filterIconColor by animateColorAsState(
        targetValue = if (filterActive) Color(0xFFFFF1E8) else Color(0xFFF2DCC0),
        animationSpec = tween(220),
        label = "Filter icon",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF3A2E20), Color(0xFFC98F65), Color(0xFF3A2E20)),
                ),
                RoundedCornerShape(16.dp),
            )
            .padding(2.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(Color(0xFFF2E2C4), RoundedCornerShape(13.dp))
                .border(1.dp, borderColor, RoundedCornerShape(13.dp))
                .padding(start = 15.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, Modifier.size(22.dp), tint = Color(0xFFC98F65))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        placeholder,
                        color = Color(0xFF857754),
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    interactionSource = interaction,
                    textStyle = TextStyle(
                        color = Color(0xFF3A2E20),
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    cursorBrush = SolidColor(Gold),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(filterColor, RoundedCornerShape(10.dp))
                    .clickable(onClick = onFilterClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.FilterAlt,
                    contentDescription = if (filterActive) "筛选已启用" else "筛选",
                    modifier = Modifier.size(23.dp),
                    tint = filterIconColor,
                )
            }
        }
    }
}
