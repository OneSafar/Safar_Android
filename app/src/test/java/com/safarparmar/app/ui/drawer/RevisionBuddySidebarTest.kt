package com.safarparmar.app.ui.drawer

import com.safarparmar.app.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RevisionBuddySidebarTest {
    @Test fun `Revision Buddy has a direct sidebar entry without a duplicate study menu item`() {
        val areas = sidebarAreas()
        assertEquals(1, areas.count { it.route == Routes.REVISION_BUDDY })
        assertTrue(areas.first { it.route == Routes.REVISION_BUDDY }.items.isEmpty())
        assertTrue(areas.none { area -> area.items.any { it.route == Routes.REVISION_BUDDY } })
        assertEquals(Routes.REVISION_BUDDY, selectedSidebarArea(Routes.REVISION_BUDDY + "?topic=abc"))
    }
}
