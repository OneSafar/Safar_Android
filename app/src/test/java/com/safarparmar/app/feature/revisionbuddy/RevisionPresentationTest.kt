package com.safarparmar.app.feature.revisionbuddy

import org.junit.Assert.assertEquals
import org.junit.Test

class RevisionPresentationTest {
    private fun row(id: String, completed: Boolean) = Revision(
        id = id, owner = "test", subject = "Maths", topic = "Topic", scheduledAt = 100,
        cycleStartedAt = 0, completedAt = if (completed) 200 else null,
    )

    @Test fun progressIncludesPendingRevisionsInTheDenominator() {
        assertEquals(.5f, revisionSubjectProgress(listOf(row("a", true), row("b", false))), .001f)
        assertEquals(0f, revisionSubjectProgress(emptyList()), .001f)
        assertEquals(1f, revisionSubjectProgress(listOf(row("a", true))), .001f)
    }

    @Test fun subjectNameDropsAccidentalSpaces() {
        assertEquals("Modern History", row("a", false).copy(subject = " Modern  History ").subjectName)
    }

    @Test fun wheelHandlesMidnightNoonAndAfternoon() {
        assertEquals(0, revisionWheelHour(12, false))
        assertEquals(12, revisionWheelHour(12, true))
        assertEquals(9, revisionWheelHour(9, false))
        assertEquals(16, revisionWheelHour(4, true))
    }
}
