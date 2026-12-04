package com.safarparmar.app.ui.dhyan

import org.junit.Assert.assertEquals
import org.junit.Test

class DhyanCentreNavigationTest {
    @Test fun dhyanIncludesPracticeLiveAndCourses() {
        val tabs = listOf(DhyanTab.DHYAN, DhyanTab.LIVE, DhyanTab.COURSES)
        val expected = if (com.safarparmar.app.ui.calmcentre.CalmCentreFeature.ENABLED)
            tabs + DhyanTab.CALM_CENTRE else tabs
        assertEquals(expected, dhyanTabsFor(DhyanTab.DHYAN))
        assertEquals(expected, dhyanTabsFor(DhyanTab.CALM_CENTRE))
    }

    @Test fun coursesAndDirectLiveLinksShareTheCoursesScreenTabs() {
        val tabs = listOf(DhyanTab.COURSES, DhyanTab.LIVE)
        assertEquals(tabs, dhyanTabsFor(DhyanTab.LIVE))
        assertEquals(tabs, dhyanTabsFor(DhyanTab.COURSES))
    }
}
