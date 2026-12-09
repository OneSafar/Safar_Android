package com.safarparmar.app.ui.ekagra.focusshield

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KavachContentPolicyTest {
    @Test fun `Reels acknowledgement requires a confirmed Profile without the viewer`() {
        assertFalse(reelExitConfirmed(viewerVisible = false, profileSelected = false))
        assertFalse(reelExitConfirmed(viewerVisible = true, profileSelected = true))
        assertTrue(reelExitConfirmed(viewerVisible = false, profileSelected = true))
    }

    @Test fun `each rule requires its own enablement and consent`() {
        val defaults = KavachContentRules()
        assertFalse(defaults.canInspect(KavachContentFeature.INSTAGRAM_REELS))
        assertFalse(defaults.canInspect(KavachContentFeature.WEBSITES))
        val rules = defaults.copy(reelsEnabled = true, reelsConsent = true, websitesEnabled = true, websitesConsent = true)
        assertTrue(rules.canInspect(KavachContentFeature.INSTAGRAM_REELS))
        assertTrue(rules.canInspect(KavachContentFeature.WEBSITES))
        assertTrue(rules.copy(domains = setOf("instagram.com")).canInspect(KavachContentFeature.WEBSITES))
        assertFalse(rules.copy(reelsConsent = false).canInspect(KavachContentFeature.INSTAGRAM_REELS))
    }

    @Test fun `a committed Chrome host matches only a complete domain boundary`() {
        val allowed = setOf("instagram.com")
        fun matches(url: String) = committedChromeHost(url, focused = false, inToolbar = true)
            ?.let { KavachWebsiteHost.isAllowed(it, allowed) } ?: false
        assertTrue(matches("HTTPS://Instagram.com./reels"))
        assertTrue(matches("m.instagram.com:443/reels"))
        assertFalse(KavachWebsiteHost.isAllowed("instagram.com", emptySet()))
        assertFalse(matches("notinstagram.com"))
        assertFalse(matches("instagram.com.example.org"))
        assertFalse(matches("https://google.com/search?q=Instagram"))
        assertFalse(matches("https://example.org/instagram.com"))
        assertFalse(matches("https://instagram.com@example.org"))
        assertFalse(matches("Instagram"))
        assertNull(committedChromeHost("instagram.com", focused = true, inToolbar = true))
        assertNull(committedChromeHost("instagram.com", focused = false, inToolbar = false))
        assertEquals("xn--caf-dma.example", KavachWebsiteHost.parse("café.example"))
    }

    @Test fun `an inline or offscreen Reel pager cannot trigger the blocker`() {
        assertTrue(isInstagramReelViewer(true, 1f, 0.89f, emptySet()))
        assertFalse(isInstagramReelViewer(false, 1f, 1f, setOf("like", "share", "comment")))
        assertFalse(isInstagramReelViewer(true, 1f, 0.35f, setOf("like", "share")))
        assertFalse(isInstagramReelViewer(true, 0f, 1f, emptySet()))
        assertFalse(isInstagramReelViewer(true, 0.9f, 0.75f, setOf("like")))
        assertTrue(isInstagramReelViewer(true, 0.9f, 0.75f, setOf("like", "share")))
    }

    @Test fun `foreground uses the active application ahead of a higher background window`() {
        val youtube = ContentWindowCandidate(id = 1, layer = 2, focused = true)
        val chrome = ContentWindowCandidate(id = 2, layer = 5, focused = false)
        val applications = listOf(chrome, youtube)
        assertEquals(1, selectContentWindow(applications, activeApplicationId = 1, behindOwnOverlay = false))
        assertEquals(1, selectContentWindow(applications, activeApplicationId = null, behindOwnOverlay = false))
        assertEquals(2, selectContentWindow(applications, activeApplicationId = null, behindOwnOverlay = true))
        assertNull(selectContentWindow(applications, activeApplicationId = 3, behindOwnOverlay = false))
    }
}
