package com.safarparmar.app.feature.youtubestudyv2

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@androidx.annotation.Keep
data class YoutubeV2Node(
    val text: String? = null,
    val contentDescription: String? = null,
    val viewId: String? = null,
    val className: String? = null,
    val visibleToUser: Boolean = false,
    val clickable: Boolean = false,
    val selected: Boolean = false,
    val parentIndex: Int? = null,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerY: Int get() = top + height / 2
}

@androidx.annotation.Keep
data class YoutubeV2Snapshot(
    val packageName: String,
    val density: Float,
    val screenWidth: Int,
    val screenHeight: Int,
    val nodes: List<YoutubeV2Node>,
)

enum class YoutubeV2ContentKind { VIDEO, SHORTS, MINI_PLAYER, NON_PLAYBACK }

enum class YoutubeFullscreenSidePanel { NONE, SPONSORED, LIVE_CHAT }

@androidx.annotation.Keep
data class YoutubeV2Observation(
    val kind: YoutubeV2ContentKind,
    val watchScreenConfirmed: Boolean = false,
    val title: String? = null,
    val exactHandle: String? = null,
    val displayName: String? = null,
    val adPlaying: Boolean = false,
    val canResumeWatchSession: Boolean = false,
    val exactChannelId: String? = null,
    val fullscreen: Boolean = false,
    val fullscreenSidePanel: YoutubeFullscreenSidePanel = YoutubeFullscreenSidePanel.NONE,
    val homeFeed: Boolean = false,
    val windowId: Int? = null,
) {
    val hasOwnerEvidence: Boolean
        get() = exactChannelId != null || !exactHandle.isNullOrBlank() || !displayName.isNullOrBlank()

    val stableKey: String
        get() = listOf(kind.name, title.orEmpty(), exactChannelId.orEmpty(), exactHandle.orEmpty(), displayName.orEmpty(), adPlaying.toString())
            .joinToString("|") { it.trim().lowercase() }
}

/**
 * Accessibility-only parser. It identifies the uploader text exposed on this
 * device; the local repository compares that exact normalized handle or name
 * with the user's allow list.
 */
object YoutubeStudyV2Parser {
    private val regularWatchIds = listOf(
        "watch_player", "movie_player", "fullscreen_player",
        "player_view", "player_fragment_container", "player_overlays",
        "watch_panel_scrim", "watch_panel", "next_gen_watch", "player_control",
    )
    private val shortsWatchIds = listOf(
        "reel_watch",
        "reel_player",
        "reel_recycler",
        "reel_container",
        "reel_view",
        "reel_pager",
        "shorts_player",
        "shorts_video",
        "shorts_container",
        "shorts_surface",
        "shorts_pager",
        "reel_item",
    )
    private val miniPlayerIds = listOf("modern_miniplayer", "miniplayer_container")
    private val titleIds = listOf("video_title", "watch_title", "title_text")
    private val ownerIds = listOf("video_owner", "owner_row", "channel_row", "channel_info")
    private val handleRegex = Regex("@[\\p{L}\\p{N}_.-]{3,30}")
    private val leadingHandleRegex = Regex("^\\s*(@[\\p{L}\\p{N}_.-]{3,30})(?=\\s|$)")

    /**
     * Recommendations, comments and chip shelves can hold thousands of nodes.
     * Their subtrees carry no owner evidence, so a bounded read visits them
     * last and spends its budget on the player and the owner row first.
     */
    internal fun isDeferredScanId(viewId: String?): Boolean {
        val id = viewId?.substringAfterLast('/')?.lowercase() ?: return false
        return METADATA_SECTION_IDS.any(id::contains)
    }

    internal fun isMiniPlayerId(viewId: String?): Boolean =
        miniPlayerIds.any(viewId.orEmpty().lowercase()::contains)

    internal fun isMiniPlayerCloseControl(viewId: String?, label: String?): Boolean {
        val id = viewId.orEmpty().lowercase()
        val normalizedLabel = label?.trim()?.lowercase()
        return ((id.contains("miniplayer") || id.contains("mini_player")) &&
            (id.contains("close") || id.contains("dismiss"))) ||
            normalizedLabel in setOf(
                "close player",
                "close minimised player",
                "close minimized player",
                "dismiss minimised player",
                "dismiss minimized player",
                "मिनी प्लेयर बंद करें",
            )
    }

