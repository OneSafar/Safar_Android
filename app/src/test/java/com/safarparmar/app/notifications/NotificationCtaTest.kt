package com.safarparmar.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationCtaTest {
    private fun message(link: String = "safar://ekagra", label: String? = null, type: String = "announcements") =
        buildMap {
            put("type", type)
            put("deepLink", link)
            label?.let { put("ctaLabel", it) }
        }

    @Test fun `custom Ekagra notifications have a default button independent of copy`() {
        assertEquals(NotificationCta("Start Ekagra", "safar://ekagra"), NotificationCta.resolve(message()))
        assertEquals("Start Ekagra", NotificationCta.resolve(message(label = "Start Ekagra Session"))?.label)
    }

    @Test fun `explicit labels preserve the full destination including session and plan parameters`() {
        listOf("safar://live/session/session-123", "safar://study_planner?planId=abc&tab=revision", "https://example.com/page").forEach { link ->
            assertEquals(NotificationCta("Open now", link), NotificationCta.resolve(message(link, "Open now")))
        }
    }

    @Test fun `accepts the compact label limit`() {
        assertEquals("x".repeat(16), NotificationCta.resolve(message(label = "x".repeat(16)))?.label)
    }

    @Test fun `does not infer a timer button for the app picker or other notifications`() {
        assertNull(NotificationCta.resolve(message("safar://ekagra/app_picker")))
        assertNull(NotificationCta.resolve(message(type = "focus_timer")))
        assertNull(NotificationCta.resolve(message("safar://live/sessions")))
        assertNull(NotificationCta.resolve(emptyMap()))
    }

    @Test fun `rejects malformed destinations unsafe schemes and invalid labels`() {
        listOf("javascript:alert(1)", "http://example.com", "https://", "safar://", "https://user@example.com", "bad link").forEach {
            assertNull(NotificationCta.resolve(message(it, "Open")))
        }
        assertNull(NotificationCta.resolve(message(label = "x".repeat(17))))
        assertNull(NotificationCta.resolve(message(label = "Start\nEkagra")))
    }
}
