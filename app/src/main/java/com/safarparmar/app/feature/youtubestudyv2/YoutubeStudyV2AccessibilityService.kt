package com.safarparmar.app.feature.youtubestudyv2

import com.safarparmar.app.R

import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.view.accessibility.AccessibilityNodeInfo
import com.safarparmar.app.BuildConfig
import com.safarparmar.app.MainActivity
import com.safarparmar.app.feature.youtubeinsights.YoutubeInsightsRepository
import com.safarparmar.app.notifications.NotificationDeepLinkHandler
import com.safarparmar.app.ui.ekagra.focusshield.KavachBlockOverlay
import com.safarparmar.app.ui.ekagra.focusshield.KavachContentFeature
import com.safarparmar.app.ui.ekagra.focusshield.KavachContentMonitor
import com.safarparmar.app.ui.ekagra.focusshield.KavachContentRules
import com.safarparmar.app.ui.ekagra.focusshield.FocusShieldRepository
import com.safarparmar.app.ui.ekagra.focusshield.afterContentOverlayRemoved
import com.safarparmar.app.ui.ekagra.focusshield.foregroundContentRoot
import com.safarparmar.app.ui.navigation.Routes
import androidx.compose.ui.graphics.toArgb
import com.safarparmar.app.ui.theme.RoyalPurpleDark
import com.safarparmar.app.ui.theme.RoyalPurpleDeep
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/**
 * Channel decisions follow a video tap or a restored, identified watch page.
 * A confirmed Shorts viewer is always blocked locally and never needs identity
 * resolution or a backend request.
 */
@AndroidEntryPoint
class YoutubeStudyV2AccessibilityService : AccessibilityService() {
    @Inject lateinit var repository: YoutubeStudyV2Repository
    @Inject lateinit var preferences: YoutubeStudyV2Preferences
    @Inject lateinit var youtubeInsightsRepository: YoutubeInsightsRepository
    @Inject lateinit var focusShieldRepository: FocusShieldRepository

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val session = YoutubeStudyV2Session()
    private var classificationObserver: Job? = null
    private var enabledObserver: Job? = null
    private var contentObserver: Job? = null
    private val contentMonitor by lazy {
        KavachContentMonitor(
            service = this,
            handler = handler,
            screenAvailable = { screenIsInteractive() && !blockOverlayVisible },
            wholeAppBlocked = { focusShieldRepository.isWholeAppBlocked(it) },
            returnToSafar = { openSafar(Routes.FOCUS_SHIELD) },
        )
    }
    private val overlay by lazy { KavachBlockOverlay(this, accessibilityOverlay = true) }
    private val blockedAudio by lazy { com.safarparmar.app.ui.ekagra.focusshield.BlockedContentAudio(this) }
    private var latestDetectionReport: YoutubeDetectionReport? = null
    private var firstStableRead: YoutubeV2Observation? = null
    @Volatile private var lastEvaluatedKey: String? = null
    @Volatile private var evaluationGeneration = 0L
    private var navigatingFromBlock = false
    private val blockDismissal = YoutubeBlockDismissal()
    private var verifiedVideo: YoutubeVerifiedVideo? = null
    private val fullscreenTransition = YoutubeFullscreenTransition()
    private var fullscreenMissingSinceMs: Long? = null
    private var fullscreenHudRevealAtMs = 0L
    private var fullscreenHudRevealAttempts = 0
    private var fullscreenHudRevealInFlight = false
    private var fullscreenSidePanelDismissAtMs = 0L
    private var fullscreenSidePanelDismissAttempts = 0
    private var fullscreenSidePanelDismissInFlight = false
    // Next was tapped inside fullscreen while a productive video was verified.
    private var fullscreenCarryFromNextTap = false
    // One exit-fullscreen attempt per unidentified fullscreen episode.
    private var fullscreenExitAttempted = false
    // Owner seen on the watch page but not yet evaluated. Lets a floating
    // player that appears in the meantime wait for the result.
    private var floatingCandidate: YoutubeV2Observation? = null
    private var floatingCandidateAtMs = 0L
    private var floatingEvaluationJob: Job? = null
    private var ignoreHudRevealClickUntilMs = 0L
    private var pausedForFullscreenIdentity = false
    private var blockNavigationGeneration = 0L
    private var pendingEvaluationKey: String? = null
    private var evaluationJob: Job? = null
    private var savingAllowlistEntry = false
    private var confirmation: Runnable? = null
    private var confirmationKey: String? = null
    private var lastLoggedKey: String? = null
    private var lastYoutubeTapMs = 0L

    private fun trace(message: String) {
        if (BuildConfig.DEBUG) android.util.Log.d("YTV2_DEBUG",
            "t=${SystemClock.elapsedRealtime()} tapAgeMs=${if (lastYoutubeTapMs > 0) SystemClock.elapsedRealtime() - lastYoutubeTapMs else -1} $message")
    }
    private var blockOverlayVisible = false
    private var youtubeBlockWindowId: Int? = null
    private var blockShownAtMs = 0L
    private var blockMisses = 0
    private var lastWatchWindowId: Int? = null
    private var ownerMissingSinceMs: Long? = null
    private var ownerRecoveryAttempts = 0
    private var pendingYoutubeClickAtMs: Long? = null
    private var analyticsOpen = false
    private var analyticsChannelId: String? = null
    private var analyticsCategory: String? = null
    private var analyticsShorts = false
    private var lastWatchedChannelId: String? = null
    private var lastWatchedDisplayName: String? = null
    private var lastWatchedExactHandle: String? = null
    private var lastWatchedClassification: YoutubeChannelClassification? = null
    private var classificationsByChannelId: Map<String, YoutubeChannelClassification> = emptyMap()

