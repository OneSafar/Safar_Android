package com.safarparmar.app.ui.home

import com.safarparmar.app.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Test

class RevisionBuddyBannerTest {
    @Test fun `Revision Buddy is always the first promo and appears once`() {
        val promos = homePromos()
        assertEquals(Routes.REVISION_BUDDY, promos.first().route)
        assertEquals(1, promos.count { it.route == Routes.REVISION_BUDDY })
        assertEquals(true, promos.any { it.route == Routes.TIMETABLE })
    }

    @Test fun `automatic rotation gives Revision Buddy at least ten seconds`() {
        assertEquals(10_000L, homePromoDwellMillis(Routes.REVISION_BUDDY))
        assertEquals(10_000L, homePromoDwellMillis(Routes.REVISION_BUDDY, 6_000L))
        assertEquals(15_000L, homePromoDwellMillis(Routes.REVISION_BUDDY, 15_000L))
        assertEquals(5_000L, homePromoDwellMillis(Routes.HABIT_TRACKER))
    }
}
