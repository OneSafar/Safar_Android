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

    @Test fun deviceRecoveryCollapsesMissedRemindersIntoDue() {
        assertEquals(RevisionReminderKind.DUE, nextRevisionReminder(topic(), due + revisionHalfHour)?.kind)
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

    @Test fun customLeadReplacesDefaultAndDueStillFires() {
        val row = topic().copy(reminderLeadMillis = 2 * revisionHalfHour)
        assertEquals(RevisionReminder(RevisionReminderKind.HEADS_UP, due - 2 * revisionHalfHour), nextRevisionReminder(row, 0))
        assertEquals(RevisionReminder(RevisionReminderKind.DUE, due),
            nextRevisionReminder(row.copy(handledThrough = RevisionReminderKind.HEADS_UP.ordinal), due - 100))
    }

    @Test fun matchingReminderAndRevisionTimesProduceOneDueNotification() {
        val row = topic().copy(reminderLeadMillis = 0)
        assertEquals(RevisionReminder(RevisionReminderKind.DUE, due), nextRevisionReminder(row, 0))
        assertNull(nextRevisionReminder(row.copy(handledThrough = RevisionReminderKind.DUE.ordinal), due))
    }

    @Test fun defaultIsThirtyMinutesBeforeAndStopsAfterDue() {
        assertEquals(RevisionReminder(RevisionReminderKind.HEADS_UP, due - revisionHalfHour), nextRevisionReminder(topic(), 0))
        assertNull(nextRevisionReminder(topic().copy(handledThrough = RevisionReminderKind.DUE.ordinal), due + revisionHalfHour))
    }

    @Test fun missedCustomHeadsUpIsSkippedWhenCreatedTooLate() {
        val row = topic().copy(reminderLeadMillis = 2 * revisionHalfHour, cycleStartedAt = due - revisionHalfHour)
        assertEquals(RevisionReminderKind.DUE, nextRevisionReminder(row, due - revisionHalfHour)?.kind)
    }

    @Test fun reschedulingPreservesCustomLeadAcrossDates() {
        val row = topic().copy(reminderLeadMillis = 48 * revisionHalfHour, scheduledAt = due + 96 * revisionHalfHour)
        assertEquals(row.scheduledAt - 48 * revisionHalfHour, nextRevisionReminder(row, 0)?.at)
    }

    @Test fun oldJsonDefaultsAndNewSettingsSurvivePersistence() {
        val gson = com.google.gson.Gson()
        val oldJson = gson.toJson(topic()).replace(Regex(",?\"reminderLeadMillis\":null"), "")
        val legacy = gson.fromJson(oldJson, Revision::class.java)
        assertEquals(revisionHalfHour, revisionReminderLead(legacy))
        listOf(0L, 7 * revisionHalfHour).forEach { lead ->
            val restored = gson.fromJson(gson.toJson(topic().copy(reminderLeadMillis = lead)), Revision::class.java)
            assertEquals(lead, revisionReminderLead(restored))
        }
    }

    @Test fun subjectOnlyRevisionHasReadableLabelAndReminders() {
        val row = topic().copy(topic = "")
        assertEquals("Maths", row.displayTopic)
        assertNotNull(nextRevisionReminder(row, 0))
    }

    @Test fun editingKeepsAReminderThatAlreadyWentOut() {
        val row = topic().copy(reminderLeadMillis = 2 * revisionHalfHour)
        val now = due - revisionHalfHour
        assertEquals(true, revisionTimesAllowed(due, row.reminderLeadMillis, row, now))
        // A new or changed reminder in the past, or a past revision time, is still refused.
        assertEquals(false, revisionTimesAllowed(due, row.reminderLeadMillis, null, now))
        assertEquals(false, revisionTimesAllowed(due, 3 * revisionHalfHour, row, now))
        assertEquals(false, revisionTimesAllowed(now, null, row, now))
    }
}
