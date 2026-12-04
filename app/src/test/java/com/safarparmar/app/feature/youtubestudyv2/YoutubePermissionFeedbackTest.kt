package com.safarparmar.app.feature.youtubestudyv2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YoutubePermissionFeedbackTest {
    @Test fun grantedAccessRemovesOldMissingPermissionWarning() {
        assertNull(youtubeFocusVisiblePermissionError("Allow access", "Allow access", true))
    }

    @Test fun missingAccessKeepsItsWarning() {
        assertEquals("Allow access", youtubeFocusVisiblePermissionError("Allow access", "Allow access", false))
    }

    @Test fun grantingAccessDoesNotHideAnUnrelatedActivationFailure() {
        assertEquals("Could not start protection", youtubeFocusVisiblePermissionError("Could not start protection", "Allow access", true))
        assertNull(youtubeFocusVisiblePermissionError(null, "Allow access", true))
    }
}
