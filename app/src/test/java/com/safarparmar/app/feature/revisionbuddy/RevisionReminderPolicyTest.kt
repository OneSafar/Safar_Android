package com.safarparmar.app.feature.revisionbuddy

import org.junit.Assert.*
import org.junit.Test

class RevisionReminderPolicyTest {
    private val due = 10 * revisionHalfHour
    private fun topic() = Revision("topic", "student", "Maths", "Fractions", due, 0)

    @Test fun lateCreationSkipsPastHeadsUp() {
        val row = topic().copy(cycleStartedAt = due - 1000)
        assertEquals(RevisionReminderKind.DUE, nextRevisionReminder(row, due - 500)?.kind)
    }

    @Test fun deviceRecoveryCollapsesMissedRemindersIntoCurrentFollowUp() {
        assertEquals(RevisionReminderKind.FOLLOW_UP, nextRevisionReminder(topic(), due + revisionHalfHour)?.kind)
    }

    @Test fun deliveredRetryStopsAutomaticNudgesUntilStudentResponds() {
        val row = topic().copy(handledThrough = RevisionReminderKind.RETRY.ordinal)
        assertNull(nextRevisionReminder(row, due + 3 * revisionHalfHour))
    }

    @Test fun completedTopicsHaveNoRemainingReminder() {
        assertNull(nextRevisionReminder(topic().copy(completedAt = due), due))
    }

    @Test fun remindLaterReplacesTheOriginalScheduleReminders() {
        val later = due + 3 * revisionHalfHour
        val row = topic().copy(cycleStartedAt = due, remindLaterAt = later)
        assertEquals(RevisionReminder(RevisionReminderKind.FOLLOW_UP, later), nextRevisionReminder(row, due))
        assertEquals(RevisionReminder(RevisionReminderKind.RETRY, later + revisionHalfHour),
            nextRevisionReminder(row.copy(handledThrough = RevisionReminderKind.FOLLOW_UP.ordinal), later))
    }

    @Test fun longExpiredRemindersStayPendingWithoutSendingOldMessages() {
        assertNull(nextRevisionReminder(topic(), due + 100 * revisionHalfHour))
    }
}
