package com.hustomorrow.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.hustomorrow.app.data.PlayerResume
import com.hustomorrow.app.data.TeamRecruitment
import java.io.File

internal fun shareTeamImage(
    context: Context,
    team: TeamRecruitment,
    notify: (String) -> Unit,
) {
    val roles = team.roles.joinToString(" · ") {
        "${it.name} ${it.accepted_count}/${it.required_count}"
    }
    val contacts = team.contacts.ifEmpty {
        listOf(com.hustomorrow.app.data.TeamContact(team.contact_type, team.contact_value))
    }.joinToString(" · ") {
        "${it.type.uppercase()} ${it.value}"
    }
    shareCommunityImage(
        context = context,
        eyebrow = "队伍招募",
        title = team.team_name,
        subtitle = team.competition_title,
        body = team.self_intro,
        facts = listOf(
            "招募进度 ${team.occupied_count}/${team.team_size}",
            roles,
            "联系方式 $contacts",
        ),
        fileName = "team-${team.id}.png",
        notify = notify,
    )
}

internal fun shareResumeImage(
    context: Context,
    resume: PlayerResume,
    notify: (String) -> Unit,
) {
    shareCommunityImage(
        context = context,
        eyebrow = "队友自荐",
        title = resume.owner.nickname ?: "同学的个人简历",
        subtitle = "${resume.owner.college ?: "学院未填写"} · ${resume.competition_title}",
        body = resume.personal_info,
        facts = listOf(
            "可投入时间 ${resume.available_time}",
            resume.skills.take(6).joinToString(" · ").ifBlank { "技能暂未填写" },
            "联系方式 ${resume.contact_value}",
        ),
        fileName = "resume-${resume.id}.png",
        notify = notify,
    )
}

private fun shareCommunityImage(
    context: Context,
    eyebrow: String,
    title: String,
    subtitle: String,
    body: String,
    facts: List<String>,
    fileName: String,
    notify: (String) -> Unit,
) {
    runCatching {
        val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(255, 248, 228))
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 211, 78) }
        canvas.drawCircle(1010f, 70f, 310f, gold)
        canvas.drawCircle(-80f, 1260f, 260f, gold)

        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(28f, 0f, 18f, 0x22000000)
        }
        canvas.drawRoundRect(RectF(72f, 150f, 1008f, 1210f), 52f, 52f, card)

        val ink = Color.rgb(43, 33, 20)
        val brown = Color.rgb(119, 82, 27)
        val muted = Color.rgb(102, 87, 69)
        val eyebrowPaint = textPaint(34f, brown, bold = true)
        val titlePaint = textPaint(70f, ink, bold = true)
        val subtitlePaint = textPaint(34f, muted)
        val bodyPaint = textPaint(38f, ink)
        val factPaint = textPaint(30f, muted)
        val footerPaint = textPaint(30f, brown, bold = true)

        canvas.drawText(eyebrow, 130f, 250f, eyebrowPaint)
        var y = drawWrappedText(canvas, title, titlePaint, 130f, 350f, 820f, 84f)
        y += 18f
        y = drawWrappedText(canvas, subtitle, subtitlePaint, 130f, y, 820f, 52f)
        y += 34f
        y = drawWrappedText(canvas, body, bodyPaint, 130f, y, 820f, 60f)
        y = (y + 36f).coerceAtMost(890f)
        canvas.drawLine(130f, y, 950f, y, Paint().apply { color = Color.rgb(237, 225, 201); strokeWidth = 3f })
        y += 58f
        facts.filter { it.isNotBlank() }.forEach { fact ->
            y = drawWrappedText(canvas, fact, factPaint, 130f, y, 820f, 49f) + 12f
        }
        canvas.drawText("Hustomorrow · 发现校园里的下一个机会", 130f, 1150f, footerPaint)

        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享到"))
    }.onFailure {
        notify("图片生成失败，请稍后重试")
    }
}

private fun textPaint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    textSize = size
    typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
}

private fun drawWrappedText(
    canvas: Canvas,
    text: String,
    paint: Paint,
    x: Float,
    startY: Float,
    maxWidth: Float,
    lineHeight: Float,
): Float {
    var y = startY
    text.trim().lineSequence().forEach { paragraph ->
        if (paragraph.isBlank()) {
            y += lineHeight * 0.6f
            return@forEach
        }
        var remaining = paragraph.trim()
        while (remaining.isNotEmpty()) {
            val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
            canvas.drawText(remaining.take(count), x, y, paint)
            remaining = remaining.drop(count)
            y += lineHeight
        }
    }
    return y
}
