package com.safarparmar.app.ui.ekagra.focusshield

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.view.accessibility.AccessibilityNodeInfo
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

class InstagramBackTest {
    @Test fun `Back leaves the Reel without selecting the available Profile tab`() {
        val service = mockk<AccessibilityService>(relaxed = true)
        val root = mockk<AccessibilityNodeInfo>(relaxed = true)
        val profile = mockk<AccessibilityNodeInfo>(relaxed = true)
        val back = mockk<AccessibilityNodeInfo>(relaxed = true)
        every { root.findAccessibilityNodeInfosByViewId(any()) } returns emptyList()
        every { root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/profile_tab") } returns listOf(profile)
        every { root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/action_bar_button_back") } returns listOf(back)
        every { profile.isVisibleToUser } returns true
        every { profile.isClickable } returns true
        every { profile.performAction(AccessibilityNodeInfo.ACTION_CLICK) } returns true
        every { back.isVisibleToUser } returns true
        every { back.isClickable } returns true
        every { back.performAction(AccessibilityNodeInfo.ACTION_CLICK) } returns true

        leave(service, root)

        verify(exactly = 1) { back.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
        verify(exactly = 0) { profile.performAction(any()) }
        verify(exactly = 0) { service.performGlobalAction(any()) }
    }

    @Test fun `explicit Profile exit clicks the Instagram Profile tab`() {
        val service = mockk<AccessibilityService>(relaxed = true)
        val root = mockk<AccessibilityNodeInfo>(relaxed = true)
        val profile = mockk<AccessibilityNodeInfo>(relaxed = true)
        every { root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/profile_tab") } returns listOf(profile)
        every { profile.isVisibleToUser } returns true
        every { profile.isClickable } returns true
        every { profile.parent } returns null
        every { profile.performAction(AccessibilityNodeInfo.ACTION_CLICK) } returns true

        val monitor = KavachContentMonitor(service, mockk<Handler>(relaxed = true), { true }, { false })
        KavachContentMonitor::class.java.getDeclaredMethod("openInstagramProfile", AccessibilityNodeInfo::class.java)
            .apply { isAccessible = true }.invoke(monitor, root)

        verify(exactly = 1) { profile.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
        verify(exactly = 0) { service.performGlobalAction(any()) }
    }

    @Test fun `without an in-app back button Kavach sends exactly one Android Back`() {
        val service = mockk<AccessibilityService>(relaxed = true)
        val root = mockk<AccessibilityNodeInfo>(relaxed = true)
        every { root.findAccessibilityNodeInfosByViewId(any()) } returns emptyList()

        leave(service, root)

        verify(exactly = 1) { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) }
        verify(exactly = 0) { service.startActivity(any()) }
    }

    @Test fun `the Home tab exits Reels without sending Android Back`() {
        val service = mockk<AccessibilityService>(relaxed = true)
        val root = mockk<AccessibilityNodeInfo>(relaxed = true)
        val home = mockk<AccessibilityNodeInfo>(relaxed = true)
        every { root.findAccessibilityNodeInfosByViewId(any()) } returns emptyList()
        every { root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/feed_tab") } returns listOf(home)
        every { home.isVisibleToUser } returns true
        every { home.isClickable } returns true
        every { home.parent } returns null
        every { home.performAction(AccessibilityNodeInfo.ACTION_CLICK) } returns true

        leave(service, root)

        verify(exactly = 1) { home.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
        verify(exactly = 0) { service.performGlobalAction(any()) }
        verify(exactly = 0) { service.startActivity(any()) }
    }

    private fun leave(service: AccessibilityService, root: AccessibilityNodeInfo) {
        val monitor = KavachContentMonitor(service, mockk<Handler>(relaxed = true), { true }, { false })
        KavachContentMonitor::class.java.getDeclaredMethod(
            "leaveInstagram", AccessibilityNodeInfo::class.java,
        ).apply { isAccessible = true }.invoke(monitor, root)
    }
}