    fun parse(snapshot: YoutubeV2Snapshot): YoutubeV2Observation {
        if (snapshot.packageName != YOUTUBE_PACKAGE) return YoutubeV2Observation(YoutubeV2ContentKind.NON_PLAYBACK)
        val nodes = snapshot.nodes
        val visible = nodes.indices.filter { nodes[it].visibleToUser }
        // Fast-path 1: detect if user is on the Shorts tab in bottom navigation
        val isShortsTabSelected = visible.any { index ->
            val node = nodes[index]
            val id = node.viewId.orEmpty().lowercase()
            val text = node.text?.trim()?.lowercase().orEmpty()
            val desc = node.contentDescription?.trim()?.lowercase().orEmpty()
            val isShortsPivot = id.contains("pivot_shorts") || id.contains("tab_shorts") ||
                text == "shorts" || text == "शॉर्ट्स" ||
                desc == "shorts" || desc == "शॉर्ट्स" ||
                desc.startsWith("shorts,") || desc.startsWith("shorts ") ||
                desc.startsWith("शॉर्ट्स,") || desc.startsWith("शॉर्ट्स ")
            if (!isShortsPivot) return@any false
            val parentSelected = node.parentIndex?.takeIf(nodes.indices::contains)?.let { nodes[it].selected } ?: false
            node.selected || parentSelected || desc.contains("selected")
        }
        if (isShortsTabSelected) {
            return YoutubeV2Observation(
                kind = YoutubeV2ContentKind.SHORTS,
                watchScreenConfirmed = true,
            )
        }

        // Check if any feed tab is selected (Home, Subscriptions, Library/You, Explore, Trending)
        val feedSelected = visible.any { index ->
            val node = nodes[index]
            node.selected && listOf("pivot_home", "pivot_subscriptions", "pivot_library", "pivot_trending", "pivot_explore")
                .any(node.viewId.orEmpty().lowercase()::contains)
        }

        val surface = visible.map(nodes::get).filter(::isVideoSurface).maxByOrNull { it.width * it.height }

        // Fast-path 2: detect active Shorts viewer containers or controls (prioritized over regular video!)
        // When not on a feed tab, active Shorts controls or viewer container confirm Shorts playback.
        val shortsWatchMarker = visible.asSequence().map(nodes::get).filter { node ->
            val id = node.viewId.orEmpty().lowercase()
            shortsWatchIds.any(id::contains)
        }.maxByOrNull { it.width * it.height }

        // Wording that only the Shorts player uses.
        val namedShortsControls = visible.any { index ->
            val node = nodes[index]
            val desc = node.contentDescription?.trim()?.lowercase().orEmpty()
            val text = node.text?.trim()?.lowercase().orEmpty()
            desc.contains("dislike this short") ||
                desc.contains("remix this short") ||
                desc.contains("like this short") ||
                desc.contains("share this short") ||
                desc == "shorts player" || desc == "शॉर्ट्स प्लेयर" ||
                desc.contains("comments for short") ||
                desc.contains("sound used in short") ||
                text == "remix"
        }

        // The vertical action rail. A regular watch page in fullscreen also puts
        // Like and Dislike on the right, so one control proves nothing: require
        // several of them, in portrait, over a tall playback surface.
        val railControls = visible.mapNotNull { index ->
            val node = nodes[index]
            val desc = node.contentDescription?.trim()?.lowercase().orEmpty()
            if (node.left <= snapshot.screenWidth * 0.65f) return@mapNotNull null
            when {
                desc == "like" || desc.startsWith("like this video") || desc.startsWith("like video") ||
                    desc == "पसंद करें" -> "like"
                desc == "dislike" || desc.startsWith("dislike this video") || desc.startsWith("dislike video") ||
                    desc == "नापसंद करें" -> "dislike"
                desc.startsWith("comments") || desc.startsWith("open comments") || desc.startsWith("view comments") ||
                    desc.startsWith("टिप्पणियां") || desc.startsWith("टिप्पणियाँ") -> "comments"
                desc.contains("sound") && node.bottom > snapshot.screenHeight * 0.70f -> "sound"
                else -> null
            }
        }.toSet()

        val shortsPlaybackRegion = surface ?: shortsWatchMarker
        val portrait = snapshot.screenHeight > snapshot.screenWidth
        val tallPlayback = shortsPlaybackRegion != null &&
            shortsPlaybackRegion.height >= snapshot.screenHeight * SHORTS_RAIL_MIN_HEIGHT_RATIO
        val railShortsControls = portrait && tallPlayback && railControls.size >= MIN_SHORTS_RAIL_CONTROLS
        val hasShortsControls = namedShortsControls || railShortsControls
        if ((shortsWatchMarker != null && hasShortsControls || !feedSelected && (shortsWatchMarker != null || hasShortsControls)) &&
            shortsPlaybackRegion != null &&
            shortsPlaybackRegion.width >= snapshot.screenWidth * MIN_SURFACE_WIDTH_RATIO &&
            shortsPlaybackRegion.height >= snapshot.screenHeight * MIN_SURFACE_HEIGHT_RATIO
        ) {
            return YoutubeV2Observation(
                kind = YoutubeV2ContentKind.SHORTS,
                watchScreenConfirmed = true,
            )
        }

        if (visible.any { index -> isMiniPlayerId(nodes[index].viewId) }) {
            // A floating player is real playback, not an idle feed. Do not use
            // channel names from recommendations underneath it as owner evidence.
            return YoutubeV2Observation(YoutubeV2ContentKind.MINI_PLAYER)
        }

        // Dedicated watch screen containers that can never be part of a feed
        val hasWatchPageMarkers = visible.any { index ->
            val id = nodes[index].viewId.orEmpty().lowercase()
            id.contains("watch_panel_scrim") ||
                id.contains("watch_list") ||
                id.contains("watch_panel") ||
                id.contains("next_gen_watch") ||
                id.contains("watch_layout") ||
                id.contains("movie_player")
        }
        val hasCoveringWatchPlayer = visible.any { index ->
            val node = nodes[index]
            val id = node.viewId?.substringAfterLast('/')
            (id == "watch_player" || id == "fullscreen_player") &&
                node.width >= snapshot.screenWidth * 0.85f && node.height >= snapshot.screenHeight * 0.4f
        }
        if (!hasCoveringWatchPlayer && hasSelectedHomeFeed(nodes, visible)) {
            return YoutubeV2Observation(YoutubeV2ContentKind.NON_PLAYBACK, homeFeed = true)
        }

        // Feed browsing markers: presence of feed recycler, filter chips, logo, or pivot bar
        val isFeedBrowsing = feedSelected || (!hasWatchPageMarkers && visible.any { index ->
            val node = nodes[index]
            val id = node.viewId.orEmpty().lowercase()
            val desc = node.contentDescription?.trim()?.lowercase().orEmpty()
            id.contains("feed_filter_bar") ||
                id.contains("chips_container") ||
                id.contains("chip_cloud") ||
                id.contains("filter_bar") ||
                id.contains("results_recycler") ||
                id.contains("pane_fragment_container") ||
                id.contains("rich_grid") ||
                id.contains("elements_recycler") ||
                (id.contains("logo") && (desc == "youtube" || desc == "होम" || desc == "home")) ||
                id.contains("pivot_bar")
        })

        if (isFeedBrowsing && !hasCoveringWatchPlayer) {
            return YoutubeV2Observation(YoutubeV2ContentKind.NON_PLAYBACK)
        }

        // Check for regular video player
        val regularWatchMarker = visible.asSequence().map(nodes::get).filter { node ->
            val id = node.viewId.orEmpty().lowercase()
            regularWatchIds.any(id::contains)
        }.maxByOrNull { it.width * it.height }

        val regularPlaybackRegion = surface ?: regularWatchMarker
        val isRegularWatchScreen = regularWatchMarker != null && regularPlaybackRegion != null &&
            regularPlaybackRegion.width >= snapshot.screenWidth * MIN_SURFACE_WIDTH_RATIO &&
            regularPlaybackRegion.height >= snapshot.screenHeight * MIN_SURFACE_HEIGHT_RATIO

        if (isRegularWatchScreen) {
            val fullscreen = regularWatchMarker.viewId.orEmpty().contains("fullscreen", true) ||
                visible.any { index ->
                    sequenceOf(nodes[index].text, nodes[index].contentDescription).filterNotNull()
                        .any { it.trim().lowercase() in setOf("exit fullscreen", "exit full screen") }
                } ||
                (snapshot.screenWidth > snapshot.screenHeight &&
                    regularPlaybackRegion.width >= snapshot.screenWidth * 0.85f &&
                    regularPlaybackRegion.height >= snapshot.screenHeight * 0.85f)
            val fullscreenSidePanel = detectFullscreenSidePanel(snapshot, visible)
            val metadataNodes = watchMetadataNodes(snapshot, visible, regularPlaybackRegion)
            val watchMetadata = watchHeaderMetadata(nodes, metadataNodes)
            val hudMetadata = if (fullscreen) fullscreenHudMetadata(snapshot, visible) else null
            // YouTube can leave a visible title-only portrait watch header in
            // the tree after rotation. Merge that partial result with the
            // fullscreen HUD instead of allowing it to suppress the HUD handle.
            val metadata = when {
                watchMetadata == null -> hudMetadata
                hudMetadata == null -> watchMetadata
                else -> WatchHeaderMetadata(
                    title = hudMetadata.title ?: watchMetadata.title,
                    handle = hudMetadata.handle ?: watchMetadata.handle,
                )
            }
            val title = if (metadata != null || nodes.any { it.viewId?.substringAfterLast('/') == "watch_list" }) metadata?.title else metadataNodes.asSequence()
                .map(nodes::get)
                .firstOrNull { node -> titleIds.any(node.viewId.orEmpty().lowercase()::contains) }
                ?.let { cleanText(it.text ?: it.contentDescription) }
                ?.takeUnless { isDisallowedTitleText(it.lowercase()) }
                ?: run {
                    // Some builds expose the title with no resource id at all. Fall back to
                    // the first substantial text node directly under the player that isn't
                    // itself uploader/engagement metadata.
                    metadataNodes.asSequence()
                        .map(nodes::get)
                        .filter { node ->
                            node.top >= regularPlaybackRegion.bottom - 8 * snapshot.density &&
                                node.top <= regularPlaybackRegion.bottom + 120 * snapshot.density &&
                                node.className.orEmpty().let { it.contains("TextView", true) || it.contains("ViewGroup", true) }
                        }
                        .mapNotNull { node -> cleanText(node.text ?: node.contentDescription) }
                        .firstOrNull { value ->
                            val lower = value.lowercase()
                            value.length > 8 && !handleRegex.containsMatchIn(value) &&
                                !hasUploaderMetadataProof(value) &&
                                !isDisallowedTitleText(lower)
                        }
                }

            val owner = findOwnerRow(snapshot, metadataNodes, regularPlaybackRegion.bottom, title)
            val subscribeChannel = if (owner?.displayName == null && owner?.handle == null) {
                extractChannelFromSubscribeButton(nodes, visible, regularPlaybackRegion.bottom, snapshot.density)
            } else null
            val finalOwner = if (subscribeChannel != null && owner == null) {
                OwnerEvidence(handle = null, displayName = subscribeChannel)
            } else if (subscribeChannel != null && owner != null && owner.displayName == null) {
                owner.copy(displayName = subscribeChannel)
            } else {
                owner
            }
            val ownerChannelIds = metadataNodes.asSequence().filter { index ->
                val node = nodes[index]
                node.top >= regularPlaybackRegion.bottom - 24 * snapshot.density &&
                    node.top <= regularPlaybackRegion.bottom + 260 * snapshot.density &&
                    (ownerIds.any(node.viewId.orEmpty()::contains) || hasOwnerAncestor(nodes, index))
            }.flatMap { index -> sequenceOf(nodes[index].text, nodes[index].contentDescription) }
                .filterNotNull().mapNotNull { value ->
                    Regex("(?:https?://(?:www\\.)?youtube\\.com)?/channel/(UC[A-Za-z0-9_-]{22})(?:[/?#\\s]|$)")
                        .find(value)?.groupValues?.get(1)
                        ?: value.trim().takeIf { Regex("UC[A-Za-z0-9_-]{22}").matches(it) }
                }.distinct().toList()
            val ownerChannelId = ownerChannelIds.singleOrNull()
            val hasWatchContainer = nodes.any { node ->
                val id = node.viewId.orEmpty().lowercase()
                id.contains("watch_panel_scrim") || id.contains("watch_list") ||
                    id.contains("watch_panel") || id.contains("next_gen_watch") ||
                    id.contains("watch_layout") || id.contains("movie_player") ||
                    id.contains("watch_player")
            }
            val isConfirmedWatchScreen = fullscreen || hasWatchContainer ||
                (metadata?.handle != null || finalOwner != null || ownerChannelId != null || !title.isNullOrBlank())

            return YoutubeV2Observation(
                kind = if (isConfirmedWatchScreen) YoutubeV2ContentKind.VIDEO else YoutubeV2ContentKind.NON_PLAYBACK,
                watchScreenConfirmed = isConfirmedWatchScreen,
                fullscreen = fullscreen,
                title = title,
                exactHandle = metadata?.handle ?: finalOwner?.handle,
                exactChannelId = ownerChannelId,
                displayName = finalOwner?.displayName,
                adPlaying = isAdPlayback(nodes, visible, regularPlaybackRegion),
                canResumeWatchSession = (metadata?.handle != null || finalOwner != null || ownerChannelId != null) && !title.isNullOrBlank(),
                fullscreenSidePanel = fullscreenSidePanel,
            )
        }

        return YoutubeV2Observation(YoutubeV2ContentKind.NON_PLAYBACK)
    }

