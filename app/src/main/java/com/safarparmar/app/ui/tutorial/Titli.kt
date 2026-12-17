package com.safarparmar.app.ui.tutorial

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import com.safarparmar.app.ui.components.popups.SafarMaterialAlertDialog as AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safarparmar.app.ui.theme.isLightBackground
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.R
import com.safarparmar.app.data.local.SafarDataStore
import com.safarparmar.app.performance.LocalMotionPolicy
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** User-supplied vector, shared by toolbar icons, portraits and the spotlight companion. */
@Composable
internal fun TitliIcon(modifier: Modifier = Modifier, animate: Boolean = false) {
    val palette = titliPalette(!MaterialTheme.colorScheme.background.isLightBackground())
    AnimatedTitliButterfly(modifier = modifier, size = 48.dp, baseAngleDegrees = 12f,
        enableHoverBob = false, animate = animate,
        wingColor = palette.wing, accentColor = palette.accent,
        outlineColor = palette.outline, detailColor = palette.detail,
        outlineWidth = palette.outlineWidth)
}

/** Decorative guide follows the measured spotlight, without intercepting practice controls. */
@Composable
internal fun TitliSpotlightCompanion(target: () -> Rect, stageSize: Size, positioned: Boolean = true) {
    val enabled = LocalMotionPolicy.current.animationsEnabled
    val phase = if (enabled) {
        rememberInfiniteTransition(label = "titliCompanion").animateFloat(
            0f, (Math.PI * 2).toFloat(),
            infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "titliLevitation",
        )
    } else remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val companionSize = with(density) { Size(64.dp.toPx(), 50.dp.toPx()) }
    val gap = with(density) { 10.dp.toPx() }
    val amplitude = with(density) { 3.dp.toPx() }
    Box(Modifier.size(64.dp, 50.dp)
        .graphicsLayer {
            val anchor = if (positioned) titliCompanionPosition(target(), stageSize, companionSize, gap) else Offset.Zero
            translationX = anchor.x
            translationY = anchor.y + if (enabled) sin(phase.value) * amplitude else 0f
        }.testTag("titli.companion").semantics { hideFromAccessibility() }) {
        TitliIcon(Modifier.align(Alignment.BottomStart).size(46.dp), animate = true)

    }
}

/** The speech and its guide float above the feature; they never participate in its layout. */
@Composable
internal fun TitliSpeechBubble(
    target: () -> Rect,
    stageSize: Size,
    modifier: Modifier = Modifier,
    positionReady: Boolean = true,
    bubble: @Composable (Modifier) -> Unit,
) {
    var measured by remember { mutableStateOf(Size.Zero) }
    val gap = with(LocalDensity.current) { 12.dp.toPx() }
    val surface = tutorialVisualColors(!MaterialTheme.colorScheme.background.isLightBackground()).card.copy(alpha = 0.96f)
    val enabled = LocalMotionPolicy.current.animationsEnabled
    val position = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var positioned by remember { mutableStateOf(false) }
    val destination = if (positionReady && measured.width > 0f && measured.height > 0f && stageSize.width > 0f && stageSize.height > 0f) {
        titliCompanionPosition(target(), stageSize, measured, gap)
    } else null
    LaunchedEffect(destination, enabled) {
        if (destination == null) return@LaunchedEffect
        if (!positioned || !enabled) {
            position.snapTo(destination)
            positioned = true
        } else {
            // Animatable retains its current position when a newer step interrupts the flight.
            position.animateTo(destination, tween(350, easing = FastOutSlowInEasing))
        }
    }
    Column(modifier.graphicsLayer {
        translationX = position.value.x
        translationY = position.value.y
        alpha = if (positioned) 1f else 0f
    }.onSizeChanged { measured = Size(it.width.toFloat(), it.height.toFloat()) }
        .testTag("titli.speech")) {
        bubble(Modifier.fillMaxWidth())
        androidx.compose.foundation.Canvas(Modifier.padding(start = 28.dp).size(20.dp, 12.dp)) {
            val tail = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(0f, size.height); close() }
            drawPath(tail, surface)
        }
        TitliSpotlightCompanion(target, stageSize, positioned = false)
    }
}

