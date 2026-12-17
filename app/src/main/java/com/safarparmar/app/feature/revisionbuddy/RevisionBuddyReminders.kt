package com.safarparmar.app.feature.revisionbuddy

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.gson.Gson
import com.safarparmar.app.R
import com.safarparmar.app.data.local.SafarDataStore
import com.safarparmar.app.notifications.SafarNotificationChannels
import com.safarparmar.app.notifications.SafarNotificationManager
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RevisionBuddyReminders @Inject constructor(
    @ApplicationContext private val context: Context,
    private val account: SafarDataStore,
) {
    private val mutex = Mutex()
    private val gson = Gson()
    private val prefs by lazy { context.getSharedPreferences("revision_buddy", Context.MODE_PRIVATE) }
    private val alarms get() = context.getSystemService(AlarmManager::class.java)
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val records = MutableStateFlow<List<Revision>?>(null)
    private val owner = combine(account.userId, account.isLoggedIn) { id, loggedIn ->
        id?.takeIf { loggedIn && it.isNotBlank() }
    }.distinctUntilChanged()
    suspend fun enableNotifications() { account.setNotificationsEnabled(true) }
    val notificationsEnabled = account.notificationsEnabled
    fun channelAllowed() = SafarNotificationManager(context)
        .evaluateNotificationAvailability(SafarNotificationChannels.STUDY_REMINDERS).allowed

    val revisions = combine(records, owner) { rows, id -> rows?.filter { it.owner == id } }

    fun introSeen() = prefs.getBoolean("intro_seen", false)
    fun markIntroSeen() { prefs.edit().putBoolean("intro_seen", true).apply() }

    fun exactAlarmsAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    private fun read(): List<Revision> = records.value ?: prefs.getString("entries", null)?.let { stored ->
        gson.fromJson(stored, Array<Revision>::class.java).toList()
    }.orEmpty().also { records.value = it }

    private fun write(items: List<Revision>) {
        check(prefs.edit().putString("entries", gson.toJson(items)).commit())
        records.value = items
    }

    suspend fun observeSettings() {
        combine(owner, account.notificationsEnabled) { id, enabled -> id to enabled }
            .distinctUntilChanged().onEach { reconcile() }.retryWhen { error, _ ->
                if (error is CancellationException) throw error
                Log.w("RevisionBuddy", "Retrying reminder setup", error)
                delay(30_000)
                true
            }.collect {}
    }

    suspend fun reconcile() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val accountId = owner.first()
            val enabled = account.notificationsEnabled.first()
            val now = System.currentTimeMillis()
            RevisionVoiceFiles.deleteOrphans(context, read().mapNotNull { it.voiceNote }.toSet())
            read().forEach { row ->
                if (enabled && row.owner == accountId && row.completedAt == null) arm(row, now)
                else cancel(row)
            }
        }
    }

    /**
     * [voiceNote] replaces the note only when [replaceVoice] is true (the editor); a quick new
     * time keeps whatever note the revision had.
     */
    suspend fun save(id: String?, subject: String, topic: String, at: Long,
        voiceNote: String? = null, replaceVoice: Boolean = false,
        reminderLeadMillis: Long? = null, replaceReminder: Boolean = false) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            require(subject.isNotBlank() && at > now)
            require(reminderLeadMillis == null || reminderLeadMillis >= 0)
            val who = checkNotNull(owner.first())
            val current = read()
            val old = current.firstOrNull { it.id == id && it.owner == who && it.completedAt == null }
            check(id == null || old != null)
            if (replaceReminder) require(revisionTimesAllowed(at, reminderLeadMillis, old, now))
            val note = if (replaceVoice) voiceNote?.takeIf { RevisionVoiceFiles.exists(context, it) } else old?.voiceNote
            val revised = Revision(id ?: UUID.randomUUID().toString(), who, subject, topic, at, now, voiceNote = note,
                reminderLeadMillis = if (replaceReminder) reminderLeadMillis else old?.reminderLeadMillis)
            write(current.filterNot { it.id == revised.id } + revised)
            if (old?.voiceNote != null && old.voiceNote != note) RevisionVoiceFiles.delete(context, old.voiceNote)
            cancel(revised)
            if (account.notificationsEnabled.first()) arm(revised, now)
        }
    }

    /** Removes a pending or completed revision with its alarm, notification and voice note. */
    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val who = owner.first() ?: return@withLock
            val current = read()
            val old = current.firstOrNull { it.id == id && it.owner == who } ?: return@withLock
            write(current - old)
            cancel(old)
            RevisionVoiceFiles.delete(context, old.voiceNote)
        }
    }

    suspend fun respond(id: String, action: String, cycle: String? = null) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val who = owner.first() ?: return@withLock
            val current = read()
            val old = current.firstOrNull { it.owner == who && it.id == id && it.completedAt == null }
                ?: return@withLock
            if (cycle != null && old.cycle != cycle) return@withLock
            val now = System.currentTimeMillis()
            val next = when (action) {
                COMPLETE -> old.copy(completedAt = now)
                // Snoozing something that is not due yet would pull it earlier and drop its
                // 30-minute heads-up, so it is ignored.
                LATER -> if (now < (old.remindLaterAt ?: old.scheduledAt)) return@withLock else old.copy(
                    cycle = UUID.randomUUID().toString(), cycleStartedAt = now,
                    remindLaterAt = now + revisionHalfHour, handledThrough = -1,
                )
                else -> return@withLock
            }
            write(current.map { if (it.id == next.id) next else it })
            cancel(next)
            if (account.notificationsEnabled.first()) arm(next, now)
        }
    }

    suspend fun deliver(id: String, cycle: String) = mutex.withLock {
        val current = read()
        val row = current.firstOrNull { it.id == id && it.cycle == cycle && it.completedAt == null }
            ?: return@withLock
        if (row.owner != owner.first() || !account.notificationsEnabled.first()) {
            cancel(row)
            return@withLock
        }
        val now = System.currentTimeMillis()
        val next = nextRevisionReminder(row, now) ?: return@withLock
        if (next.at > now) {
            arm(row, now)
            return@withLock
        }
        SafarNotificationChannels.createAll(context)
        val manager = SafarNotificationManager(context)
        val delivered = row.copy(handledThrough = next.kind.ordinal)
        write(current.map { if (it.id == id) delivered else it })
        // Rearm before posting so completion, retry, and process recreation see the same state.
        arm(delivered, now)
        if (manager.evaluateNotificationAvailability(SafarNotificationChannels.STUDY_REMINDERS).allowed &&
            row.owner == owner.first() && account.notificationsEnabled.first()) {
            try {
                post(manager, row, next.kind)
                if (row.owner != owner.first()) notifications.cancel(tag(row), 0)
            } catch (_: SecurityException) {
                // The permission may have changed after the availability check.
            }
        }
    }

    private fun arm(row: Revision, now: Long) {
        val next = nextRevisionReminder(row, now)
        if (next == null) {
            cancelAlarm(row)
            return
        }
        val pending = broadcast(row, FIRE, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val at = maxOf(next.at, now + 500)
        if (exactAlarmsAllowed()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                return
            } catch (_: SecurityException) { /* Permission revoked while scheduling. */ }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    private fun cancel(row: Revision) {
        cancelAlarm(row)
        notifications.cancel(tag(row), 0)
    }

    private fun cancelAlarm(row: Revision) {
        broadcast(row, FIRE, PendingIntent.FLAG_NO_CREATE)?.let {
            alarms.cancel(it)
            it.cancel()
        }
    }

    private fun broadcast(row: Revision, action: String, flag: Int): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, Intent(context, RevisionBuddyReceiver::class.java)
            .setAction("com.safar.revision.$action")
            .setData(Uri.parse("safar-revision://$action/${row.id}"))
            .putExtra("id", row.id).putExtra("cycle", row.cycle),
        flag or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun post(manager: SafarNotificationManager, row: Revision, kind: RevisionReminderKind) {
        val time = DateFormat.getTimeFormat(context).format(row.scheduledAt)
        val body = when (kind) {
            RevisionReminderKind.HEADS_UP -> context.getString(R.string.revision_buddy_notice_soon, row.displayTopic, time)
            RevisionReminderKind.DUE -> context.getString(R.string.revision_buddy_notice_due, row.displayTopic)
            RevisionReminderKind.FOLLOW_UP, RevisionReminderKind.RETRY ->
                context.getString(R.string.revision_buddy_notice_follow, row.displayTopic)
        }
        val link = "safar://revision_buddy/${row.id}"
        val complete = NotificationCompat.Action(0, context.getString(R.string.revision_buddy_action_done),
            broadcast(row, COMPLETE, PendingIntent.FLAG_UPDATE_CURRENT))
        // System notification actions share one row. Keep these dedicated labels
        // short rather than shrinking text or reusing the longer in-app labels.
        // With a note, Play leads; tapping the notification opens the revision.
        val play = if (RevisionVoiceFiles.exists(context, row.voiceNote)) NotificationCompat.Action(0,
            context.getString(R.string.revision_buddy_action_play), RevisionVoiceService.playIntent(context, row)) else null
        val actions = if (kind == RevisionReminderKind.HEADS_UP) listOfNotNull(play, complete)
        else listOfNotNull(
            play, complete,
            NotificationCompat.Action(0, context.getString(R.string.revision_buddy_action_later),
                broadcast(row, LATER, PendingIntent.FLAG_UPDATE_CURRENT)),
        )
        notifications.notify(tag(row), 0, manager.buildNotification(
            title = context.getString(R.string.revision_buddy_title), body = body,
            channelId = SafarNotificationChannels.STUDY_REMINDERS, deepLink = link, actions = actions,
        ))
    }

    private fun tag(row: Revision) = "revision-buddy:${row.id}"

    companion object {
        const val FIRE = "fire"
        const val COMPLETE = "complete"
        const val LATER = "later"
    }
}

@AndroidEntryPoint
class RevisionBuddyReceiver : BroadcastReceiver() {
    @Inject internal lateinit var reminders: RevisionBuddyReminders

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8_000) {
                    val id = intent.getStringExtra("id")
                    val cycle = intent.getStringExtra("cycle")
                    when {
                        id == null || cycle == null -> reminders.reconcile()
                        intent.action == "com.safar.revision.fire" -> reminders.deliver(id, cycle)
                        intent.action == "com.safar.revision.complete" -> reminders.respond(id, RevisionBuddyReminders.COMPLETE, cycle)
                        intent.action == "com.safar.revision.later" -> reminders.respond(id, RevisionBuddyReminders.LATER, cycle)
                    }
                }
            } catch (error: Exception) {
                Log.w("RevisionBuddy", "Could not process reminder", error)
            } finally {
                result.finish()
            }
        }
    }
}