    private fun hasSelectedHomeFeed(nodes: List<YoutubeV2Node>, visible: List<Int>): Boolean {
        fun id(index: Int) = nodes[index].viewId?.substringAfterLast('/')
        if (visible.any { id(it) in setOf(
            "search_edit_text", "search_results", "results_recycler", "watch_list", "watch_panel_scrim",
        ) }) return false
        val selectedHome = visible.any { index ->
            val node = nodes[index]
            val parentSelected = node.parentIndex?.let(nodes::getOrNull)?.selected == true
            if (!node.selected && !parentSelected) return@any false
            if (id(index) == "pivot_home") return@any true
            val homeLabel = (node.contentDescription ?: node.text)?.trim()?.lowercase() in setOf("home", "होम")
            homeLabel && hasAncestorWithId(nodes, node, listOf("pivot_bar"))
        }
        return selectedHome && visible.any { id(it) in setOf(
            "browse_fragment_layout_coordinator_layout", "rich_grid", "feed_filter_bar", "elements_recycler",
        ) && nodes[it].width > 0 && nodes[it].height > 0 }
    }

    private data class WatchHeaderMetadata(val title: String?, val handle: String?)

    /**
     * YouTube can replace the normal landscape HUD with a right-side sponsored
     * card or live-chat pane. Handles inside live chat belong to commenters and
     * must never be treated as uploader evidence.
     */
    private fun detectFullscreenSidePanel(
        snapshot: YoutubeV2Snapshot,
        visible: List<Int>,
    ): YoutubeFullscreenSidePanel {
        val rightSideLabels = visible.asSequence()
            .map(snapshot.nodes::get)
            .filter { node ->
                node.right > snapshot.screenWidth * FULLSCREEN_SIDE_PANEL_LEFT_RATIO &&
                    // Sponsored recommendations and comments are watch-list content,
                    // not an open panel covering the player or its metadata.
                    !hasAncestorWithId(snapshot.nodes, node, listOf("watch_list"))
            }
            .flatMap { node -> sequenceOf(node.text, node.contentDescription, node.viewId).filterNotNull() }
            .map { it.trim().lowercase() }
            .toList()
        return when {
            rightSideLabels.any { value -> LIVE_CHAT_PANEL_MARKERS.any(value::contains) } ->
                YoutubeFullscreenSidePanel.LIVE_CHAT
            rightSideLabels.any { value -> SPONSORED_PANEL_MARKERS.any(value::contains) } ->
                YoutubeFullscreenSidePanel.SPONSORED
            else -> YoutubeFullscreenSidePanel.NONE
        }
    }

    /**
     * In landscape YouTube moves the uploader into the player's top-left HUD.
     * That HUD is outside watch_list and usually exposes a bare @handle without
     * views/likes metadata, so the portrait owner-row rules cannot identify it.
     * Accept the handle only when it forms YouTube's title-over-handle pair in
     * the upper-left HUD; this keeps @mentions in captions and controls out.
     */
    private fun fullscreenHudMetadata(
        snapshot: YoutubeV2Snapshot,
        visible: List<Int>,
    ): WatchHeaderMetadata? {
        val nodes = snapshot.nodes
        val density = snapshot.density.coerceAtLeast(1f)
        val candidates = visible.asSequence().mapNotNull { index ->
            val node = nodes[index]
            val label = cleanText(node.text) ?: cleanText(node.contentDescription) ?: return@mapNotNull null
            if (!handleRegex.matches(label)) return@mapNotNull null
            if (node.left > snapshot.screenWidth * FULLSCREEN_HUD_MAX_LEFT_RATIO ||
                node.top > snapshot.screenHeight * FULLSCREEN_HUD_MAX_TOP_RATIO ||
                isExcludedMetadataNode(nodes, index)
            ) return@mapNotNull null

            val title = visible.asSequence()
                .map(nodes::get)
                .filter { candidate ->
                    candidate.bottom <= node.top + 4 * density &&
                        node.top - candidate.bottom <= FULLSCREEN_HUD_TITLE_GAP_DP * density &&
                        abs(candidate.left - node.left) <= FULLSCREEN_HUD_ALIGNMENT_DP * density
                }
                .mapNotNull { cleanText(it.text) ?: cleanText(it.contentDescription) }
                .filter { value ->
                    value.length > 8 && !handleRegex.containsMatchIn(value) &&
                        !hasUploaderMetadataProof(value) && !isDisallowedTitleText(value.lowercase())
                }
                .maxByOrNull(String::length)
                ?: return@mapNotNull null
            WatchHeaderMetadata(title, YoutubeStudyV2Repository.normalizeHandle(label))
        }.toList()
        // Compose-based YouTube builds may expose the same drawn HUD string
        // through more than one semantic node. Reject conflicting handles, but
        // accept duplicates that resolve to one uploader identity.
        val distinctHandles = candidates.mapNotNull(WatchHeaderMetadata::handle).distinct()
        if (distinctHandles.size != 1) return null
        return candidates
            .filter { it.handle == distinctHandles.single() }
            .maxByOrNull { it.title?.length ?: 0 }
    }

