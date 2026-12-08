package com.hustomorrow.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.ui.theme.Accent
import com.hustomorrow.app.ui.theme.AccentPale
import com.hustomorrow.app.ui.theme.AccentSoft
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Line
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.Paper
import com.hustomorrow.app.ui.theme.WarmBrown

@Composable
fun ClubDetailScreen(
    club: Club,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    Scaffold(containerColor = Cream) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, bottom = 26.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Ink)
                }
                Text("团队资料", style = MaterialTheme.typography.titleMedium, color = Ink)
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(27.dp),
                color = Accent,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Accent, AccentPale.copy(alpha = 0.72f))))
                        .padding(22.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill(club.category, container = Ink.copy(alpha = 0.08f), content = Ink)
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(Paper.copy(alpha = 0.62f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = WarmBrown)
                        }
                    }
                    Text(
                        club.name,
                        modifier = Modifier.padding(top = 18.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Ink,
                    )
                    Text(
                        club.college,
                        modifier = Modifier.padding(top = 7.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmBrown,
                    )
                }
            }

            DetailBlock(title = "一句话概览") {
                Text(
                    club.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink,
                )
            }

            DetailBlock(title = "团队介绍") {
                Text(
                    club.description?.takeIf { it.isNotBlank() } ?: club.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfoTile(title = "团队类型", value = club.category, modifier = Modifier.weight(1f))
                InfoTile(title = "所属单位", value = club.college, modifier = Modifier.weight(1f))
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                shape = RoundedCornerShape(20.dp),
                color = AccentSoft,
            ) {
                Column(Modifier.padding(17.dp)) {
                    Text("资料说明", style = MaterialTheme.typography.titleSmall, color = Ink)
                    Text(
                        "本页由 Hustomorrow 对公开团队资料进行统一整理和摘要，不代表团队最新招新公告。具体招新时间、报名方式和团队动态请以原始资料为准。",
                        modifier = Modifier.padding(top = 7.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmBrown,
                    )
                }
            }

            Button(
                onClick = {
                    if (club.official_url.isNotBlank()) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(club.official_url)))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Ink,
                ),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    "查看公开资料原文",
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun DetailBlock(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.padding(top = 22.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Ink)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            shape = RoundedCornerShape(21.dp),
            color = Paper,
            border = BorderStroke(1.dp, Line),
        ) {
            Box(Modifier.padding(18.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun InfoTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(19.dp),
        color = Paper,
        border = BorderStroke(1.dp, Line),
    ) {
        Column(Modifier.padding(15.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = Muted)
            Text(
                value,
                modifier = Modifier.padding(top = 5.dp),
                style = MaterialTheme.typography.titleSmall,
                color = Ink,
            )
        }
    }
}
