package com.safarparmar.app.feature.kavachanalytics

import com.safarparmar.app.feature.kavachanalytics.domain.CategoryTotals
import com.safarparmar.app.feature.kavachanalytics.domain.DailyTrendPoint
import com.safarparmar.app.feature.kavachanalytics.domain.DataCoverage
import com.safarparmar.app.feature.kavachanalytics.ui.buildKavachStory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class KavachStoryTest {
    private val today = LocalDate.parse("2026-11-23")
    private val day = today.minusDays(1)
    private val previous = point(day.minusDays(1), distraction = 1000)

    @Test fun completedComparableDaysShowSignedChangeAndProductiveTime() {
        val story = buildKavachStory(day, today, point(day, 900), previous)
        assertEquals(460 * 60, story?.productiveSeconds)
        assertEquals(-10, story?.distractionChange)
    }

    @Test fun partialAndZeroBaselineOmitTheComparison() {
        assertNull(buildKavachStory(day, today, point(day, 900, DataCoverage.PARTIAL), previous)?.distractionChange)
        assertNull(buildKavachStory(day, today, point(day, 900), previous.copy(coverage = DataCoverage.PARTIAL))?.distractionChange)
        assertNull(buildKavachStory(day, today, point(day, 900), point(day.minusDays(1), 0))?.distractionChange)
        assertNull(buildKavachStory(day, today, point(day, 900), point(day.minusDays(2), 1000))?.distractionChange)
    }

    @Test fun todayShowsSoFarAndMissingMeasurementCannotBeShared() {
        val story = buildKavachStory(today, today, point(today, 900), point(day, 1000))
        assertTrue(story?.todaySoFar == true)
        assertNull(story?.distractionChange)
        assertNull(buildKavachStory(day, today, point(day, 900, DataCoverage.UNAVAILABLE), previous))
        assertNull(buildKavachStory(day, today, point(today, 900), previous))
    }

    private fun point(date: LocalDate, distraction: Int, coverage: DataCoverage = DataCoverage.COMPLETE) =
        DailyTrendPoint(
            date.toString(),
            CategoryTotals(productiveSeconds = 460 * 60, distractingSeconds = distraction),
            CategoryTotals(), 0, 0, coverage,
        )
}