    /** Read bounded watch-header items, allowing leading spacers and separate wrappers. */
    private fun watchHeaderMetadata(nodes: List<YoutubeV2Node>, metadataNodes: List<Int>): WatchHeaderMetadata? {
        val list = nodes.indexOfFirst {
            val id = it.viewId?.substringAfterLast('/')?.lowercase().orEmpty()
            id == "watch_list" || id == "watch_scroll_container" || id == "watch_recycler" || id == "watch_panel"
        }
        if (list < 0) return null
        val candidates = nodes.indices.asSequence()
            .filter { nodes[it].parentIndex == list && nodes[it].visibleToUser && nodes[it].height > 0 }
            .mapNotNull { watchHeaderItemMetadata(nodes, metadataNodes, it) }
            .toList()
        val handles = candidates.mapNotNull { it.handle }.distinct()
        if (handles.size > 1) return null
        return candidates.firstOrNull { it.handle != null } ?: candidates.firstOrNull()
    }

    private fun watchHeaderItemMetadata(
        nodes: List<YoutubeV2Node>, metadataNodes: List<Int>, header: Int,
    ): WatchHeaderMetadata? {
        val members = metadataNodes.filter { index ->
            var ancestor: Int? = index
            var found = false
            repeat(8) {
                if (ancestor == header) found = true
                ancestor = ancestor?.takeIf(nodes.indices::contains)?.let { nodes[it].parentIndex }
            }
            found && nodes[index].visibleToUser && !isExcludedMetadataNode(nodes, index)
        }
        val handles = members.mapNotNull { index ->
            val node = nodes[index]
            val label = cleanText(node.text ?: node.contentDescription) ?: return@mapNotNull null
            val bare = label.takeIf(handleRegex::matches)
            val handle = if (bare != null && members.any { siblingIndex ->
                if (siblingIndex == index) false else {
                    val sibling = nodes[siblingIndex]
                    val overlap = min(node.bottom, sibling.bottom) - max(node.top, sibling.top)
                    overlap > 0 && overlap.toFloat() / min(node.height, sibling.height).coerceAtLeast(1) >= MIN_VERTICAL_OVERLAP &&
                        sequenceOf(sibling.text, sibling.contentDescription).filterNotNull().any(::hasUploaderMetadataProof)
                }
            }) bare else verifiedUploaderHandle(label) ?: mergedWatchUploader(label)?.second
            handle?.let { index to YoutubeStudyV2Repository.normalizeHandle(it) }
        }
        val handle = handles.map { it.second }.distinct().singleOrNull()
        val handleTop = handles.minOfOrNull { nodes[it.first].top }
        val mergedTitle = members.asSequence().map(nodes::get)
            .flatMap { sequenceOf(it.text, it.contentDescription).filterNotNull() }
            .mapNotNull(::mergedWatchUploader)
            .firstOrNull { it.second == handle }?.first
        val title = mergedTitle ?: members.asSequence().map(nodes::get)
            .filter { node -> handleTop == null || node.bottom <= handleTop }
            .mapNotNull { cleanText(it.text ?: it.contentDescription) }
            .firstOrNull { value -> value.length > 8 && !handleRegex.containsMatchIn(value) &&
                !hasUploaderMetadataProof(value) && !isDisallowedTitleText(value.lowercase()) }
        // Require a real metadata header, not a scrolled recommendation/action item.
        if (handle == null && title == null) return null
        return WatchHeaderMetadata(title, handle)
    }

    // Only used inside the bounded watch header. Require statistics immediately
    // after the handle so a title mention or an arbitrary control is insufficient.
    private fun mergedWatchUploader(value: String): Pair<String, String>? {
        val label = cleanText(value) ?: return null
        val match = handleRegex.findAll(label).lastOrNull() ?: return null
        val statistics = label.substring(match.range.last + 1).trimStart()
        if (!WATCH_UPLOADER_STATISTICS.containsMatchIn(statistics)) return null
        val title = label.substring(0, match.range.first).trim()
        if (title.length <= 8 || isDisallowedTitleText(title.lowercase())) return null
        return title to YoutubeStudyV2Repository.normalizeHandle(match.value)
    }

    private val WATCH_UPLOADER_STATISTICS = Regex(
        "^\\d[\\d.,]*\\s*(?:k|m|b|lakh|crore)?\\s+(?:likes?\\s+\\d[\\d.,]*\\s*(?:k|m|b|lakh|crore)?\\s+)?(?:views?|watching)\\b",
        RegexOption.IGNORE_CASE,
    )

    private fun isExcludedMetadataNode(nodes: List<YoutubeV2Node>, index: Int): Boolean {
        var ancestor: Int? = index
        repeat(8) {
            val node = ancestor?.takeIf(nodes.indices::contains)?.let(nodes::get) ?: return false
            if (NON_OWNER_TEXT_IDS.any(node.viewId.orEmpty().lowercase()::contains)) return true
            ancestor = node.parentIndex
        }
        return false
    }

    /** Exclude whole recommendation items, even when their thumbnails scroll offscreen. */
    private fun watchMetadataNodes(
        snapshot: YoutubeV2Snapshot,
        visible: List<Int>,
        player: YoutubeV2Node,
    ): List<Int> {
        val nodes = snapshot.nodes
        val listItems = nodes.indices.filter { index ->
            nodes[index].parentIndex?.let { nodes[it].viewId?.substringAfterLast('/') == "watch_list" } == true
        }.toSet()
        fun listItem(index: Int): Int? {
            var current: Int? = index
            repeat(32) {
                val at = current?.takeIf(nodes.indices::contains) ?: return null
                if (at in listItems) return at
                current = nodes[at].parentIndex
            }
            return null
        }
        val itemByNode = nodes.indices.associateWith(::listItem)
        val recommendationItems = nodes.indices.filter { index ->
            val node = nodes[index]
            val id = node.viewId.orEmpty().lowercase()
            METADATA_SECTION_IDS.any(id::contains) || id.contains("thumbnail") ||
                (node.className.orEmpty().contains("ImageView", true) &&
                    node.width >= snapshot.screenWidth * 0.45f &&
                    node.height >= 90 * snapshot.density)
        }.mapNotNull { itemByNode[it] }.toSet()
        // Compose-based YouTube often omits resource IDs on comments and cards.
        // Their labels and avatars can occupy the same band as the uploader after
        // scrolling. Stop at the first engagement section or recommendation
        // thumbnail, using offscreen thumbnails too when their card is recycled.
        val metadataEnd = nodes.indices.filter { index ->
            val node = nodes[index]
            if (hasAncestorWithId(nodes, node, regularWatchIds)) return@filter false
            val id = node.viewId.orEmpty().lowercase()
            val thumbnail = id.contains("thumbnail") ||
                (node.className.orEmpty().contains("ImageView", true) &&
                    node.width >= snapshot.screenWidth * 0.45f && node.height >= 90 * snapshot.density)
            // YouTube keeps this empty overlay host across the whole screen,
            // including when no engagement panel is open. Its bounds cannot
            // delimit the watch header; actual panel children still can.
            val overlayHost = id.substringAfterLast('/') == "engagement_panel_wrapper"
            val section = !overlayHost && node.visibleToUser && (METADATA_SECTION_IDS.any(id::contains) ||
                sequenceOf(node.text, node.contentDescription).filterNotNull().any(::isWatchSectionLabel))
            (thumbnail || section) && node.bottom >= player.bottom - 8 * snapshot.density
        }.minOfOrNull { nodes[it].top.coerceAtLeast(player.bottom) }
        return visible.filter { index ->
            val node = nodes[index]
            !isExcludedMetadataNode(nodes, index) && itemByNode[index] !in recommendationItems &&
                (metadataEnd == null || (node.top < metadataEnd &&
                    // A merged parent label must not bring lower-screen text
                    // back into the otherwise bounded metadata region.
                    (node.bottom <= metadataEnd || (node.text.isNullOrBlank() && node.contentDescription.isNullOrBlank()))))
        }
    }

