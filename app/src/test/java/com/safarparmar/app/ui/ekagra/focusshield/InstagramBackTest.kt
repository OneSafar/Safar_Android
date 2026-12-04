package com.safarparmar.app.ui.ekagra.focusshield

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.view.accessibility.AccessibilityNodeInfo
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

class InstagramBackTest {
    @Test fun `viewer uses Instagram back control without a second navigation`() {
        val service = mockk<AccessibilityService>(relaxed = true)
        val root = mockk<AccessibilityNodeInfo>(relaxed = true)
        val back = mockk<AccessibilityNodeInfo>(relaxed = true)
        every { root.findAccessibilityNodeInfosByViewId(any()) } returns emptyList()
        every { root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/action_bar_button_back") } returns listOf(back)
        every { back.isVisibleToUser } returns true
        every { back.isClickable } returns true
        every { back.performAction(AccessibilityNodeInfo.ACTION_CLICK) } returns true
        leave(service, root)
        verify(exactly = 1) { back.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
        verify(exactly = 0) { service.performGlobalAction(any()) }
        verify(exactly = 0) { service.startActivity(any()) }
    }

    @Test fun `Reels tab exits through Instagram Home when no back control exists`() {
        val service = mockk<AccessibilityService>(relaxed = true)
        val root = mockk<AccessibilityNodeInfo>(relaxed = true)
        val home = mockk<AccessibilityNodeInfo>(relaxed = true)
        val tab = mockk<AccessibilityNodeInfo>(relaxed = true)
        every { root.findAccessibilityNodeInfosByViewId(any()) } returns emptyList()
        every { root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/clips_tab") } returns listOf(tab)
        every { tab.isVisibleToUser } returns true
        every { tab.isSelected } returns true
        every { root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/feed_tab") } returns listOf(home)
        every { home.isVisibleToUser } returns true
        every { home.isClickable } returns true
        every { home.performAction(AccessibilityNodeInfo.ACTION_CLICK) } returns true
        leave(service, root)
        verify(exactly = 1) { home.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
        verify(exactly = 0) { service.performGlobalAction(any()) }
        verify(exactly = 0) { service.startActivity(any()) }
    }

    private fun leave(service: AccessibilityService, root: AccessibilityNodeInfo) {
        val monitor = KavachContentMonitor(service, mockk<Handler>(relaxed = true), { true }, { false })
        KavachContentMonitor::class.java.getDeclaredMethod("leaveInstagram", AccessibilityNodeInfo::class.java)
            .apply { isAccessible = true }.invoke(monitor, root)
    }
}