/** Prefer open space below the target; try above and either side before clamping. */
internal fun titliCompanionPosition(target: Rect, stage: Size, companion: Size, gap: Float): Offset {
    val margin = gap / 2f
    val maxX = (stage.width - companion.width - margin).coerceAtLeast(margin)
    val maxY = (stage.height - companion.height - margin).coerceAtLeast(margin)
    val candidates = listOf(
        Offset(target.left, target.bottom + gap),
        Offset(target.left, target.top - gap - companion.height),
        Offset(target.right + gap, target.center.y - companion.height / 2f),
        Offset(target.left - gap - companion.width, target.center.y - companion.height / 2f),
    )
    val safeTarget = target.inflate(gap / 2f)
    return candidates.map { Offset(it.x.coerceIn(margin, maxX), it.y.coerceIn(margin, maxY)) }
        .firstOrNull { !Rect(it, companion).overlaps(safeTarget) }
        ?: Offset(maxX, maxY)
}

internal enum class TitliFeature { EKAGRA, GOALS, YOUTUBE, HABITS, TOPPERS_BATCH, MEHFIL, DHYAN, STUDY_CIRCLE, CHECK_IN, JOURNAL, STREAKS, ANALYTICS, EXAM_PLANNER, REVISION_BUDDY }
internal data class TitliRegistration(val feature: TitliFeature?, val start: () -> Unit, val lessons: () -> Unit, val ready: () -> Boolean = { true })

/** Exact tutorial owners only: unrelated child/detail screens never inherit a guide. */
internal fun titliFeaturesForRoute(route: String): Set<TitliFeature> = when (route.substringBefore("?")) {
    Routes.EKAGRA -> setOf(TitliFeature.EKAGRA)
    Routes.NISHTHA -> setOf(TitliFeature.CHECK_IN, TitliFeature.JOURNAL, TitliFeature.GOALS, TitliFeature.STREAKS)
    Routes.ANALYTICS -> setOf(TitliFeature.ANALYTICS)
    Routes.YOUTUBE_STUDY_MODE_V2 -> setOf(TitliFeature.YOUTUBE)
    Routes.HABIT_TRACKER -> setOf(TitliFeature.HABITS)
    Routes.TOPPERS_BATCH -> setOf(TitliFeature.TOPPERS_BATCH)
    Routes.MEHFIL -> setOf(TitliFeature.MEHFIL)
    Routes.DHYAN -> setOf(TitliFeature.DHYAN)
    Routes.STUDY_CIRCLES -> setOf(TitliFeature.STUDY_CIRCLE)
    Routes.REVISION_BUDDY -> setOf(TitliFeature.REVISION_BUDDY)
    Routes.STUDY_PLANNER -> setOf(TitliFeature.EXAM_PLANNER)
    else -> emptySet()
}
internal val LocalTitliRoute = staticCompositionLocalOf { Routes.HOME }

@Stable
internal class TitliController {
    internal val guides = mutableStateMapOf<Any, TitliRegistration>()
    var requested by mutableStateOf(false)
        private set
    fun tap() { requested = true }
    fun dismiss() { requested = false }
}
internal val LocalTitliController = staticCompositionLocalOf<TitliController?> { null }

/** Register only while a feature is actually composed; callbacks retain its eligibility checks. */
@Composable
internal fun RegisterTitliGuide(start: () -> Unit, lessons: () -> Unit, feature: TitliFeature? = null, ready: Boolean = true) {
    val controller = LocalTitliController.current ?: return
    val currentStart by rememberUpdatedState(start)
    val currentLessons by rememberUpdatedState(lessons)
    val currentReady by rememberUpdatedState(ready)
    val key = remember { Any() }
    DisposableEffect(controller, key, feature) {
        controller.guides[key] = TitliRegistration(feature, { currentStart() }, { currentLessons() }, { currentReady })
        onDispose { controller.guides.remove(key) }
    }
}

