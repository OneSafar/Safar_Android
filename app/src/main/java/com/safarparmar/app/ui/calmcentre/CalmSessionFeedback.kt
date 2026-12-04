package com.safarparmar.app.ui.calmcentre

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlin.math.min

/**
 * Which cue a vibration belongs to, at a given time. Breathing pulses once per phase change; guided
 * practices pulse once per step. Callers compare successive values and vibrate only on a change.
 */
internal fun calmFeedbackIndex(practice: CalmPractice, technique: CalmBreathTechnique, elapsed: Long, duration: Long): Long =
    if (practice == CalmPractice.BREATHE) calmBreathPhaseIndex(elapsed, technique)
    else {
        val steps = calmGuidedCues(practice).size.coerceAtLeast(1)
        ((elapsed.coerceAtLeast(0L) * steps) / duration.coerceAtLeast(1L)).coerceAtMost(steps - 1L)
    }

private fun Context.vibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
} else {
    @Suppress("DEPRECATION") getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
}

/** Follows the system "touch feedback" setting as well as the in-app toggle. */
private fun Context.systemHapticsOn(): Boolean =
    runCatching { Settings.System.getInt(contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0 }.getOrDefault(true)

/**
 * Soft, low-amplitude pulses so a practice can be followed with eyes closed: one at each phase or
 * step change, plus a light tick every 0.6 s during Bhramari's hum. Silent when paused or disabled.
 */
@Composable
internal fun CalmHapticCues(practice: CalmPractice, technique: CalmBreathTechnique, elapsed: MutableLongState,
    duration: Long, playing: Boolean, enabled: Boolean) {
    val context = LocalContext.current
    val vibrator = remember(context) { context.vibrator() }
    if (!enabled || !playing || vibrator == null || !vibrator.hasVibrator()) return
    val index by remember(practice, technique, duration) {
        derivedStateOf { calmFeedbackIndex(practice, technique, elapsed.longValue, duration) }
    }
    val humming by remember(practice, technique) {
        derivedStateOf {
            practice == CalmPractice.BREATHE && technique.hum &&
                calmBreathFrame(elapsed.longValue, technique).phase == CalmBreathPhase.OUT
        }
    }
    var last by remember { mutableLongStateOf(index) }
    LaunchedEffect(index) {
        if (index != last && context.systemHapticsOn()) {
            vibrator.vibrate(VibrationEffect.createOneShot(28, 70))
        }
        last = index
    }
    LaunchedEffect(humming) {
        while (humming && context.systemHapticsOn()) {
            delay(600)
            if (humming) vibrator.vibrate(VibrationEffect.createOneShot(12, 35))
        }
    }
}

/** A timed practice must not let the phone lock mid-breath. Released when paused or left. */
@Composable
internal fun CalmKeepScreenOn(active: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, active) {
        view.keepScreenOn = active
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * Technique-specific guide drawn over the session artwork. Box: a dot walks the four sides.
 * 4-7-8: a ring fills in three segments. Others need nothing extra (the blossom already shows them;
 * the sigh opens in two steps). Static when motion is off; the text and vibration still guide.
 */
@Composable
internal fun CalmTechniqueOverlay(technique: CalmBreathTechnique, elapsed: () -> Long, color: Color,
    motionEnabled: Boolean, modifier: Modifier = Modifier) {
    if (technique != CalmBreathTechnique.BOX && technique != CalmBreathTechnique.FOUR_SEVEN_EIGHT) return
    Canvas(modifier) {
        val side = min(size.width, size.height) * 0.78f
        val topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f)
        val cycle = technique.cycleMillis
        val t = if (motionEnabled) elapsed() % cycle else 0L
        val fraction = t / cycle.toFloat()
        if (technique == CalmBreathTechnique.BOX) {
            drawRoundRect(color.copy(alpha = 0.28f), topLeft, Size(side, side),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.06f), style = Stroke(4f))
            val corners = listOf(Offset(0f, side), Offset(0f, 0f), Offset(side, 0f), Offset(side, side))
            val edge = (fraction * 4f).toInt().coerceIn(0, 3)
            val within = fraction * 4f - edge
            val a = corners[edge]; val b = corners[(edge + 1) % 4]
            val dot = topLeft + Offset(a.x + (b.x - a.x) * within, a.y + (b.y - a.y) * within)
            drawCircle(color, 11f, dot)
        } else {
            // 4-7-8: in / hold / out as three arcs proportional to their length.
            val total = (technique.inhale + technique.hold + technique.exhale).toFloat()
            val spans = listOf(technique.inhale, technique.hold, technique.exhale).map { it / total * 360f }
            var start = -90f
            var passed = fraction * 360f
            spans.forEach { sweep ->
                drawArc(color.copy(alpha = 0.22f), start + 2f, sweep - 4f, false, topLeft, Size(side, side), style = Stroke(8f, cap = StrokeCap.Round))
                val filled = passed.coerceIn(0f, sweep)
                if (filled > 4f) drawArc(color, start + 2f, filled - 4f, false, topLeft, Size(side, side), style = Stroke(8f, cap = StrokeCap.Round))
                passed -= sweep
                start += sweep
            }
        }
    }
}

/** Original completion mark: a soft disc that settles, then a check that draws itself once. */
@Composable
internal fun CalmDrawnCheck(disc: Color, ink: Color, motionEnabled: Boolean, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(if (motionEnabled) 0f else 1f) }
    LaunchedEffect(motionEnabled) {
        if (motionEnabled) progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) else progress.snapTo(1f)
    }
    Canvas(modifier) {
        val p = progress.value
        drawCircle(disc, radius = size.minDimension / 2f * (0.86f + 0.14f * p))
        val check = Path().apply {
            moveTo(size.width * 0.30f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.66f)
            lineTo(size.width * 0.71f, size.height * 0.37f)
        }
        val measure = PathMeasure().apply { setPath(check, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * ((p - 0.25f) / 0.75f).coerceIn(0f, 1f), drawn, true)
        drawPath(drawn, ink, style = Stroke(width = size.minDimension * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
