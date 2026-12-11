package com.hustomorrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.ui.theme.*

@Composable
fun NotificationCenterScreen(
    items: List<AppNotification>,
    back: () -> Unit,
    open: (AppNotification) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar("通知", back)
        if (items.isEmpty()) {
            InlineState("暂时没有新通知")
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.key }) { item ->
                    Surface(
                        onClick = { open(item) },
                        modifier = Modifier.fillMaxWidth(),
                        color = Paper,
                        shape = RoundedCornerShape(15.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(13.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            Box(
                                Modifier.size(36.dp).background(SoftGold, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (item.kind == NotificationKind.Event) Icons.Rounded.EmojiEvents
                                    else Icons.Rounded.Groups,
                                    null,
                                    Modifier.size(19.dp),
                                    tint = Brown,
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(item.body, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                "打开通知详情",
                                Modifier.size(18.dp),
                                tint = Muted,
                            )
                        }
                    }
                }
            }
        }
    }
}
