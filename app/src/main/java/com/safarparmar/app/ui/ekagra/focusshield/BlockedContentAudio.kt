package com.safarparmar.app.ui.ekagra.focusshield

import android.content.Context
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.view.accessibility.AccessibilityNodeInfo

/** Holds transient audio focus only while a blocked player is covered. */
internal class BlockedContentAudio(context: Context) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val request by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setOnAudioFocusChangeListener { change ->
                if (change < 0) holding = false
            }
            .build()
    }
    private var holding = false

    /** True only when the player exposes a paused state or accepts Pause. */
    fun silence(root: AccessibilityNodeInfo): Boolean {
        val packageName = root.packageName?.toString() ?: return false
        BlockedMediaEnforcer.stop(rootContext, packageName)
        if (!holding) {
            holding = runCatching { manager?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED }
                .getOrDefault(false)
        }
        // Instagram inline players often have no media session. Their mute control
        // remains actionable under our accessibility overlay.
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var count = 0
        var paused = false
        while (queue.isNotEmpty() && count++ < 650) {
            val node = queue.removeFirst()
            val id = node.viewIdResourceName.orEmpty().substringAfterLast('/')
            val label = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val bounds = Rect().also(node::getBoundsInScreen)
            val mute = label in setOf("mute", "mute video", "mute audio", "turn sound off", "sound on", "आवाज़ बंद करें") ||
                label.startsWith("audio is on") || label.startsWith("sound is on") || label.startsWith("tap to mute")
            val pause = label in setOf("pause", "pause video", "pause playback", "रोकें")
            val play = label in setOf("play video", "play playback", "resume video")
            if (node.isVisibleToUser && !bounds.isEmpty && play) paused = true
            if (node.isVisibleToUser && !bounds.isEmpty &&
                (pause || (mute && (id.contains("audio") || id.contains("mute") || id.contains("sound"))))
            ) {
                val control = if (node.isClickable) node else node.parent?.takeIf { it.isClickable }
                val accepted = control?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                if (pause && accepted) paused = true
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
        return paused
    }

    private val rootContext = context.applicationContext

    fun release() {
        if (holding) runCatching { manager?.abandonAudioFocusRequest(request) }
        holding = false
    }
}
