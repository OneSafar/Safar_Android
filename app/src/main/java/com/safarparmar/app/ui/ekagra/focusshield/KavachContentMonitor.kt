package com.safarparmar.app.ui.ekagra.focusshield

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.safarparmar.app.R
import java.util.Locale

internal fun isInstagramReelViewer(
    visiblePager: Boolean,
    widthFraction: Float,
    heightFraction: Float,
    viewerControls: Set<String>,
): Boolean = visiblePager && widthFraction >= 0.75f &&
    (heightFraction >= 0.82f || (heightFraction >= 0.65f && viewerControls.size >= 2))

internal fun committedChromeHost(text: String?, focused: Boolean, inToolbar: Boolean): String? =
    text?.takeIf { !focused && inToolbar }?.let(KavachWebsiteHost::parse)

internal class KavachContentMonitor(
    private val service: AccessibilityService,
    private val handler: Handler,
    private val screenAvailable: () -> Boolean,
    private val wholeAppBlocked: (String) -> Boolean,
    private val returnToSafar: () -> Unit = {},
) {
    private data class Block(val feature: KavachContentFeature, val windowId: Int, val host: String? = null)

    private val overlay by lazy { KavachBlockOverlay(service, accessibilityOverlay = true) }
    private var rules = KavachContentRules()
    private val audio by lazy { BlockedContentAudio(service) }
    private var shown: Block? = null
    private var playbackRemoved: Block? = null
    private var protectionQueued = false
    private val protectPlayback = Runnable {
        protectionQueued = false
        protectInstagramPlayback()
    }
    private var exitFallback: Block? = null
    private var leaving: Block? = null
    private var inspectionQueued = false
    private var shownAtMs = 0L
    private var misses = 0
    private val inspect = Runnable {
        inspectionQueued = false
        scan()
    }

    fun setRules(updated: KavachContentRules) {
        if (rules == updated) return
        clear()
        rules = updated
        requestScan()
    }

    fun requestScan() {
        if (!inspectionQueued && KavachContentFeature.entries.any(rules::canInspect)) {
            inspectionQueued = true
            handler.postDelayed(inspect, 65L)
        }
    }

    fun clear() {
        handler.removeCallbacks(inspect)
        handler.removeCallbacks(protectPlayback)
        protectionQueued = false
        playbackRemoved = null
        inspectionQueued = false
        leaving = null
        audio.release()
        if (shown != null) overlay.dismiss()
        shown = null
        exitFallback = null
        shownAtMs = 0L
        misses = 0
    }

    fun scan() {
        if (leaving != null || KavachContentFeature.entries.none(rules::canInspect)) return
        val acknowledged = playbackRemoved
        if (acknowledged != null && shown == acknowledged) {
            val root = service.foregroundContentRoot(allowOwnOverlay = true)
            if (screenAvailable() && rules.canInspect(acknowledged.feature) &&
                root?.windowId == acknowledged.windowId &&
                root.packageName?.toString() == acknowledged.feature.targetPackage &&
                !wholeAppBlocked(acknowledged.feature.targetPackage)
            ) return
            clear()
            return
        }
        val block = currentBlock(allowOwnOverlay = shown != null && overlay.isShowing)
        if (block == null) {
            if (shown == null) return
            // Window bookkeeping lags behind our own overlay, so a single miss is
            // usually transient. Dismissing on it makes the overlay blink.
            misses++
            if (misses < MISSES_BEFORE_DISMISS || SystemClock.uptimeMillis() - shownAtMs < MIN_VISIBLE_MS) {
                requestScan()
                return
            }
            clear()
            return
        }
        misses = 0
        if (block != shown || !overlay.isShowing) show(block)
    }

    private fun currentBlock(allowOwnOverlay: Boolean, allowKeyboard: Boolean = true): Block? {
        if (!screenAvailable()) return null
        val root = service.foregroundContentRoot(allowOwnOverlay, allowKeyboard) ?: return null
        val packageName = root.packageName?.toString() ?: return null
        val feature = KavachContentFeature.entries.firstOrNull { it.targetPackage == packageName } ?: return null
        if (!rules.canInspect(feature) || wholeAppBlocked(packageName)) return null
        return when (feature) {
            // Only the Reels viewer is blocked. A Reel playing inside the feed
            // could not be left reliably, so it is not detected at all.
            KavachContentFeature.INSTAGRAM_REELS ->
                if (isFullscreenReel(root)) Block(feature, root.windowId) else null
            KavachContentFeature.WEBSITES -> chromeHost(root)
                ?.takeIf { KavachWebsiteHost.isBlocked(it, rules.domains) }
                ?.let { Block(feature, root.windowId, it) }
        }
    }

    private fun show(block: Block) {
        if (shown != block || !overlay.isShowing) shownAtMs = SystemClock.uptimeMillis()
        shown = block
        misses = 0
        val reels = block.feature == KavachContentFeature.INSTAGRAM_REELS
        // A second sheet for the same surface means the exit did not work.
        // Offer the way out instead of repeating a button that just failed.
        val finalAction = exitFallback == block
        // A Reel keeps playing behind a translucent scrim; hide it completely and pause the video.
        if (reels) BlockedMediaEnforcer.stop(service, block.feature.targetPackage)
        overlay.showContent(
            title = if (reels) service.getString(R.string.kavach_reels_blocked)
                else service.getString(R.string.kavach_website_blocked, block.host),
            subtitle = service.getString(if (reels) R.string.kavach_reels_block_body else R.string.kavach_website_block_body),
            buttonText = service.getString(when {
                finalAction -> R.string.kavach_content_return_to_safar
                reels -> R.string.common_back
                else -> R.string.kavach_leave_site
            }),
            onAction = {
                if (finalAction) {
                    leaving = block
                    service.afterContentOverlayRemoved(handler, block.feature.targetPackage, block.windowId,
                        stillCurrent = { leaving == block }) { root ->
                        if (root != null && currentBlock(allowOwnOverlay = false) == block) returnToSafar()
                        clear()
                    }
                } else leave(block)
            },
            opaqueBackground = reels,
        )
        if (reels) schedulePlaybackProtection()
    }

    private fun leave(block: Block) {
        if (shown != block || leaving != null) return
        if (playbackRemoved == block) {
            clear()
            requestScan()
            return
        }
        leaving = block
        service.afterContentOverlayRemoved(handler, block.feature.targetPackage, block.windowId,
            stillCurrent = { leaving == block }) { root ->
            if (root != null && rules.canInspect(block.feature) && !wholeAppBlocked(block.feature.targetPackage)) {
                if (block.feature == KavachContentFeature.INSTAGRAM_REELS) {
                    leaveInstagram(root)
                } else if (currentBlock(allowOwnOverlay = false, allowKeyboard = false) == block) {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                }
            }
            handler.postDelayed({
                if (leaving != block) return@postDelayed
                leaving = null
                val next = currentBlock(allowOwnOverlay = false)
                if (next?.feature == block.feature) {
                    exitFallback = next
                    show(next)
                } else {
                    clear()
                    scan()
                }
            }, 320L)
        }
    }

    private fun schedulePlaybackProtection() {
        if (protectionQueued || shown?.feature != KavachContentFeature.INSTAGRAM_REELS) return
        protectionQueued = true
        handler.postDelayed(protectPlayback, 150L)
    }

    private fun protectInstagramPlayback() {
        val block = shown ?: return
        if (block.feature != KavachContentFeature.INSTAGRAM_REELS || leaving != null) return
        val root = service.foregroundContentRoot(allowOwnOverlay = true)
        if (!screenAvailable() || !rules.canInspect(block.feature) || root?.windowId != block.windowId ||
            root.packageName?.toString() != block.feature.targetPackage || wholeAppBlocked(block.feature.targetPackage)
        ) {
            clear()
            return
        }
        if (isFullscreenReel(root)) {
            if (!audio.silence(root)) {
                // A muted or hidden video is still playing. Remove the playback
                // surface when Instagram exposes no confirmed pause state.
                leaveInstagram(root, allowGlobalBack = false)
            }
            schedulePlaybackProtection()
        } else {
            playbackRemoved = block
            // Keep the audio hold until the acknowledgement is dismissed.
            // Autoplay can otherwise restart a background player on focus gain.
            schedulePlaybackProtection()
        }
    }

    private fun leaveInstagram(root: AccessibilityNodeInfo) = leaveInstagram(root, allowGlobalBack = true)

    private fun leaveInstagram(root: AccessibilityNodeInfo, allowGlobalBack: Boolean) {
        val back = listOf("action_bar_button_back", "clips_viewer_action_bar_back_button")
            .asSequence().flatMap { root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/$it").asSequence() }
            .firstOrNull { it.isVisibleToUser && it.isClickable }
        if (back?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return
        // A selected Reels tab is a top-level destination. Home is its in-app exit.
        val reelsTabSelected = root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/clips_tab")
            .any { it.isVisibleToUser && it.isSelected } ||
            tabIsSelected(bottomNavTab(root, REELS_TAB_LABELS))
        val home = listOf("feed_tab", "home_tab").asSequence()
            .flatMap { root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/$it").asSequence() }
            .firstOrNull { it.isVisibleToUser && it.isClickable }
            ?: bottomNavTab(root, HOME_TAB_LABELS)
        if ((reelsTabSelected || !allowGlobalBack) &&
            home?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        ) return
        if (allowGlobalBack) service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    }

    /**
     * Instagram renames its tab view ids between releases, so the bottom bar is
     * found by its labels and position instead. Without this the Home tab is
     * never clicked and Back alone cannot leave a top-level Reels tab.
     */
    private fun bottomNavTab(root: AccessibilityNodeInfo, labels: Set<String>): AccessibilityNodeInfo? {
        val window = Rect().also(root::getBoundsInScreen)
        if (window.isEmpty) return null
        val strip = window.bottom - window.height() * 0.16f
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0
        while (queue.isNotEmpty() && count++ < 650) {
            val node = queue.removeFirst()
            val bounds = Rect().also(node::getBoundsInScreen)
            if (node.isVisibleToUser && bounds.centerY() >= strip) {
                val label = (node.contentDescription ?: node.text)?.toString()
                    ?.trim()?.lowercase(Locale.ROOT)?.removeSuffix(" tab")?.trim()
                if (label in labels) {
                    var candidate: AccessibilityNodeInfo? = node
                    repeat(4) {
                        val current = candidate ?: return@repeat
                        if (current.isClickable) return current
                        candidate = current.parent
                    }
                    candidate?.takeIf { it.isClickable }?.let { return it }
                }
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
        return null
    }

    /** A tab marks itself selected on the clickable row or on an ancestor. */
    private fun tabIsSelected(tab: AccessibilityNodeInfo?): Boolean {
        var node = tab ?: return false
        repeat(3) {
            if (node.isSelected) return true
            node = node.parent ?: return false
        }
        return false
    }

    
    
    private fun isFullscreenReel(root: AccessibilityNodeInfo): Boolean {
        val pager = root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/clips_viewer_view_pager")
            .firstOrNull { it.isVisibleToUser } ?: return false
        val windowBounds = Rect().also(root::getBoundsInScreen)
        val pagerBounds = Rect().also(pager::getBoundsInScreen)
        if (windowBounds.isEmpty || !pagerBounds.intersect(windowBounds)) return false
        val width = pagerBounds.width().toFloat() / windowBounds.width()
        val height = pagerBounds.height().toFloat() / windowBounds.height()
        if (isInstagramReelViewer(true, width, height, emptySet())) return true
        if (width < 0.75f || height < 0.65f) return false

        val controls = mutableSetOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(pager)
        var inspected = 0
        while (queue.isNotEmpty() && inspected++ < 300) {
            val node = queue.removeFirst()
            val bounds = Rect().also(node::getBoundsInScreen)
            if (node.isVisibleToUser && bounds.centerX() >= pagerBounds.left + pagerBounds.width() * 0.72f) {
                val label = node.contentDescription?.toString()?.trim()?.lowercase(Locale.ROOT)
                when (label) {
                    "like", "unlike", "पसंद करें" -> controls += "like"
                    "comment", "comments", "टिप्पणी करें" -> controls += "comment"
                    "share", "send", "शेयर करें" -> controls += "share"
                }
            }
            if (controls.size >= 2) return true
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
        }
        return false
    }

    private fun chromeHost(root: AccessibilityNodeInfo): String? {
        val incognitoBadge = root.findAccessibilityNodeInfosByViewId("$CHROME_ID/location_bar_incognito_badge")
        if (incognitoBadge.any { it.isVisibleToUser }) return null
        return root.findAccessibilityNodeInfosByViewId("$CHROME_ID/url_bar").firstNotNullOfOrNull { address ->
            if (!address.isVisibleToUser || address.windowId != root.windowId || address.isPassword) {
                return@firstNotNullOfOrNull null
            }
            var parent = address.parent
            var locationBar = false
            repeat(5) {
                when (parent?.viewIdResourceName) {
                    "$CHROME_ID/location_bar" -> locationBar = true
                    "$CHROME_ID/toolbar" -> return@firstNotNullOfOrNull committedChromeHost(
                        address.text?.toString(), address.isFocused, locationBar,
                    )
                }
                parent = parent?.parent
            }
            null
        }
    }

    private companion object {
        /** Consecutive empty scans before the overlay is taken down. */
        const val MISSES_BEFORE_DISMISS = 3
        /** Keep a freshly shown overlay up at least this long so it cannot flicker. */
        const val MIN_VISIBLE_MS = 600L
        val HOME_TAB_LABELS = setOf("home", "होम")
        val REELS_TAB_LABELS = setOf("reels", "reel", "रील", "रील्स")
        const val INSTAGRAM_ID = "com.instagram.android:id"
        const val CHROME_ID = "com.android.chrome:id"
    }
}