    private fun isWatchEngagementLabel(value: String): Boolean {
        val lower = value.trim().lowercase()
        return isWatchSectionLabel(value) ||
            (isActionButtonText(lower) && lower !in setOf("subscribe", "subscribed", "join", "सदस्यता लें", "सदस्यता ली गई") &&
                !lower.startsWith("subscribe to ") && !lower.startsWith("सदस्यता लें ")) ||
            COMMENT_AND_VIDEO_REACTION_LABELS.any { lower == it || lower.startsWith("$it ") }
    }

    // Buttons such as "more", Share and Like can share the uploader's row.
    // They are invalid identities, but must not cut off nearby channel metadata.
    private fun isWatchSectionLabel(value: String): Boolean =
        Regex("^(?:comments?|टिप्पणियाँ|टिप्पणियां)(?:$|[\\s·•]+[\\d.,km]+$)")
            .matches(value.trim().lowercase())

    private data class OwnerEvidence(val handle: String?, val displayName: String?)

    private fun hasRowSubscribeButton(
        nodes: List<YoutubeV2Node>,
        visible: List<Int>,
        avatarIndex: Int,
        textIndex: Int,
        density: Float,
    ): Boolean {
        val avatar = nodes[avatarIndex]
        val textNode = nodes[textIndex]
        val rowTop = min(avatar.top, textNode.top) - (12 * density).toInt()
        val rowBottom = max(avatar.bottom, textNode.bottom) + (12 * density).toInt()
        return visible.any { index ->
            val node = nodes[index]
            if (node.bottom < rowTop || node.top > rowBottom) return@any false
            val desc = node.contentDescription?.trim()?.lowercase().orEmpty()
            val text = node.text?.trim()?.lowercase().orEmpty()
            val id = node.viewId.orEmpty().lowercase()
            id.contains("subscribe") ||
                desc.contains("subscribe") || desc.contains("सदस्यता") || desc == "join" ||
                text.contains("subscribe") || text.contains("सदस्यता") || text == "join"
        }
    }

    private fun findOwnerRow(
        snapshot: YoutubeV2Snapshot,
        visible: List<Int>,
        playerBottom: Int,
        titleText: String? = null,
    ): OwnerEvidence? {
        val nodes = snapshot.nodes
        val density = snapshot.density.coerceAtLeast(1f)
        // Recent YouTube watch pages expose an exact @handle beside the title
        // before their semantic owner card has finished rendering. Restrict the
        // search to the watch-metadata band so handles in comments, descriptions,
        // or recommendations can never become the video owner.
        val metadataHandle = exactHandleInMetadataBand(nodes, visible, playerBottom, density, titleText)
        semanticOwnerCard(snapshot, visible, playerBottom)?.let { evidence ->
            val matchedHandle = evidence.handle ?: metadataHandle?.takeIf { h ->
                evidence.displayName == null || isHandleCompatibleWithDisplay(h, evidence.displayName)
            }
            return evidence.copy(handle = matchedHandle)
        }
        val avatars = visible.filter { index ->
            val node = nodes[index]
            val className = node.className.orEmpty()
            val id = node.viewId.orEmpty().lowercase()
            val widthDp = node.width / density
            val heightDp = node.height / density
            (className.contains("ImageView", true) || id.contains("avatar") || id.contains("channel_image") ||
                node.contentDescription.orEmpty().startsWith("go to channel", true)) &&
                node.bottom >= playerBottom - OWNER_BAND_TOP_SLOP_DP * density &&
                node.top <= playerBottom + OWNER_HANDLE_MAX_OFFSET_DP * density &&
                widthDp in AVATAR_MIN_DP..AVATAR_MAX_DP && heightDp in AVATAR_MIN_DP..AVATAR_MAX_DP &&
                max(widthDp, heightDp) / min(widthDp, heightDp).coerceAtLeast(1f) <= MAX_AVATAR_ASPECT
        }

        val candidates = mutableListOf<Triple<Int, Int, Int>>() // score, avatar index, text index
        avatars.forEach { avatarIndex ->
            val avatar = nodes[avatarIndex]
            visible.forEach { textIndex ->
                if (textIndex == avatarIndex) return@forEach
                val textNode = nodes[textIndex]
                val isTextHolder = textNode.className.orEmpty().let { it.contains("TextView", true) || it.contains("ViewGroup", true) }
                if (!isTextHolder) return@forEach
                val value = cleanText(textNode.text ?: textNode.contentDescription) ?: return@forEach
                if (!isPlausibleOwnerLabel(value)) return@forEach
                val horizontalGapDp = (textNode.left - avatar.right) / density
                if (horizontalGapDp !in MIN_HORIZONTAL_GAP_DP..MAX_HORIZONTAL_GAP_DP) return@forEach
                val overlap = min(avatar.bottom, textNode.bottom) - max(avatar.top, textNode.top)
                if (overlap <= 0 || overlap.toFloat() / min(avatar.height, textNode.height).coerceAtLeast(1) < MIN_VERTICAL_OVERLAP) {
                    return@forEach
                }
                val sharedParent = avatar.parentIndex != null && avatar.parentIndex == textNode.parentIndex
                val sharedGrandparent = parentOf(nodes, avatar.parentIndex) != null &&
                    parentOf(nodes, avatar.parentIndex) == parentOf(nodes, textNode.parentIndex)
                val ownerAncestor = hasOwnerAncestor(nodes, textIndex) || hasOwnerAncestor(nodes, avatarIndex)
                val hasSubscribeButton = hasRowSubscribeButton(nodes, visible, avatarIndex, textIndex, density)
                val hasAvatarChannelProof = avatar.contentDescription.orEmpty().startsWith("go to channel", true)
                // Require structural channel corroboration: either an owner ancestor, a Subscribe button in the row,
                // an avatar with "go to channel" proof, or an exact handle in metadata band.
                // Never accept arbitrary text near an icon without proof!
                if (!ownerAncestor && !hasSubscribeButton && !hasAvatarChannelProof && metadataHandle == null) return@forEach
                if (!sharedParent && !sharedGrandparent && !ownerAncestor) return@forEach
                val score = (if (sharedParent) 100 else 0) + (if (ownerAncestor) 150 else 0) +
                    (if (hasSubscribeButton) 120 else 0) + (if (hasAvatarChannelProof) 80 else 0) -
                    abs(avatar.centerY - textNode.centerY)
                candidates += Triple(score, avatarIndex, textIndex)
            }
        }

        val best = candidates.maxByOrNull { it.first } ?: run {
            val avatarDisplay = avatars.asSequence()
                .filter { index -> nodes[index].contentDescription.orEmpty().startsWith("go to channel", true) }
                .mapNotNull { index -> cleanOwnerText(nodes[index].contentDescription ?: nodes[index].text) }
                .firstOrNull(::isPlausibleOwnerLabel)
            return semanticOwner(nodes, visible)
                ?.let { evidence ->
                    val matchedHandle = evidence.handle ?: metadataHandle?.takeIf { h ->
                        evidence.displayName == null || isHandleCompatibleWithDisplay(h, evidence.displayName)
                    }
                    evidence.copy(handle = matchedHandle, displayName = evidence.displayName ?: avatarDisplay)
                }
                ?: avatarDisplay?.let { d ->
                    val matchedHandle = metadataHandle?.takeIf { h -> isHandleCompatibleWithDisplay(h, d) }
                    OwnerEvidence(matchedHandle, d)
                }
                ?: metadataHandle?.let { OwnerEvidence(it, null) }
        }
        val groupIndices = visible.filter { index ->
            val node = nodes[index]
            val textNode = nodes[best.third]
            node.parentIndex == textNode.parentIndex ||
                parentOf(nodes, node.parentIndex) == parentOf(nodes, textNode.parentIndex)
        }
        val structuralHandle = groupIndices.asSequence()
            .flatMap { index -> sequenceOf(nodes[index].text, nodes[index].contentDescription) }
            .filterNotNull()
            .mapNotNull { handleRegex.find(it)?.value }
            .firstOrNull()
            ?.let(YoutubeStudyV2Repository::normalizeHandle)
        val display = cleanText(nodes[best.third].text ?: nodes[best.third].contentDescription)
            ?.takeUnless { handleRegex.matches(it) }
        val resolvedHandle = structuralHandle ?: metadataHandle?.takeIf { h ->
            display == null || isHandleCompatibleWithDisplay(h, display)
        }
        return OwnerEvidence(resolvedHandle, display)
    }

