package com.safarparmar.app.ui.dhyan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DhyanCentreNavigationTest {
    @Test fun personalPracticeSharesOnlyBreathingAndCalmCentreTabs() {
        // Calm Centre is held behind a flag; while it is off, personal practice is Dhyan alone.
        val personalTabs = if (com.safarparmar.app.ui.calmcentre.CalmCentreFeature.ENABLED)
            listOf(DhyanTab.DHYAN, DhyanTab.CALM_CENTRE) else listOf(DhyanTab.DHYAN)
        assertEquals(personalTabs, dhyanTabsFor(DhyanTab.DHYAN))
        assertEquals(personalTabs, dhyanTabsFor(DhyanTab.CALM_CENTRE))
        assertFalse(dhyanTabsFor(DhyanTab.DHYAN).contains(DhyanTab.LIVE))
        assertFalse(dhyanTabsFor(DhyanTab.DHYAN).contains(DhyanTab.COURSES))
    }

    @Test fun courseAndLiveEntryPointsShareOnlyTheLiveCentreTabs() {
        val tabs = listOf(DhyanTab.LIVE, DhyanTab.COURSES)
        assertEquals(tabs, dhyanTabsFor(DhyanTab.LIVE))
        assertEquals(tabs, dhyanTabsFor(DhyanTab.COURSES))
    }
}
