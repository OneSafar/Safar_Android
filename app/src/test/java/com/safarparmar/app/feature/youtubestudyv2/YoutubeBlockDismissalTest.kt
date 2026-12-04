package com.safarparmar.app.feature.youtubestudyv2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeBlockDismissalTest {
    @Test fun `going back suppresses repeated mini player and pip sheets until a new video`() {
        val dismissal = YoutubeBlockDismissal()
        assertFalse(dismissal.suppressFloatingSheet)
        dismissal.onBlockAcknowledged()
        repeat(3) { assertTrue(dismissal.suppressFloatingSheet) }
        dismissal.onVideoEntered()
        assertFalse(dismissal.suppressFloatingSheet)
    }
}
