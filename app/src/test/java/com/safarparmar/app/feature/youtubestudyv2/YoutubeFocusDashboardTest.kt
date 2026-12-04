package com.safarparmar.app.feature.youtubestudyv2

import org.junit.Assert.*
import org.junit.Test

class YoutubeFocusDashboardTest {
    private val saved = YoutubeV2IdentityEntity("one", "@study", "Study", null, 0L)
    @Test fun savedAllowedChannelsAppearOnceWithoutInventedDefaults() {
        val state = YoutubeStudyV2UiState(allowed = listOf(saved), available = listOf(ResolvedYoutubeChannelDto("one", "@study", "Study")))
        assertEquals(listOf("one"), youtubeFocusStudyChannels(state).map { it.channelId })
        assertTrue(youtubeFocusStudyChannels(YoutubeStudyV2UiState()).isEmpty())
    }
    @Test fun aNewBlockedOrRemovedClassificationOverridesTheSavedAllowList() {
        for (classification in listOf(YoutubeChannelClassification.DISTRACTING, YoutubeChannelClassification.OTHERS)) {
            assertTrue(youtubeFocusStudyChannels(YoutubeStudyV2UiState(allowed = listOf(saved), classifications = mapOf("one" to classification))).isEmpty())
        }
    }
    @Test fun newlySelectedChannelsAppearBeforeTheAllowListRefreshes() {
        val state = YoutubeStudyV2UiState(available = listOf(ResolvedYoutubeChannelDto("two", "@new", "New")),
            classifications = mapOf("two" to YoutubeChannelClassification.PRODUCTIVE))
        assertEquals("two", youtubeFocusStudyChannels(state).single().channelId)
        assertEquals(1, youtubeFocusAllChannels(state).size)
    }
}
