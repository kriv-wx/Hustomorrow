package com.hustomorrow.app.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hustomorrow.app.MainActivity
import com.hustomorrow.app.R
import com.hustomorrow.app.data.Competition
import com.hustomorrow.app.data.TeamInfo
import com.hustomorrow.app.ui.deadlineDate
import com.hustomorrow.app.ui.formattedDeadline
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZonedDateTime
import java.time.LocalDate
import java.time.ZoneId

private const val CHANNEL_ID = "signup_reminders"
private const val PREFS = "hustomorrow_reminders"
private const val PLAN = "plan"
private const val DELIVERED = "delivered"

internal fun TeamInfo.dissolutionReminderAt(): Long? = competition_end_date?.let { date ->
    runCatching {
        LocalDate.parse(date).plusDays(1).atTime(9, 0)
            .atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()
    }.getOrNull()
}

internal fun TeamInfo.dissolutionReminderKey() = "team-end:${owner.id}:$id:$competition_end_date"

class SignupReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title").orEmpty()
        val body = intent.getStringExtra("body").orEmpty()
        val key = intent.getStringExtra("key").orEmpty()
        if (title.isBlank()) return
        if (!SignupReminders.canNotify(context)) return
        SignupReminders.show(context, intent.getIntExtra("nid", title.hashCode()), title, body)
        if (key.isNotBlank()) SignupReminders.markDelivered(context, key)
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) SignupReminders.restore(context)
    }
}

object SignupReminders {
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "赛事与组队提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "赛事报名截止与赛后队伍管理提醒"
        }
        manager.createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    fun cancelAll(context: Context) {
        sync(context, emptyList(), -1, emptyMap())
    }

    fun sync(
        context: Context,
        events: List<Competition>,
        leadDays: Int,
        overrides: Map<Long, Int>,
        teams: List<TeamInfo>? = emptyList(),
        teamOwnerId: Long? = null,
    ) {
        ensureChannel(context)
        val alarm = context.getSystemService(AlarmManager::class.java)
        val previous = readPlan(context)
        previous.forEach { alarm.cancel(pending(context, it)) }
        val delivered = delivered(context)
        val now = System.currentTimeMillis()
        val next = mutableListOf<Plan>()
        for (event in events) {
            if (event.deadline_status != "upcoming") continue
            val days = (overrides[event.id] ?: leadDays).coerceIn(-1, 30)
            if (days < 0) continue
            val fire = fireAt(event, days) ?: continue
            val deadlineMs = fire.deadline.toInstant().toEpochMilli()
            if (deadlineMs <= now) continue
            val key = "${event.id}:$days:${event.deadline.orEmpty()}"
            val ideal = fire.at.toInstant().toEpochMilli()
            if (ideal <= now + 5_000 && key in delivered) continue
            val whenMs = if (ideal > now + 5_000) ideal else now + 8_000
            val body = when (days) {
                0 -> "今天就到报名截止。${event.formattedDeadline()?.let { "$it。" } ?: ""}去官网看原文。"
                else -> "还有 $days 天。${event.formattedDeadline()?.let { "$it 截止。" } ?: ""}去官网看原文。"
            }
            next += Plan(code(event.id), whenMs, event.title, body, key)
        }
        if (teams == null && teamOwnerId != null) {
            next += previous.filter {
                it.key.startsWith("team-end:$teamOwnerId:") && it.key !in delivered && it.at > now
            }
        }
        for (team in teams.orEmpty()) {
            if (!team.is_owner) continue
            val fire = team.dissolutionReminderAt() ?: continue
            val key = team.dissolutionReminderKey()
            if (key in delivered) continue
            val at = if (fire > now) fire else previous.firstOrNull { it.key == key && it.at > now }?.at ?: now + 8_000
            next += Plan(
                "team-end:${team.id}".hashCode(), at, "赛后队伍管理提醒",
                "「${team.name}」的比赛已结束。可在队伍看板确认是否解散。", key,
            )
        }
        next.forEach { plan ->
            runCatching {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, plan.at, pending(context, plan))
            }
        }
        writePlan(context, next)
    }

    fun restore(context: Context) {
        ensureChannel(context)
        val alarm = context.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        val delivered = delivered(context)
        readPlan(context).filter { it.at > now - 60_000 && it.key !in delivered }.forEach { plan ->
            val whenMs = if (plan.at > now + 5_000) plan.at else now + 8_000
            runCatching {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pending(context, plan))
            }
        }
    }

    fun show(context: Context, id: Int, title: String, body: String) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ginkgo)
            .setLargeIcon(
                BitmapFactory.decodeResource(context.resources, R.drawable.ginkgo)
            )
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    fun markDelivered(context: Context, key: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = delivered(context).toMutableSet()
        next += key
        prefs.edit().putStringSet(DELIVERED, next).apply()
    }

    private fun fireAt(event: Competition, days: Int): Fire? {
        val zone = event.deadlineDate() ?: return null
        val dateOnly = !event.deadline.orEmpty().contains('T')
        val deadline = if (dateOnly) {
            zone.toLocalDate().plusDays(1).atStartOfDay(zone.zone).minusSeconds(1)
        } else {
            zone
        }
        var at = zone.toLocalDate().minusDays(days.toLong()).atTime(9, 0).atZone(zone.zone)
        if (!at.isBefore(deadline)) at = deadline.minusHours(1)
        return Fire(at, deadline)
    }

    private fun code(id: Long) = (id xor (id ushr 32)).toInt()

    private fun pending(context: Context, plan: Plan): PendingIntent {
        val intent = Intent(context, SignupReminderReceiver::class.java).apply {
            if (plan.key.startsWith("team-end:")) action = plan.key
            putExtra("nid", plan.id)
            putExtra("title", plan.title)
            putExtra("body", plan.body)
            putExtra("key", plan.key)
        }
        return PendingIntent.getBroadcast(
            context,
            plan.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun delivered(context: Context) = prefs(context).getStringSet(DELIVERED, emptySet()).orEmpty()

    private fun readPlan(context: Context): List<Plan> {
        val raw = prefs(context).getString(PLAN, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    Plan(
                        id = item.optInt("id"),
                        at = item.optLong("at"),
                        title = item.optString("title"),
                        body = item.optString("body"),
                        key = item.optString("key"),
                    ),
                )
            }
        }
    }

    private fun writePlan(context: Context, plans: List<Plan>) {
        val array = JSONArray()
        plans.forEach { plan ->
            array.put(
                JSONObject()
                    .put("id", plan.id)
                    .put("at", plan.at)
                    .put("title", plan.title)
                    .put("body", plan.body)
                    .put("key", plan.key),
            )
        }
        prefs(context).edit().putString(PLAN, array.toString()).apply()
    }
}

private data class Plan(val id: Int, val at: Long, val title: String, val body: String, val key: String)

private data class Fire(val at: ZonedDateTime, val deadline: ZonedDateTime)
