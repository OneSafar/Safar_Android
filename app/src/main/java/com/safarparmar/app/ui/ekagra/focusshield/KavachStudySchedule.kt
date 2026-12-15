package com.safarparmar.app.ui.ekagra.focusshield

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.safarparmar.app.BuildConfig
import com.safarparmar.app.MainActivity
import com.safarparmar.app.R
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal data class KavachStudySchedule(
    val id: String,
    val name: String,
    val days: Set<Int>,
    val start: Int,
    val end: Int,
    val packages: Set<String>?,
    val reminder: Boolean = false,
    val enabled: Boolean = true,
) {
    fun windows(now: ZonedDateTime): List<StudyWindow> = (-1L..7L).mapNotNull { offset ->
        val day = now.toLocalDate().plusDays(offset)
        if (!enabled || day.dayOfWeek.value !in days) return@mapNotNull null
        fun at(date: LocalDate, minute: Int) =
            date.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(now.zone)
        val begins = at(day, start)
        val finishes = at(day.plusDays(if (end < start) 1 else 0), end)
        if (finishes.isAfter(begins)) StudyWindow(this, begins, finishes) else null
    }
}

internal data class StudyWindow(
    val schedule: KavachStudySchedule,
    val starts: ZonedDateTime,
    val ends: ZonedDateTime,
) {
    fun contains(now: ZonedDateTime) = !now.isBefore(starts) && now.isBefore(ends)
}

internal object KavachStudySchedules {
    private const val FILE = "kavach_study_schedules"
    private const val KEY = "schedules"
    private const val BOUNDARY = "com.safar.kavach.STUDY_BOUNDARY"
    private const val REMINDER = "com.safar.kavach.STUDY_REMINDER"
    private const val CHANNEL = "kavach_study_reminders"
    private const val NOTIFICATION_TAG = "kavach_study_schedule"
    private const val REMINDER_AT = "reminder_at"

    // The monitor reads frequently. Keep an immutable snapshot and refresh it on every write.
    @Volatile private var cached: List<KavachStudySchedule>? = null

    @Synchronized
    fun read(context: Context): List<KavachStudySchedule> {
        cached?.let { return it }
        val stored = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "[]")
        val array = runCatching { JSONArray(stored ?: "[]") }.getOrElse { JSONArray() }
        return List(array.length()) { index ->
            runCatching {
                val item = array.getJSONObject(index)
                val days = item.getJSONArray("days")
                val packages = item.optJSONArray("packages")
                KavachStudySchedule(
                    item.getString("id"), item.getString("name"),
                    List(days.length()) { days.getInt(it) }.filter { it in 1..7 }.toSet(),
                    item.getInt("start"), item.getInt("end"),
                    packages?.let { List(it.length()) { index -> it.getString(index) }.toSet() },
                    item.optBoolean("reminder"), item.optBoolean("enabled", true),
                )
            }.getOrNull()
        }.filterNotNull().filter { it.start in 0..1439 && it.end in 0..1439 && it.start != it.end }
            .also { cached = it }
    }

    @Synchronized
    fun write(context: Context, schedules: List<KavachStudySchedule>) {
        val encoded = JSONArray()
        schedules.forEach { schedule ->
            encoded.put(JSONObject().apply {
                put("id", schedule.id)
                put("name", schedule.name)
                put("days", JSONArray(schedule.days.toList()))
                put("start", schedule.start)
                put("end", schedule.end)
                schedule.packages?.let { put("packages", JSONArray(it.toList())) }
                put("reminder", schedule.reminder)
                put("enabled", schedule.enabled)
            })
        }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, encoded.toString()).apply()
        cached = schedules.toList()
    }

    fun active(context: Context, now: ZonedDateTime = ZonedDateTime.now()): List<StudyWindow> {
        if (!BuildConfig.KAVACH_STUDY_SCHEDULES_ENABLED) return emptyList()
        return read(context).flatMap { it.windows(now) }.filter { it.contains(now) }
    }

    fun canSchedule(context: Context): Boolean =
        BuildConfig.KAVACH_STUDY_SCHEDULES_ENABLED && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())

    fun canBlock(context: Context) = FocusShieldPermissionHelper.hasUsageStatsPermission(context) &&
        FocusShieldPermissionHelper.hasOverlayPermission(context)

    fun refresh(context: Context, systemTrigger: Boolean = false, reminderDeliveredAt: Long? = null) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val boundaryIntent = pending(context, BOUNDARY)
        val reminderIntent = pending(context, REMINDER)
        alarm.cancel(boundaryIntent)
        alarm.cancel(reminderIntent)
        if (!BuildConfig.KAVACH_STUDY_SCHEDULES_ENABLED) {
            val notifications = context.getSystemService(NotificationManager::class.java)
            notifications.activeNotifications.filter { it.tag == NOTIFICATION_TAG }
                .forEach { notifications.cancel(it.tag, it.id) }
            return
        }
        if (!canSchedule(context)) return

        val now = ZonedDateTime.now()
        val windows = read(context).flatMap { it.windows(now) }
        if (reminderDeliveredAt != null && FocusShieldPermissionHelper.hasNotificationPermission(context)) {
            windows.filter {
                it.schedule.reminder && now.isBefore(it.starts) &&
                    it.starts.minusMinutes(5).toInstant().toEpochMilli() == reminderDeliveredAt
            }.forEach { notifyReminder(context, it) }
        }

        val boundary = windows.flatMap { listOf(it.starts, it.ends) }.filter { it.isAfter(now) }.minOrNull()
        val reminder = windows.filter { it.schedule.reminder }.map { it.starts.minusMinutes(5) }
            .filter { it.isAfter(now) }.minOrNull()
        try {
            boundary?.let { alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.toInstant().toEpochMilli(), boundaryIntent) }
            // Reminders are a courtesy. Keep them separate from the exact enforcement alarm.
            reminder?.let {
                val at = it.toInstant().toEpochMilli()
                alarm.setExact(AlarmManager.RTC_WAKEUP, at, pending(context, REMINDER, at))
            }
        } catch (_: SecurityException) {
            // Exact alarm access may be revoked between checking and scheduling.
            return
        }
        if (reminderDeliveredAt == null && windows.any { it.contains(now) } && canBlock(context)) {
            KavachAlwaysOnService.start(context, isBootTrigger = systemTrigger)
        }
    }

    fun receive(context: Context, intent: Intent) {
        val deliveredAt = if (intent.action == REMINDER) intent.getLongExtra(REMINDER_AT, 0L) else null
        refresh(context, systemTrigger = true, reminderDeliveredAt = deliveredAt)
    }

    private fun pending(context: Context, action: String, at: Long = 0L) = PendingIntent.getBroadcast(
        context, 0, Intent(context, KavachStudyScheduleReceiver::class.java).setAction(action).putExtra(REMINDER_AT, at),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun notifyReminder(context: Context, window: StudyWindow) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.kavach_schedule_reminder_channel), NotificationManager.IMPORTANCE_DEFAULT,
        ))
        val open = PendingIntent.getActivity(
            context, 0, Intent(Intent.ACTION_VIEW, android.net.Uri.parse("safar://app/kavach/schedules"), context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(NOTIFICATION_TAG, window.schedule.id.hashCode(), NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_safar_notification_sparkle)
            .setContentTitle(window.schedule.name)
            .setContentText(context.getString(R.string.kavach_schedule_reminder_body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}

class KavachStudyScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        KavachStudySchedules.receive(context, intent)
    }
}
