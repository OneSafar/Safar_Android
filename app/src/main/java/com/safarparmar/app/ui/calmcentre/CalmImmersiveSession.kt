package com.safarparmar.app.ui.calmcentre

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Button as UiButton
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Text as UiText
import com.composables.ui.components.Icon as UiIcon
import com.safarparmar.app.R

@Composable
internal fun CalmImmersiveSession(practice: CalmPractice, technique: CalmBreathTechnique, minutes: Int,
    colors: CalmColors, elapsed: MutableLongState, playing: Boolean, cueTitle: String, cueDetail: String, remaining: String,
    duration: Long, animations: Boolean, onPlayingChange: (Boolean) -> Unit, onChooseAnother: () -> Unit,
    hapticsOn: Boolean = true, onToggleHaptics: () -> Unit = {}) {
    val title = stringResource(if (practice == CalmPractice.BREATHE && technique != CalmBreathTechnique.GENTLE) technique.titleRes else practice.titleRes)
    // Nothing has run yet: a calm "ready" state with an explicit Begin, never auto-play.
    val notStarted = !playing && elapsed.longValue == 0L
    // Eyes-closed mode: after ~2 breaths with no touch while playing, fade everything but the shape.
    // Off for screen-reader users, who rely on the controls being present and readable.
    val context = androidx.compose.ui.platform.LocalContext.current
    val touchExploration = remember(context) {
        (context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager)
            ?.isTouchExplorationEnabled == true
    }
    var touches by remember { mutableIntStateOf(0) }
    var dimmed by remember { mutableStateOf(false) }
    LaunchedEffect(playing, touches, touchExploration) {
        dimmed = false
        if (playing && !touchExploration) { kotlinx.coroutines.delay(20_000); dimmed = true }
    }
    val controlsAlpha by androidx.compose.animation.core.animateFloatAsState(
        if (dimmed) 0.15f else 1f, androidx.compose.animation.core.tween(if (animations) 900 else 0), label = "calm-dim")
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                if (event.changes.any { it.pressed }) touches++
            }
        }
    }) {
        val artHeight = (maxHeight * 0.30f).coerceIn(180.dp, 300.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(colors.stage(practice),
                lerp(colors.stage(practice), colors.background, 0.35f)))), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = colors.ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).semantics { heading() })
                Text("${stringResource(if (practice == CalmPractice.BREATHE) technique.titleRes else practice.categoryRes)} · ${stringResource(R.string.calm_minutes_short, minutes)}",
                    style = MaterialTheme.typography.labelLarge, color = colors.ink,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(colors.surface.copy(alpha = 0.8f))
                        .padding(horizontal = 18.dp, vertical = 9.dp))
                Box(Modifier.fillMaxWidth().height(artHeight)) {
                    CalmArtwork(practice, Modifier.matchParentSize(), elapsedMillis = { elapsed.longValue },
                        durationMillis = duration, technique = technique, motionEnabled = animations)
                    if (practice == CalmPractice.BREATHE) CalmTechniqueOverlay(technique, { elapsed.longValue }, colors.plum,
                        animations, Modifier.matchParentSize())
                }
                if (dimmed) Text(stringResource(R.string.calm_dim_hint), color = colors.muted,
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                Canvas(Modifier.fillMaxWidth().height(30.dp)) {
                    val wave = Path().apply {
                        moveTo(0f, size.height)
                        cubicTo(size.width * 0.16f, -size.height * 0.2f, size.width * 0.72f, -size.height * 0.2f, size.width, size.height)
                        close()
                    }
                    drawPath(wave, colors.background)
                }
            }
            Column(Modifier.fillMaxWidth().background(colors.background).graphicsLayer { alpha = controlsAlpha }
                .padding(horizontal = 24.dp).padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val progress = {
                    if (!playing || !animations) 1f
                    else if (practice == CalmPractice.BREATHE) calmBreathFrame(elapsed.longValue, technique).progress
                    else calmCueProgress(practice, elapsed.longValue, duration)
                }
                val headline = when {
                    playing -> cueTitle
                    notStarted -> stringResource(R.string.calm_ready_title)
                    else -> stringResource(R.string.calm_pause_title)
                }
                val detail = when {
                    playing -> cueDetail
                    notStarted -> stringResource(R.string.calm_ready_detail)
                    else -> stringResource(R.string.calm_pause_detail)
                }
                CalmTimedText(headline,
                    MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold), colors.muted, colors.plum,
                    progress, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                CalmTimedText(detail, MaterialTheme.typography.bodyLarge, colors.muted, colors.ink, progress, Modifier.heightIn(min = 48.dp))
                val remainingCd = stringResource(R.string.calm_remaining_cd, remaining)
                Text(remaining, color = colors.ink, style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.semantics { contentDescription = remainingCd })
                Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(4.dp)) {
                    drawRoundRect(colors.ink.copy(alpha = 0.12f), cornerRadius = CornerRadius(size.height))
                    drawRoundRect(colors.plum, size = Size(size.width * elapsed.longValue / duration, size.height), cornerRadius = CornerRadius(size.height))
                }
                UiButton(onClick = { onPlayingChange(!playing) }, style = ButtonStyle.Primary, shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    UiText(stringResource(when {
                        playing -> R.string.calm_pause_practice
                        notStarted -> R.string.calm_begin
                        else -> R.string.calm_resume_practice
                    }), color = colors.onPlum, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    UiIcon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null,
                        tint = colors.onPlum, modifier = Modifier.size(22.dp))
                }
                Text(stringResource(if (practice == CalmPractice.BREATHE) technique.descriptionRes else practice.descriptionRes),
                    color = colors.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                UiButton(onClick = onChooseAnother, style = ButtonStyle.Ghost, modifier = Modifier.heightIn(min = 48.dp)) {
                    UiText(stringResource(R.string.calm_choose_another), color = colors.plum)
                }
                UiButton(onClick = onToggleHaptics, style = ButtonStyle.Ghost,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    UiText(stringResource(if (hapticsOn) R.string.calm_haptics_on else R.string.calm_haptics_off), color = colors.muted)
                }
                if (practice == CalmPractice.BREATHE && technique.hold > 0) Text(stringResource(R.string.calm_prefer_no_holds),
                    color = colors.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
    }
}
