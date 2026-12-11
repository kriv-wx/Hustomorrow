package com.hustomorrow.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.hustomorrow.app.data.Club
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.FeedbackReason
import com.hustomorrow.app.data.Mentor
import com.hustomorrow.app.ui.theme.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Composable
fun EventDetailScreen(
    event: Competition?,
    error: String?,
    subscribed: Boolean,
    busy: Boolean,
    back: () -> Unit,
    refresh: () -> Unit,
    toggleSubscription: () -> Unit,
    feedback: (Competition) -> Unit,
    notify: (String) -> Unit,
    reminderDays: Int,
    reminderFollowsDefault: Boolean,
    onReminderDays: (Int) -> Unit,
    onUseDefaultReminder: () -> Unit,
) {
    val context = LocalContext.current
    val openSource = { openLink(context, event?.source_url, notify) }
    Column(Modifier.fillMaxSize()) {
        DetailBar("赛事详情", back, refresh)
        DetailContent(
            modifier = Modifier.weight(1f),
            error = error,
            retry = refresh,
            ready = event != null,
        ) {
            if (event != null) {
                Panel(color = HeroGold) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Badge(if (event.event_type == "exam") "考试" else "竞赛", WelcomeCream)
                            if (event.category.isNotBlank()) Badge(event.category, WelcomeCream)
                        }
                        Title(event.title, 26)
                        HorizontalDivider(color = Brown.copy(alpha = 0.30f))
                        Text(event.formattedDeadline() ?: "截止时间待确认", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        val deadlineNote = when (event.deadline_status) {
                            "expired" -> "已截止 · 北京时间"
                            "upcoming" -> "报名截止 · 北京时间"
                            else -> null
                        }
                        deadlineNote?.let { Caption(it) }
                    }
                }
                SectionTitle("提醒报名")
                when {
                    !subscribed -> Caption("订阅之后，可以给这场单独设提前几天提醒。")
                    event.deadline_status == "expired" -> Caption("这场已经截止，提醒先歇着。")
                    event.deadline_status != "upcoming" || event.deadlineDate() == null ->
                        Caption("这场还没有能用的截止时间，先不排闹钟。")
                    else -> {
                        if (reminderFollowsDefault) Caption("正在用设置里的默认提前量。")
                        ReminderLeadPicker(
                            days = reminderDays,
                            onChange = onReminderDays,
                            onUseDefault = if (reminderFollowsDefault) null else onUseDefaultReminder,
                        )
                    }
                }
                SectionTitle("赛事摘要")
                Caption(event.summary.ifBlank { "请查看官网原文了解赛事信息。" })
                if (event.tags.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        event.tags.forEach { Badge(it) }
                    }
                }
                Caption("适用学院 · ${event.audience()}")
                event.attachment_url?.takeIf { it.isNotBlank() }?.let { url ->
                    RowCard("赛事附件", "在浏览器查看附件", { IconTile(Icons.Rounded.AttachFile) },
                        { openLink(context, url, notify) }, 64.dp)
                }
                TextButton(onClick = { feedback(event) }, enabled = !busy) {
                    Icon(Icons.Rounded.OutlinedFlag, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(9.dp))
                    Text("反馈信息错误")
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp))
                }
            }
        }
        if (event != null) {
            DetailSubscriptionBar(
                linkDescription = "打开赛事官方原文",
                linkEnabled = event.source_url.isNotBlank(),
                onOpenLink = openSource,
                actionText = if (subscribed) "取消订阅" else "订阅赛事",
                actionEnabled = !busy,
                onAction = toggleSubscription,
            )
        }
    }
}

@Composable
fun MentorDetailScreen(
    mentor: Mentor?,
    error: String?,
    back: () -> Unit,
    refresh: () -> Unit,
    notify: (String) -> Unit,
    followed: Boolean,
    busy: Boolean,
    toggleFollow: () -> Unit,
) {
    val context = LocalContext.current
    val openProfile = { openLink(context, mentor?.profile_url, notify) }
    Column(Modifier.fillMaxSize()) {
        DetailBar("导师资料", back, refresh)
        DetailContent(Modifier.weight(1f), error, refresh, mentor != null) {
            if (mentor != null) {
                Panel(color = SoftGold) {
                    Box(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().heightIn(min = 225.dp).padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        ) {
                            MentorAvatar(mentor.name, 70.dp)
                            Title(mentor.name, 28)
                            Caption(mentor.college)
                            Badge("学院官方资料", WelcomeCream)
                        }
                    }
                }
                SectionTitle("研究方向")
                Caption(mentor.research_direction?.takeIf { it.isNotBlank() } ?: "研究方向暂未公开")
                if (mentor.source.isNotBlank()) Caption("资料来源 · ${mentor.source}")
            }
        }
        mentor?.let {
            DetailSubscriptionBar(
                linkDescription = "打开导师官方主页",
                linkEnabled = it.profile_url.isNotBlank(),
                onOpenLink = openProfile,
                actionText = if (followed) "取消订阅" else "订阅导师",
                actionEnabled = !busy,
                onAction = toggleFollow,
            )
        }
    }
}

