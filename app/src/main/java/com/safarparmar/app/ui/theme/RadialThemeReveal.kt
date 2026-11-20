package com.safarparmar.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/** Snapshot only the app content. Either direction, the new theme expands as a circle from the tap; never contracts. */
@Composable
internal fun RadialThemeReveal(viewModel: ThemeViewModel, content: @Composable () -> Unit) {
    val view = LocalView.current
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var previous by remember { mutableStateOf<ImageBitmap?>(null) }
    var touch by remember { mutableStateOf<Offset?>(null) }
    var center by remember { mutableStateOf(Offset.Zero) }
    var generation by remember { mutableIntStateOf(0) }
    var runningGeneration by remember { mutableIntStateOf(-1) }
    var capturing by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    DisposableEffect(viewModel, view, layer, scope) {
        val capture: (Boolean, () -> Unit) -> Unit = { dark, commit ->
            val enabled = Settings.Global.getFloat(view.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
            if (!enabled) {
                previous = null
                commit()
            } else if (!capturing) {
                capturing = true
                val origin = touch ?: Offset(view.width * 0.9f, view.height * 0.07f)
                scope.launch {
                    try {
                        val snapshot = runCatching { layer.toImageBitmap() }.getOrNull()
                        previous = snapshot
                        center = origin
                        generation++
                        commit()
                    } finally { capturing = false }
                }
            }
        }
        viewModel.onBeforeThemeToggle = capture
        onDispose { if (viewModel.onBeforeThemeToggle === capture) viewModel.onBeforeThemeToggle = null }
    }
    LaunchedEffect(generation) {
        if (previous != null) {
            progress.snapTo(0f)
            runningGeneration = generation
            withFrameNanos { }
            progress.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
            previous = null
        }
    }
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.firstOrNull()?.let { touch = it.position }
            }
        }
    }) {
        Box(Modifier.fillMaxSize().drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }) { content() }
        previous?.let { bitmap ->
            Canvas(Modifier.matchParentSize()) {
                val farX = max(center.x, size.width - center.x)
                val farY = max(center.y, size.height - center.y)
                val fraction = if (runningGeneration == generation) progress.value else 0f
                val radius = hypot(farX, farY) * fraction
                val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, radius)) }
                // Old theme stays outside the growing circle; new theme shows inside it.
                clipPath(circle, ClipOp.Difference) { drawImage(bitmap) }
            }
        }
    }
}
