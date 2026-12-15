package com.safarparmar.app.feature.revisionbuddy

import org.junit.Assert.*
import org.junit.Test

class RevisionTimingTest {
    private fun revision(id: String, at: Long) = Revision(
        id = id, owner = "student", subject = "Maths", topic = "Fractions",
        scheduledAt = at, cycleStartedAt = 0,
    )

    @Test fun expiredTopicDoesNotTakeTheUpcomingTicket() {
        val expired = revision("expired", 100)
        val later = revision("later", 400)
        val next = revision("next", 300)
        assertEquals(RevisionTiming.EXPIRED, revisionTiming(expired, 200))
        assertEquals("next", nextUpcomingRevision(listOf(expired, later, next), 200)?.id)
    }

    @Test fun postponementMakesExpiredTopicUpcomingAgain() {
        val row = revision("topic", 100).copy(remindLaterAt = 500)
        assertEquals(RevisionTiming.UPCOMING, revisionTiming(row, 200))
        assertEquals(RevisionTiming.EXPIRED, revisionTiming(row, 501))
    }

    @Test fun completedTopicNeverExpires() {
        val row = revision("done", 100).copy(completedAt = 150)
        assertEquals(RevisionTiming.COMPLETED, revisionTiming(row, 500))
        assertNull(nextUpcomingRevision(listOf(row), 500))
    }

    @Test fun dueNowStaysUpcomingUntilItsTimeHasPassed() {
        val row = revision("now", 200)
        assertEquals(RevisionTiming.UPCOMING, revisionTiming(row, 200))
        assertEquals(RevisionTiming.EXPIRED, revisionTiming(row, 201))
    }

    @Test fun subjectGroupingNormalizesCaseAndWhitespaceWithoutCorrectingSpelling() {
        assertEquals(revisionSubjectKey("Maths"), revisionSubjectKey("  MATHS  "))
        assertEquals(revisionSubjectKey("Social Science"), revisionSubjectKey("Social   Science"))
        assertNotEquals(revisionSubjectKey("Maths"), revisionSubjectKey("Mathematic"))
    }
}