    private fun exactHandleInMetadataBand(
        nodes: List<YoutubeV2Node>,
        visible: List<Int>,
        playerBottom: Int,
        density: Float,
        titleText: String? = null,
    ): String? = visible.asSequence()
        .map { index -> index to nodes[index] }
        .filter { (_, node) ->
            val id = node.viewId.orEmpty().lowercase()
            node.bottom >= playerBottom - OWNER_BAND_TOP_SLOP_DP * density &&
                node.top <= playerBottom + (OWNER_HANDLE_MAX_OFFSET_DP * 1.5f) * density &&
                NON_OWNER_TEXT_IDS.none(id::contains)
        }
        .mapNotNull { (index, node) ->
            val values = sequenceOf(node.text, node.contentDescription).filterNotNull()
            val id = node.viewId.orEmpty().lowercase()
            val semanticOwnerProof = hasOwnerAncestor(nodes, index) ||
                ownerIds.any(id::contains) ||
                node.contentDescription.orEmpty().startsWith("go to channel", true)
            // A same-row sibling can supply the engagement/time proof that a
            // bare-handle node lacks on its own. Only siblings vertically aligned
            // with this node (same metadata row) count — never the whole band.
            val siblingProof = hasSiblingUploaderMetadataProof(nodes, visible, index, node)
            val valueAndHandle = values.mapNotNull { value ->
                verifiedUploaderHandle(value, semanticOwnerProof || siblingProof)?.let { value to it }
            }.firstOrNull() ?: return@mapNotNull null
            val (rawValue, handle) = valueAndHandle
            val uploaderMetadataProof = hasUploaderMetadataProof(rawValue) || siblingProof
            // A title may contain @mentions. Position alone is never identity
            // proof: the candidate must look like YouTube's uploader metadata or
            // live inside a semantic owner container.
            if (!semanticOwnerProof && !uploaderMetadataProof) return@mapNotNull null
            val score =
                (if (hasOwnerAncestor(nodes, index)) 1_000 else 0) +
                (if (ownerIds.any(id::contains)) 600 else 0) +
                (if (node.contentDescription.orEmpty().startsWith("go to channel", true)) 400 else 0) +
                (if (uploaderMetadataProof) 250 else 0) +
                (if (node.className.orEmpty().contains("TextView", true)) 50 else 0) -
                ((node.top - playerBottom).coerceAtLeast(0) / density).toInt()
            score to YoutubeStudyV2Repository.normalizeHandle(handle)
        }
        .maxByOrNull { it.first }
        ?.second

    /**
     * A bare handle node (e.g. "@akshathsharma") often sits beside, not inside,
     * the text carrying likes/views/ago. Accept proof from a same-parent sibling
     * that vertically overlaps this node — i.e. the same metadata row — so the
     * handle and its proof can live in separate accessibility nodes.
     */
    private fun hasSiblingUploaderMetadataProof(
        nodes: List<YoutubeV2Node>,
        metadataNodes: List<Int>,
        index: Int,
        node: YoutubeV2Node,
    ): Boolean {
        val parent = node.parentIndex ?: return false
        return metadataNodes.any { siblingIndex ->
            if (siblingIndex == index) return@any false
            val sibling = nodes[siblingIndex]
            if (sibling.parentIndex != parent) return@any false
            val overlap = min(node.bottom, sibling.bottom) - max(node.top, sibling.top)
            if (overlap <= 0 || overlap.toFloat() / min(node.height, sibling.height).coerceAtLeast(1) < MIN_VERTICAL_OVERLAP) {
                return@any false
            }
            sequenceOf(sibling.text, sibling.contentDescription).filterNotNull().any(::hasUploaderMetadataProof)
        }
    }

    /**
     * YouTube sometimes merges title + uploader metadata into one accessibility
     * node. Split at each handle and accept only the segment that owns the
     * engagement/time metadata. A title mention before that segment is ignored.
     */
    internal fun verifiedUploaderHandle(value: String, semanticOwnerProof: Boolean = false): String? {
        val matches = handleRegex.findAll(value).toList()
        if (matches.isEmpty()) return null
        if (semanticOwnerProof) {
            return matches.last().value.let(YoutubeStudyV2Repository::normalizeHandle)
        }

        val leading = leadingHandleRegex.find(value)?.groupValues?.getOrNull(1)
        matches.forEachIndexed { index, match ->
            val segmentEnd = matches.getOrNull(index + 1)?.range?.first ?: value.length
            val segment = value.substring(match.range.last + 1, segmentEnd)
            val beginsUploaderLine = leading != null && match.range.first == value.indexOf(leading)
            val followsEarlierMention = index > 0
            if ((beginsUploaderLine || followsEarlierMention) && hasUploaderMetadataProof(segment)) {
                return YoutubeStudyV2Repository.normalizeHandle(match.value)
            }
        }
        return null
    }

    private val METRIC_COUNT_REGEX = Regex("\\b\\d+(?:\\.\\d+)?\\s*(?:k|m|b|lakh|crore)\\b", RegexOption.IGNORE_CASE)