@Composable
internal fun TitliGuideButton(onClick: (() -> Unit)? = null, modifier: Modifier = Modifier, artworkSize: androidx.compose.ui.unit.Dp = 36.dp) {
    if (!com.safarparmar.app.BuildConfig.TITLI_TUTORIALS_ENABLED) return
    val controller = LocalTitliController.current
    val route = LocalTitliRoute.current
    val isHome = route.substringBefore("?") == Routes.HOME
    val allowed = titliFeaturesForRoute(route)
    // Screen registrations are disposed with their tab. Prefer the latest composed
    // matching owner during transitions; never use an unrelated outgoing screen.
    val guide = controller?.guides?.values?.lastOrNull { it.feature in allowed }
    if (!isHome && (allowed.isEmpty() || guide == null)) return
    val action: () -> Unit = if (isHome) {
        onClick ?: controller?.let { it::tap } ?: return
    } else {
        // Start the feature walkthrough, not its lesson picker or the Home directory.
        guide?.start ?: return
    }
    val description = stringResource(R.string.titli_description)
    IconButton(onClick = action, colors = IconButtonDefaults.iconButtonColors(containerColor = androidx.compose.ui.graphics.Color.Transparent), modifier = modifier.size(48.dp).testTag("titli.button").semantics { contentDescription = description }) {
        TitliIcon(Modifier.size(artworkSize))
    }
}

@Composable
internal fun TitliIntroduction(onContinue: () -> Unit, onDismiss: () -> Unit) {
    TutorialVisualStyle { TitliIntroductionContent(onContinue, onDismiss) }
}

@Composable
private fun TitliIntroductionContent(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            val motion = LocalMotionPolicy.current
            val lift = if (motion.animationsEnabled) {
                val transition = rememberInfiniteTransition(label = "titliIntroduction")
                transition.animateFloat(-1f, 1f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "titliLevitation")
            } else remember { mutableFloatStateOf(0f) }
            val amplitude = with(LocalDensity.current) { 5.dp.toPx() }
            Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                TitliIcon(Modifier.size(120.dp).testTag("titli.portrait").graphicsLayer { translationY = lift.value * amplitude }, animate = true)
            }
        },
        title = { Text(stringResource(R.string.titli_hello)) },
        text = { Text(stringResource(R.string.titli_introduction), modifier = Modifier.verticalScroll(rememberScrollState()).testTag("titli.introduction")) },
        confirmButton = { TextButton(onClick = onContinue, modifier = Modifier.testTag("titli.begin")) { Text(stringResource(R.string.titli_begin)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ekagra_tutorial_later)) } },
    )
}

