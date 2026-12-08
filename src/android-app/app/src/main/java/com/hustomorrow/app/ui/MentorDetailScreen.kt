package com.hustomorrow.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.OpenInNew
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
import com.hustomorrow.app.data.Mentor
import com.hustomorrow.app.ui.theme.Accent
import com.hustomorrow.app.ui.theme.AccentPale
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Ink
import com.hustomorrow.app.ui.theme.Line
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.Paper
import com.hustomorrow.app.ui.theme.WarmBrown

@Composable
fun MentorDetailScreen(
    mentor: Mentor,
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
                .padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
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
                Text(
                    "导师资料",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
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
                        .background(Brush.verticalGradient(listOf(Accent, AccentPale.copy(alpha = 0.45f))))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .background(Paper.copy(alpha = 0.75f), RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            mentor.name.take(1),
                            style = MaterialTheme.typography.displayLarge,
                            color = WarmBrown,
                        )
                    }
                    Text(
                        mentor.name,
                        modifier = Modifier.padding(top = 14.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Ink,
                    )
                    Text(
                        mentor.college,
                        modifier = Modifier.padding(top = 5.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink.copy(alpha = 0.66f),
                    )
                }
            }
            Text(
                "研究方向",
                modifier = Modifier.padding(top = 26.dp, bottom = 10.dp),
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(21.dp),
                color = Paper,
                border = androidx.compose.foundation.BorderStroke(1.dp, Line),
            ) {
                Text(
                    mentor.research_direction?.takeIf { it.isNotBlank() } ?: "官网暂未提取到明确的研究方向。",
                    modifier = Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (mentor.research_direction.isNullOrBlank()) Muted else Ink,
                )
            }
            Text(
                "资料来源",
                modifier = Modifier.padding(top = 22.dp, bottom = 9.dp),
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            Text(
                mentor.source.ifBlank { "学校官方教师名录" },
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    if (mentor.profile_url.isNotBlank()) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mentor.profile_url)))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Ink,
                ),
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    "打开学校官方主页",
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                "导师信息来自公开师资页面，仅保存姓名、学院、研究方向和主页链接。",
                modifier = Modifier.padding(top = 14.dp),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }
}