    private var lastPipAnalyticsAtMs = 0L
    private val launcherPackageName: String? by lazy {
        packageManager.resolveActivity(
            android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_HOME),
            0,
        )?.activityInfo?.packageName
    }

    private val pipMonitor = object : Runnable {
        override fun run() {
            if (blockOverlayVisible && !shouldKeepYoutubeBlockOverlay(
                    screenAvailable = screenIsInteractive(),
                    youtubeForeground = isYoutubeOverlayHostVisible(),
                )
            ) {
                // Window bookkeeping lags behind our own overlay, so a single
                // miss is usually transient. Dismissing on it makes the block
                // screen blink and shows the video again.
                if (blockOverlayMissConfirmed(blockMisses.also { blockMisses = it + 1 })) {
                    dismissBlockOverlaySilently()
                }
            } else if (preferences.enabled.value) {
                blockMisses = 0
                // Window lookup is cheap. The in-app mini-player needs a full
                // node-tree traversal and is handled from parsed observations.
                enforceYoutubePip()
            }
            handler.postDelayed(this, PIP_CHECK_MS)
        }
    }

    private var scheduledReadAtMs = Long.MAX_VALUE
    private val debounce = Runnable {
        scheduledReadAtMs = Long.MAX_VALUE
        captureFirstRead()
    }
    private val heartbeat = object : Runnable {
        override fun run() {
            if (preferences.enabled.value) {
                preferences.recordAccessibilityHeartbeat()
            }
            handler.postDelayed(this, HEARTBEAT_MS)
        }
    }
    private val analyticsHeartbeat = object : Runnable {
        override fun run() {
            handler.postDelayed(this, ANALYTICS_HEARTBEAT_MS)
            contentMonitor.scan()
            if (!preferences.enabled.value) {
                stopAnalytics()
                return
            }
            if (blockOverlayVisible && screenIsInteractive()) {
                youtubeWindowRoot()?.takeIf { it.windowId == youtubeBlockWindowId }?.let {
                    blockedAudio.silence(it)
                    pauseMedia()
                }
            }
            if (navigatingFromBlock || blockOverlayVisible) return
            // YouTube occasionally changes the watch page without sending a
            // useful accessibility event. Process the watchdog snapshot now;
            // scheduling another debounced read added several seconds on some
            // devices when content-change events kept replacing that callback.
            captureFirstRead()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        _connection.value = true
        contentObserver?.cancel()
        contentObserver = scope.launch(Dispatchers.Main.immediate) {
            combine(preferences.enabled, focusShieldRepository.contentRules) { enabled, content ->
                enabled to content
            }.collect { (enabled, content) ->
                updateContentEventScope(enabled, content)
                contentMonitor.setRules(content)
                if (enabled) scheduleRead(0L)
            }
        }
        enabledObserver?.cancel()
        enabledObserver = scope.launch(Dispatchers.Main.immediate) {
            preferences.enabled.collect { enabled ->
                if (enabled) {
                    scheduleRead(0L)
                } else {
                    clearPlaybackState()
                    YoutubeStudyV2GuardService.stop(this@YoutubeStudyV2AccessibilityService)
                }
            }
        }
        classificationObserver?.cancel()
        classificationObserver = scope.launch(Dispatchers.Main.immediate) {
            repository.classifications.collect { classifications ->
                classificationsByChannelId = classifications.associate { entity ->
                    entity.channelId to YoutubeChannelClassification.fromWire(entity.classification)
                }
                val watchedChannelId = lastWatchedChannelId
                val playbackGeneration = evaluationGeneration
                val currentClassification = currentYoutubePlaybackClassification(
                    channelId = watchedChannelId,
                    previous = lastWatchedClassification,
                    observedRules = classificationsByChannelId,
                    reload = { channelId ->
                        withContext(Dispatchers.IO) { repository.evaluateChannelId(channelId).classification }
                    },
                )
                // A read can suspend while the user disables Focus or selects another video.
                if (evaluationGeneration != playbackGeneration || lastWatchedChannelId != watchedChannelId) {
                    return@collect
                }
                lastWatchedClassification = currentClassification
                if (currentClassification != YoutubeChannelClassification.PRODUCTIVE) {
                    verifiedVideo = null
                }
                // Invalidate both cached and in-flight decisions after a saved rule
                // change. The next stable read uses the updated local allowlist.
                evaluationGeneration++
                lastEvaluatedKey = null
                firstStableRead = null
                stopAnalytics()
                if (preferences.enabled.value && isYoutubeVisible()) scheduleRead(0L)
            }
        }
        if (preferences.enabled.value) {
            preferences.recordAccessibilityHeartbeat()
            YoutubeStudyV2GuardService.start(this)
            // A restore at app start may have given up before Android connected
            // this service. Finish it now and clear the "connection" error.
            focusShieldRepository.onYoutubeMonitorConnected()
        }
        handler.removeCallbacks(pipMonitor)
        handler.post(pipMonitor)
        handler.removeCallbacks(heartbeat)
        handler.post(heartbeat)
        handler.removeCallbacks(analyticsHeartbeat)
        handler.post(analyticsHeartbeat)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        contentMonitor.requestScan(event)
        if (!preferences.enabled.value) {
            return
        }
        if (event?.packageName?.toString() == YoutubeStudyV2Parser.YOUTUBE_PACKAGE &&
            event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            lastYoutubeTapMs = SystemClock.elapsedRealtime()
            trace("CLICK id=${event.source?.viewIdResourceName} label=${event.contentDescription ?: event.source?.contentDescription}")
            if (isShortsClick(event)) {
                // A new Shorts entry supersedes an unfinished return or channel lookup.
                evaluationGeneration++
                evaluationJob?.cancel()
                pendingEvaluationKey = null
                blockNavigationGeneration++
                navigatingFromBlock = false
                dismissBlockOverlaySilently()
                beginShortsTap()
                return
            }
        }
        if (navigatingFromBlock || blockOverlayVisible) return
        // PiP belongs to a separate window even while another app has focus.
        // Avoid a full mini-player tree scan on every accessibility event.
        if (enforceYoutubePip()) return
        if (event?.packageName?.toString() != YoutubeStudyV2Parser.YOUTUBE_PACKAGE) {
            stopAnalytics()
            return
        }
        preferences.recordAccessibilityHeartbeat()

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val clickAtMs = SystemClock.elapsedRealtime()
            if (clickAtMs <= ignoreHudRevealClickUntilMs) {
                scheduleRead(HUD_READ_DELAY_MS)
                return
            }
            val sourceId = event.source?.viewIdResourceName.orEmpty().lowercase()
            val sourceLabel = (event.source?.contentDescription ?: event.contentDescription ?: event.source?.text)
                ?.toString().orEmpty().lowercase()
            if (sourceId.contains("fullscreen") || sourceId.contains("full_screen") ||
                sourceLabel in setOf("full screen", "fullscreen", "enter full screen", "exit full screen")) {
                // Capture the owner before YouTube replaces the portrait metadata.
                // The click event may arrive after rotation has already emptied the tree.
                fullscreenTransition.beginLayoutTransition(clickAtMs)
                readObservation()
                fullscreenTransition.beginLayoutTransition(clickAtMs)
                scheduleRead(CLICK_TRANSITION_MS)
                return
            }
            if (isCurrentWatchPageInteraction(sourceId, sourceLabel)) {
                scheduleRead(SHORTS_PROBE_MS)
                return
            }
            if (isShortsClick(event)) {
                beginShortsTap()
            } else if (isVideoCardClick(event) ||
                isFullscreenPlaybackChangeControl(sourceId, sourceLabel)
            ) {
                val carryProductive = isFullscreenPlaybackChangeControl(sourceId, sourceLabel) &&
                    lastWatchedClassification == YoutubeChannelClassification.PRODUCTIVE &&
                    verifiedVideo != null
                beginVideoTap(clickAtMs)
                fullscreenCarryFromNextTap = carryProductive
                scheduleRead(CLICK_TRANSITION_MS)
            } else {
                // YouTube does not consistently label video-card clicks across
                // devices and experiments. Arm the click, then let a confirmed
                // watch page create the session; a feed click remains inert.
                if (session.state == YoutubeStudyV2Session.State.BROWSING) {
                    pendingYoutubeClickAtMs = clickAtMs
                }
                scheduleRead(SHORTS_PROBE_MS)
            }
            return
        }

        // Scroll events are intentionally not subscribed to. Content changes on
        // feeds/previews may schedule a parse, but tap-gating makes them inert.
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                if (isShortsEvent(event)) {
                    scheduleRead(0L)
                } else {
                    scheduleRead(DEBOUNCE_MS)
                }
            }
        }
    }

    override fun onInterrupt() {
        // Android interrupts accessibility feedback without unbinding this service.
        // Retain the verified owner and connection, and resume monitoring afterward.
        blockNavigationGeneration++
        navigatingFromBlock = false
        evaluationGeneration++
        evaluationJob?.cancel()
        pendingEvaluationKey = null
        confirmation?.let(handler::removeCallbacks)
        confirmation = null
        confirmationKey = null
        lastEvaluatedKey = null
        dismissBlockOverlaySilently()
        contentMonitor.clear()
        stopAnalytics()
        if (preferences.enabled.value) scheduleRead(0L)
    }

    override fun onDestroy() {
        isConnected = false
        stopRuntime()
        scope.cancel()
        super.onDestroy()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        isConnected = false
        stopRuntime()
        return super.onUnbind(intent)
    }

    private fun stopRuntime() {
        isConnected = false
        _connection.value = false
        contentObserver?.cancel()
        contentObserver = null
        contentMonitor.setRules(KavachContentRules())
        YoutubeStudyV2GuardService.stop(this)
        enabledObserver?.cancel()
        enabledObserver = null
        classificationObserver?.cancel()
        classificationObserver = null
        handler.removeCallbacks(heartbeat)
        handler.removeCallbacks(analyticsHeartbeat)
        handler.removeCallbacks(pipMonitor)
        clearPlaybackState()
    }

    private fun updateContentEventScope(youtubeEnabled: Boolean, rules: KavachContentRules) {
        val targets = buildList {
            if (youtubeEnabled) add(YoutubeStudyV2Parser.YOUTUBE_PACKAGE)
            KavachContentFeature.entries.filter(rules::canInspect).forEach { add(it.targetPackage) }
        }
        val config = serviceInfo
        config.packageNames = targets.ifEmpty { listOf(packageName) }.toTypedArray()
        setServiceInfo(config)
    }

    /** Disabling Focus clears its overlay and pending decisions without unbinding accessibility. */
    private fun clearPlaybackState() {
        blockNavigationGeneration++
        evaluationJob?.cancel()
        confirmation?.let(handler::removeCallbacks)
        confirmationKey = null
        navigatingFromBlock = false
        handler.removeCallbacks(debounce)
        scheduledReadAtMs = Long.MAX_VALUE
        evaluationGeneration++
        firstStableRead = null
        lastEvaluatedKey = null
        ownerMissingSinceMs = null
        pendingYoutubeClickAtMs = null
        fullscreenTransition.clear()
        verifiedVideo = null
        lastWatchedChannelId = null
        lastWatchedDisplayName = null
        lastWatchedExactHandle = null
        lastWatchedClassification = null
        pendingEvaluationKey = null
        lastWatchWindowId = null
        fullscreenMissingSinceMs = null
        fullscreenHudRevealAttempts = 0
        fullscreenHudRevealInFlight = false
        fullscreenSidePanelDismissAtMs = 0L
        fullscreenSidePanelDismissAttempts = 0
        fullscreenSidePanelDismissInFlight = false
        pausedForFullscreenIdentity = false
        savingAllowlistEntry = false
        fullscreenCarryFromNextTap = false
        fullscreenExitAttempted = false
        clearFloatingCandidate()
        session.onBrowsing()
        dismissBlockOverlaySilently()
        stopAnalytics()
    }

    private fun scheduleRead(delayMs: Long) {
        val dueAt = SystemClock.elapsedRealtime() + delayMs
        // If a read is already scheduled sooner or equal, don't postpone it.
        // But if delayMs is 0L (immediate probe), always execute promptly!
        if (delayMs > 0L && scheduledReadAtMs <= dueAt) return
        handler.removeCallbacks(debounce)
        scheduledReadAtMs = dueAt
        if (delayMs <= 0L) {
            handler.post(debounce)
        } else {
            handler.postDelayed(debounce, delayMs)
        }
    }

    private fun captureFirstRead() {
        if (navigatingFromBlock || blockOverlayVisible) return
        if (!preferences.enabled.value) return stopAnalytics()
        if (!screenIsInteractive()) return stopAnalytics()
        // Android PiP is discoverable without walking YouTube's node tree.
        if (enforceYoutubePip()) return
        val window = youtubeWindowRoot() ?: return stopAnalytics()
        if (lastWatchWindowId != null && lastWatchWindowId != window.windowId &&
            !fullscreenTransition.isLayoutTransitionPending(SystemClock.elapsedRealtime())
        ) clearPlaybackState()
        lastWatchWindowId = window.windowId
        val observation = readObservation(window)
        if (observation.kind == YoutubeV2ContentKind.NON_PLAYBACK &&
            fullscreenTransition.isLayoutTransitionPending(SystemClock.elapsedRealtime())) {
            scheduleRead(CLICK_TRANSITION_MS)
            return
        }
        if (observation.kind == YoutubeV2ContentKind.SHORTS) {
            blockShorts()
            return
        }
        if (observation.kind == YoutubeV2ContentKind.MINI_PLAYER) {
            enforceYoutubeMiniPlayer()
            return
        }
        if (observation.fullscreen && !observation.hasOwnerEvidence &&
            canRetainFullscreenPermission(verifiedVideo?.title, observation.title, lastWatchedClassification)) {
            heartbeatAnalytics()
            return
        }
        val carryOver = canCarryFullscreenPermission(
            observation, verifiedVideo, lastWatchedClassification, fullscreenCarryFromNextTap,
        )
        if (observation.kind == YoutubeV2ContentKind.VIDEO && !observation.adPlaying &&
            !observation.hasOwnerEvidence && recoverHiddenOwner(observation, keepPlaying = carryOver)) return
        if (observation.hasOwnerEvidence) ownerRecoveryAttempts = 0
        if (observation.fullscreen && !observation.hasOwnerEvidence) {
            val now = SystemClock.elapsedRealtime()
            val missingSince = fullscreenMissingSinceMs ?: now.also { fullscreenMissingSinceMs = it }
            // Rotation may briefly rebuild the player hierarchy. If metadata
            // remains absent, reveal YouTube's HUD so its accessibility nodes
            // become available without exiting fullscreen.
            if (now - missingSince < FULLSCREEN_METADATA_GRACE_MS) {
                scheduleRead(150L)
                return
            }
            // A video that follows a verified productive one keeps playing
            // while it is identified. Anything else waits paused.
            if (!carryOver && !pausedForFullscreenIdentity) {
                pauseMedia()
                pausedForFullscreenIdentity = true
            }
            if (observation.fullscreenSidePanel != YoutubeFullscreenSidePanel.NONE &&
                fullscreenSidePanelDismissAttempts < MAX_FULLSCREEN_SIDE_PANEL_DISMISSES &&
                !fullscreenSidePanelDismissInFlight &&
                now - fullscreenSidePanelDismissAtMs >= FULLSCREEN_SIDE_PANEL_DISMISS_COOLDOWN_MS
            ) {
                dismissFullscreenSidePanel(observation.fullscreenSidePanel)
                return
            }
            if (fullscreenHudRevealAttempts < MAX_FULLSCREEN_HUD_REVEALS &&
                !fullscreenHudRevealInFlight &&
                now - fullscreenHudRevealAtMs >= FULLSCREEN_HUD_REVEAL_COOLDOWN_MS
            ) {
                revealFullscreenHud()
                return
            }
            if (now - missingSince >= FULLSCREEN_METADATA_TIMEOUT_MS &&
                fullscreenHudRevealAttempts >= MAX_FULLSCREEN_HUD_REVEALS &&
                !fullscreenHudRevealInFlight
            ) {
                // Leaving fullscreen shows the portrait owner row. That gets a
                // normal evaluation, and a block from there has an Allow button.
                if (!fullscreenExitAttempted && exitFullscreenToIdentify()) return
                lastWatchedClassification = null
                verifiedVideo = null
                fullscreenCarryFromNextTap = false
                block("This channel")
                return
            }
            scheduleRead(200L)
            return
        }
        fullscreenMissingSinceMs = null
        fullscreenHudRevealAttempts = 0
        fullscreenHudRevealInFlight = false
        fullscreenSidePanelDismissAtMs = 0L
        fullscreenSidePanelDismissAttempts = 0
        fullscreenSidePanelDismissInFlight = false
        fullscreenExitAttempted = false
        fullscreenCarryFromNextTap = false
        if (observation.watchScreenConfirmed && lastEvaluatedKey != observation.stableKey &&
            !retainsVerifiedPermission(verifiedVideo, observation, lastWatchedClassification)
        ) {
            // Autoplay can change the video without a tap. Until the new owner
            // is evaluated, do not carry a productive decision into PiP.
            lastWatchedClassification = null
        }
        if (observation.kind == YoutubeV2ContentKind.SHORTS) {
            blockShorts()
            return
        }
        val now = SystemClock.elapsedRealtime()
        val pendingClick = pendingYoutubeClickAtMs
        if (
            observation.kind == YoutubeV2ContentKind.VIDEO &&
            observation.watchScreenConfirmed &&
            session.state == YoutubeStudyV2Session.State.BROWSING &&
            // Without a tap, only a watch page that can be restored starts a
            // session. A feed surface that merely parses as a player must not.
            (pendingClick != null || observation.canResumeWatchSession)
        ) {
            beginVideoTap(pendingClick ?: now)
        }
        if (!observation.watchScreenConfirmed) {
            recordAnalytics(null, YoutubeInsightsRepository.CATEGORY_UNIDENTIFIED, false)
            session.acceptStable(observation, now)
            firstStableRead = null
            if (!blockOverlayVisible) overlay.dismiss()
            if (pendingClick != null && now - pendingClick <= GENERIC_CLICK_TRANSITION_WINDOW_MS) {
                scheduleRead(DEBOUNCE_MS)
            } else {
                pendingYoutubeClickAtMs = null
                lastEvaluatedKey = null
            }
            return
        }
        if (observation.kind == YoutubeV2ContentKind.VIDEO && observation.adPlaying && !observation.hasOwnerEvidence) {
            // An ad can replace the title/owner nodes while a decision for the
            // underlying video is waiting for confirmation. Cancel that work so
            // advertiser metadata can never produce a channel-block sheet.
            confirmation?.let(handler::removeCallbacks)
            confirmation = null
            confirmationKey = null
            evaluationGeneration++
            evaluationJob?.cancel()
            evaluationJob = null
            pendingEvaluationKey = null
            lastEvaluatedKey = null
            ownerMissingSinceMs = null
            firstStableRead = null
            scheduleRead(OWNER_EVIDENCE_RETRY_MS)
            return
        }
        if (retainsVerifiedPermission(verifiedVideo, observation, lastWatchedClassification)) {
            // Same allowed video. Only part of its owner evidence is visible
            // now (scrolling, header re-render). Keep the decision instead of
            // re-checking with weaker evidence.
            verifiedVideo = verifiedVideo?.mergedWith(observation)
            confirmation?.let(handler::removeCallbacks)
            confirmation = null
            confirmationKey = null
            ownerMissingSinceMs = null
            firstStableRead = null
            lastEvaluatedKey = observation.stableKey
            if (pausedForFullscreenIdentity) {
                resumeMedia()
                pausedForFullscreenIdentity = false
            }
            if (!analyticsOpen) {
                recordAnalytics(lastWatchedChannelId, YoutubeInsightsRepository.CATEGORY_PRODUCTIVE, false)
            }
            return
        }
        if (observation.kind == YoutubeV2ContentKind.VIDEO && !observation.hasOwnerEvidence) {
            val now = SystemClock.elapsedRealtime()
            val missingSince = ownerMissingSinceMs ?: now.also { ownerMissingSinceMs = it }
            // Wait briefly for the owner row before reporting unresolved identity.
            if (now - missingSince < OWNER_EVIDENCE_WAIT_MS) {
                firstStableRead = null
                scheduleRead(OWNER_EVIDENCE_RETRY_MS)
                return
            }
        } else {
            ownerMissingSinceMs = null
        }

        // Fast-path evaluation: owner evidence is confirmed
        firstStableRead = observation
        if (observation.kind == YoutubeV2ContentKind.VIDEO && observation.hasOwnerEvidence &&
            !observation.adPlaying && lastEvaluatedKey != observation.stableKey
        ) {
            if (floatingCandidate?.stableKey != observation.stableKey) floatingCandidateAtMs = now
            floatingCandidate = observation
        }
        val generation = evaluationGeneration
        val candidateKey = "$generation:${observation.windowId}:${observation.stableKey}"
        if (confirmationKey == candidateKey) return
        confirmation?.let(handler::removeCallbacks)
        confirmationKey = candidateKey
        confirmation = Runnable {
            confirmationKey = null
            confirmation = null
            captureConfirmation(observation, generation)
        }.also { handler.postDelayed(it, STABILITY_GAP_MS) }
    }

    private fun captureConfirmation(first: YoutubeV2Observation, generation: Long) {
        if (generation != evaluationGeneration || !preferences.enabled.value || blockOverlayVisible || navigatingFromBlock) return
        val second = readObservation()
        if (second.windowId != first.windowId || second.stableKey != first.stableKey || !second.watchScreenConfirmed) {
            firstStableRead = null
            scheduleRead(DEBOUNCE_MS)
            return
        }
        if (!session.acceptStable(second, SystemClock.elapsedRealtime()) &&
            session.state != YoutubeStudyV2Session.State.MONITORING
        ) {
            firstStableRead = null
            return
        }
        if (session.isAlreadyEvaluated(second.stableKey, lastEvaluatedKey)) {
            if (pausedForFullscreenIdentity && lastWatchedClassification == YoutubeChannelClassification.PRODUCTIVE) {
                resumeMedia()
                pausedForFullscreenIdentity = false
            }
            if (!analyticsOpen && lastWatchedClassification == YoutubeChannelClassification.PRODUCTIVE) {
                recordAnalytics(lastWatchedChannelId, YoutubeInsightsRepository.CATEGORY_PRODUCTIVE, false)
            }
            return
        }
        if (pendingEvaluationKey == "$generation:${second.windowId}:${second.stableKey}") return
        lastEvaluatedKey = second.stableKey
        decide(second, generation)
    }

    private fun decide(observation: YoutubeV2Observation, generation: Long) {
        if (!observation.hasOwnerEvidence && !observation.fullscreen) {
            firstStableRead = null
            scheduleRead(OWNER_EVIDENCE_RETRY_MS)
            return
        }
        blockDismissal.onVideoEntered()
        val requestKey = "$generation:${observation.windowId}:${observation.stableKey}"
        pendingEvaluationKey = requestKey
        val handle = observation.exactHandle
        val displayName = observation.displayName ?: handle ?: "This channel"
        evaluationJob?.cancel()
        evaluationJob = scope.launch {
            val evaluationStartedAtMs = SystemClock.elapsedRealtime()
            var applied = false
            try {
                val evaluation = repository.evaluate(handle, observation.displayName, observation.exactChannelId)
                trace(
                    "EVALUATION result=${evaluation.classification} durationMs=" +
                        (SystemClock.elapsedRealtime() - evaluationStartedAtMs),
                )
                withContext(Dispatchers.Main) {
                    if (!preferences.enabled.value || !screenIsInteractive() || navigatingFromBlock ||
                        generation != evaluationGeneration) return@withContext
                    val current = readObservation()
                    if (current.windowId != observation.windowId || current.stableKey != observation.stableKey) return@withContext
                    applied = true
                    clearFloatingCandidate()
                    lastWatchedChannelId = evaluation.channelId
                    lastWatchedDisplayName = displayName
                    lastWatchedExactHandle = handle
                    lastWatchedClassification = evaluation.classification
                    verifiedVideo = YoutubeVerifiedVideo.from(observation)
                        .takeIf { evaluation.decision == YoutubeV2RuntimeDecision.ALLOW }
                    lastEvaluatedKey = observation.stableKey
                    if (evaluation.decision == YoutubeV2RuntimeDecision.ALLOW) {
                        fullscreenTransition.markVerified(observation)
                        blockedAudio.release()
                        blockOverlayVisible = false
                        overlay.dismiss()
                        if (pausedForFullscreenIdentity) resumeMedia()
                        pausedForFullscreenIdentity = false
                        recordAnalytics(evaluation.channelId, YoutubeInsightsRepository.CATEGORY_PRODUCTIVE, false)
                    } else {
                        pausedForFullscreenIdentity = false
                        block(
                            displayName = displayName,
                            allowReference = handle ?: observation.displayName,
                            expectedVideoKey = observation.stableKey,
                        )
                    }
                }
            } finally {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) {
                    if (pendingEvaluationKey == requestKey) {
                        pendingEvaluationKey = null
                        if (!applied && lastEvaluatedKey == observation.stableKey) {
                            lastEvaluatedKey = null
                            trace("EVALUATION discarded; scheduling fresh read")
                            if (preferences.enabled.value && !navigatingFromBlock && !blockOverlayVisible) scheduleRead(0L)
                        }
                    }
                }
            }
        }
    }

    private fun leaveBlockedPlayback(windowId: Int, shorts: Boolean = false) {
        if (navigatingFromBlock || !preferences.enabled.value) return
        blockDismissal.onBlockAcknowledged()
        lastEvaluatedKey = null
        navigatingFromBlock = true
        val generation = ++blockNavigationGeneration

        val pip = youtubePipWindow()?.takeIf { it.id == windowId }
        if (pip != null) {
            handler.post {
                if (generation != blockNavigationGeneration) return@post
                val foreground = foregroundContentRoot(allowOwnOverlay = true)?.packageName?.toString()
                if (preferences.enabled.value && screenIsInteractive() &&
                    launcherPackageName != null && foreground == launcherPackageName
                ) {
                    youtubePipWindow()?.takeIf { it.id == windowId }?.root
                        ?.performAction(AccessibilityNodeInfo.ACTION_DISMISS)
                }
                finishYoutubeNavigation(generation)
            }
            return
        }

        afterContentOverlayRemoved(handler, YoutubeStudyV2Parser.YOUTUBE_PACKAGE, windowId,
            stillCurrent = { generation == blockNavigationGeneration }) { root ->
            if (root != null && preferences.enabled.value && screenIsInteractive()) {
                exitYoutubeSurface(root, shorts)
                verifyBlockedSurfaceLeft(generation, windowId, shorts, attempt = 1)
            } else {
                finishYoutubeNavigation(generation)
            }
        }
    }

    /**
     * The Shorts player is a top-level destination: Back keeps the viewer on
     * Shorts, so the sheet comes straight back. YouTube's own Home tab leaves
     * it. Back stays right for a watch page, which has somewhere to go back to.
     */
    private fun exitYoutubeSurface(root: AccessibilityNodeInfo, shorts: Boolean) {
        if (shorts && tapYoutubeHomeTab(root)) return
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    /** YouTube renames its pivot ids between releases, so labels are the fallback. */
    private fun tapYoutubeHomeTab(root: AccessibilityNodeInfo): Boolean {
        val byId = root
            .findAccessibilityNodeInfosByViewId("${YoutubeStudyV2Parser.YOUTUBE_PACKAGE}:id/pivot_home")
            .firstOrNull { it.isVisibleToUser }
        if (clickSelfOrParent(byId)) return true
        val window = Rect().also(root::getBoundsInScreen)
        if (window.isEmpty) return false
        val strip = window.bottom - window.height() * 0.14f
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var inspected = 0
        while (queue.isNotEmpty() && inspected++ < MAX_NODES) {
            val node = queue.removeFirst()
            val bounds = Rect().also(node::getBoundsInScreen)
            if (node.isVisibleToUser && bounds.centerY() >= strip) {
                val label = (node.contentDescription ?: node.text)?.toString()
                    ?.trim()?.lowercase()?.substringBefore(',')?.trim()
                if (label in HOME_TAB_LABELS && clickSelfOrParent(node)) return true
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
        }
        return false
    }

    private fun clickSelfOrParent(node: AccessibilityNodeInfo?): Boolean {
        var candidate = node ?: return false
        repeat(4) {
            if (candidate.isClickable) return candidate.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            candidate = candidate.parent ?: return false
        }
        return false
    }

    /**
     * Without this check the sheet is dismissed, the same screen is detected
     * again and the block returns. Retry, then leave YouTube rather than loop.
     */
    private fun verifyBlockedSurfaceLeft(generation: Long, windowId: Int, shorts: Boolean, attempt: Int) {
        handler.postDelayed({
            if (generation != blockNavigationGeneration) return@postDelayed
            if (!preferences.enabled.value || !screenIsInteractive() ||
                !stillOnBlockedSurface(windowId, shorts)
            ) {
                finishYoutubeNavigation(generation)
                return@postDelayed
            }
            if (attempt < MAX_LEAVE_ATTEMPTS) {
                youtubeWindowRoot(allowOwnOverlay = false)?.let { exitYoutubeSurface(it, shorts) }
                verifyBlockedSurfaceLeft(generation, windowId, shorts, attempt + 1)
            } else {
                trace("LEAVE exhausted shorts=$shorts; going home")
                performGlobalAction(GLOBAL_ACTION_HOME)
                finishYoutubeNavigation(generation)
            }
        }, LEAVE_VERIFY_DELAY_MS)
    }

    private fun stillOnBlockedSurface(windowId: Int, shorts: Boolean): Boolean {
        val root = youtubeWindowRoot(allowOwnOverlay = false) ?: return false
        if (root.windowId != windowId) return false
        val observation = readObservation(root)
        return if (shorts) {
            observation.kind == YoutubeV2ContentKind.SHORTS
        } else {
            observation.kind == YoutubeV2ContentKind.VIDEO && observation.watchScreenConfirmed
        }
    }

    private fun finishYoutubeNavigation(generation: Long) {
        handler.postDelayed({
            if (generation == blockNavigationGeneration) {
                navigatingFromBlock = false
                scheduleRead(0L)
            }
        }, CLICK_TRANSITION_MS)
    }

    /** Record when a block sheet went up so it cannot be torn down a frame later. */
    private fun markBlockOverlayShown() {
        if (!blockOverlayVisible || !overlay.isShowing) blockShownAtMs = SystemClock.uptimeMillis()
        blockMisses = 0
    }

    /**
     * True once the block sheet has really outlived its target: the sheet has
     * been up long enough and several consecutive checks agree it should go.
     */
    private fun blockOverlayMissConfirmed(previousMisses: Int): Boolean =
        SystemClock.uptimeMillis() - blockShownAtMs >= MIN_BLOCK_VISIBLE_MS &&
            previousMisses + 1 >= BLOCK_MISSES_BEFORE_DISMISS

    private fun dismissBlockOverlaySilently() {
        if (!blockOverlayVisible && !overlay.isShowing) return
        blockMisses = 0
        // The sheet is being taken down without a verdict of its own (app switch,
        // screen off). The same video must be judged again when it comes back,
        // otherwise it resumes unblocked.
        lastEvaluatedKey = null
        blockOverlayVisible = false
        youtubeBlockWindowId = null
        blockedAudio.release()
        overlay.dismiss()
    }

    private fun openSafar(route: String) {
        runCatching {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(NotificationDeepLinkHandler.EXTRA_ROUTE, route))
        }
    }

    
    
    
    
    private fun block(
        displayName: String? = null,
        allowReference: String? = null,
        expectedVideoKey: String? = null,
        pipWindowId: Int? = null,
    ) {
        if (navigatingFromBlock || !preferences.enabled.value) return
        val windowId = pipWindowId ?: youtubeWindowRoot()?.windowId ?: return
        youtubeBlockWindowId = windowId
        stopAnalytics()
        pauseMedia()
        focusShieldRepository.recordBlockedHit(YoutubeStudyV2Parser.YOUTUBE_PACKAGE)
        markBlockOverlayShown()
        blockOverlayVisible = true
        pauseMedia()
        trace("SHEET not_allowlisted")
        val identifiedReference = allowReference?.takeIf { it.isNotBlank() }
        val detectionReport = latestDetectionReport
        overlay.showContent(
            title = getString(if (identifiedReference == null) R.string.youtube_focus_channel_unidentified else R.string.youtube_focus_channel_blocked),
            subtitle = if (identifiedReference == null) {
                getString(R.string.youtube_focus_channel_unidentified_body)
            } else {
                getString(R.string.youtube_focus_channel_not_allowed_body, displayName ?: getString(R.string.youtube_focus_this_channel))
            },
            buttonText = getString(R.string.common_back),
            onAction = { leaveBlockedPlayback(windowId) },
            classificationOptions = identifiedReference?.let { reference ->
                listOf(
                    KavachBlockOverlay.ClassificationOption(
                        label = getString(R.string.youtube_focus_add_productive),
                        backgroundColor = RoyalPurpleDeep.toArgb(),
                        strokeColor = RoyalPurpleDark.toArgb(),
                        textColor = Color.WHITE,
                        onSelected = { addBlockedChannelToAllowlist(reference, displayName, expectedVideoKey) },
                        dismissOnSelect = false,
                    ),
                )
            } ?: detectionReport?.takeIf { SHOW_DETECTION_REPORT_BUTTON }?.let { report ->
                listOf(KavachBlockOverlay.ClassificationOption(
                    label = getString(R.string.youtube_focus_share_detection_report),
                    backgroundColor = Color.TRANSPARENT,
                    strokeColor = Color.WHITE,
                    textColor = Color.WHITE,
                    onSelected = { shareDetectionReport(report) },
                    dismissOnSelect = false,
                ))
            }.orEmpty(),
            onDismiss = ::clearBlockedPlaybackOverlay,
            opaqueBackground = true,
        )
    }

    private fun shareDetectionReport(report: YoutubeDetectionReport) {
        scope.launch {
            runCatching {
                val directory = java.io.File(cacheDir, "exports").apply { mkdirs() }
                val file = java.io.File(directory, "youtube-detection-report.json")
                file.writeText(com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(report))
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    this@YoutubeStudyV2AccessibilityService, "$packageName.fileprovider", file,
                )
                withContext(Dispatchers.Main) {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        clipData = android.content.ClipData.newRawUri("YouTube detection report", uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    // The accessibility overlay otherwise covers Android's share sheet.
                    // Re-evaluate the paused video when YouTube becomes active again.
                    lastEvaluatedKey = null
                    dismissBlockOverlaySilently()
                    startActivity(android.content.Intent.createChooser(
                        send, getString(R.string.youtube_focus_detection_report_disclosure),
                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }.onFailure {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(this@YoutubeStudyV2AccessibilityService,
                        R.string.youtube_focus_detection_report_failed, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun addBlockedChannelToAllowlist(
        reference: String,
        displayName: String?,
        expectedVideoKey: String?,
    ) {
        if (savingAllowlistEntry) return
        val windowId = youtubeBlockWindowId
        savingAllowlistEntry = true
        scope.launch {
            val result = repository.resolveAndAllow(reference, displayName)
            withContext(Dispatchers.Main) {
                savingAllowlistEntry = false
                if (result.isFailure) {
                    android.widget.Toast.makeText(
                        this@YoutubeStudyV2AccessibilityService,
                        result.exceptionOrNull()?.message ?: "Could not add this channel. Please try again.",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    return@withContext
                }
                if (!blockOverlayVisible || navigatingFromBlock || youtubeBlockWindowId != windowId ||
                    !isYoutubeOverlayHostVisible()) return@withContext
                evaluationGeneration++
                evaluationJob?.cancel()
                pendingEvaluationKey = null
                val current = readObservation()
                val sameFloatingPlayback = expectedVideoKey == null &&
                    reference == (lastWatchedExactHandle ?: lastWatchedDisplayName) &&
                    (youtubePipWindow()?.id == windowId ||
                        (current.windowId == windowId && current.kind == YoutubeV2ContentKind.MINI_PLAYER))
                dismissBlockOverlaySilently()
                val sameWatchPlayback = expectedVideoKey != null && current.windowId == windowId &&
                    current.stableKey == expectedVideoKey && current.watchScreenConfirmed && !current.adPlaying
                if (!sameWatchPlayback && !sameFloatingPlayback) {
                    lastEvaluatedKey = null
                    scheduleRead(0L)
                    return@withContext
                }
                val channel = result.getOrThrow().channel
                lastWatchedChannelId = channel.channelId
                lastWatchedDisplayName = displayName ?: channel.displayName
                lastWatchedExactHandle = reference.takeIf { it.startsWith('@') }
                lastWatchedClassification = YoutubeChannelClassification.PRODUCTIVE
                if (sameFloatingPlayback) {
                    scheduleRead(0L)
                    return@withContext
                }
                verifiedVideo = YoutubeVerifiedVideo.from(current)
                fullscreenTransition.markVerified(current)
                val now = SystemClock.elapsedRealtime()
                session.onVideoTap(now)
                session.acceptStable(current, now)
                resumeMedia()
                recordAnalytics(channel.channelId, YoutubeInsightsRepository.CATEGORY_PRODUCTIVE, false)
                lastEvaluatedKey = current.stableKey
            }
        }
    }

    private fun resumeMedia() {
        val manager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY))
        manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY))
    }

    /**
     * Leave fullscreen so the portrait owner row can identify the channel.
     * Uses YouTube's own exit control when one is exposed, otherwise Back,
     * which YouTube handles as "exit fullscreen". Runs once per episode.
     */
    private fun exitFullscreenToIdentify(): Boolean {
        fullscreenExitAttempted = true
        val root = youtubeWindowRoot() ?: return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var inspected = 0
        var exitControl: AccessibilityNodeInfo? = null
        while (queue.isNotEmpty() && inspected++ < MAX_NODES && exitControl == null) {
            val node = queue.removeFirst()
            val label = (node.contentDescription ?: node.text)?.toString()?.trim()?.lowercase().orEmpty()
            if (node.isVisibleToUser && node.isClickable && label in setOf("exit fullscreen", "exit full screen")) {
                exitControl = node
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
        }
        val now = SystemClock.elapsedRealtime()
        ignoreHudRevealClickUntilMs = now + HUD_REVEAL_CLICK_GUARD_MS
        val accepted = exitControl?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ?: (youtubeWindowRoot(allowOwnOverlay = false, allowKeyboard = false)?.windowId == root.windowId &&
                performGlobalAction(GLOBAL_ACTION_BACK))
        trace("ACTION exit_fullscreen_to_identify control=${exitControl != null} accepted=$accepted")
        if (!accepted) return false
        fullscreenTransition.beginLayoutTransition(now)
        fullscreenMissingSinceMs = null
        ownerMissingSinceMs = null
        firstStableRead = null
        scheduleRead(CLICK_TRANSITION_MS)
        return true
    }

    private fun revealFullscreenHud() {
        val root = youtubeWindowRoot() ?: return scheduleRead(200L)
        val bounds = Rect().also(root::getBoundsInScreen)
        if (bounds.width() <= 0 || bounds.height() <= 0) return scheduleRead(200L)
        val now = SystemClock.elapsedRealtime()
        fullscreenHudRevealAtMs = now
        fullscreenHudRevealAttempts++
        fullscreenHudRevealInFlight = true
        ignoreHudRevealClickUntilMs = now + HUD_REVEAL_CLICK_GUARD_MS
        val path = Path().apply {
            moveTo(
                bounds.left + bounds.width() * 0.25f,
                bounds.top + bounds.height() * 0.35f,
            )
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 45L))
            .build()
        trace("ACTION reveal_fullscreen_hud attempt=$fullscreenHudRevealAttempts")
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                fullscreenHudRevealInFlight = false
                scheduleRead(HUD_READ_DELAY_MS)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                fullscreenHudRevealInFlight = false
                scheduleRead(FULLSCREEN_HUD_REVEAL_COOLDOWN_MS)
            }
        }, null)
        if (!accepted) {
            fullscreenHudRevealInFlight = false
            scheduleRead(FULLSCREEN_HUD_REVEAL_COOLDOWN_MS)
        }
    }

    /** Reveal the real watch header before showing an unidentified-channel sheet.
     * Use only semantic controls; never infer a channel from the covering panel.
     */
    private fun recoverHiddenOwner(observation: YoutubeV2Observation, keepPlaying: Boolean = false): Boolean {
        if (ownerRecoveryAttempts >= 3) return false
        val root = youtubeWindowRoot() ?: return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        queue.add(root)
        var inspected = 0
        while (queue.isNotEmpty() && inspected++ < MAX_NODES) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) nodes += node
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
        }
        fun label(node: AccessibilityNodeInfo) = (node.contentDescription ?: node.text)
            ?.toString()?.trim()?.lowercase().orEmpty()
        val panelHeader = nodes.firstOrNull { label(it) in setOf("sponsored", "live chat", "top chat") }
        val panelBounds = panelHeader?.let { Rect().also(it::getBoundsInScreen) }
        val close = if (observation.fullscreenSidePanel != YoutubeFullscreenSidePanel.NONE && panelBounds != null) {
            nodes.firstOrNull { node ->
                val bounds = Rect().also(node::getBoundsInScreen)
                node.isClickable && label(node) in FULLSCREEN_SIDE_PANEL_CLOSE_LABELS &&
                    kotlin.math.abs(bounds.centerY() - panelBounds.centerY()) <= 72 * resources.displayMetrics.density &&
                    bounds.centerX() > panelBounds.centerX()
            }
        } else null
        val exit = if (observation.fullscreen) nodes.firstOrNull { node ->
            node.isClickable && label(node) in setOf("exit fullscreen", "exit full screen")
        } else null
        val watchList = if (!observation.fullscreen) nodes.firstOrNull { node ->
            node.viewIdResourceName?.substringAfterLast('/') == "watch_list" && node.isScrollable &&
                node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD }
        } else null
        val target = close ?: exit ?: watchList ?: return false
        ownerRecoveryAttempts++
        if (target === exit) fullscreenExitAttempted = true
        ignoreHudRevealClickUntilMs = SystemClock.elapsedRealtime() + HUD_REVEAL_CLICK_GUARD_MS
        if (!keepPlaying && !pausedForFullscreenIdentity) {
            pauseMedia()
            pausedForFullscreenIdentity = true
        }
        val action = if (target === watchList) AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_CLICK
        val accepted = target.performAction(action)
        trace("ACTION recover_watch_owner attempt=$ownerRecoveryAttempts accepted=$accepted")
        if (!accepted) return false
        ownerMissingSinceMs = null
        fullscreenMissingSinceMs = SystemClock.elapsedRealtime()
        scheduleRead(FULLSCREEN_SIDE_PANEL_SETTLE_MS)
        return true
    }

    private fun dismissFullscreenSidePanel(panel: YoutubeFullscreenSidePanel) {
        val root = youtubeWindowRoot() ?: return scheduleRead(FULLSCREEN_SIDE_PANEL_RETRY_MS)
        val bounds = Rect().also(root::getBoundsInScreen)
        if (bounds.width() <= 0 || bounds.height() <= 0) return scheduleRead(FULLSCREEN_SIDE_PANEL_RETRY_MS)
        val now = SystemClock.elapsedRealtime()
        fullscreenSidePanelDismissAtMs = now
        fullscreenSidePanelDismissAttempts++
        fullscreenSidePanelDismissInFlight = true

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var inspected = 0
        while (queue.isNotEmpty() && inspected++ < MAX_NODES) {
            val node = queue.removeFirst()
            val nodeBounds = Rect().also(node::getBoundsInScreen)
            val id = node.viewIdResourceName.orEmpty().lowercase()
            val label = (node.contentDescription ?: node.text)?.toString()?.trim()?.lowercase().orEmpty()
            val onPanelHeader = nodeBounds.centerX() >= bounds.left + bounds.width() * FULLSCREEN_SIDE_PANEL_LEFT_RATIO &&
                nodeBounds.centerY() <= bounds.top + bounds.height() * FULLSCREEN_SIDE_PANEL_HEADER_RATIO
            val semanticClose = id.contains("close") &&
                (id.contains("chat") || id.contains("panel") || id.contains("companion") || id.contains("ad")) ||
                label in FULLSCREEN_SIDE_PANEL_CLOSE_LABELS
            if (node.isVisibleToUser && node.isClickable && onPanelHeader && semanticClose &&
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            ) {
                trace("ACTION dismiss_fullscreen_side_panel panel=$panel method=node")
                fullscreenSidePanelDismissInFlight = false
                fullscreenMissingSinceMs = SystemClock.elapsedRealtime()
                handler.postDelayed({ scheduleRead(0L) }, FULLSCREEN_SIDE_PANEL_SETTLE_MS)
                return
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
        }

        // Some Compose variants draw the X without an actionable semantic node.
        // The panel marker proves this is the panel's top-right close target.
        val path = Path().apply {
            moveTo(
                bounds.left + bounds.width() * FULLSCREEN_SIDE_PANEL_CLOSE_X_RATIO,
                bounds.top + bounds.height() * FULLSCREEN_SIDE_PANEL_CLOSE_Y_RATIO,
            )
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 45L))
            .build()
        trace("ACTION dismiss_fullscreen_side_panel panel=$panel method=gesture")
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                fullscreenSidePanelDismissInFlight = false
                fullscreenMissingSinceMs = SystemClock.elapsedRealtime()
                scheduleRead(FULLSCREEN_SIDE_PANEL_SETTLE_MS)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                fullscreenSidePanelDismissInFlight = false
                scheduleRead(FULLSCREEN_SIDE_PANEL_RETRY_MS)
            }
        }, null)
        if (!accepted) {
            fullscreenSidePanelDismissInFlight = false
            scheduleRead(FULLSCREEN_SIDE_PANEL_RETRY_MS)
        }
    }

    private fun beginShortsTap() {
        // Wait for YouTube's click transition; Back on the old feed can exit the app.
        scheduleRead(CLICK_TRANSITION_MS)
    }

    private fun blockShorts() {
        if (blockOverlayVisible || overlay.isShowing) return
        val windowId = youtubeWindowRoot()?.windowId ?: return
        if (isShortsQuickUnlockActive()) {
            lastWatchedChannelId = null
            lastWatchedDisplayName = "Shorts"
            lastWatchedClassification = YoutubeChannelClassification.DISTRACTING
            recordAnalytics(null, YoutubeInsightsRepository.CATEGORY_DISTRACTING, true)
            return
        }
        stopAnalytics()
        pauseMedia()
        lastWatchedChannelId = null
        lastWatchedDisplayName = "Shorts"
        lastWatchedClassification = YoutubeChannelClassification.DISTRACTING
        focusShieldRepository.recordBlockedHit(YoutubeStudyV2Parser.YOUTUBE_PACKAGE)

        showShortsBlockedSheet(windowId)
    }

    private fun isShortsQuickUnlockActive(): Boolean =
        FocusShieldRepository.ShieldPrefs.isInGracePeriodForPackage(this, YoutubeStudyV2Parser.YOUTUBE_PACKAGE) &&
            FocusShieldRepository.ShieldPrefs.quickUnlockOrigin(this) ==
                FocusShieldRepository.ShieldPrefs.QUICK_UNLOCK_ORIGIN_YOUTUBE_STUDY

    private fun showShortsBlockedSheet(windowId: Int) {
        if (!preferences.enabled.value || isShortsQuickUnlockActive()) return
        youtubeBlockWindowId = windowId
        markBlockOverlayShown()
        blockOverlayVisible = true
        pauseMedia()
        trace("SHEET shorts")
        overlay.showContent(
            title = getString(R.string.youtube_focus_shorts_blocked),
            subtitle = getString(R.string.youtube_focus_shorts_blocked_body),
            buttonText = getString(R.string.common_back),
            onAction = { leaveBlockedPlayback(windowId, shorts = true) },
            // Shorts have no quick unlock: Focus blocks them outright.
            onDismiss = ::clearBlockedPlaybackOverlay,
            opaqueBackground = true,
        )
    }

    private fun clearBlockedPlaybackOverlay() {
        blockedAudio.release()
        blockOverlayVisible = false
        youtubeBlockWindowId = null
    }

    private fun recordAnalytics(channelId: String?, category: String, shorts: Boolean) {
        analyticsOpen = true
        analyticsChannelId = channelId
        analyticsCategory = category
        analyticsShorts = shorts
        youtubeInsightsRepository.recordViewing(channelId, category, shorts)
    }

    private fun heartbeatAnalytics() {
        if (!analyticsOpen) return
        val category = analyticsCategory ?: return
        youtubeInsightsRepository.recordViewing(analyticsChannelId, category, analyticsShorts)
    }

    private fun stopAnalytics() {
        if (!analyticsOpen) return
        analyticsOpen = false
        analyticsChannelId = null
        analyticsCategory = null
        analyticsShorts = false
        youtubeInsightsRepository.finishViewing()
    }

    private fun screenIsInteractive(): Boolean =
        getSystemService(android.os.PowerManager::class.java).isInteractive &&
            !getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked

    private fun youtubePipWindow(): AccessibilityWindowInfo? =
        windows.firstOrNull { window ->
            window.isInPictureInPictureMode &&
                window.root?.packageName?.toString() == YoutubeStudyV2Parser.YOUTUBE_PACKAGE
        }

    /**
     * TYPE_ACCESSIBILITY_OVERLAY becomes rootInActiveWindow while the sheet is
     * visible. Read the highest real application window underneath it instead.
     */
    private fun isYoutubeOverlayHostVisible(): Boolean {
        val root = foregroundContentRoot(allowOwnOverlay = true)
        val foregroundApplication = root?.packageName?.toString()
        return (foregroundApplication == YoutubeStudyV2Parser.YOUTUBE_PACKAGE &&
                (youtubeBlockWindowId == null || root.windowId == youtubeBlockWindowId)) ||
            (launcherPackageName != null && foregroundApplication == launcherPackageName &&
                youtubePipWindow()?.let { youtubeBlockWindowId == null || it.id == youtubeBlockWindowId } == true)
    }

    private fun youtubeWindowRoot(
        allowOwnOverlay: Boolean = blockOverlayVisible,
        allowKeyboard: Boolean = true,
    ): AccessibilityNodeInfo? = if (!screenIsInteractive()) null else
        foregroundContentRoot(allowOwnOverlay, allowKeyboard)
            ?.takeIf { it.packageName?.toString() == YoutubeStudyV2Parser.YOUTUBE_PACKAGE }

    private fun enforceYoutubeMiniPlayer(): Boolean {
        val root = youtubeWindowRoot() ?: return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val miniNodes = mutableListOf<AccessibilityNodeInfo>()
        queue.add(root)
        var inspected = 0
        while (queue.isNotEmpty() && inspected++ < MAX_NODES) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser && YoutubeStudyV2Parser.isMiniPlayerId(node.viewIdResourceName)) {
                miniNodes.add(node)
                // The close-control search owns this subtree. Do not collect
                // its descendants again and rescan them on every heartbeat.
                continue
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::addLast)
        }
        if (miniNodes.isEmpty()) return false
        val classification = floatingPlaybackClassification()
        if (awaitFloatingIdentity(classification, root.windowId, pip = false)) return true
        if (!(analyticsShorts && isShortsQuickUnlockActive()) && shouldBlockYoutubePip(false, classification)) {
            stopAnalytics()
            pauseMedia()
            if (blockDismissal.suppressFloatingSheet) return true
            val miniChannelId = lastWatchedChannelId
            val miniDisplayName = lastWatchedDisplayName ?: "This channel"
            if (!miniChannelId.isNullOrBlank() || classification != YoutubeChannelClassification.PRODUCTIVE) {
                block(
                    displayName = miniDisplayName,
                    allowReference = lastWatchedExactHandle ?: lastWatchedDisplayName,
                )
            }
        } else {
            recordFloatingPlayback()
        }
        return true
    }

    private fun recordFloatingPlayback() {
        val now = SystemClock.elapsedRealtime()
        if (!analyticsOpen || now - lastPipAnalyticsAtMs >= ANALYTICS_HEARTBEAT_MS) {
            lastPipAnalyticsAtMs = now
            val classification = floatingPlaybackClassification()
            recordAnalytics(
                lastWatchedChannelId,
                if (classification != YoutubeChannelClassification.PRODUCTIVE)
                    YoutubeInsightsRepository.CATEGORY_DISTRACTING
                else YoutubeInsightsRepository.CATEGORY_PRODUCTIVE,
                analyticsShorts,
            )
        }
    }

    /**
     * True while a floating player should keep playing because its owner,
     * seen just before minimising, is still being evaluated.
     */
    private fun awaitFloatingIdentity(classification: YoutubeChannelClassification?, windowId: Int, pip: Boolean): Boolean {
        val candidate = floatingCandidate ?: return false
        val ageMs = SystemClock.elapsedRealtime() - floatingCandidateAtMs
        if (floatingPlaybackDecision(classification, ageMs) != FloatingPlaybackDecision.WAIT) return false
        evaluateFloatingCandidate(candidate, windowId, pip)
        // PiP is polled by pipMonitor. The in-app mini-player needs a read once the grace ends.
        scheduleRead((FLOATING_IDENTITY_GRACE_MS - ageMs).coerceAtLeast(0L) + DEBOUNCE_MS)
        return true
    }

    /** Evaluates the owner seen on the watch page. No second watch-page read is possible once minimised. */
    private fun evaluateFloatingCandidate(candidate: YoutubeV2Observation, windowId: Int, pip: Boolean) {
        if (floatingEvaluationJob?.isActive == true) return
        val generation = evaluationGeneration
        floatingEvaluationJob = scope.launch {
            val evaluation = repository.evaluate(candidate.exactHandle, candidate.displayName, candidate.exactChannelId)
            withContext(Dispatchers.Main) {
                if (generation != evaluationGeneration || floatingCandidate !== candidate ||
                    lastWatchedClassification != null || !preferences.enabled.value || !screenIsInteractive()
                ) return@withContext
                val current = if (pip) youtubePipWindow()?.id else
                    readObservation().takeIf { it.kind == YoutubeV2ContentKind.MINI_PLAYER }?.windowId
                if (current != windowId) return@withContext
                clearFloatingCandidate()
                lastWatchedChannelId = evaluation.channelId
                lastWatchedDisplayName = candidate.displayName ?: candidate.exactHandle ?: "This channel"
                lastWatchedExactHandle = candidate.exactHandle
                lastWatchedClassification = evaluation.classification
                if (evaluation.decision == YoutubeV2RuntimeDecision.ALLOW) {
                    verifiedVideo = YoutubeVerifiedVideo.from(candidate)
                    lastEvaluatedKey = candidate.stableKey
                }
                trace("FLOATING_EVALUATION result=${evaluation.classification}")
                if (preferences.enabled.value && !navigatingFromBlock && !blockOverlayVisible) scheduleRead(0L)
            }
        }
    }

    private fun clearFloatingCandidate() {
        floatingCandidate = null
        floatingCandidateAtMs = 0L
    }

    /** Returns true while PiP owns playback, so the normal watch parser stays idle. */
    private fun enforceYoutubePip(): Boolean {
        if (!screenIsInteractive()) return false
        val pip = youtubePipWindow() ?: return false
        val classification = floatingPlaybackClassification()
        if (awaitFloatingIdentity(classification, pip.id, pip = true)) return true
        if (!(analyticsShorts && isShortsQuickUnlockActive()) && shouldBlockYoutubePip(false, classification)) {
            stopAnalytics()
            pauseMedia()
            if (blockDismissal.suppressFloatingSheet || blockOverlayVisible) return true
            val foreground = foregroundContentRoot()?.packageName?.toString()
            if (launcherPackageName == null || foreground != launcherPackageName) return true
            val pipChannelId = lastWatchedChannelId
            val pipDisplayName = lastWatchedDisplayName ?: "This channel"
            if (!pipChannelId.isNullOrBlank() || classification != YoutubeChannelClassification.PRODUCTIVE) {
                block(
                    displayName = pipDisplayName,
                    allowReference = lastWatchedExactHandle ?: lastWatchedDisplayName,
                    pipWindowId = pip.id,
                )
            }
        } else {
            recordFloatingPlayback()
        }
        return true
    }

    private fun floatingPlaybackClassification(): YoutubeChannelClassification? =
        lastWatchedChannelId?.let(classificationsByChannelId::get) ?: lastWatchedClassification

    private fun isYoutubeVisible(): Boolean =
        youtubeWindowRoot() != null || (screenIsInteractive() && youtubePipWindow() != null)

    private fun readObservation(): YoutubeV2Observation =
        youtubeWindowRoot()?.let(::readObservation) ?: YoutubeV2Observation(YoutubeV2ContentKind.NON_PLAYBACK)

    private fun readObservation(root: AccessibilityNodeInfo): YoutubeV2Observation {
        val observationStartedNs = SystemClock.elapsedRealtimeNanos()
        val metrics = resources.displayMetrics
        // Service display metrics can remain portrait during YouTube rotation.
        val windowBounds = Rect().also(root::getBoundsInScreen)
        val nodes = readNodes(root)
        val parseStartedNs = SystemClock.elapsedRealtimeNanos()
        val snapshot = YoutubeV2Snapshot(
            packageName = YoutubeStudyV2Parser.YOUTUBE_PACKAGE,
            density = metrics.density,
            screenWidth = windowBounds.width().takeIf { it > 0 } ?: metrics.widthPixels,
            screenHeight = windowBounds.height().takeIf { it > 0 } ?: metrics.heightPixels,
            nodes = nodes,
        )
        val observation = YoutubeStudyV2Parser.parse(snapshot).copy(windowId = root.windowId)
        if (BuildConfig.DEBUG && lastLoggedKey != observation.stableKey) {
            val finishedNs = SystemClock.elapsedRealtimeNanos()
            val treeReadMs = (parseStartedNs - observationStartedNs) / 1_000_000.0
            val parseMs = (finishedNs - parseStartedNs) / 1_000_000.0
            lastLoggedKey = observation.stableKey
            trace(
                "OBSERVATION fullscreen=${observation.fullscreen} ad=${observation.adPlaying} " +
                    "sidePanel=${observation.fullscreenSidePanel} " +
                    "nodes=${nodes.size} treeMs=${"%.1f".format(treeReadMs)} parseMs=${"%.1f".format(parseMs)}",
            )
            android.util.Log.d(
                "YTV2_DUMP",
                "--> PARSED: kind=${observation.kind} watchConfirmed=${observation.watchScreenConfirmed} " +
                    "title='${observation.title}' handle='${observation.exactHandle}' " +
                    "display='${observation.displayName}' channelId='${observation.exactChannelId}'",
            )
        }
        val effectiveObservation = fullscreenTransition.observe(observation, SystemClock.elapsedRealtime())
        latestDetectionReport = YoutubeDetectionReport(
            appVersion = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            capturedAtEpochMs = System.currentTimeMillis(),
            nodeLimitReached = nodes.size >= MAX_NODES,
            snapshot = snapshot,
            parsed = observation,
            effective = effectiveObservation,
        )
        return effectiveObservation
    }

    private fun readNodes(root: AccessibilityNodeInfo): List<YoutubeV2Node> {
        val result = ArrayList<YoutubeV2Node>()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int?>>()
        // Recommendation and comment subtrees are read only after everything
        // else, so a busy watch page cannot spend the node budget before the
        // owner row is reached.
        val deferred = ArrayDeque<Pair<AccessibilityNodeInfo, Int?>>()
        queue.add(root to null)
        while ((queue.isNotEmpty() || deferred.isNotEmpty()) && result.size < MAX_NODES) {
            val (node, parentIndex) = if (queue.isNotEmpty()) queue.removeFirst() else deferred.removeFirst()
            val bounds = Rect().also(node::getBoundsInScreen)
            val nodeIndex = result.size
            result += YoutubeV2Node(
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                viewId = node.viewIdResourceName,
                className = node.className?.toString(),
                visibleToUser = node.isVisibleToUser,
                clickable = node.isClickable,
                selected = node.isSelected,
                parentIndex = parentIndex,
                left = bounds.left,
                top = bounds.top,
                right = bounds.right,
                bottom = bounds.bottom,
            )
            val childQueue = if (YoutubeStudyV2Parser.isDeferredScanId(node.viewIdResourceName)) deferred else queue
            for (index in 0 until node.childCount) node.getChild(index)?.let { childQueue.addLast(it to nodeIndex) }
        }
        return result
    }

    private fun isVideoCardClick(event: AccessibilityEvent): Boolean {
        val sourceLabel = (event.source?.contentDescription ?: event.contentDescription)?.toString()
        if (isCurrentVideoTransportControl(event.source?.viewIdResourceName, sourceLabel)) return false
        val labels = mutableListOf<CharSequence>()
        event.contentDescription?.let(labels::add)
        if (event.text.isNotEmpty()) labels += event.text.joinToString(" ")
        var node = event.source
        repeat(CLICK_PARENT_DEPTH) {
            node ?: return@repeat
            node?.contentDescription?.let(labels::add)
            node?.text?.let(labels::add)
            node = node?.parent
        }
        return labels.any(::isClickedVideoCardLabel)
    }

    private fun isClickedVideoCardLabel(value: CharSequence?): Boolean {
        return isVideoCardAccessibilityLabel(value)
    }

    private fun isShortsClick(event: AccessibilityEvent): Boolean {
        val source = event.source
        val sourceId = source?.viewIdResourceName.orEmpty().lowercase()
        if (isShortsRelatedId(sourceId)) return true

        val labels = mutableListOf<CharSequence>()
        event.contentDescription?.let(labels::add)
        if (event.text.isNotEmpty()) labels += event.text.joinToString(" ")

        var node = source
        repeat(CLICK_PARENT_DEPTH) {
            node ?: return@repeat
            val id = node?.viewIdResourceName.orEmpty().lowercase()
            if (isShortsRelatedId(id)) return true
            node?.contentDescription?.let(labels::add)
            node?.text?.let(labels::add)
            node = node?.parent
        }

        return labels.any(::isShortsLabel)
    }

    private fun isShortsRelatedId(id: String): Boolean {
        if (id.isEmpty()) return false
        return id.contains("pivot_shorts") ||
            id.contains("tab_shorts") ||
            id.contains("reel_") ||
            id.contains("shorts_") ||
            id.contains("short_shelf") ||
            id.contains("reel_shelf") ||
            id.contains("reel_recycler")
    }

    private fun isShortsLabel(value: CharSequence?): Boolean {
        val label = value?.toString()?.trim()?.lowercase().orEmpty()
        if (label.isEmpty()) return false
        if (label == "shorts" || label == "शॉर्ट्स" || label == "short" || label == "शॉर्ट") return true
        if (label.startsWith("shorts") || label.startsWith("शॉर्ट्स") ||
            label.startsWith("play short") || label.contains("short video") || label.startsWith("shorts -") ||
            label.contains("short •") || label.contains("short ·")
        ) return true
        return false
    }

    private fun isShortsEvent(event: AccessibilityEvent): Boolean {
        val source = event.source
        val id = source?.viewIdResourceName.orEmpty().lowercase()
        if (isShortsRelatedId(id)) return true
        val desc = event.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
        val text = event.text.joinToString(" ").lowercase()
        return desc == "shorts player" || desc == "शॉर्ट्स प्लेयर" ||
            desc.startsWith("shorts") || text.startsWith("shorts") ||
            desc.contains("short") || text.contains("short") ||
            desc.contains("शॉर्ट") || text.contains("शॉर्ट") ||
            desc.contains("dislike this short") || desc.contains("like this short") ||
            desc.contains("remix this short") || desc.contains("share this short")
    }

    private fun stopMediaPlayback() {
        val manager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
            manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
        }
    }

    private fun pauseMedia() {
        stopMediaPlayback()
        if (blockOverlayVisible) {
            youtubeWindowRoot()?.takeIf { it.windowId == youtubeBlockWindowId }?.let(blockedAudio::silence)
        }
    }

    private fun beginVideoTap(clickAtMs: Long) {
        ownerRecoveryAttempts = 0
        evaluationJob?.cancel()
        pendingEvaluationKey = null
        confirmation?.let(handler::removeCallbacks)
        confirmationKey = null
        fullscreenTransition.clear()
        fullscreenMissingSinceMs = null
        fullscreenHudRevealAttempts = 0
        fullscreenHudRevealInFlight = false
        fullscreenSidePanelDismissAtMs = 0L
        fullscreenSidePanelDismissAttempts = 0
        fullscreenSidePanelDismissInFlight = false
        pausedForFullscreenIdentity = false
        fullscreenCarryFromNextTap = false
        fullscreenExitAttempted = false
        clearFloatingCandidate()
        blockDismissal.onVideoEntered()
        verifiedVideo = null
        // An earlier productive video cannot authorize a new, unidentified PiP.
        lastWatchedChannelId = null
        lastWatchedDisplayName = null
        lastWatchedExactHandle = null
        lastWatchedClassification = null
        recordAnalytics(null, YoutubeInsightsRepository.CATEGORY_UNIDENTIFIED, false)
        evaluationGeneration++
        session.onVideoTap(clickAtMs)
        pendingYoutubeClickAtMs = null
        firstStableRead = null
        lastEvaluatedKey = null
        ownerMissingSinceMs = null
        blockedAudio.release()
        blockOverlayVisible = false
        overlay.dismiss()
    }

    companion object {
        // In-process connection state, never restored from a stale preference after a crash.
        @Volatile
        var isConnected: Boolean = false
            private set
        private val _connection = MutableStateFlow(false)
        val connection = _connection.asStateFlow()

        // Retain diagnostics for future investigations, with no visible share action.
        private const val SHOW_DETECTION_REPORT_BUTTON = false
        private const val PIP_CHECK_MS = 250L
        /** Keep a freshly shown block sheet up at least this long so it cannot flicker. */
        private const val MIN_BLOCK_VISIBLE_MS = 600L
        /** Consecutive checks that agree the block sheet should go before it is removed. */
        private const val BLOCK_MISSES_BEFORE_DISMISS = 3
        private const val DEBOUNCE_MS = 120L
        private const val STABILITY_GAP_MS = 120L
        private const val CLICK_TRANSITION_MS = 120L
        private const val SHORTS_PROBE_MS = 80L
        private const val OWNER_EVIDENCE_RETRY_MS = 150L
        private const val OWNER_EVIDENCE_WAIT_MS = 3_500L
        private const val FULLSCREEN_METADATA_GRACE_MS = 500L
        private const val FULLSCREEN_METADATA_TIMEOUT_MS = 4_000L
        private const val FULLSCREEN_HUD_REVEAL_COOLDOWN_MS = 900L
        private const val HUD_REVEAL_CLICK_GUARD_MS = 700L
        private const val HUD_READ_DELAY_MS = 180L
        private const val MAX_FULLSCREEN_HUD_REVEALS = 2
        private const val FULLSCREEN_SIDE_PANEL_DISMISS_COOLDOWN_MS = 700L
        private const val FULLSCREEN_SIDE_PANEL_RETRY_MS = 250L
        private const val FULLSCREEN_SIDE_PANEL_SETTLE_MS = 220L
        private const val MAX_FULLSCREEN_SIDE_PANEL_DISMISSES = 2
        private const val FULLSCREEN_SIDE_PANEL_LEFT_RATIO = 0.52f
        private const val FULLSCREEN_SIDE_PANEL_HEADER_RATIO = 0.24f
        private const val FULLSCREEN_SIDE_PANEL_CLOSE_X_RATIO = 0.968f
        private const val FULLSCREEN_SIDE_PANEL_CLOSE_Y_RATIO = 0.075f
        private val FULLSCREEN_SIDE_PANEL_CLOSE_LABELS = setOf(
            "close", "dismiss", "close live chat", "close chat", "close ad", "close panel",
        )
        private const val GENERIC_CLICK_TRANSITION_WINDOW_MS = 2_500L
        private const val HEARTBEAT_MS = 30_000L
        // Also acts as a recovery watchdog when a YouTube build omits a
        // window-content event during an instant fullscreen transition.
        private const val ANALYTICS_HEARTBEAT_MS = 1_000L
        private const val CLICK_PARENT_DEPTH = 5
        private const val MAX_NODES = 900
        /** Settle time before checking that the exit actually left the blocked screen. */
        private const val LEAVE_VERIFY_DELAY_MS = 450L
        private const val MAX_LEAVE_ATTEMPTS = 3
        private val HOME_TAB_LABELS = setOf("home", "होम")
        /** How long a video may stay paused for identification before the generic sheet. */
        private const val SCAN_TIMEOUT_MS = 4_000L
        /** Settle time before checking that Back actually left the blocked screen. */
    }
}