    private fun hasUploaderMetadataProof(value: String): Boolean {
        val lower = value.lowercase()
        return UPLOADER_ENGAGEMENT_MARKERS.any(lower::contains) ||
            UPLOADER_CONTEXT_MARKERS.any(lower::contains) ||
            ((value.contains("·") || value.contains("•")) && value.any { it.isDigit() } &&
                (lower.contains("k") || lower.contains("m") || lower.contains("b") || lower.contains("lakh") || lower.contains("crore") ||
                    lower.contains("view") || lower.contains("like") || lower.contains("ago") || lower.contains("दृश्य") || lower.contains("पहले"))) ||
            METRIC_COUNT_REGEX.containsMatchIn(value)
    }

    private fun hasAncestorWithId(
        nodes: List<YoutubeV2Node>,
        node: YoutubeV2Node,
        markers: List<String>,
    ): Boolean {
        var index = node.parentIndex
        repeat(MAX_ANCESTOR_HOPS) {
            val current = index?.takeIf(nodes.indices::contains) ?: return false
            val id = nodes[current].viewId.orEmpty().lowercase()
            if (markers.any(id::contains)) return true
            index = nodes[current].parentIndex
        }
        return false
    }

    private fun isAdPlayback(
        nodes: List<YoutubeV2Node>,
        visible: List<Int>,
        playbackRegion: YoutubeV2Node,
    ): Boolean = visible.asSequence()
        .map(nodes::get)
        .filter { node -> node.top < playbackRegion.bottom && node.bottom > playbackRegion.top }
        .flatMap { node ->
            sequenceOf(node.text, node.contentDescription, node.viewId)
                .filterNotNull()
        }
        .map(String::lowercase)
        .any { value -> AD_PLAYBACK_MARKERS.any(value::contains) }

    private fun semanticOwnerCard(
        snapshot: YoutubeV2Snapshot,
        visible: List<Int>,
        playerBottom: Int,
    ): OwnerEvidence? {
        val nodes = snapshot.nodes
        val density = snapshot.density.coerceAtLeast(1f)
        return visible.asSequence()
            .filter { index ->
                val node = nodes[index]
                val heightDp = node.height / density
                node.clickable && node.top >= playerBottom - 8 * density &&
                    node.top <= playerBottom + OWNER_CARD_MAX_OFFSET_DP * density &&
                    heightDp in OWNER_CARD_MIN_HEIGHT_DP..OWNER_CARD_MAX_HEIGHT_DP &&
                    node.width <= snapshot.screenWidth * OWNER_CARD_MAX_WIDTH_RATIO &&
                    (hasImageDescendant(nodes, index) || node.contentDescription.orEmpty().startsWith("go to channel", true))
            }
            .mapNotNull { index -> cleanOwnerText(nodes[index].contentDescription ?: nodes[index].text) }
            .firstOrNull(::isPlausibleOwnerLabel)
            ?.let { value ->
                val handle = handleRegex.find(value)?.value?.let(YoutubeStudyV2Repository::normalizeHandle)
                OwnerEvidence(handle, value.takeUnless { handleRegex.matches(it) })
            }
    }

    private fun hasImageDescendant(nodes: List<YoutubeV2Node>, ancestor: Int): Boolean {
        var frontier = listOf(ancestor)
        repeat(OWNER_IMAGE_DESCENDANT_HOPS) {
            frontier = nodes.indices.filter { index -> nodes[index].parentIndex in frontier }
            if (frontier.any { index -> nodes[index].className.orEmpty().contains("ImageView", true) }) return true
            if (frontier.isEmpty()) return false
        }
        return false
    }

    private fun semanticOwner(nodes: List<YoutubeV2Node>, visible: List<Int>): OwnerEvidence? {
        visible.forEach { index ->
            if (!hasOwnerAncestor(nodes, index)) return@forEach
            sequenceOf(nodes[index].text, nodes[index].contentDescription).filterNotNull().forEach { value ->
                handleRegex.find(value)?.value?.let {
                    return OwnerEvidence(YoutubeStudyV2Repository.normalizeHandle(it), null)
                }
            }
        }
        return null
    }

    private fun hasOwnerAncestor(nodes: List<YoutubeV2Node>, start: Int): Boolean {
        var index: Int? = start
        repeat(MAX_ANCESTOR_HOPS) {
            val current = index?.takeIf(nodes.indices::contains) ?: return false
            val id = nodes[current].viewId.orEmpty().lowercase()
            if (ownerIds.any(id::contains)) return true
            index = nodes[current].parentIndex
        }
        return false
    }

    private fun parentOf(nodes: List<YoutubeV2Node>, index: Int?): Int? =
        index?.takeIf(nodes.indices::contains)?.let { nodes[it].parentIndex }

    private fun isVideoSurface(node: YoutubeV2Node): Boolean {
        val className = node.className.orEmpty()
        return className.contains("SurfaceView", true) || className.contains("TextureView", true)
    }

    internal fun isPlausibleOwnerLabel(value: String): Boolean {
        if (value.length !in 2..120) return false
        val lower = value.trim().lowercase()
        if (isWatchEngagementLabel(value) || isActionButtonText(lower)) return false
        if (ACTION_PREFIXES.any(lower::startsWith)) return false
        if (ACTION_SUFFIXES.any(lower::endsWith)) return false
        if (lower in setOf("exit full screen", "enter full screen", "full screen", "fullscreen", "play", "pause", "next video", "previous video", "close player", "close", "dismiss", "back", "quote", "description", "बंद करें", "वापस")) return false
        return INVALID_OWNER_WORDS.none(lower::contains)
    }

    private fun cleanText(value: String?): String? = value?.trim()?.replace(Regex("\\s+"), " ")
        ?.takeIf { it.isNotBlank() }

