package com.hustomorrow.app.ui

import com.hustomorrow.app.data.Competition
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val beijing = ZoneId.of("Asia/Shanghai")
private val dateFormat = DateTimeFormatter.ofPattern("M 月 d 日", Locale.SIMPLIFIED_CHINESE)
private val deadlineFormat = DateTimeFormatter.ofPattern("M 月 d 日 HH:mm", Locale.SIMPLIFIED_CHINESE)

fun Competition.deadlineDate() = deadline?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
    runCatching { OffsetDateTime.parse(raw).atZoneSameInstant(beijing) }.getOrNull()
        ?: runCatching { LocalDate.parse(raw).atStartOfDay(beijing) }.getOrNull()
}

/** 带时刻的截止时间显示到分钟。只有日期时不补 00:00。 */
fun Competition.formattedDeadline(): String? {
    val raw = deadline?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    runCatching { OffsetDateTime.parse(raw).atZoneSameInstant(beijing) }.getOrNull()?.let {
        return it.format(deadlineFormat)
    }
    return runCatching { LocalDate.parse(raw).format(dateFormat) }.getOrNull()
}

fun Competition.deadlineLabel(): String = when (deadline_status) {
    "expired" -> "已截止"
    "upcoming" -> formattedDeadline()?.let { "$it 截止" } ?: "截止时间待确认"
    else -> "截止时间待确认"
}

fun Competition.audience() =
    if (target_colleges.isEmpty()) "面向全校" else target_colleges.joinToString("、")
