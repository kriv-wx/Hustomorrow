package com.hustomorrow.app.ui

import com.hustomorrow.app.data.Competition
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val beijing = ZoneId.of("Asia/Shanghai")
private val deadlineFormat = DateTimeFormatter.ofPattern("M 月 d 日 HH:mm", Locale.SIMPLIFIED_CHINESE)

fun Competition.deadlineDate() = deadline?.let {
    runCatching { OffsetDateTime.parse(it).atZoneSameInstant(beijing) }.getOrNull()
}

fun Competition.formattedDeadline() = deadlineDate()?.format(deadlineFormat)

fun Competition.deadlineLabel(): String = when (deadline_status) {
    "expired" -> "已截止"
    "upcoming" -> formattedDeadline()?.let { "$it 截止" } ?: "截止时间待确认"
    else -> "截止时间待确认"
}

fun Competition.audience() =
    if (target_colleges.isEmpty()) "面向全校" else target_colleges.joinToString("、")
