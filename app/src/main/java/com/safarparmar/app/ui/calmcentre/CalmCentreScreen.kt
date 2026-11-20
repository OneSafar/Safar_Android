package com.safarparmar.app.ui.calmcentre

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.*
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.safarparmar.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.composables.ui.components.Button as UiButton
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Icon as UiIcon
import com.composables.ui.components.IconButton as UiIconButton
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.performance.LocalMotionPolicy
import com.safarparmar.app.ui.drawer.SafarDrawerScaffold
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.ui.studyplanner.components.LocalPlannerIsDarkTheme
import com.safarparmar.app.ui.theme.LocalSafarComposablesAccent
import com.safarparmar.app.ui.theme.SafarComposablesTheme

/* Hallmark · SAFAR native / guided check-in · ivory, plum and practice-specific pastels.
 * Existing Hanken Grotesk typography and drawer retained. One clock coordinates practice motion.
 * Pre-emit critique: Philosophy 4 / Hierarchy 4 / Execution 4 / Specificity 5 / Restraint 4 / Variety 4.
 */
@Composable
fun CalmCentreScreen(
    currentRoute: String = Routes.CALM_CENTRE,
    isDarkTheme: Boolean = false,
    initialPractice: String? = null,
    onNavigate: (String) -> Unit = {},
    onBack: () -> Unit = {},
    onToggleDarkTheme: () -> Unit = {},
) {
    com.safarparmar.app.ui.dhyan.DhyanScreen(
        initialTab = com.safarparmar.app.ui.dhyan.DhyanTab.CALM_CENTRE,
        currentRoute = currentRoute,
        isDarkTheme = isDarkTheme,
        initialCalmPractice = initialPractice,
        onNavigate = onNavigate,
        onToggleDarkTheme = onToggleDarkTheme,
    )
}

