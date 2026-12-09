package com.safarparmar.app.ui.ekagra.focusshield

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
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

internal fun reelExitConfirmed(viewerVisible: Boolean, profileSelected: Boolean): Boolean =
    !viewerVisible && profileSelected

internal class KavachContentMonitor(
    private val service: AccessibilityService,
    private val handler: Handler,
    private val screenAvailable: () -> Boolean,
    private val wholeAppBlocked: (String) -> Boolean,
    private val returnToSafar: () -> Unit = {},
) {
    private enum class ReelExit { NAVIGATING, ACKNOWLEDGE, LEAVING_APP }

    private val overlay by lazy { KavachBlockOverlay(service, accessibilityOverlay = true) }
    private val audio by lazy { BlockedContentAudio(service) }
    private var rules = KavachContentRules()
    private var reelExit: ReelExit? = null
    private var reelCheckAfter = 0L
    private var reelExitDeadline = 0L
    private var safeSince: Long? = null
    private var chromeUnknownSince: Long? = null
    private var chromeRedirectAfter = 0L
    private var chromeBlockReported = false
    private var inspectionQueued = false
    private var exitRequested = false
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

    fun requestScan(event: AccessibilityEvent? = null) {
        if (KavachContentFeature.entries.none(rules::canInspect)) return
        val reelsTabClicked = event?.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED &&
            event.packageName?.toString() == KavachContentFeature.INSTAGRAM_REELS.targetPackage &&
            event.source?.viewIdResourceName == "$INSTAGRAM_ID/clips_tab"
        if (reelsTabClicked) {
            handler.removeCallbacks(inspect)
            inspectionQueued = false
            scheduleScan(0L)
        } else scheduleScan(65L)
    }

    private fun scheduleScan(delay: Long) {
        if (inspectionQueued) return
        inspectionQueued = true
        handler.postDelayed(inspect, delay)
    }

    fun clear() {
        handler.removeCallbacks(inspect)
        inspectionQueued = false
        clearReelExit()
        clearChromeBlock()
    }

    private fun clearReelExit() {
        if (reelExit != null) {
            overlay.dismiss()
            audio.release()
        }
        reelExit = null
        safeSince = null
        exitRequested = false
    }

    fun scan() {
        if (KavachContentFeature.entries.none(rules::canInspect)) return
        if (!screenAvailable()) {
            clear()
            return
        }
        val root = service.foregroundContentRoot(allowOwnOverlay = reelExit != null)
        if (root == null) {
            if (reelExit != null || chromeUnknownSince != null) scheduleScan(100L)
            return
        }
        val packageName = root.packageName?.toString()
        if (packageName != KavachContentFeature.INSTAGRAM_REELS.targetPackage) clearReelExit()
        if (packageName != KavachContentFeature.WEBSITES.targetPackage) {
            clearChromeBlock()
        }
        if (packageName == null || wholeAppBlocked(packageName)) {
            clear()
            return
        }
        when (packageName) {
            KavachContentFeature.INSTAGRAM_REELS.targetPackage ->
                if (rules.canInspect(KavachContentFeature.INSTAGRAM_REELS)) inspectInstagram(root)
            KavachContentFeature.WEBSITES.targetPackage ->
                if (rules.canInspect(KavachContentFeature.WEBSITES)) inspectChrome(root)
        }
    }

    private fun inspectInstagram(root: AccessibilityNodeInfo) {
        val blocked = isReelsTabSelected(root) || isFullscreenReel(root)
        val now = SystemClock.uptimeMillis()
        when (reelExit) {
            null -> if (blocked) {
                reelExit = ReelExit.NAVIGATING
                reelCheckAfter = now + REEL_SETTLE_MS
                reelExitDeadline = now + REEL_EXIT_TIMEOUT_MS
                showReelNotice()
                audio.silence(root)
                if (!openInstagramProfile(root)) leaveInstagram(root)
                scheduleScan(REEL_SETTLE_MS)
            }
            ReelExit.ACKNOWLEDGE -> {
                if (canAcknowledge(root, blocked)) {
                    if (exitRequested) clearReelExit()
                } else {
                    // Instagram can complete a pending navigation after the first safe read.
                    reelExit = ReelExit.NAVIGATING
                    reelCheckAfter = now
                    safeSince = null
                    scheduleScan(0L)
                }
            }
            ReelExit.NAVIGATING -> {
                if (now < reelCheckAfter) {
                    scheduleScan(reelCheckAfter - now)
                    return
                }
                if (canAcknowledge(root, blocked)) {
                    val since = safeSince ?: now.also { safeSince = it }
                    if (now - since >= REEL_SAFE_MS) {
                        if (exitRequested) clearReelExit() else reelExit = ReelExit.ACKNOWLEDGE
                        return
                    }
                    scheduleScan(REEL_SAFE_MS - (now - since))
                } else {
                    safeSince = null
                    audio.silence(root)
                    reelCheckAfter = now + REEL_SETTLE_MS
                    if (now >= reelExitDeadline) {
                        reelExit = ReelExit.LEAVING_APP
                        returnToSafar()
                    } else {
                        openInstagramProfile(root)
                    }
                    scheduleScan(REEL_SETTLE_MS)
                }
            }
            ReelExit.LEAVING_APP -> {
                if (now >= reelCheckAfter) {
                    audio.silence(root)
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                    reelCheckAfter = now + REEL_EXIT_TIMEOUT_MS
                }
                scheduleScan(reelCheckAfter - now)
            }
        }
    }

    private fun showReelNotice() {
        overlay.showContent(
            title = service.getString(R.string.kavach_reels_blocked),
            subtitle = service.getString(R.string.kavach_reels_block_body),
            buttonText = service.getString(R.string.common_ok),
            onAction = {
                exitRequested = true
                scan()
            },
            opaqueBackground = true,
            dismissOnOutsideTap = true,
            dismissOnAction = false,
        )
    }

    private fun canAcknowledge(root: AccessibilityNodeInfo, blocked: Boolean): Boolean =
        reelExitConfirmed(blocked, tabIsSelected(instagramProfileTab(root)))

    private fun leaveInstagram(root: AccessibilityNodeInfo) {
        val back = listOf("action_bar_button_back", "clips_viewer_action_bar_back_button")
            .asSequence().flatMap { root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/$it").asSequence() }
            .firstOrNull { it.isVisibleToUser && it.isClickable }
        if (back?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true || openInstagramHome(root)) return
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    }

    private fun isReelsTabSelected(root: AccessibilityNodeInfo): Boolean =
        root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/clips_tab")
            .any { it.isVisibleToUser && tabIsSelected(it) } ||
            tabIsSelected(bottomNavTab(root, REELS_TAB_LABELS))

    private fun inspectChrome(root: AccessibilityNodeInfo) {
        val now = SystemClock.uptimeMillis()
        val decision = chromeWebsiteDecision(root)
        val shouldRedirect = when (decision) {
            ChromeDecision.ALLOW -> {
                clearChromeBlock()
                false
            }
            ChromeDecision.BLOCK -> true
            ChromeDecision.UNKNOWN -> {
                val since = chromeUnknownSince ?: now.also { chromeUnknownSince = it }
                if (now - since < CHROME_SETTLE_MS) {
                    scheduleScan(CHROME_SETTLE_MS - (now - since))
                    false
                } else true
            }
        }
        if (shouldRedirect) {
            if (now >= chromeRedirectAfter) {
                chromeRedirectAfter = now + CHROME_SETTLE_MS
                returnToSafar()
                if (!chromeBlockReported) {
                    chromeBlockReported = true
                    Toast.makeText(service, R.string.kavach_website_allowlist_notice, Toast.LENGTH_SHORT).show()
                }
                scheduleScan(100L)
            } else scheduleScan(chromeRedirectAfter - now)
        }
    }

    private fun clearChromeBlock() {
        chromeUnknownSince = null
        chromeRedirectAfter = 0L
        chromeBlockReported = false
    }

    private enum class ChromeDecision { ALLOW, BLOCK, UNKNOWN }

    private fun chromeWebsiteDecision(root: AccessibilityNodeInfo): ChromeDecision {
        fun visible(id: String) = root.findAccessibilityNodeInfosByViewId("$CHROME_ID/$id")
            .firstOrNull { it.isVisibleToUser && it.windowId == root.windowId && !it.isPassword }
        if (visible("location_bar_incognito_badge") != null || visible("incognito_new_tab_page") != null) {
            return ChromeDecision.BLOCK
        }
        val address = visible("url_bar")
        if (address?.isFocused == true || address == null && visible("search_box_text")?.isFocused == true) {
            return ChromeDecision.ALLOW
        }
        val host = committedChromeHost(address?.text?.toString(), focused = false, inToolbar = address != null)
        if (host != null) {
            return if (KavachWebsiteHost.isAllowed(host, rules.domains)) ChromeDecision.ALLOW else ChromeDecision.BLOCK
        }
        if (listOf("ntp_content", "search_box", "tab_list_recycler_view").any { visible(it) != null }) {
            return ChromeDecision.ALLOW
        }
        return ChromeDecision.UNKNOWN
    }

    private fun openInstagramHome(root: AccessibilityNodeInfo): Boolean {
        val home = instagramHomeTab(root) ?: return false
        return !tabIsSelected(home) && home.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun instagramHomeTab(root: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        listOf("feed_tab", "home_tab").asSequence()
            .flatMap { root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/$it").asSequence() }
            .firstOrNull { it.isVisibleToUser && it.isClickable }
            ?: bottomNavTab(root, HOME_TAB_LABELS)

    private fun openInstagramProfile(root: AccessibilityNodeInfo): Boolean {
        val profile = instagramProfileTab(root)
        return profile != null && !tabIsSelected(profile) &&
            profile.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun instagramProfileTab(root: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/profile_tab")
            .firstOrNull { it.isVisibleToUser && it.isClickable }
            ?: bottomNavTab(root, PROFILE_TAB_LABELS)

    /** Fall back to the bottom bar's position and labels when Instagram changes its view IDs. */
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
        if (root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_ID/clips_viewer_action_bar_back_button")
                .any { it.isVisibleToUser && it.isClickable }
        ) return true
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

    private companion object {
        const val REEL_SETTLE_MS = 320L
        const val REEL_SAFE_MS = 200L
        const val REEL_EXIT_TIMEOUT_MS = 1_600L
        const val CHROME_SETTLE_MS = 500L
        val HOME_TAB_LABELS = setOf("home", "होम")
        val PROFILE_TAB_LABELS = setOf("profile", "प्रोफ़ाइल", "प्रोफाइल")
        val REELS_TAB_LABELS = setOf("reels", "reel", "रील", "रील्स")
        const val INSTAGRAM_ID = "com.instagram.android:id"
        const val CHROME_ID = "com.android.chrome:id"
    }
}