@Composable
fun ClubDetailScreen(
    club: Club,
    back: () -> Unit,
    notify: (String) -> Unit,
    loadLogo: suspend (String?) -> Bitmap?,
    followed: Boolean,
    busy: Boolean,
    toggleFollow: () -> Unit,
) {
    val context = LocalContext.current
    val openClubSite = { openLink(context, club.official_url, notify) }
    Column(Modifier.fillMaxSize()) {
        DetailBar("组织详情", back)
        DetailContent(Modifier.weight(1f)) {
            Panel(color = HeroGold) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 205.dp).padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        ClubLogo(club, 55.dp, loadLogo)
                    }
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Title(club.name, 28)
                        Caption(club.college)
                        if (club.summary.isNotBlank()) Caption(club.summary)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Badge(club.category, WelcomeCream)
                    }
                }
            }
            club.description?.takeIf { it.isNotBlank() }?.let {
                SectionTitle("组织介绍")
                Caption(it)
            }
        }
        DetailSubscriptionBar(
            linkDescription = "打开组织公开资料",
            linkEnabled = club.official_url.isNotBlank(),
            onOpenLink = openClubSite,
            actionText = if (followed) "取消订阅" else "订阅组织",
            actionEnabled = !busy,
            onAction = toggleFollow,
        )
    }
}

@Composable
private fun DetailSubscriptionBar(
    linkDescription: String,
    linkEnabled: Boolean,
    onOpenLink: () -> Unit,
    actionText: String,
    actionEnabled: Boolean,
    onAction: () -> Unit,
) {
    Surface(color = Paper, shadowElevation = 10.dp) {
        Column {
            HorizontalDivider(color = Edge)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconButton(
                    onClick = onOpenLink,
                    enabled = linkEnabled,
                    modifier = Modifier
                        .size(52.dp)
                        .background(
                            if (linkEnabled) PaleGold else Edge,
                            CircleShape,
                        ),
                ) {
                    Icon(
                        Icons.Rounded.Link,
                        linkDescription,
                        Modifier.size(23.dp),
                        tint = if (linkEnabled) Brown else Muted,
                    )
                }
                ActionButton(
                    actionText,
                    onAction,
                    Modifier.weight(1f),
                    enabled = actionEnabled,
                )
            }
        }
    }
}

@Composable
fun FeedbackScreen(event: Competition, reasons: List<FeedbackReason>, busy: Boolean, back: () -> Unit, submit: (String, String) -> Unit) {
    var reason by rememberSaveable(event.id) { mutableStateOf(reasons.firstOrNull()?.code) }
    var detail by rememberSaveable(event.id) { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        DetailBar("反馈赛事信息", back)
        DetailContent(Modifier.weight(1f)) {
            Header("哪项信息有误？", event.title)
            reasons.forEach {
                val example = when (it.code) {
                    "deadline_incorrect" -> "例如报名时间与通知原文不一致"
                    "info_incorrect" -> "例如名称、类别或参与对象不准确"
                    "source_invalid" -> "例如官网链接无法打开"
                    else -> "说明需要核对的问题"
                }
                ChoiceCard(it.label, example, reason == it.code) { reason = it.code }
            }
            OutlinedTextField(
                detail, { if (it.codePointCount(0, it.length) <= 1000) detail = it }, Modifier.fillMaxWidth(),
                label = { Text("补充说明（选填）") }, placeholder = { Text("可以附上官网通知中的相关内容") },
                supportingText = { Text("${detail.codePointCount(0, detail.length)} / 1000") }, minLines = 3, maxLines = 6,
            )
        }
        ActionButton(
            if (busy) "正在提交…" else "提交反馈",
            { reason?.let { submit(it, detail) } },
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            enabled = reason != null && !busy,
        )
    }
}

@Composable
private fun DetailContent(
    modifier: Modifier,
    error: String? = null,
    retry: (() -> Unit)? = null,
    ready: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = ScreenPadding, end = ScreenPadding, top = 14.dp, bottom = 12.dp),
    ) {
        when {
            error != null -> InlineState(error, retry)
            !ready -> Loading()
            else -> Column(Modifier.fillMaxWidth().reveal(), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
        }
    }
}

private fun openLink(context: Context, value: String?, showMessage: (String) -> Unit) {
    val url = value?.toHttpUrlOrNull()
    if (url == null) {
        showMessage("链接暂不可用")
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toString().toUri()))
    } catch (_: ActivityNotFoundException) {
        showMessage("未找到可打开此链接的浏览器")
    }
}
