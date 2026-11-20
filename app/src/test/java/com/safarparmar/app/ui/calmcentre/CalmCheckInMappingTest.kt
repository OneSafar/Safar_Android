package com.safarparmar.app.ui.calmcentre

import com.safarparmar.app.ui.navigation.Routes
import org.junit.Assert.*
import org.junit.Test

class CalmCheckInMappingTest {
    @Test fun everyMoodGetsAPracticeAndBreathingAlwaysHasATechnique() {
        CheckInMoodKey.entries.forEach { mood ->
            val s = calmSuggestionFor(mood)
            if (s.practice == CalmPractice.BREATHE) assertNotNull(mood.name, s.technique) else assertNull(mood.name, s.technique)
        }
    }

    @Test fun upsetMoodsNeverGetBreathHolds() {
        listOf(CheckInMoodKey.ANGRY, CheckInMoodKey.ANXIOUS, CheckInMoodKey.SAD, CheckInMoodKey.TIRED).forEach { mood ->
            assertEquals(mood.name, 0, calmSuggestionFor(mood).technique?.hold ?: 0)
        }
    }

    @Test fun keepsTodaysGuidedMappingAndAngerGetsALongerExhale() {
        assertEquals(CalmPractice.GROUND, calmSuggestionFor(CheckInMoodKey.ANXIOUS).practice)
        assertEquals(CalmPractice.KINDNESS, calmSuggestionFor(CheckInMoodKey.SAD).practice)
        assertEquals(CalmPractice.REST, calmSuggestionFor(CheckInMoodKey.TIRED).practice)
        assertEquals(CalmBreathTechnique.LONG_EXHALE, calmSuggestionFor(CheckInMoodKey.ANGRY).technique)
        assertEquals(CalmBreathTechnique.GENTLE, calmSuggestionFor(CheckInMoodKey.HAPPY).technique)
    }

    @Test fun offerIsForDifficultMoodsOnly() {
        val difficult = CheckInMoodKey.entries.filter(::isDifficultMood).toSet()
        assertEquals(setOf(CheckInMoodKey.ANXIOUS, CheckInMoodKey.SAD, CheckInMoodKey.ANGRY, CheckInMoodKey.TIRED), difficult)
    }

    @Test fun helplineLineOnlyForHeavySadOrAnxious() {
        assertTrue(showsSupportLine(CheckInMoodKey.SAD, 5))
        assertTrue(showsSupportLine(CheckInMoodKey.ANXIOUS, 4))
        assertFalse(showsSupportLine(CheckInMoodKey.ANXIOUS, 3))
        assertFalse(showsSupportLine(CheckInMoodKey.ANGRY, 5))
        assertFalse(showsSupportLine(CheckInMoodKey.HAPPY, 5))
    }

    @Test fun routeRoundTripsThroughTheParser() {
        val route = Routes.calmPractice("BREATHE", "LONG_EXHALE")
        assertEquals("calm_practice?practice=BREATHE&technique=LONG_EXHALE&source=checkin&start=catalogue", route)
        assertEquals("calm_practice?practice=GROUND&source=checkin_saved&start=ready",
            Routes.calmPractice("GROUND", null, source = "checkin_saved", start = "ready"))
        assertFalse(Routes.CALM_PRACTICE == Routes.CALM_CENTRE)
    }

    @Test fun parserIsTolerant() {
        assertEquals(CalmSuggestion(CalmPractice.GROUND, null), parseCalmArgs("GROUND", "BOX"))
        assertEquals(CalmBreathTechnique.GENTLE, parseCalmArgs("BREATHE", null)?.technique)
        assertEquals(CalmBreathTechnique.BOX, parseCalmArgs("BREATHE", "BOX")?.technique)
        assertEquals(CalmBreathTechnique.GENTLE, parseCalmArgs("BREATHE", "NOPE")?.technique)
        assertNull(parseCalmArgs("NOPE", null))
        assertNull(parseCalmArgs(null, null))
    }

    @Test fun trackingSourceIsAllowListed() {
        assertEquals("calm_centre_checkin", calmTrackingSource("checkin"))
        assertEquals("calm_centre_checkin", calmTrackingSource("checkin_saved"))
        assertEquals("calm_centre", calmTrackingSource("calm_centre"))
        assertEquals("calm_centre", calmTrackingSource("anything else"))
        assertEquals("calm_centre", calmTrackingSource(null))
    }

    @Test fun cardLabelsNameTheTechniqueOnlyWhenItIsNotTheDefault() {
        val angry = calmSuggestionLabels(calmSuggestionFor(CheckInMoodKey.ANGRY))
        assertEquals(CalmBreathTechnique.LONG_EXHALE.titleRes, angry.titleRes)
        val happy = calmSuggestionLabels(calmSuggestionFor(CheckInMoodKey.HAPPY))
        assertEquals(CalmPractice.BREATHE.titleRes, happy.titleRes)
    }
}
