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
    /** Null keeps the default; zero means only the due notification. Preserved on reschedule. */
    val reminderLeadMillis: Long? = null,
)

internal val Revision.displayTopic: String get() = topic.ifBlank { subject }

/** The subject as shown on screen, without accidental double spaces. */
internal val Revision.subjectName: String get() = subject.trim().replace(Regex("\\s+"), " ")

/**
 * A custom reminder must still be ahead, except when an edit leaves it as it was: fixing a typo
 * shortly before the revision must not fail because its reminder has already gone out.
 */
internal fun revisionTimesAllowed(at: Long, leadMillis: Long?, old: Revision?, now: Long): Boolean =
    at > now && (leadMillis == null || at - leadMillis > now || (old != null && old.reminderLeadMillis == leadMillis))

internal fun revisionReminderLead(row: Revision): Long = (row.reminderLeadMillis ?: revisionHalfHour).coerceAtLeast(0L)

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
    } ?: buildList {
        val lead = revisionReminderLead(revision)
        // Equal reminder and revision times are represented by DUE only.
        if (lead > 0) add(RevisionReminder(RevisionReminderKind.HEADS_UP, revision.scheduledAt - lead))
        add(RevisionReminder(RevisionReminderKind.DUE, revision.scheduledAt))
    }
    val remaining = reminders.filter {
        it.kind.ordinal > revision.handledThrough && it.at >= revision.cycleStartedAt && now - it.at < reminderExpiry
    }
    // At most one message when the device comes back online. A stale heads-up must
    // never replace a due or follow-up message.
    return remaining.lastOrNull { it.at <= now } ?: remaining.firstOrNull()
}
