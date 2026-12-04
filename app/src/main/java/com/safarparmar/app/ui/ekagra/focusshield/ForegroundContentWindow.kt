package com.safarparmar.app.ui.ekagra.focusshield

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

internal data class ContentWindowCandidate(val id: Int, val layer: Int, val focused: Boolean)

internal fun selectContentWindow(
    applications: List<ContentWindowCandidate>,
    activeApplicationId: Int?,
    behindOwnOverlay: Boolean,
): Int? {
    if (activeApplicationId != null) return applications.firstOrNull { it.id == activeApplicationId }?.id
    val eligible = if (behindOwnOverlay) applications else applications.filter { it.focused }
    return eligible.maxByOrNull { it.layer }?.id
}

/** Window types that sit above the foreground app without replacing it. */
internal fun isTransientOverlay(type: Int): Boolean = type == AccessibilityWindowInfo.TYPE_SYSTEM ||
    type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY ||
    type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER ||
    type == AccessibilityWindowInfo.TYPE_MAGNIFICATION_OVERLAY

/** Select the active application once. Floating playback has its own policy. */
internal fun AccessibilityService.foregroundContentRoot(
    allowOwnOverlay: Boolean = false,
    allowKeyboard: Boolean = true,
): AccessibilityNodeInfo? {
    val activeRoot = rootInActiveWindow
    val windows = windows
    val activeWindow = windows.firstOrNull { it.id == activeRoot?.windowId } ?: activeRoot?.window
        ?: windows.firstOrNull { it.isActive }
    val ownOverlay = activeWindow?.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY &&
        (activeRoot ?: activeWindow.root)?.packageName?.toString() == packageName
    val behindOwnOverlay = allowOwnOverlay && ownOverlay
    val behindKeyboard = allowKeyboard && activeWindow?.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD
    // A system dialog, another service's overlay, the split-screen divider or
    // the magnifier can be the active window while the app underneath keeps
    // playing. Those never change which app is in front, so read through them
    // instead of reporting that no application is visible.
    val behindTransientWindow = activeWindow != null && !ownOverlay && isTransientOverlay(activeWindow.type)
    val activeApplicationId = activeWindow?.takeIf { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }?.id
    if (activeApplicationId == null && activeWindow != null &&
        !behindOwnOverlay && !behindKeyboard && !behindTransientWindow
    ) return null
    if (activeRoot != null && activeWindow == null) return null

    val applications = (windows + listOfNotNull(activeWindow)).distinctBy { it.id }
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && !it.isInPictureInPictureMode }
    val id = selectContentWindow(
        applications.map { ContentWindowCandidate(it.id, it.layer, it.isFocused || it.isActive) },
        activeApplicationId = activeApplicationId,
        behindOwnOverlay = behindOwnOverlay || behindTransientWindow,
    )
    return activeRoot?.takeIf { it.windowId == id } ?: applications.firstOrNull { it.id == id }?.root
}

/** Android can report a just-removed overlay as active until its accessibility windows update. */
internal fun AccessibilityService.afterContentOverlayRemoved(
    handler: Handler,
    targetPackage: String,
    windowId: Int,
    stillCurrent: () -> Boolean,
    onReady: (AccessibilityNodeInfo?) -> Unit,
) {
    val deadline = SystemClock.uptimeMillis() + 350L
    fun check() {
        if (!stillCurrent()) return
        val foreground = foregroundContentRoot(allowKeyboard = false)
        if (foreground == null && SystemClock.uptimeMillis() < deadline) {
            handler.postDelayed(::check, 50L)
            return
        }
        onReady(foreground?.takeIf { it.windowId == windowId && it.packageName?.toString() == targetPackage })
    }
    handler.post(::check)
}