/** Supplies actions/dialogs only. It adds no toolbar, space, insets, or screen overlay. */
@Composable
internal fun TitliHost(dataStore: SafarDataStore, onOpenEkagra: () -> Unit, onOpenGoals: () -> Unit,
    onOpenYoutube: () -> Unit = {}, onOpenHabits: () -> Unit = {},
    onOpenBatch: () -> Unit = {}, onOpenMehfil: () -> Unit = {}, onOpenDhyan: () -> Unit = {}, onOpenQueries: () -> Unit = {},
    onOpenCircle: () -> Unit = {}, onOpenCheckIn: () -> Unit = {}, onOpenJournal: () -> Unit = {}, onOpenStreaks: () -> Unit = {}, onOpenAnalytics: () -> Unit = {}, onOpenPlanner: () -> Unit = {}, onOpenRevisionBuddy: () -> Unit = {},
    introductionKey: String = "titli_introduction_v1", currentRoute: String = Routes.HOME, content: @Composable () -> Unit) {
    if (!com.safarparmar.app.BuildConfig.TITLI_TUTORIALS_ENABLED) {
        content()
        return
    }
    val controller = remember { TitliController() }
    val seen by remember(dataStore, introductionKey) { dataStore.titliIntroductionSeen(introductionKey) }.collectAsStateWithLifecycle(initialValue = null)
    val name by dataStore.userName.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var pendingFeature by remember { mutableStateOf<TitliFeature?>(null) }
    LaunchedEffect(pendingFeature) {
        val feature = pendingFeature ?: return@LaunchedEffect
        val guide = withTimeoutOrNull(6000) {
            snapshotFlow { controller.guides.values.firstOrNull { it.feature == feature && it.ready() } }.first { it != null }
        }
        pendingFeature = null
        (guide ?: controller.guides.values.firstOrNull { it.feature == feature })?.start?.invoke()
    }
    var showAvailable by remember { mutableStateOf(false) }
    val home = currentRoute.substringBefore("?") == Routes.HOME
    fun showFeature() {
        if (home) showAvailable = true
        else controller.guides.values.lastOrNull { it.feature in titliFeaturesForRoute(currentRoute) }?.start?.invoke()
    }
    LaunchedEffect(currentRoute) {
        // Dismiss the Home directory/introduction when navigating away.
        if (!home) { showAvailable = false; controller.dismiss() }
    }
    LaunchedEffect(controller.requested, seen) {
        if (controller.requested && (!home || seen == true)) { controller.dismiss(); showFeature() }
    }
    CompositionLocalProvider(LocalTitliController provides controller, LocalTitliRoute provides currentRoute) { content() }
    if (home && controller.requested && seen == false) TitliIntroduction(
        onContinue = { controller.dismiss(); scope.launch { dataStore.setTitliIntroductionSeen(introductionKey) }; showFeature() },
        onDismiss = { controller.dismiss(); scope.launch { dataStore.setTitliIntroductionSeen(introductionKey) } },
    )
    if (home && showAvailable) TitliHelpMenu(name,
        onFeature = { feature ->
            showAvailable = false
            pendingFeature = feature
            when (feature) {
                TitliFeature.EKAGRA -> onOpenEkagra()
                TitliFeature.GOALS -> onOpenGoals()
                TitliFeature.YOUTUBE -> onOpenYoutube()
                TitliFeature.HABITS -> onOpenHabits()
                TitliFeature.TOPPERS_BATCH -> onOpenBatch()
                TitliFeature.MEHFIL -> onOpenMehfil()
                TitliFeature.DHYAN -> onOpenDhyan()
                TitliFeature.STUDY_CIRCLE -> onOpenCircle()
                TitliFeature.CHECK_IN -> onOpenCheckIn()
                TitliFeature.JOURNAL -> onOpenJournal()
                TitliFeature.STREAKS -> onOpenStreaks()
                TitliFeature.ANALYTICS -> onOpenAnalytics()
                TitliFeature.EXAM_PLANNER -> onOpenPlanner()
                TitliFeature.REVISION_BUDDY -> onOpenRevisionBuddy()
            }
        }, onQueries = { showAvailable = false; onOpenQueries() }, onDismiss = { showAvailable = false })
}

/** Brief feature-specific help; permission setup keeps its existing separate walkthrough. */
@Composable
internal fun TitliFeatureHelp(feature: TitliFeature, onDone: () -> Unit) {
    TutorialVisualStyle { TitliFeatureHelpContent(feature, onDone) }
}

@Composable
private fun TitliFeatureHelpContent(feature: TitliFeature, onDone: () -> Unit) {
    if (!com.safarparmar.app.BuildConfig.TITLI_TUTORIALS_ENABLED) return
    val youtube = feature == TitliFeature.YOUTUBE
    AlertDialog(onDismissRequest = onDone, icon = { TitliIcon(Modifier.size(64.dp)) },
        title = { Text(stringResource(if (youtube) R.string.titli_help_youtube else R.string.titli_help_habits)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val steps = if (youtube) listOf(R.string.titli_youtube_step_1, R.string.titli_youtube_step_2, R.string.titli_youtube_step_3)
                    else listOf(R.string.titli_habits_step_1, R.string.titli_habits_step_2, R.string.titli_habits_step_3)
                steps.forEachIndexed { index, text -> Text("${index + 1}. ${stringResource(text)}") }
            }
        }, confirmButton = { TextButton(onClick = onDone, modifier = Modifier.testTag("titli.feature.ok")) { Text(stringResource(R.string.feature_tutorial_finish)) } })
}
