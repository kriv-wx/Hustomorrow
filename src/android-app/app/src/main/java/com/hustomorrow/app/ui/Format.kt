package com.hustomorrow.app.ui

import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 把后端北京时间 ISO 时间显示成易读文本。 */
fun deadlineLabel(deadline: String?, status: String?): String {
    if (deadline.isNullOrBlank()) return "截止时间待确认"
    val local = parseDeadline(deadline) ?: return "截止：$deadline"
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA)
    val text = local.format(formatter)
    return when (status) {
        "expired" -> "$text（已截止）"
        else -> "截止：$text"
    }
}

fun deadlineShortLabel(deadline: String?, status: String?): String {
    if (deadline.isNullOrBlank()) return "截止时间待确认"
    val local = parseDeadline(deadline) ?: return deadline
    val date = local.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
    val time = local.format(DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA))
    return when (status) {
        "expired" -> "$date $time 已截止"
        else -> "$date $time 截止"
    }
}

fun deadlineOnlyDate(deadline: String?, status: String?): String {
    if (deadline.isNullOrBlank()) return "待确认"
    val local = parseDeadline(deadline) ?: return deadline
    val date = local.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
    val time = local.format(DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA))
    return if (status == "expired") "$date $time 已截止" else "$date $time 截止"
}

fun eventTypeLabel(eventType: String): String = when (eventType) {
    "exam" -> "考试"
    else -> "竞赛"
}

private fun parseDeadline(deadline: String): OffsetDateTime? = try {
    OffsetDateTime.parse(deadline)
} catch (_: Exception) {
    null
}
