package com.safarparmar.app.feature.youtubestudyv2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeHomeFeedTest {
    private fun node(id: String? = null, text: String? = null, selected: Boolean = false, parent: Int? = null) =
        YoutubeV2Node(
            viewId = id?.let { "com.google.android.youtube:id/$it" },
            contentDescription = text,
            visibleToUser = true,
            selected = selected,
            parentIndex = parent,
            right = 720,
            bottom = 800,
        )

    private fun parse(vararg nodes: YoutubeV2Node) = YoutubeStudyV2Parser.parse(
        YoutubeV2Snapshot(YoutubeStudyV2Parser.YOUTUBE_PACKAGE, 1f, 720, 1516, nodes.toList()),
    )

    @Test fun `Motorola Home uses a selected anonymous button inside pivot bar`() {
        assertTrue(parse(
            node("pivot_bar"),
            node(text = "Home", selected = true, parent = 0),
            node("browse_fragment_layout_coordinator_layout"),
            node("next_gen_watch_container_layout"),
        ).homeFeed)
    }

    @Test fun `a label or selected Home without a visible feed is insufficient`() {
        val feed = node("browse_fragment_layout_coordinator_layout")
        assertFalse(parse(node(text = "Home", selected = true), feed).homeFeed)
        assertFalse(parse(node("pivot_home", selected = true)).homeFeed)
        assertFalse(parse(node("pivot_home", selected = true), feed.copy(visibleToUser = false)).homeFeed)
        assertFalse(parse(node("pivot_subscriptions", selected = true), feed).homeFeed)
    }

    @Test fun `search and playback take priority over stale Home markers`() {
        val home = node("pivot_home", selected = true)
        val feed = node("browse_fragment_layout_coordinator_layout")
        assertFalse(parse(home, feed, node("search_edit_text")).homeFeed)
        assertFalse(parse(home, feed, node("watch_player")).homeFeed)
        val watch = parse(node("watch_player"), node("next_gen_watch_layout_no_player_fragment_container"))
        assertEquals(YoutubeV2ContentKind.VIDEO, watch.kind)
        assertTrue(watch.watchScreenConfirmed)
    }
}
