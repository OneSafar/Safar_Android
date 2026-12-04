package com.safarparmar.app.ui.calmcentre

import com.safarparmar.app.R
import org.junit.Assert.*
import org.junit.Test

class CalmCatalogueLogicTest {
    @Test fun recentRoundTripsAndDropsJunk() {
        val items = listOf(CalmRecent(CalmPractice.BREATHE, CalmBreathTechnique.SIGH, 1), CalmRecent(CalmPractice.REST, null, 5))
        assertEquals(items, decodeCalmRecent(encodeCalmRecent(items)))
        assertEquals(emptyList<CalmRecent>(), decodeCalmRecent(null))
        assertEquals(emptyList<CalmRecent>(), decodeCalmRecent("NOPE||2;REST||7;garbage"))
        // A breathing entry without a technique falls back to the default rather than being dropped.
        assertEquals(CalmBreathTechnique.GENTLE, decodeCalmRecent("BREATHE||2").single().technique)
    }

    @Test fun recentKeepsNewestFirstWithoutDuplicates() {
        val a = CalmRecent(CalmPractice.GROUND, null, 2)
        val b = CalmRecent(CalmPractice.BREATHE, CalmBreathTechnique.BOX, 1)
        val c = CalmRecent(CalmPractice.REST, null, 5)
        assertEquals(listOf(b, a), pushCalmRecent(listOf(a), b))
        assertEquals(listOf(a.copy(minutes = 5), b), pushCalmRecent(listOf(b, a), a.copy(minutes = 5)))
        assertEquals(listOf(c, b), pushCalmRecent(listOf(b, a), c))
    }

    @Test fun timeOfDaySuggestionIsLabelledHonestly() {
        assertEquals(CalmPractice.REST, calmTimeOfDayRecommendation(22).practice)
        assertEquals(R.string.calm_reason_evening, calmTimeOfDayRecommendation(2).reasonRes)
        assertEquals(R.string.calm_reason_morning, calmTimeOfDayRecommendation(7).reasonRes)
        assertEquals(R.string.calm_reason_default, calmTimeOfDayRecommendation(14).reasonRes)
        (0..23).forEach { assertNotNull(calmTimeOfDayRecommendation(it)) }
    }

    @Test fun quickResetsAreShortAndHoldFree() {
        CalmQuickReset.entries.forEach {
            assertTrue(it.minutes in setOf(1, 2, 5))
            assertFalse(it.name, it.technique?.hasHolds ?: false)
        }
        assertEquals(CalmBreathTechnique.SIGH, CalmQuickReset.EXAM.technique)
    }

    @Test fun noHoldTechniquesAreListedBeforeHoldOnes() {
        val firstHold = CalmBreathTechnique.entries.indexOfFirst { it.hasHolds }
        assertTrue(CalmBreathTechnique.entries.drop(firstHold).all { it.hasHolds })
        assertFalse(CalmBreathTechnique.entries.any { it.hold > 7 })
    }

    @Test fun sighRisesInTwoStepsAndBhramariHums() {
        val sigh = CalmBreathTechnique.SIGH
        assertEquals(CalmBreathPhase.IN, calmBreathFrame(1_000, sigh).phase)
        assertEquals(R.string.calm_cue_top_up, calmBreathFrame(2_500, sigh).titleRes)
        assertEquals(0.75f, calmBreathFrame(2_000, sigh).expansion, 0.001f)
        assertEquals(1f, calmBreathFrame(2_999, sigh).expansion, 0.01f)
        assertEquals(R.string.calm_cue_hum, calmBreathFrame(5_000, CalmBreathTechnique.BHRAMARI).titleRes)
        assertEquals(R.string.calm_cue_hold, calmBreathFrame(5_000, CalmBreathTechnique.FOUR_SEVEN_EIGHT).titleRes)
    }

    @Test fun phaseIndexOnlyMovesForwardAndChangesOncePerPhase() {
        CalmBreathTechnique.entries.forEach { t ->
            var last = -1L
            var changes = 0
            for (ms in 0L until t.cycleMillis * 2 step 50L) {
                val i = calmBreathPhaseIndex(ms, t)
                assertTrue(i >= last)
                if (i != last) changes++
                last = i
            }
            val phasesPerCycle = listOf(t.inhale, t.topUp, t.hold, t.exhale, t.rest).count { it > 0 }
            assertEquals(t.name, phasesPerCycle * 2, changes)
        }
    }

    @Test fun guidedPracticesStepThroughEveryCue() {
        CalmPractice.entries.filter { it != CalmPractice.BREATHE }.forEach { p ->
            val cues = calmGuidedCues(p)
            assertTrue(p.name, cues.size in 4..5)
            val duration = 120_000L
            val seen = (0 until cues.size).map { calmCue(p, it * duration / cues.size, duration) }
            assertEquals(p.name, cues, seen)
            assertEquals(cues.size - 1L, calmFeedbackIndex(p, CalmBreathTechnique.GENTLE, duration, duration))
        }
    }

    @Test fun everyPracticeHasArtAndEveryCatalogueCardIsDistinct() {
        CalmPractice.entries.forEach { assertNotNull(it.family) }
        val ids = (calmBreathingItems + calmGuidedItems).map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(CalmPractice.entries.size - 1, calmGuidedItems.size)
    }

    @Test fun rhythmGlyphsDifferBetweenTechniques() {
        val curves = CalmBreathTechnique.entries.associateWith { calmRhythmCurve(it) }
        curves.values.forEach { c -> assertTrue(c.all { (x, y) -> x in 0f..1f && y in 0f..1f }) }
        assertEquals(CalmBreathTechnique.entries.size, curves.values.map { c -> c.map { (it.first * 100).toInt() to (it.second * 100).toInt() } }.toSet().size)
    }
}