/** State lives above page transitions, so answers and elapsed time survive rotation and back. */
@Composable
internal fun CalmCentreFlow(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
    initialPractice: CalmPractice? = null,
    suggestion: CalmSuggestion? = null,
    entry: CalmEntry = CalmEntry.BROWSE,
    startReady: Boolean = false,
    onOpenSupport: (() -> Unit)? = null,
    onSessionComplete: (minutes: Int) -> Unit = {},
) {
    val colors = CalmColors.forTheme(isDarkTheme)
    val fromCheckIn = entry == CalmEntry.CHECK_IN && suggestion != null
    // Re-seed saved state when a different suggestion arrives (e.g. a reused nav entry).
    val seed = "${entry.name}|${suggestion?.practice?.name}|${suggestion?.technique?.name}|${initialPractice?.name}|$startReady"
    var page by rememberSaveable(seed) { mutableIntStateOf(when {
        fromCheckIn && startReady -> 4
        fromCheckIn || initialPractice != null -> 3
        else -> 0
    }) }
    var mood by rememberSaveable(seed) { mutableStateOf<CalmMood?>(null) }
    var intention by rememberSaveable(seed) { mutableStateOf<CalmIntention?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { CalmPrefs(context) }
    var recent by remember { mutableStateOf(prefs.recent()) }
    var hapticsOn by remember { mutableStateOf(prefs.hapticsEnabled) }
    // Remember the last duration the student chose instead of resetting to 2 every visit.
    var minutes by rememberSaveable(seed) { mutableIntStateOf(prefs.lastMinutes()) }
    var technique by rememberSaveable(seed) { mutableStateOf(suggestion?.technique ?: CalmBreathTechnique.GENTLE) }
    var practice by rememberSaveable(seed) { mutableStateOf(suggestion?.practice ?: initialPractice ?: CalmPractice.BREATHE) }
    val elapsed = rememberSaveable(seed) { mutableLongStateOf(0L) }
    var playing by rememberSaveable(seed) { mutableStateOf(false) }
    var reflection by rememberSaveable(seed) { mutableStateOf<CalmReflection?>(null) }
    val motion = LocalMotionPolicy.current
    val haptic = LocalHapticFeedback.current
    val answered = mood != null && intention != null
    val recommendation = when {
        answered -> recommendCalmPractice(mood!!, intention!!)
        fromCheckIn -> CalmRecommendation(suggestion!!.practice, R.string.calm_reason_from_checkin, suggestion.technique)
        initialPractice != null -> CalmRecommendation(initialPractice, R.string.calm_reason_default,
            if (initialPractice == CalmPractice.BREATHE) CalmBreathTechnique.GENTLE else null)
        // Nothing known about the mood: suggest by time of day, and say so.
        else -> calmTimeOfDayRecommendation(java.time.LocalTime.now().hour)
    }
    val goBack: () -> Unit = {
        playing = false
        when {
            page == 3 && fromCheckIn -> onExit()
            page == 0 && fromCheckIn -> page = 3 // questionnaire was opened from the catalogue
            page == 4 || page == 5 -> page = 3
            else -> page = (page - 1).coerceAtLeast(0)
        }
    }
    BackHandler { if (page == 0 && !fromCheckIn) onExit() else goBack() }
    CompositionLocalProvider(LocalSafarComposablesAccent provides colors.plum) {
        SafarComposablesTheme {
            Box(modifier.background(colors.background), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = if (page == 4) 0.dp else 20.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (page > 0 || fromCheckIn) {
                            val backCd = stringResource(if (fromCheckIn && page == 3) R.string.calm_back_to_checkin_cd else R.string.calm_back)
                            UiIconButton(onClick = goBack, style = ButtonStyle.Ghost, modifier = Modifier.size(48.dp)) {
                                UiIcon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backCd, tint = colors.ink, modifier = Modifier.size(21.dp))
                            }
                        }
                        Text(stringResource(when {
                                page < 3 -> R.string.calm_header_journey
                                page == 4 -> practice.categoryRes
                                else -> R.string.calm_header_for_moment
                            }).uppercase().takeIf { page != 3 }.orEmpty(),
                            color = colors.muted, style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.8.sp, modifier = Modifier.weight(1f))
                        if (page < 3) Text(stringResource(R.string.calm_step_of, page + 1, 3), color = colors.muted, style = MaterialTheme.typography.labelMedium)
                    }
                    if (page < 3) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(3) { i -> Box(Modifier.weight(1f).height(3.dp).clip(CircleShape)
                                .background(if (i <= page) colors.plum else colors.line)) }
                        }
                    }
                    AnimatedContent(
                        targetState = page,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        transitionSpec = { fadeIn(tween(motion.navigationMillis)) togetherWith fadeOut(tween(motion.navigationMillis)) },
                        label = "Calm journey",
                    ) { currentPage ->
                        when (currentPage) {
                            0, 1, 2 -> CalmQuestions(
                                currentPage, mood, intention, minutes, colors,
                                onBrowse = { page = 3 },
                                onMood = { mood = it }, onIntention = { intention = it }, onMinutes = { minutes = it },
                                onContinue = {
                                    if (currentPage == 2) practice = recommendation.practice
                                    page = currentPage + 1
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                            )
                            3 -> CalmCatalogue(recommendation, minutes, colors, hasCheckIn = answered || fromCheckIn,
                                recent = recent,
                                onMinutes = { minutes = it }, onStart = { item, chosenMinutes ->
                                    practice = item.practice
                                    technique = item.technique ?: CalmBreathTechnique.GENTLE
                                    minutes = chosenMinutes
                                    val entryRecent = CalmRecent(item.practice,
                                        if (item.practice == CalmPractice.BREATHE) technique else null, chosenMinutes)
                                    prefs.remember(entryRecent)
                                    recent = prefs.recent()
                                    elapsed.longValue = 0L
                                    reflection = null
                                    playing = true
                                    page = 4
                                }, onCheckIn = { page = 0 })
                            4 -> CalmSession(practice, technique, minutes, colors, elapsed, playing,
                                hapticsOn = hapticsOn,
                                onToggleHaptics = { hapticsOn = !hapticsOn; prefs.hapticsEnabled = hapticsOn },
                                onPlayingChange = { playing = it },
                                onComplete = {
                                    playing = false
                                    reflection = null
                                    page = 5
                                    onSessionComplete(minutes)
                                },
                                onChooseAnother = { playing = false; page = 3 })
                            5 -> if (fromCheckIn) CalmCheckInComplete(practice, minutes, colors, reflection,
                                    onReflect = { reflection = it },
                                    onBackToCheckIn = onExit,
                                    onTryDifferent = { page = 3 },
                                    onOpenSupport = onOpenSupport)
                                else CalmComplete(practice, minutes, colors, onDone = { page = 3 }, onCheckIn = { page = 0 })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalmQuestions(
    step: Int, mood: CalmMood?, intention: CalmIntention?, minutes: Int, colors: CalmColors,
    onMood: (CalmMood) -> Unit, onIntention: (CalmIntention) -> Unit, onMinutes: (Int) -> Unit,
    onContinue: () -> Unit,
    onBrowse: () -> Unit,
) {
    val title = stringResource(when (step) {
        0 -> R.string.calm_q0_title
        1 -> R.string.calm_q1_title
        else -> R.string.calm_q2_title
    })
    val subtitle = stringResource(when (step) {
        0 -> R.string.calm_q0_sub
        1 -> R.string.calm_q1_sub
        else -> R.string.calm_q2_sub
    })
    val visual = when (step) {
        0 -> when (mood) {
            CalmMood.LOW -> CalmPractice.KINDNESS
            CalmMood.RESTLESS -> CalmPractice.GROUND
            CalmMood.TIRED -> CalmPractice.REST
            else -> CalmPractice.BREATHE
        }
        1 -> when (intention) {
            CalmIntention.SUPPORT -> CalmPractice.KINDNESS
            CalmIntention.FOCUS -> CalmPractice.GROUND
            CalmIntention.REST -> CalmPractice.REST
            else -> CalmPractice.BREATHE
        }
        else -> CalmPractice.BREATHE
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CalmHeading(title, subtitle, colors)
            Box(Modifier.fillMaxWidth().height(if (step == 2) 190.dp else 116.dp), contentAlignment = Alignment.Center) {
                CalmArtwork(visual, Modifier.width(250.dp).fillMaxHeight())
            }
            when (step) {
                0 -> CalmMood.entries.forEach { item ->
                    CalmChoice(stringResource(item.titleRes), stringResource(item.detailRes), mood == item, colors, onClick = { onMood(item) })
                }
                1 -> CalmIntention.entries.forEach { item ->
                    CalmChoice(stringResource(item.titleRes), stringResource(item.detailRes), intention == item, colors, onClick = { onIntention(item) })
                }
                else -> listOf(1, 2, 5).forEach { value ->
                    CalmChoice(pluralStringResource(R.plurals.calm_minutes, value, value),
                        stringResource(when (value) { 1 -> R.string.calm_min1_detail; 2 -> R.string.calm_min2_detail; else -> R.string.calm_min5_detail }),
                        minutes == value, colors, onClick = { onMinutes(value) })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.padding(top = 12.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CalmAction(stringResource(if (step == 2) R.string.calm_find_practice else R.string.calm_continue), colors,
                enabled = when (step) { 0 -> mood != null; 1 -> intention != null; else -> true }, onClick = onContinue)
            if (step == 0) UiButton(onClick = onBrowse, style = ButtonStyle.Ghost, modifier = Modifier.heightIn(min = 48.dp)) {
                UiText(stringResource(R.string.calm_browse_all), color = colors.plum)
            }
            if (step == 0) Text(stringResource(R.string.calm_no_pressure), color = colors.muted,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun CalmHeading(title: String, subtitle: String, colors: CalmColors, centered: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
        Text(title, color = colors.ink, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, lineHeight = 35.sp),
            fontWeight = FontWeight.SemiBold, textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.semantics { heading() })
        Text(subtitle, color = colors.muted, style = MaterialTheme.typography.bodyMedium,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start)
    }
}

@Composable
private fun CalmChoice(title: String, detail: String, checked: Boolean, colors: CalmColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    UiButton(
        onClick = onClick, style = ButtonStyle.Ghost, shape = shape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp)
            .background(if (checked) colors.rose else colors.surface, shape)
            .border(if (checked) 1.5.dp else 1.dp, if (checked) colors.plum else colors.line, shape)
            .semantics { selected = checked; role = Role.RadioButton },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            UiText(title, color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (detail.isNotBlank()) UiText(detail, color = colors.muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(21.dp).border(1.dp, if (checked) colors.plum else colors.muted, CircleShape)
            .background(if (checked) colors.plum else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
            if (checked) UiIcon(Icons.Default.Check, contentDescription = null, tint = colors.onPlum, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun CalmAction(label: String, colors: CalmColors, enabled: Boolean = true, icon: ImageVector? = Icons.AutoMirrored.Filled.ArrowForward, onClick: () -> Unit) {
    UiButton(onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled,
        style = ButtonStyle.Primary, shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(16.dp)) {
        UiText(label, color = colors.onPlum, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        if (icon != null) UiIcon(icon, contentDescription = null, tint = colors.onPlum, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun CalmSession(
    practice: CalmPractice, technique: CalmBreathTechnique, minutes: Int, colors: CalmColors, elapsed: MutableLongState, playing: Boolean,
    hapticsOn: Boolean, onToggleHaptics: () -> Unit,
    onPlayingChange: (Boolean) -> Unit, onComplete: () -> Unit, onChooseAnother: () -> Unit,
) {
    val duration = minutes * 60_000L
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycle by lifecycleOwner.lifecycle.currentStateAsState()
    val foreground = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val latestComplete by rememberUpdatedState(onComplete)
    val latestPlayingChange by rememberUpdatedState(onPlayingChange)
    val motion = LocalMotionPolicy.current
    // Pause synchronously on loss of focus, before the background recomposer stops drawing.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) latestPlayingChange(false)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(playing, foreground, duration) {
        if (playing && foreground) {
            var previousFrame = withFrameNanos { it }
            var remainderNanos = 0L
            while (elapsed.longValue < duration) {
                withFrameNanos { frame ->
                    val delta = (frame - previousFrame).coerceAtLeast(0L) + remainderNanos
                    elapsed.longValue = (elapsed.longValue + delta / 1_000_000L).coerceAtMost(duration)
                    remainderNanos = delta % 1_000_000L
                    previousFrame = frame
                }
            }
            latestComplete()
        }
    }
    // Only the artwork and progress track observe every frame. Text updates once per second.
    val second by remember(elapsed) { derivedStateOf { elapsed.longValue / 1000L } }
    val cue = if (practice == CalmPractice.BREATHE) {
        calmBreathFrame(second * 1000L, technique).let { CalmCue(it.titleRes, it.detailRes, it.count) }
    } else calmCue(practice, second * 1000L, duration)
    val cueTitle = stringResource(cue.titleRes)
    val cueDetail = if (cue.count != null) stringResource(cue.detailRes, cue.count) else stringResource(cue.detailRes)
    val remaining = calmTimeLabel(duration - second * 1000L)
    CalmHapticCues(practice, technique, elapsed, duration, playing, hapticsOn)
    CalmKeepScreenOn(playing)
    CalmImmersiveSession(practice, technique, minutes, colors, elapsed, playing, cueTitle, cueDetail, remaining, duration,
        motion.animationsEnabled, onPlayingChange, onChooseAnother, hapticsOn, onToggleHaptics)

}

@Composable
private fun CalmComplete(practice: CalmPractice, minutes: Int, colors: CalmColors, onDone: () -> Unit, onCheckIn: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        CalmCompleteHeader(practice, minutes, colors)
        Text(stringResource(R.string.calm_complete_note), color = colors.muted,
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        CalmAction(stringResource(R.string.calm_back_to_practices), colors, onClick = onDone)
        UiButton(onCheckIn, style = ButtonStyle.Ghost, modifier = Modifier.heightIn(min = 48.dp)) {
            UiText(stringResource(R.string.calm_check_in_again), color = colors.plum, fontSize = 14.sp)
        }
    }
}

@Composable
private fun CalmCompleteHeader(practice: CalmPractice, minutes: Int, colors: CalmColors) {
    CalmDrawnCheck(colors.sage, colors.ink, LocalMotionPolicy.current.animationsEnabled, Modifier.size(64.dp))
    CalmHeading(stringResource(R.string.calm_complete_title),
        stringResource(R.string.calm_complete_sub, pluralStringResource(R.plurals.calm_minutes, minutes, minutes)), colors, centered = true)
    Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(28.dp)).background(colors.stage(practice))) {
        CalmArtwork(practice, Modifier.fillMaxSize())
    }
}

/**
 * Completion after a check-in practice. The question is optional and two-sided; nothing here is saved
 * as a mood. "Worse" always shows the helpline, whatever the mood or intensity was.
 */
@Composable
private fun CalmCheckInComplete(
    practice: CalmPractice, minutes: Int, colors: CalmColors, reflection: CalmReflection?,
    onReflect: (CalmReflection?) -> Unit, onBackToCheckIn: () -> Unit, onTryDifferent: () -> Unit,
    onOpenSupport: (() -> Unit)?,
) {
    var skipped by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        CalmCompleteHeader(practice, minutes, colors)
        if (reflection == null && !skipped) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.calm_reflect_title), color = colors.ink, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.calm_reflect_optional), color = colors.muted, style = MaterialTheme.typography.bodySmall)
                listOf(CalmReflection.BETTER to R.string.calm_reflect_better, CalmReflection.SAME to R.string.calm_reflect_same,
                    CalmReflection.WORSE to R.string.calm_reflect_worse).forEach { (value, label) ->
                    CalmChoice(stringResource(label), "", false, colors, onClick = { onReflect(value) })
                }
                UiButton(onClick = { skipped = true }, style = ButtonStyle.Ghost, modifier = Modifier.heightIn(min = 48.dp)) {
                    UiText(stringResource(R.string.calm_reflect_skip), color = colors.plum)
                }
            }
        } else {
            reflection?.let {
                Text(stringResource(when (it) {
                    CalmReflection.BETTER -> R.string.calm_reflect_better_msg
                    CalmReflection.SAME -> R.string.calm_reflect_same_msg
                    CalmReflection.WORSE -> R.string.calm_reflect_worse_msg
                }), color = colors.ink, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (reflection == CalmReflection.WORSE) {
                CalmHelplineLine(colors.ink, colors.muted, colors.plum, colors.surface, withEmergency = true)
                if (onOpenSupport != null) UiButton(onClick = onOpenSupport, style = ButtonStyle.Ghost, modifier = Modifier.heightIn(min = 48.dp)) {
                    UiText(stringResource(R.string.calm_talk_to_volunteer), color = colors.plum)
                }
            }
            if (reflection == CalmReflection.SAME) {
                UiButton(onClick = onTryDifferent, style = ButtonStyle.Ghost, modifier = Modifier.heightIn(min = 48.dp)) {
                    UiText(stringResource(R.string.calm_try_different), color = colors.plum)
                }
            }
        }
        CalmAction(stringResource(R.string.calm_back_to_checkin), colors, onClick = onBackToCheckIn)
    }
}
