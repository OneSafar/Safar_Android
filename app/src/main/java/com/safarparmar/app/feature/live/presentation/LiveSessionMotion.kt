package com.safarparmar.app.feature.live.presentation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.safarparmar.app.R
import com.safarparmar.app.performance.LocalMotionPolicy

internal const val LiveSessionMotionMillis = 300
internal const val LiveMotionReplayKey = "liveMotionReplay"
internal const val LiveMotionThumbnailKey = "liveMotionThumbnail"

internal data class LiveSessionArtwork(val sessionId: String, val thumbnailUrl: String?, val replay: Boolean) {
    val model: Any
        get() = thumbnailUrl ?: if (replay) R.drawable.safar_3_0_meditation else R.drawable.dhyan_session_placeholder
}

@OptIn(ExperimentalSharedTransitionApi::class)
internal class LiveSessionMotion(
    val sharedScope: SharedTransitionScope,
    val visibilityScope: AnimatedVisibilityScope,
    val openFromCard: ((LiveSessionArtwork) -> Unit)? = null,
    val artwork: LiveSessionArtwork? = null,
)

internal val LocalLiveSessionMotion = staticCompositionLocalOf<LiveSessionMotion?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun liveSessionArtworkBounds(sessionId: String): Modifier {
    val motion = LocalLiveSessionMotion.current ?: return Modifier
    if (!LocalMotionPolicy.current.decorationsEnabled) return Modifier
    return with(motion.sharedScope) {
        Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState("live-session-artwork-$sessionId"),
            animatedVisibilityScope = motion.visibilityScope,
            boundsTransform = { _, _ -> tween(LiveSessionMotionMillis, easing = FastOutSlowInEasing) },
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(12.dp)),
        )
    }
}
