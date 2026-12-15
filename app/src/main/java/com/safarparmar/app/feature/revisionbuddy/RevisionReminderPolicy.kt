package com.safarparmar.app.feature.revisionbuddy

import androidx.annotation.Keep
import java.util.UUID
import java.util.concurrent.TimeUnit

internal val revisionHalfHour = TimeUnit.MINUTES.toMillis(30)
private val reminderExpiry = TimeUnit.HOURS.toMillis(24)

@Keep
internal data class Revision(
    val id: String,
    val owner: String,
    val subject: String,
    val topic: String,
    val scheduledAt: Long,
    val cycleStartedAt: Long,
    val cycle: String = UUID.randomUUID().toString(),
    val completedAt: Long? = null,
    val remindLaterAt: Long? = null,
    val handledThrough: Int = -1,
    /** File name of an optional voice note, see [RevisionVoiceFiles]. */
    val voiceNote: String? = null,
)

internal enum class RevisionTiming { EXPIRED, UPCOMING, COMPLETED }

internal fun revisionTiming(row: Revision, now: Long): RevisionTiming = when {
    row.completedAt != null -> RevisionTiming.COMPLETED
    (row.remindLaterAt ?: row.scheduledAt) < now -> RevisionTiming.EXPIRED
    else -> RevisionTiming.UPCOMING
}

internal fun nextUpcomingRevision(rows: List<Revision>, now: Long): Revision? =
    rows.filter { revisionTiming(it, now) == RevisionTiming.UPCOMING }
        .minByOrNull { it.remindLaterAt ?: it.scheduledAt }

internal enum class RevisionReminderKind { HEADS_UP, DUE, FOLLOW_UP, RETRY }

internal data class RevisionReminder(val kind: RevisionReminderKind, val at: Long)

internal fun nextRevisionReminder(revision: Revision, now: Long): RevisionReminder? {
    if (revision.completedAt != null) return null
    val reminders = revision.remindLaterAt?.let { later ->
        listOf(
            RevisionReminder(RevisionReminderKind.FOLLOW_UP, later),
            RevisionReminder(RevisionReminderKind.RETRY, later + revisionHalfHour),
        )
    } ?: listOf(
        RevisionReminder(RevisionReminderKind.HEADS_UP, revision.scheduledAt - revisionHalfHour),
        RevisionReminder(RevisionReminderKind.DUE, revision.scheduledAt),
        RevisionReminder(RevisionReminderKind.FOLLOW_UP, revision.scheduledAt + revisionHalfHour),
        RevisionReminder(RevisionReminderKind.RETRY, revision.scheduledAt + revisionHalfHour * 2),
    )
    val remaining = reminders.filter {
        it.kind.ordinal > revision.handledThrough && it.at >= revision.cycleStartedAt && now - it.at < reminderExpiry
    }
    // At most one message when the device comes back online. A stale heads-up must
    // never replace a due or follow-up message.
    return remaining.lastOrNull { it.at <= now } ?: remaining.firstOrNull()
}