    internal fun cleanOwnerText(value: String?): String? {
        val cleaned = cleanText(value) ?: return null
        val withoutAction = cleaned.replace(Regex("^go to channel(?:\\s+|$)", RegexOption.IGNORE_CASE), "")
        return withoutAction
            .replace(METADATA_SUFFIX, "")
            .replace(SUBSCRIBER_SUFFIX, "")
            .trim(' ', '.', ',', '·', '-', '•', '|')
            .takeIf { it.isNotBlank() }
    }

    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    private const val MIN_SURFACE_WIDTH_RATIO = 0.35f
    /** A Short fills the screen; a fullscreen landscape video does not. */
    private const val SHORTS_RAIL_MIN_HEIGHT_RATIO = 0.60f
    private const val MIN_SHORTS_RAIL_CONTROLS = 2
    private const val MIN_SURFACE_HEIGHT_RATIO = 0.10f
    private const val AVATAR_MIN_DP = 20f
    private const val AVATAR_MAX_DP = 88f
    private const val MAX_AVATAR_ASPECT = 1.35f
    private const val MIN_HORIZONTAL_GAP_DP = -8f
    private const val MAX_HORIZONTAL_GAP_DP = 64f
    private const val MIN_VERTICAL_OVERLAP = 0.35f
    private const val OWNER_CARD_MAX_OFFSET_DP = 280f
    private const val OWNER_HANDLE_MAX_OFFSET_DP = 280f
    private const val OWNER_BAND_TOP_SLOP_DP = 16f
    private const val OWNER_CARD_MIN_HEIGHT_DP = 28f
    private const val OWNER_CARD_MAX_HEIGHT_DP = 140f
    private const val OWNER_CARD_MAX_WIDTH_RATIO = 0.90f
    private const val OWNER_IMAGE_DESCENDANT_HOPS = 4
    private const val MAX_ANCESTOR_HOPS = 5
    private const val FULLSCREEN_HUD_MAX_LEFT_RATIO = 0.55f
    private const val FULLSCREEN_HUD_MAX_TOP_RATIO = 0.30f
    private const val FULLSCREEN_HUD_TITLE_GAP_DP = 48f
    private const val FULLSCREEN_HUD_ALIGNMENT_DP = 72f
    private const val FULLSCREEN_SIDE_PANEL_LEFT_RATIO = 0.52f
    private val ACTION_PREFIXES = listOf(
        "open ", "close ", "show ", "hide ", "expand ", "collapse ", "view ",
        "tap ", "click ", "select ", "toggle ", "press ", "switch ", "create ",
        "add ", "reply ", "play ", "pause ", "replay ", "resume ", "stop ",
        "खोलें", "बंद करें", "दिखाएं", "छुपाएं", "जोड़ें", "बनाएं",
    )
    private val ACTION_SUFFIXES = listOf(
        " picker", " button", " icon", " avatar", " badge", " menu", " tray", " sheet",
        " dialog", " popup", " container", " cloud", " chips",
    )
    private val INVALID_OWNER_WORDS = listOf(
        "views", "likes", "comments", "subscribe", "subscribed", "share", "download",
        "save", "more", "play video", "minutes", "hours", "advertiser", "ad panel",
        "sponsored", "install", "सदस्यता", "टिप्पणियां",
        "home", "shorts", "subscriptions", "library", "you", "explore", "trending",
        "होम", "शॉर्ट्स", "सदस्यताएं", "लाइब्रेरी", "आप", "एक्सप्लोर", "ट्रेंडिंग",
        "emoji", "picker", "button", "avatar", "badge", "tooltip", "filter",
        "notification", "settings", "search", "overflow", "account", "profile picture",
        "cast", "remix", "reply", "replies", "caption", "subtitles", "quality", "speed",
        "autoplay", "auto-play", "shuffle", "loop", "playback", "custom emoji",
        "खोलें", "बंद करें", "इमोजी", "टिप्पणी", "सर्च", "फ़िल्टर", "प्रोफ़ाइल",
    )
    private val AD_PLAYBACK_MARKERS = listOf(
        "visit advertiser", "skip ad", "stop ad", "ad countdown", "ad badge",
    )
    private val SPONSORED_PANEL_MARKERS = listOf(
        "sponsored", "companion_ad", "companion ad", "ad_panel", "ad panel",
    )
    private val LIVE_CHAT_PANEL_MARKERS = listOf(
        "live chat", "live_chat", "chat panel", "chat_panel",
    )
    private val METADATA_SECTION_IDS = listOf("comment", "recommend", "suggest", "transcript", "description_panel", "description_sheet", "engagement_panel", "video_card", "compact_video", "chip_cloud")
    private val NON_OWNER_TEXT_IDS = METADATA_SECTION_IDS
    private val UPLOADER_ENGAGEMENT_MARKERS = listOf(" view", " views", " like", " likes")
    private val UPLOADER_CONTEXT_MARKERS = listOf(" ago", " watching", " subscriber", " subscribers")
    private val METADATA_SUFFIX = Regex(
        "\\s*(?:·|•|\\|)?\\s*[\\d.,\\u00a0]+(?:\\s*(?:k|m|b|lakh|crore))?\\s+(?:views?|likes?|subscribers?|watching|products?|ago).*$",
        RegexOption.IGNORE_CASE,
    )
    private val SUBSCRIBE_BUTTON_REGEX = Regex(
        "^(?:Subscribe to|Subscribed to|Unsubscribe from)\\s+(.+?)\\.?$",
        RegexOption.IGNORE_CASE,
    )
    private val HINDI_SUBSCRIBE_REGEX = Regex(
        "^(.+?)\\s+(?:की सदस्यता लें|की सदस्यता ली गई|की सदस्यता छोड़ें)\\.?$",
        RegexOption.IGNORE_CASE,
    )

    internal fun extractChannelFromSubscribeButton(
        nodes: List<YoutubeV2Node>,
        visible: List<Int>,
        playerBottom: Int? = null,
        density: Float = 1f,
    ): String? {
        return visible.asSequence().map { nodes[it] }
            .filter { node ->
                playerBottom == null || node.bottom >= playerBottom - 24 * density
            }
            .mapNotNull { node ->
                val desc = cleanText(node.contentDescription) ?: cleanText(node.text) ?: return@mapNotNull null
                val extracted = SUBSCRIBE_BUTTON_REGEX.find(desc)?.groupValues?.getOrNull(1)?.trim()
                    ?: HINDI_SUBSCRIBE_REGEX.find(desc)?.groupValues?.getOrNull(1)?.trim()
                extracted?.let(::cleanOwnerText)?.takeIf(::isPlausibleOwnerLabel)
            }
            .firstOrNull()
    }

    private val SUBSCRIBER_SUFFIX = Regex(
        "\\s+[\\d.,\\u00a0]+(?:\\s*(?:k|m|b|lakh|crore|लाख|करोड़))?\\s+(?:subscribers?|सदस्य)\\b.*$",
        RegexOption.IGNORE_CASE,
    )
    private val ACTION_BUTTON_TEXTS = setOf(
        "subscribe", "subscribed", "join", "share", "download", "thanks", "remix", "save", "clip", "more",
        "सदस्यता लें", "सदस्यता ली गई", "शेयर करें", "डाउनलोड करें", "धन्यवाद",
    )
    private val COMMENT_AND_VIDEO_REACTION_LABELS = setOf(
        "like this video", "dislike this video", "like this comment", "dislike this comment", "reply to this comment",
    )
    private val PLAYER_CONTROL_LABELS = setOf(
        "like this video", "dislike this video", "like this comment", "dislike this comment",
        "reply to this comment", "exit full screen", "enter full screen",
        "play video", "pause video", "next video", "previous video", "close player",
    )
    private val DISALLOWED_TITLE_WORDS = setOf(
        "sponsored", "advertiser", "promoted", "विज्ञापन", "install", "open app",
    )
    private fun isActionButtonText(lower: String): Boolean {
        if (ACTION_BUTTON_TEXTS.contains(lower)) return true
        if (lower.startsWith("subscribe to ") || lower.startsWith("सदस्यता लें ")) return true
        return false
    }
    private fun isDisallowedTitleText(lower: String): Boolean {
        if (isActionButtonText(lower)) return true
        if (PLAYER_CONTROL_LABELS.any { lower == it || lower.startsWith("$it ") }) return true
        if (DISALLOWED_TITLE_WORDS.any { lower == it || lower.startsWith("$it ") || lower.endsWith(" $it") }) return true
        return false
    }

    internal fun isHandleCompatibleWithDisplay(handle: String, displayName: String): Boolean {
        val h = handle.trim().removePrefix("@").lowercase().filter { it.isLetterOrDigit() }
        val d = displayName.trim().lowercase().filter { it.isLetterOrDigit() }
        if (h.isEmpty() || d.isEmpty()) return true
        if (h == d || h.contains(d) || d.contains(h)) return true
        // Check word-by-word (e.g. "Tanmay Bhat" -> ["tanmay", "bhat"])
        val words = displayName.trim().lowercase().split(Regex("[\\s_.-]+")).filter { it.length >= 3 }
        if (words.isNotEmpty() && words.any { h.contains(it) }) return true
        return false
    }
}
