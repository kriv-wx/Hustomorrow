package com.hustomorrow.app.ui

import java.time.OffsetDateTime

/** 把后端北京时间 ISO 时间显示成易读文本。 */
fun deadlineLabel(deadline: String?, status: String?): String {
    if (deadline.isNullOrBlank()) return "截止时间待确认"
    return try {
        val local = OffsetDateTime.parse(deadline).toLocalDateTime()
        val text = "%d-%02d-%02d %02d:%02d".format(
            local.year, local.monthValue, local.dayOfMonth, local.hour, local.minute,
        )
        when (status) {
            "expired" -> "$text（已截止）"
            else -> "截止：$text"
        }
    } catch (e: Exception) {
        "截止：$deadline"
    }
}
