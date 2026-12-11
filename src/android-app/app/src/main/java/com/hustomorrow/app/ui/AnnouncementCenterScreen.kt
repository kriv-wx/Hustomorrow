package com.hustomorrow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.data.Announcement
import com.hustomorrow.app.ui.theme.*

@Composable
fun AnnouncementCenterScreen(
    items: List<Announcement>,
    loading: Boolean,
    error: String?,
    retry: () -> Unit,
    back: () -> Unit,
    open: (Long) -> Unit,
    openTutorial: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar("公告", back)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "tutorial-review") {
                Surface(
                    onClick = openTutorial,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = PaleGold.copy(alpha = 0.58f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.55f)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IconTile(Icons.Rounded.School, SoftGold, 42.dp)
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "新手教程",
                                    color = Ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    "常驻",
                                    Modifier.background(Gold.copy(alpha = 0.62f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    color = Brown,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                "随时回顾赛事、提醒、组队与经验分享的使用方法",
                                color = Muted,
                                fontSize = 12.sp,
                                maxLines = 2,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            "回顾新手教程",
                            Modifier.size(18.dp),
                            tint = Brown,
                        )
                    }
                }
            }
            when {
                loading && items.isEmpty() -> item { Loading() }
                error != null && items.isEmpty() -> item { InlineState(error, retry) }
                items.isEmpty() -> item { InlineState("暂时没有其他公告") }
                else -> {
                items(items, key = { it.id }) { announcement ->
                    Surface(
                        onClick = { open(announcement.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Paper,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Edge),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            IconTile(Icons.Rounded.Campaign, PaleGold, 42.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    announcement.title,
                                    color = Ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    announcement.content.replace("\n", " "),
                                    color = Muted,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                "阅读公告",
                                Modifier.size(18.dp),
                                tint = Brown,
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
fun AnnouncementDetailScreen(
    announcement: Announcement,
    back: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Cream)) {
        DetailBar("公告", back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding).padding(top = 12.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(announcement.title, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(announcement.content, color = Ink, fontSize = 14.sp, lineHeight = 23.sp)
        }
    }
}
