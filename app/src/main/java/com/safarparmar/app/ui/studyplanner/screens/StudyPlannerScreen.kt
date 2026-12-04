package com.safarparmar.app.ui.studyplanner.screens

import com.safarparmar.app.ui.adaptive.plannerPanesFit
import com.safarparmar.app.ui.adaptive.usePlannerTopNavigation
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogTextAction
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogText
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogAction
import com.safarparmar.app.ui.studyplanner.components.PlannerDialog
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.lazy.LazyListState
import com.safarparmar.app.performance.LocalMotionPolicy
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import com.safarparmar.app.ui.studyplanner.components.LocalPlannerWarmClarity
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet as ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.safarparmar.app.util.bounceClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safarparmar.app.R
import androidx.compose.ui.res.stringResource
import com.safarparmar.app.BuildConfig
import com.safarparmar.app.data.remote.api.UpdatePlanRequest
import com.safarparmar.app.data.remote.api.StructuredChapter
import com.safarparmar.app.data.remote.api.StructuredSubject
import com.safarparmar.app.data.remote.api.StructuredSyllabusPreview
import com.safarparmar.app.data.remote.api.SyllabusStats
import com.safarparmar.app.domain.model.Achievement
import com.safarparmar.app.domain.model.studyplanner.CalendarMap
import com.safarparmar.app.domain.model.studyplanner.PlannerSection
import com.safarparmar.app.domain.model.studyplanner.CalendarTopicItem
import com.safarparmar.app.domain.model.studyplanner.ExamTemplateSummary
import com.safarparmar.app.domain.model.studyplanner.PlannerAnalytics
import com.safarparmar.app.domain.model.studyplanner.PlanProgress
import com.safarparmar.app.domain.model.studyplanner.StudyChapter
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.data.remote.api.SavedSyllabus
import com.safarparmar.app.domain.model.studyplanner.StudySubject
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.drawer.SafarDrawerScaffold
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.ui.theme.*
import com.safarparmar.app.ui.studyplanner.PlannerActions
import com.safarparmar.app.ui.studyplanner.StudyPlannerUiState
import com.safarparmar.app.ui.studyplanner.StudyPlannerViewModel
import com.safarparmar.app.ui.studyplanner.StudyPlannerTab
import com.safarparmar.app.ui.studyplanner.plan.DailyTodoSetupSheet
import com.safarparmar.app.ui.studyplanner.components.ExamDaysCountdownBadge
import com.safarparmar.app.ui.studyplanner.components.PlannerExamDateField
import com.safarparmar.app.ui.studyplanner.components.PlannerFlatColors
import com.safarparmar.app.ui.studyplanner.components.PlannerOverflowMenu
import com.safarparmar.app.ui.studyplanner.components.PlannerOverflowMenuItem
import com.safarparmar.app.ui.studyplanner.components.GlassButton
import com.safarparmar.app.ui.studyplanner.components.flatCard
import com.safarparmar.app.ui.studyplanner.importexport.StudyPlannerExportUtils
import com.safarparmar.app.ui.studyplanner.logic.*
import com.safarparmar.app.ui.components.PlanCardSkeleton
import com.safarparmar.app.ui.components.SafarInlineRefreshIndicator
import com.safarparmar.app.ui.components.SafarPullRefreshBox
import com.safarparmar.app.ui.studyplanner.plan.PlanTabScreen
import com.safarparmar.app.ui.studyplanner.plan.StudyStyleOption
import com.safarparmar.app.ui.butterfly.ButterflyTourState
import com.safarparmar.app.ui.tour.TourManager
import com.safarparmar.app.ui.tour.studyPlannerTourSteps
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.source
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
// ── Liquid Glass design system ──────────────────────────────────────────────
import com.safarparmar.app.ui.glass.MacOSControlActionButton
import com.safarparmar.app.ui.glass.MacOSControlEmptyState
import com.safarparmar.app.ui.glass.MacOSControlIconBadge
import com.safarparmar.app.ui.glass.MacOSExamPlanCard

import com.safarparmar.app.ui.glass.GlassDivider as GlassHDivider

@Immutable
private data class StudyPlannerChromeState(
    val selectedPlan: StudyPlan? = null,
    val section: PlannerSection = PlannerSection.PLAN,
    val loading: Boolean = false,
    val mutating: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val messageOpensUnscheduled: Boolean = false,
    val rolloverUndoToken: String? = null,
    val deleteUndoToken: String? = null,
    val finishDayUndoAvailable: Boolean = false,
    val pendingOpenUnscheduledTopics: Boolean = false,
    val revisionParent: PlannerSection = PlannerSection.PLAN,
)

@Immutable
private data class StudyPlansListState(
    val plans: List<StudyPlan> = emptyList(),
    val templates: List<ExamTemplateSummary> = emptyList(),
    val draftSyllabi: List<com.safarparmar.app.data.remote.api.SavedSyllabus> = emptyList(),
    val loading: Boolean = false,
)

@Immutable
private data class StudyPlannerDetailState(
    val calendar: CalendarMap = emptyMap(),
    val analytics: PlannerAnalytics? = null,
    val isImporting: Boolean = false,
    val importStatus: String? = null,
    val importError: String? = null,
    val importResultSummary: String? = null,
    val rawSyllabusText: String = "",
    val isStructuringSyllabus: Boolean = false,
    val structureError: String? = null,
    val structuredPreview: StructuredSyllabusPreview? = null,
    val isImportingStructuredSyllabus: Boolean = false,
    val structuredImportError: String? = null,
    val structuredImportSuccessMessage: String? = null,
    val hydrateWarning: String? = null,
    val onboardingCompletedSteps: Set<String> = emptySet(),
    val plannerAchievements: List<Achievement> = emptyList(),
    val preferredStudyStrategy: String = "interleaved",
    val pendingManualSubjectOrder: Boolean = false,
    val activePlanTab: StudyPlannerTab = StudyPlannerTab.TODAY,
)

@Immutable
private data class StudyPlannerHomeTarget(
    val section: PlannerSection,
    val selectedPlanId: String?,
)

@Composable
fun StudyPlannerScreen(
    currentRoute: String = Routes.STUDY_PLANNER,
    isDarkTheme: Boolean = false,
    planId: String? = null,
    showDailyTodoSetup: Boolean = false,
    openTab: String? = null,
    onNavigate: (String) -> Unit = {},
    onBack: () -> Unit = {},
    onToggleDarkTheme: () -> Unit = {},
    viewModel: StudyPlannerViewModel = hiltViewModel(),
) {
    com.safarparmar.app.ui.studyplanner.components.PlannerWarmClarityTheme(isDarkTheme) {
        StudyPlannerScreenContent(currentRoute, isDarkTheme, planId, showDailyTodoSetup, openTab, onNavigate, onBack, onToggleDarkTheme, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun StudyPlannerScreenContent(
    currentRoute: String = Routes.STUDY_PLANNER,
    isDarkTheme: Boolean = false,
    planId: String? = null,
    showDailyTodoSetup: Boolean = false,
    openTab: String? = null,
    onNavigate: (String) -> Unit = {},
    onBack: () -> Unit = {},
    onToggleDarkTheme: () -> Unit = {},
    viewModel: StudyPlannerViewModel = hiltViewModel(),
) {
    val premiumViewModel: com.safarparmar.app.ui.premium.PremiumViewModel = hiltViewModel()
    val premiumStatus by premiumViewModel.premiumStatus.collectAsStateWithLifecycle()
    val canUsePremiumPlannerFeatures = premiumStatus.hasAnyPaidAccess || premiumStatus.canUseStudyPlannerInsights
    val actionsForPlanId: PlannerActions = viewModel
    var dailyTodoSetupVisible by remember(planId, showDailyTodoSetup) {
        mutableStateOf(showDailyTodoSetup)
    }
    androidx.compose.runtime.LaunchedEffect(planId, showDailyTodoSetup, openTab) {
        planId?.let {
            actionsForPlanId.openPlan(it)
            when {
                openTab.equals("revision", ignoreCase = true) ->
                    actionsForPlanId.openRevisionTopics()
                openTab.equals("home", ignoreCase = true) ->
                    actionsForPlanId.setSection(PlannerSection.PLAN)
                showDailyTodoSetup -> actionsForPlanId.setSection(PlannerSection.PLAN)
                else -> actionsForPlanId.setSection(PlannerSection.YOUR_EXAMS)
            }
        } ?: run {
            if (openTab.equals("home", ignoreCase = true)) {
                actionsForPlanId.setSection(PlannerSection.PLAN)
            } else {
                actionsForPlanId.setSection(PlannerSection.YOUR_EXAMS)
            }
        }
    }
    val initialChromeState = remember(viewModel) {
        val state = viewModel.uiState.value
        StudyPlannerChromeState(
            selectedPlan = state.selectedPlan,
            section = state.section,
            loading = state.loading,
            mutating = state.mutating,
            error = state.error,
            message = state.message,
            messageOpensUnscheduled = state.messageOpensUnscheduled,
            rolloverUndoToken = state.rolloverUndoToken,
            deleteUndoToken = state.deleteUndoToken,
            finishDayUndoAvailable = state.finishDayUndo != null,
            pendingOpenUnscheduledTopics = state.pendingOpenUnscheduledTopics,
                    revisionParent = state.backDestination?.section ?: PlannerSection.PLAN,
        )
    }
    val chromeState by remember(viewModel) {
        viewModel.uiState
            .map { state ->
                StudyPlannerChromeState(
                    selectedPlan = state.selectedPlan,
                    section = state.section,
                    loading = state.loading,
                    mutating = state.mutating,
                    error = state.error,
                    message = state.message,
                    messageOpensUnscheduled = state.messageOpensUnscheduled,
                    rolloverUndoToken = state.rolloverUndoToken,
                    deleteUndoToken = state.deleteUndoToken,
                    finishDayUndoAvailable = state.finishDayUndo != null,
                    pendingOpenUnscheduledTopics = state.pendingOpenUnscheduledTopics,
                    revisionParent = state.backDestination?.section ?: PlannerSection.PLAN,
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialChromeState)
    val initialPlansState = remember(viewModel) {
        val state = viewModel.uiState.value
        StudyPlansListState(
            plans = state.plans,
            templates = state.templates,
            draftSyllabi = state.draftSyllabi,
            loading = state.loading,
        )
    }
    val plansState by remember(viewModel) {
        viewModel.uiState
            .map { state ->
                StudyPlansListState(
                    plans = state.plans,
                    templates = state.templates,
                    draftSyllabi = state.draftSyllabi,
                    loading = state.loading,
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialPlansState)
    val initialDetailState = remember(viewModel) {
        val state = viewModel.uiState.value
        StudyPlannerDetailState(
            calendar = state.calendar,
            analytics = state.analytics,
            isImporting = state.isImporting,
            importStatus = state.importStatus,
            importError = state.importError,
            importResultSummary = state.importResultSummary,
            rawSyllabusText = state.rawSyllabusText,
            isStructuringSyllabus = state.isStructuringSyllabus,
            structureError = state.structureError,
            structuredPreview = state.structuredPreview,
            isImportingStructuredSyllabus = state.isImportingStructuredSyllabus,
            structuredImportError = state.structuredImportError,
            structuredImportSuccessMessage = state.structuredImportSuccessMessage,
            hydrateWarning = state.hydrateWarning,
            onboardingCompletedSteps = state.onboardingCompletedSteps,
            plannerAchievements = state.plannerAchievements,
            preferredStudyStrategy = state.preferredStudyStrategy,
            pendingManualSubjectOrder = state.pendingManualSubjectOrder,
            activePlanTab = state.activePlanTab,
        )
    }
    val detailState by remember(viewModel) {
        viewModel.uiState
            .map { state ->
                StudyPlannerDetailState(
                    calendar = state.calendar,
                    analytics = state.analytics,
                    isImporting = state.isImporting,
                    importStatus = state.importStatus,
                    importError = state.importError,
                    importResultSummary = state.importResultSummary,
                    rawSyllabusText = state.rawSyllabusText,
                    isStructuringSyllabus = state.isStructuringSyllabus,
                    structureError = state.structureError,
                    structuredPreview = state.structuredPreview,
                    isImportingStructuredSyllabus = state.isImportingStructuredSyllabus,
                    structuredImportError = state.structuredImportError,
                    structuredImportSuccessMessage = state.structuredImportSuccessMessage,
                    hydrateWarning = state.hydrateWarning,
                    onboardingCompletedSteps = state.onboardingCompletedSteps,
                    plannerAchievements = state.plannerAchievements,
                    preferredStudyStrategy = state.preferredStudyStrategy,
                    pendingManualSubjectOrder = state.pendingManualSubjectOrder,
                    activePlanTab = state.activePlanTab,
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialDetailState)
    val actions: PlannerActions = viewModel
    val snackbar = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.common_undo)
    val viewLabel = stringResource(R.string.common_view)
    val coroutineScope = rememberCoroutineScope()
    var tourState by remember { mutableStateOf<ButterflyTourState?>(null) }

    val dailyTodoSetupPlan = chromeState.selectedPlan
    if (
        dailyTodoSetupVisible &&
        chromeState.section == PlannerSection.PLAN &&
        dailyTodoSetupPlan?.id == planId
    ) {
        dailyTodoSetupPlan?.let { setupPlan ->
            DailyTodoSetupSheet(
                plan = setupPlan,
                actions = actions,
                onDismiss = { dailyTodoSetupVisible = false },
            )
        }
    }

    LaunchedEffect(chromeState.error, chromeState.message, detailState.hydrateWarning, detailState.importError, detailState.importResultSummary, detailState.importStatus, detailState.structureError, detailState.structuredImportError, detailState.structuredImportSuccessMessage) {
        chromeState.error?.let { snackbar.showSnackbar(it); actions.clearTransient() }
        chromeState.message?.let {
            val hasUndo = chromeState.finishDayUndoAvailable ||
                chromeState.rolloverUndoToken != null || chromeState.deleteUndoToken != null
            val result = if (hasUndo) {
                // Undo stays long enough to use, but never covers the screen forever.
                // The close icon also lets the student remove it immediately.
                withTimeoutOrNull(5_000L) {
                    snackbar.showSnackbar(
                        message = it,
                        actionLabel = undoLabel,
                        withDismissAction = true,
                        duration = SnackbarDuration.Indefinite,
                    )
                } ?: SnackbarResult.Dismissed
            } else {
                snackbar.showSnackbar(
                    message = it,
                    actionLabel = if (chromeState.messageOpensUnscheduled) viewLabel else null,
                )
            }
            if (result == SnackbarResult.ActionPerformed) {
                when {
                    chromeState.finishDayUndoAvailable -> actions.undoFinishDay()
                    chromeState.deleteUndoToken != null -> actions.undoDelete()
                    chromeState.rolloverUndoToken != null -> actions.undoRollover()
                    chromeState.messageOpensUnscheduled -> actions.openUnscheduledTopics()
                }
            }
            actions.clearTransient()
        }
        detailState.hydrateWarning?.let { snackbar.showSnackbar(it); actions.clearTransient() }
        detailState.importStatus?.let { snackbar.showSnackbar(it) }
        detailState.importResultSummary?.let { snackbar.showSnackbar(it) }
        detailState.importError?.let { snackbar.showSnackbar(it) }
        detailState.structureError?.let { snackbar.showSnackbar(it) }
        detailState.structuredImportError?.let { snackbar.showSnackbar(it) }
        detailState.structuredImportSuccessMessage?.let { snackbar.showSnackbar(it) }
    }

    var preTourSection by remember { mutableStateOf<PlannerSection?>(null) }
    var preTourPlanId by remember { mutableStateOf<String?>(null) }
    var wasTourVisible by remember { mutableStateOf(false) }

    LaunchedEffect(tourState?.isVisible) {
        val state = tourState ?: return@LaunchedEffect
        if (state.isVisible) {
            wasTourVisible = true
            preTourSection = chromeState.section
            preTourPlanId = chromeState.selectedPlan?.id
        } else {
            if (wasTourVisible) {
                wasTourVisible = false
                // Restore previous state when tour ends
                val prevSec = preTourSection
                if (prevSec != null) {
                    actions.setSection(prevSec)
                    preTourSection = null
                }
                val prevPlanId = preTourPlanId
                if (prevPlanId != null && chromeState.selectedPlan?.id != prevPlanId) {
                    actions.openPlan(prevPlanId)
                    preTourPlanId = null
                } else if (prevPlanId == null && chromeState.selectedPlan != null) {
                    actions.navigateBack()
                    preTourPlanId = null
                }
            }
        }
    }

    LaunchedEffect(tourState?.currentStepIndex, tourState?.isVisible) {
        val state = tourState ?: return@LaunchedEffect
        if (state.isVisible) {
            when (state.currentStepIndex) {
                0, 1 -> {
                    // Steps 0 and 1 are on the MY TARGET EXAMS screen
                    if (chromeState.selectedPlan != null) {
                        actions.closePlan()
                    }
                    if (chromeState.section != PlannerSection.YOUR_EXAMS) {
                        actions.setSection(PlannerSection.YOUR_EXAMS)
                    }
                }
                2, 3, 4, 5 -> {
                    // PLAN tab (Dashboard, Quick Filters, Daily Todo, Mission)
                    if (chromeState.selectedPlan == null) {
                        val firstPlan = plansState.plans.firstOrNull()
                        if (firstPlan != null) {
                            actions.openPlan(firstPlan.id)
                        } else {
                            state.dismiss()
                            return@LaunchedEffect
                        }
                    }
                    if (chromeState.section != PlannerSection.PLAN) {
                        actions.setSection(PlannerSection.PLAN)
                    }
                }
                6 -> {
                    // SYLLABUS tab
                    if (chromeState.selectedPlan == null) {
                        val firstPlan = plansState.plans.firstOrNull()
                        if (firstPlan != null) {
                            actions.openPlan(firstPlan.id)
                        } else {
                            state.dismiss()
                            return@LaunchedEffect
                        }
                    }
                    if (chromeState.section != PlannerSection.SYLLABUS) {
                        actions.setSection(PlannerSection.SYLLABUS)
                    }
                }
                7, 8 -> {
                    // CALENDAR tab
                    if (chromeState.selectedPlan == null) {
                        val firstPlan = plansState.plans.firstOrNull()
                        if (firstPlan != null) {
                            actions.openPlan(firstPlan.id)
                        } else {
                            state.dismiss()
                            return@LaunchedEffect
                        }
                    }
                    if (chromeState.section != PlannerSection.CALENDAR) {
                        actions.setSection(PlannerSection.CALENDAR)
                    }
                }
                9 -> {
                    // INSIGHTS tab
                    if (chromeState.selectedPlan == null) {
                        val firstPlan = plansState.plans.firstOrNull()
                        if (firstPlan != null) {
                            actions.openPlan(firstPlan.id)
                        } else {
                            state.dismiss()
                            return@LaunchedEffect
                        }
                    }
                    if (chromeState.section != PlannerSection.INSIGHTS) {
                        actions.setSection(PlannerSection.INSIGHTS)
                    }
                }
            }
        }
    }

    // The exam list is this feature's root. Exit it to the actual caller instead
    // of inserting the planner's Home tab into the Back path.
    BackHandler {
        if (!actions.navigateBack()) onBack()
    }

    com.safarparmar.app.ui.tutorial.ScreenPracticeEntry(com.safarparmar.app.ui.tutorial.TitliFeature.EXAM_PLANNER,
        isDarkTheme, eligible = !chromeState.loading && !chromeState.mutating && !dailyTodoSetupVisible)

    val adaptive = com.safarparmar.app.ui.adaptive.rememberSafarAdaptiveState()
    val useTopNavigation = adaptive.usePlannerTopNavigation
    val selectedNavigationSection = (if (chromeState.section == PlannerSection.REVISION) chromeState.revisionParent else chromeState.section).takeIf { chromeState.selectedPlan != null }
        ?: if (plansState.plans.isEmpty()) PlannerSection.PLAN else PlannerSection.YOUR_EXAMS
    val onPlannerSectionSelect: (PlannerSection) -> Unit = { section ->
        if (chromeState.section == PlannerSection.REVISION) actions.navigateBack()
        when {
            section == PlannerSection.YOUR_EXAMS || chromeState.selectedPlan != null ->
                actions.setSection(section)
            else -> coroutineScope.launch {
                snackbar.showSnackbar("Please select an exam plan first.")
            }
        }
    }

    val selectedPlanForDrawer = chromeState.selectedPlan
    val drawerTitle = when {
        selectedPlanForDrawer != null &&
            (chromeState.section == PlannerSection.SYLLABUS ||
                chromeState.section == PlannerSection.INSIGHTS) ->
            selectedPlanForDrawer.title.takeIf { it.isNotBlank() }
                ?: chromeState.section.label
        selectedPlanForDrawer != null &&
            chromeState.section != PlannerSection.YOUR_EXAMS ->
            chromeState.section.label
        chromeState.section == PlannerSection.YOUR_EXAMS -> PlannerSection.YOUR_EXAMS.label
        else -> "Exam Planner"
    }
    val drawerSubtitle: String? = if (selectedPlanForDrawer != null && chromeState.section == PlannerSection.SYLLABUS) {
        PlannerSection.SYLLABUS.label
    } else {
        null
    }
    CompositionLocalProvider(
        com.safarparmar.app.ui.studyplanner.components.LocalPlannerIsDarkTheme provides isDarkTheme
    ) {
        SafarDrawerScaffold(
            title = drawerTitle,
            subtitle = drawerSubtitle,
            currentRoute = currentRoute,
            isDarkTheme = isDarkTheme,
            onNavigate = onNavigate,
            onToggleDarkTheme = onToggleDarkTheme,
            showTopBarTitle = useTopNavigation || chromeState.section != PlannerSection.SYLLABUS,
            topBarTitleContent = if (useTopNavigation && canUsePremiumPlannerFeatures) {
                { PlannerTopNavigation(selectedNavigationSection, onPlannerSectionSelect) }
            } else null,
        ) { padding ->
            Scaffold(
                modifier = Modifier.padding(top = padding.calculateTopPadding()),
                containerColor = SafarSemanticColors.plannerBackground(),
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    androidx.compose.foundation.layout.WindowInsetsSides.Horizontal +
                        if (useTopNavigation) androidx.compose.foundation.layout.WindowInsetsSides.Bottom
                        else androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                ),
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (canUsePremiumPlannerFeatures && !useTopNavigation) {
                        PlannerBottomBar(selectedNavigationSection, onPlannerSectionSelect)
                    }
                },
            ) { innerPadding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    val motion = LocalMotionPolicy.current
                    val examsListState = androidx.compose.foundation.lazy.rememberLazyListState()
                    val previewScrollState = rememberScrollState()
                    var previewId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
                    var sharedExamId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
                    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = StudyPlannerHomeTarget(
                                section = chromeState.section,
                                selectedPlanId = chromeState.selectedPlan?.id
                                    .takeUnless { chromeState.section == PlannerSection.YOUR_EXAMS },
                            ),
                            transitionSpec = {
                                if (motion.animationsEnabled) {
                                    fadeIn(tween(motion.navigationMillis)) togetherWith fadeOut(tween(motion.navigationMillis))
                                } else {
                                    EnterTransition.None togetherWith ExitTransition.None
                                }
                            },
                            label = "StudyPlannerHome",
                            modifier = Modifier.fillMaxSize(),
                        ) { target ->
                            val targetPlan = remember(target.selectedPlanId, chromeState.selectedPlan, plansState.plans) {
                                when (target.selectedPlanId) {
                                    null -> null
                                    chromeState.selectedPlan?.id -> chromeState.selectedPlan
                                    else -> plansState.plans.firstOrNull { it.id == target.selectedPlanId }
                                }
                            }
                            PlannerHome(
                                chromeState = chromeState.copy(
                                    section = target.section,
                                    selectedPlan = targetPlan,
                                ),
                                plansState = plansState,
                                detailState = detailState,
                                actions = actions,
                                onNavigate = onNavigate,
                                canUsePremiumInsights = canUsePremiumPlannerFeatures,
                                isDarkTheme = isDarkTheme,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@AnimatedContent,
                                examsListState = examsListState,
                                previewScrollState = previewScrollState,
                                previewId = previewId,
                                onPreviewSelect = { previewId = it },
                                sharedExamId = sharedExamId,
                                onOpenPlan = { examId ->
                                    sharedExamId = examId
                                    viewModel.openPlanFromExams(examId)
                                },
                                onAdvanceTour = {
                                    if (tourState?.currentStepIndex == 2) tourState?.next()
                                },
                                isTourActive = tourState?.isVisible == true,
                                viewModel = viewModel,
                            )
                        }
                    }
                    val hasCachedContent = plansState.plans.isNotEmpty() || chromeState.selectedPlan != null
                    SafarInlineRefreshIndicator(
                        isRefreshing = chromeState.loading && hasCachedContent,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    if (!canUsePremiumPlannerFeatures) {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.padding(16.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    PlannerPosterEntry(onClick = { onNavigate(Routes.TOPPERS_BATCH) })
                                    PlannerGk5Entry(onClick = { onNavigate(Routes.GK5_BATCH) })
                                }
                            }
                            StudyPlannerPremiumLockOverlay(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                onUpgrade = { onNavigate(Routes.PREMIUM) },
                            )
                        }
                    }

                    TourManager(
                        dataStore = viewModel.dataStore,
                        steps = studyPlannerTourSteps(),
                        section = "study_planner",
                        askOnFirstVisit = false,
                        onTourStateReady = { tourState = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyPlannerPremiumLockOverlay(
    modifier: Modifier = Modifier,
    onUpgrade: () -> Unit,
) {
    val bgCream = com.safarparmar.app.ui.studyplanner.components.PlannerFlatColors.BgCream
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .background(bgCream.copy(alpha = 0.9f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = 32.dp)
                .padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                scheme.primary.copy(alpha = 0.28f),
                                scheme.primary.copy(alpha = 0.08f),
                                Color.Transparent,
                            )
                        ),
                        CircleShape,
                    )
                    .border(
                        1.5.dp,
                        Brush.linearGradient(
                            listOf(
                                scheme.primary.copy(alpha = 0.6f),
                                scheme.secondary.copy(alpha = 0.3f),
                            )
                        ),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = stringResource(R.string.planner_premium_feature),
                    tint = scheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = stringResource(R.string.planner_premium_feature),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onBackground,
            )
            Text(
                text = stringResource(R.string.planner_premium_body),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = scheme.onSurfaceVariant,
                lineHeight = 20.sp,
            )
            GlassButton(
                onClick = onUpgrade,
                accentColor = scheme.primary,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(0.75f),
            ) {
                Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = androidx.compose.material3.LocalContentColor.current)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.planner_upgrade_premium), fontWeight = FontWeight.Bold, color = androidx.compose.material3.LocalContentColor.current)
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun StudyPlansScreen(
    state: StudyPlansListState,
    importState: StudyPlannerDetailState,
    actions: PlannerActions,
    canUsePremiumPlannerFeatures: Boolean,
    onUpgrade: () -> Unit,
    onNavigate: (String) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    examsListState: LazyListState,
    previewScrollState: androidx.compose.foundation.ScrollState,
    previewId: String?,
    onPreviewSelect: (String) -> Unit,
    sharedExamId: String?,
    onOpenPlan: (String) -> Unit,
    onAdvanceTour: () -> Unit = {},
    activePlanAnchorId: String? = null,
) {
    var pendingDelete by remember { mutableStateOf<StudyPlan?>(null) }
    var pendingRename by remember { mutableStateOf<StudyPlan?>(null) }
    var showDraftsInfo by remember { mutableStateOf(false) }
    val isDark = !MaterialTheme.colorScheme.background.isLightBackground()

    pendingDelete?.let { plan ->
        ConfirmActionDialog(
            title = stringResource(R.string.planner_delete_plan_question),
            body = stringResource(R.string.planner_delete_plan_named, plan.title),
            onDismiss = { pendingDelete = null },
            onConfirm = { actions.deletePlan(plan.id); pendingDelete = null },
        )
    }

    pendingRename?.let { plan ->
        RenameExamDialog(
            currentTitle = plan.title.ifBlank { plan.examType ?: "Study plan" },
            onDismiss = { pendingRename = null },
            onRename = { title ->
                actions.renamePlan(plan.id, title)
                pendingRename = null
            },
        )
    }

    if (showDraftsInfo) {
        DraftsInfoDialog(
            onDismiss = { showDraftsInfo = false },
            isLight = !isDark
        )
    }

    val adaptive = com.safarparmar.app.ui.adaptive.rememberSafarAdaptiveState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (adaptive.plannerPanesFit(maxWidth, maxHeight)) {
            TabletPlannerOverview(
                previewId = previewId, onPreviewSelect = onPreviewSelect,
                listState = examsListState, previewScrollState = previewScrollState,
                plans = state.plans,
                draftCount = state.draftSyllabi.size,
                loading = state.loading,
                activePlanId = activePlanAnchorId,
                onRefresh = actions::refreshPlans,
                onNewPlan = { onAdvanceTour(); onNavigate(Routes.CREATE_PLAN) },
                onNewRevisionPlan = { onAdvanceTour(); onNavigate(Routes.CREATE_REVISION_PLAN) },
                onDrafts = { onAdvanceTour(); onNavigate("${Routes.CREATE_PLAN}?startAtSaved=true") },
                onTopperBatch = { onNavigate(Routes.TOPPERS_BATCH) },
                onGkBatch = { onNavigate(Routes.GK5_BATCH) },
                onOpenPlan = { plan -> onOpenPlan(plan.id) },
                previewModifier = { planId ->
                    if (planId == sharedExamId) plannerExamBounds(planId, sharedTransitionScope, animatedVisibilityScope)
                    else Modifier
                },
                onRename = { pendingRename = it },
                onDelete = { pendingDelete = it },
            )
        } else {
            // Exams and compact study tools in the approved Warm Clarity layout.
            Box(modifier = Modifier.fillMaxSize()) {
                SafarPullRefreshBox(
                    isRefreshing = state.loading && state.plans.isNotEmpty(),
                    onRefresh = { actions.refreshPlans() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = examsListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "new_plan") {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(R.string.planner_warm_my_exams), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                                Button(onClick = { onAdvanceTour(); onNavigate(Routes.CREATE_PLAN) }, shape = RoundedCornerShape(18.dp)) {
                                    Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.planner_warm_new_plan))
                                }
                            }
                        }

                        item(key = "new_revision_plan") {
                            PlannerEntryAction(
                                title = stringResource(R.string.revision_plan_create),
                                subtitle = stringResource(R.string.revision_plan_entry_summary),
                                icon = Icons.Default.CalendarMonth,
                                onClick = { onAdvanceTour(); onNavigate(Routes.CREATE_REVISION_PLAN) },
                            )
                        }

                        // ── Loading skeletons ────────────────────────────────────
                        if (state.loading && state.plans.isEmpty()) {
                            items(3) {
                                PlanCardSkeleton(modifier = Modifier.padding(vertical = 4.dp))
                            }
                        }

                        // ── Empty state ──────────────────────────────────────────
                        if (state.plans.isEmpty() && !state.loading) {
                            item {
                                PlannerEmptyState(
                                    title = stringResource(R.string.planner_no_target_exam),
                                    body = stringResource(R.string.planner_empty_plan_body),
                                    action = "Plan Your Exams",
                                    isLight = !isDark,
                                    onAction = {
                                        onAdvanceTour()
                                        onNavigate(Routes.CREATE_PLAN)
                                    },
                                )
                            }
                        }

                        // ── Section Header ───────────────────────────────────────
                        if (state.plans.isNotEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.planner_active_exams_count, state.plans.size),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PlannerFlatColors.TextMuted,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                )
                            }
                        }

                        // ── Plan cards ───────────────────────────────────────────
                        if (state.plans.isNotEmpty()) {
                            items(state.plans.sortedByDescending { it.id == activePlanAnchorId }, key = { it.id }) { plan ->
                                val planNumber = state.plans
                                    .sortedWith(compareBy<StudyPlan>({ it.createdAt.orEmpty() }, { it.id }))
                                    .indexOfFirst { it.id == plan.id }
                                    .let { if (it >= 0) it + 1 else 1 }
                                PlannerTargetExamRow(
                                    plan = plan,
                                    planNumber = planNumber,
                                    isActive = plan.id == activePlanAnchorId,
                                    isLight = !isDark,
                                    modifier = if (plan.id == sharedExamId) {
                                        plannerExamBounds(plan.id, sharedTransitionScope, animatedVisibilityScope)
                                    } else Modifier,
                                    onOpen = { onOpenPlan(plan.id) },
                                    onRename = { pendingRename = plan },
                                    onDelete = { pendingDelete = plan },
                                )
                            }
                        }

                        item { Spacer(Modifier.height(12.dp)) }
                        if (state.draftSyllabi.isNotEmpty()) {
                            item(key = "drafts") {
                                PlannerEntryAction(
                                    title = stringResource(R.string.planner_drafts_count, state.draftSyllabi.size),
                                    subtitle = stringResource(R.string.planner_resume_building),
                                    icon = Icons.AutoMirrored.Outlined.Article,
                                    onClick = { onAdvanceTour(); onNavigate("${Routes.CREATE_PLAN}?startAtSaved=true") },
                                )
                            }
                        }

                        item(key = "study_tools") {
                            Text(stringResource(R.string.planner_warm_study_tools), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                            PlannerPosterEntry(onClick = { onNavigate(Routes.TOPPERS_BATCH) })
                        }
                        item(key = "gk5_batch") {
                            PlannerGk5Entry(onClick = { onNavigate(Routes.GK5_BATCH) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlannerQuickActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    borderColor: Color,
    isLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onInfoClick: (() -> Unit)? = null,
) {
    val bg = if (LocalPlannerWarmClarity.current) PlannerFlatColors.CardWhite else if (isLight) Color.White else Color(0xFF181B20)
    val textPrimary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextDark else if (isLight) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val textSecondary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextMuted else if (isLight) Color(0xFF64748B) else Color(0xFF94A3B8)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(iconBg, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (onInfoClick != null) {
                    IconButton(
                        onClick = onInfoClick,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.planner_what_are_drafts),
                            tint = textSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DraftsInfoDialog(
    onDismiss: () -> Unit,
    isLight: Boolean = false,
) {
    val bg = if (LocalPlannerWarmClarity.current) PlannerFlatColors.CardWhite else if (isLight) Color.White else Color(0xFF181B20)
    val border = if (LocalPlannerWarmClarity.current) PlannerFlatColors.BorderSoft else if (isLight) Color(0xFFE2E8F0) else Color(0xFF272C35)
    val textPrimary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextDark else if (isLight) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val textSecondary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextMuted else if (isLight) Color(0xFF64748B) else Color(0xFF94A3B8)
    val accent = if (LocalPlannerWarmClarity.current) PlannerFlatColors.PrimaryAccent else if (isLight) Color(0xFF064E3B) else Color(0xFF34D399)

    com.safarparmar.app.ui.components.popups.SafarDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = bg,
            border = androidx.compose.foundation.BorderStroke(1.dp, border),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFFF59E0B).copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Article,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.planner_what_are_drafts),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                }

                Text(
                    text = stringResource(R.string.planner_drafts_explainer),
                    fontSize = 14.sp,
                    color = textSecondary,
                    lineHeight = 20.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = if (LocalPlannerWarmClarity.current) MaterialTheme.colorScheme.onPrimary else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(stringResource(R.string.common_got_it), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannerEmptyState(
    title: String,
    body: String,
    action: String,
    isLight: Boolean = false,
    onAction: () -> Unit,
) {
    val bg = if (LocalPlannerWarmClarity.current) PlannerFlatColors.CardWhite else if (isLight) Color.White else Color(0xFF181B20)
    val border = if (LocalPlannerWarmClarity.current) PlannerFlatColors.BorderSoft else if (isLight) Color(0xFFE2E8F0) else Color(0xFF272C35)
    val textPrimary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextDark else if (isLight) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val textSecondary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextMuted else if (isLight) Color(0xFF64748B) else Color(0xFF94A3B8)
    val accent = if (LocalPlannerWarmClarity.current) PlannerFlatColors.PrimaryAccent else if (isLight) Color(0xFF064E3B) else Color(0xFF34D399)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = textPrimary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    text = body,
                    fontSize = 13.sp,
                    color = textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (LocalPlannerWarmClarity.current) MaterialTheme.colorScheme.onPrimary else Color.White
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(action, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

internal fun planCreatedDate(value: String?): String? {
    if (value.isNullOrBlank()) return null
    val date = runCatching {
        Instant.parse(value).atZone(ZoneId.systemDefault()).toLocalDate()
    }.getOrElse {
        runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
    } ?: return null
    return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
}

@Composable
internal fun PlannerTargetExamRow(
    plan: StudyPlan,
    planNumber: Int,
    isActive: Boolean = false,
    isLight: Boolean = false,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember(plan) { plan.rollup() }
    val days = daysUntil(plan.examDate)
    var expanded by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Card(modifier = modifier, shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(
        containerColor = if (isActive) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = scheme.primaryContainer) {
                    Icon(Icons.Default.School, null, Modifier.padding(12.dp).size(24.dp), tint = scheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(plan.title.ifBlank { plan.examType.orEmpty() }, style = MaterialTheme.typography.titleLarge, maxLines = 2)
                    plan.examType?.takeIf { it.isNotBlank() && it != plan.title }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
                }
                Box {
                    IconButton(onClick = { expanded = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.planner_topic_options)) }
                    PlannerOverflowMenu(expanded, { expanded = false }) {
                        PlannerOverflowMenuItem(stringResource(R.string.common_rename), icon = Icons.Default.Edit) { expanded = false; onRename() }
                        PlannerOverflowMenuItem(stringResource(R.string.common_delete), icon = Icons.Default.Delete, destructive = true) { expanded = false; onDelete() }
                    }
                }
            }
            Text(listOfNotNull(plan.examDate?.let(::readableDate), days?.let {
                when {
                    it < 0 -> stringResource(R.string.planner_warm_exam_passed)
                    it == 0L -> stringResource(R.string.planner_warm_exam_today)
                    else -> stringResource(R.string.planner_warm_days_left, it.toInt())
                }
            }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LinearProgressIndicator(progress = { progress.overallProgressPercent / 100f }, modifier = Modifier.weight(1f).height(7.dp).clip(CircleShape), color = scheme.secondary, trackColor = scheme.outlineVariant)
                Text("${progress.overallProgressPercent}%", fontWeight = FontWeight.Bold)
            }
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(18.dp)) {
                Text(stringResource(if (isActive) R.string.planner_warm_continue else R.string.common_open)); Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RenameExamDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
) {
    var title by remember(currentTitle) { mutableStateOf(currentTitle) }
    val cleanTitle = title.trim()
    PlannerDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.planner_rename_exam),
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.planner_exam_name)) },
                supportingText = {
                    if (cleanTitle.isEmpty()) Text(stringResource(R.string.planner_enter_exam_name))
                },
                isError = cleanTitle.isEmpty(),
            )
        },
        dismissButton = {
            PlannerDialogTextAction(stringResource(R.string.common_cancel), onClick = onDismiss)
        },
        confirmButton = {
            PlannerDialogAction(
                text = stringResource(R.string.common_rename),
                enabled = cleanTitle.isNotEmpty() && cleanTitle != currentTitle,
                onClick = { onRename(cleanTitle) },
            )
        },
    )
}

@Composable
internal fun PremiumPlannerGateCard(
    title: String,
    body: String,
    action: String,
    onUpgrade: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(10.dp).size(20.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f))
            }
            TextButton(onClick = onUpgrade) {
                Text(action, fontWeight = FontWeight.Bold)
            }
        }
    }
}









@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PlannerHome(
    chromeState: StudyPlannerChromeState,
    plansState: StudyPlansListState,
    detailState: StudyPlannerDetailState,
    actions: PlannerActions,
    onNavigate: (String) -> Unit,
    canUsePremiumInsights: Boolean,
    isDarkTheme: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    examsListState: LazyListState,
    previewScrollState: androidx.compose.foundation.ScrollState,
    previewId: String?,
    onPreviewSelect: (String) -> Unit,
    sharedExamId: String?,
    onOpenPlan: (String) -> Unit,
    onAdvanceTour: () -> Unit = {},
    isTourActive: Boolean = false,
    viewModel: StudyPlannerViewModel,
) {
    val plan = chromeState.selectedPlan
    val persistedActivePlanId by viewModel.plannerActivePlanId.collectAsStateWithLifecycle()
    val activePlanAnchorId = plan?.id ?: persistedActivePlanId
    val activePlanState = remember(chromeState, plansState, detailState) {
        StudyPlannerUiState(
            plans = plansState.plans,
            templates = plansState.templates,
            draftSyllabi = plansState.draftSyllabi,
            selectedPlan = chromeState.selectedPlan,
            calendar = detailState.calendar,
            analytics = detailState.analytics,
            section = chromeState.section,
            loading = chromeState.loading,
            mutating = chromeState.mutating,
            error = chromeState.error,
            message = chromeState.message,
            isImporting = detailState.isImporting,
            importStatus = detailState.importStatus,
            importError = detailState.importError,
            importResultSummary = detailState.importResultSummary,
            rawSyllabusText = detailState.rawSyllabusText,
            isStructuringSyllabus = detailState.isStructuringSyllabus,
            structureError = detailState.structureError,
            structuredPreview = detailState.structuredPreview,
            isImportingStructuredSyllabus = detailState.isImportingStructuredSyllabus,
            structuredImportError = detailState.structuredImportError,
            structuredImportSuccessMessage = detailState.structuredImportSuccessMessage,
            onboardingCompletedSteps = detailState.onboardingCompletedSteps,
            plannerAchievements = detailState.plannerAchievements,
        )
    }

    Column(Modifier.fillMaxSize()) {
        // Today and Syllabus draw their own exam chip next to "Plan settings".
        if (plan != null && chromeState.section != PlannerSection.YOUR_EXAMS && chromeState.section != PlannerSection.PLAN &&
            chromeState.section != PlannerSection.SYLLABUS) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                FilledTonalButton(onClick = { actions.setSection(PlannerSection.YOUR_EXAMS) }, shape = RoundedCornerShape(16.dp)) {
                    Text(plan.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.ExpandMore, null, Modifier.size(18.dp))
                }
            }
        }
        Box(Modifier.weight(1f)) {
            if (plan == null) {
                if (
                    chromeState.section == PlannerSection.YOUR_EXAMS ||
                    plansState.loading ||
                    plansState.plans.isNotEmpty()
                ) {
                    // The Plan tab always owns the full "My Target Exams" screen,
                    // including its empty state and Create Your New Plan action.
                    StudyPlansScreen(
                        state = plansState,
                        importState = detailState,
                        actions = actions,
                        canUsePremiumPlannerFeatures = canUsePremiumInsights,
                        onUpgrade = { onNavigate(Routes.PREMIUM) },
                        onNavigate = onNavigate,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        examsListState = examsListState,
                        previewScrollState = previewScrollState,
                        previewId = previewId,
                        onPreviewSelect = onPreviewSelect,
                        sharedExamId = sharedExamId,
                        onOpenPlan = onOpenPlan,
                        onAdvanceTour = onAdvanceTour,
                        activePlanAnchorId = activePlanAnchorId,
                    )
                } else {
                    // Keep first-time users in the planner flow: the Plan tab exposes
                    // the same target-exam setup screen shown in the product design.
                    PlannerHomeEmptyState(
                        onCreatePlan = { actions.setSection(PlannerSection.YOUR_EXAMS) },
                        onCreateRevisionPlan = { onNavigate(Routes.CREATE_REVISION_PLAN) },
                    )
                }
            } else {
                when (chromeState.section) {
                    PlannerSection.YOUR_EXAMS -> StudyPlansScreen(
                        state = plansState,
                        importState = detailState,
                        actions = actions,
                        canUsePremiumPlannerFeatures = canUsePremiumInsights,
                        onUpgrade = { onNavigate(Routes.PREMIUM) },
                        onNavigate = onNavigate,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        examsListState = examsListState,
                        previewScrollState = previewScrollState,
                        previewId = previewId,
                        onPreviewSelect = onPreviewSelect,
                        sharedExamId = sharedExamId,
                        onOpenPlan = onOpenPlan,
                        onAdvanceTour = onAdvanceTour,
                        activePlanAnchorId = activePlanAnchorId,
                    )
                    PlannerSection.PLAN -> {
                    PlanTabScreen(
                        plan = plan,
                        actions = actions,
                        activeTab = detailState.activePlanTab,
                        onSelectExam = { actions.setSection(PlannerSection.YOUR_EXAMS) },
                        onNavigate = { route ->
                            if (route.startsWith("syllabus/subjects/")) {
                                actions.setSection(PlannerSection.SYLLABUS)
                            } else {
                                onNavigate(route)
                            }
                        },
                        onboardingCompletedSteps = detailState.onboardingCompletedSteps,
                        preferredStudyStrategy = detailState.preferredStudyStrategy,
                        pendingManualSubjectOrder = detailState.pendingManualSubjectOrder,
                        pendingOpenUnscheduledTopics = chromeState.pendingOpenUnscheduledTopics,
                        mutating = chromeState.mutating,
                        sharedTransitionScope = sharedTransitionScope.takeIf { plan.id == sharedExamId },
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                    }
                    PlannerSection.SYLLABUS -> {
                        SyllabusSubjectsScreen(
                            viewModel = viewModel,
                            planId = plan.id,
                            isDarkTheme = isDarkTheme,
                            onNavigate = onNavigate,
                            onBack = { actions.setSection(PlannerSection.PLAN) },
                            onPlannerSectionSelect = { section ->
                                actions.setSection(section)
                            },
                            showBottomBar = false,
                        )
                    }
                    PlannerSection.CALENDAR -> CalendarTab(plan, activePlanState, actions)
                    PlannerSection.INSIGHTS -> {
                    InsightsTab(
                        plan = plan,
                        state = activePlanState,
                        actions = actions,
                        isPremium = canUsePremiumInsights,
                        onUpgrade = { onNavigate(Routes.PREMIUM) },
                    )
                    }
                    PlannerSection.REVISION -> com.safarparmar.app.ui.studyplanner.plan.RevisionScreen(
                        plan = plan,
                        actions = actions,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlannerHomeEmptyState(onCreatePlan: () -> Unit, onCreateRevisionPlan: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp).size(32.dp),
                )
            }
            Text(
                text = stringResource(R.string.planner_create_exam_plan),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.planner_create_exam_plan_body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onCreatePlan) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.planner_create_exam_plan))
            }
            OutlinedButton(onClick = onCreateRevisionPlan) {
                Text(stringResource(R.string.revision_plan_create))
            }
        }
    }
}




@Composable
internal fun PlannerBottomBar(selected: PlannerSection, onSelect: (PlannerSection) -> Unit) {
    val sections = listOf(PlannerSection.YOUR_EXAMS, PlannerSection.PLAN, PlannerSection.SYLLABUS, PlannerSection.CALENDAR, PlannerSection.INSIGHTS)
    val icons = listOf(Icons.Default.School, Icons.Default.Today, Icons.AutoMirrored.Filled.FactCheck, Icons.Default.CalendarMonth, Icons.Default.Insights)
    val labels = listOf(R.string.planner_warm_exams, R.string.planner_warm_today, R.string.planner_warm_syllabus, R.string.planner_warm_calendar, R.string.planner_warm_progress)
    val parent = if (selected == PlannerSection.REVISION) PlannerSection.PLAN else selected
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        sections.forEachIndexed { index, section ->
            NavigationBarItem(selected = parent == section, onClick = { onSelect(section) },
                icon = { Icon(icons[index], null, Modifier.size(22.dp)) },
                label = { Text(stringResource(labels[index]), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)))
        }
    }
}

@Composable
internal fun PlannerExportButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = ButtonDefaults.outlinedShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(
            Icons.Default.FileDownload,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.common_export), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable private fun PlannerHeader(plan: StudyPlan, onExport: (() -> Unit)? = null) {
    val days = daysUntil(plan.examDate)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                plan.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            if (onExport != null) {
                PlannerExportButton(onClick = onExport)
            }
        }
        Text(
            plannerExamSubtitle(plan.examDate),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable private fun ProgressCard(percent: Int, main: String, sub: String) {
    PlannerSurface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "$percent%",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.common_complete_lower), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape))
            Text(main, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable private fun SetupGuideCard(plan: StudyPlan, actions: PlannerActions) {
    val hasDate = !plan.examDate.isNullOrBlank()
    val hasTopics = plan.flattenTopics().isNotEmpty()
    PlannerSurface {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.planner_setup_guide), fontWeight = FontWeight.Bold)
            GuideStep("Set exam date", hasDate) { actions.setSection(PlannerSection.PLAN) }
            GuideStep("Add topics", hasTopics) { actions.setSection(PlannerSection.SYLLABUS) }
            GuideStep("Tap Build Planner", plan.flattenTopics().any { !it.topic.plannedDate.isNullOrBlank() }) { actions.setSection(PlannerSection.SYLLABUS) }
            GuideStep("Review calendar", false) { actions.setSection(PlannerSection.CALENDAR) }
        }
    }
}

@Composable private fun GuideStep(label: String, done: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (done) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (done) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(if (done) "Done" else "Next", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun PlannerActionButton(text: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 52.dp), shape = ButtonDefaults.shape) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun SectionTitle(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).widthIn(min = 0.dp),
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).widthIn(min = 0.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable private fun MetricCard(label: String, value: String, modifier: Modifier) {
    PlannerSurface(modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    PlannerSurface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun OffDayPicker(selected: Set<Int>, onToggle: (Int) -> Unit) {
    val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.planner_my_rest_days), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEachIndexed { index, label ->
                FilterChip(selected = index in selected, onClick = { onToggle(index) }, label = { Text(label) })
            }
        }
    }
}

@Composable internal fun PlannerSurface(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) { content() }
}

@Composable private fun PlannerRow(title: String, subtitle: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)).clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Default.Check, contentDescription = null)
    }
}

@Composable internal fun EmptyPlannerCard(title: String, body: String, action: String, onAction: () -> Unit) {
    PlannerSurface {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text(title, fontWeight = FontWeight.Bold)
            Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Button(onClick = onAction, shape = ButtonDefaults.shape) { Text(action) }
        }
    }
}

@Composable internal fun ConfirmActionDialog(title: String, body: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    PlannerDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            PlannerDialogText(body)
        },
        dismissButton = {
            PlannerDialogTextAction(stringResource(R.string.common_cancel), onClick = onDismiss)
        },
        confirmButton = {
            // Destructive confirm keeps the error colour, rendered as glass.
            PlannerDialogAction(
                text = stringResource(R.string.common_confirm),
                accentColor = MaterialTheme.colorScheme.error,
                onClick = onConfirm,
            )
        },
    )
}











@Composable
private fun ManualExampleLine(
    text: String,
    textColor: Color,
    separatorColor: Color,
) {
    val parts = text.split(" > ")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.forEachIndexed { index, part ->
            Text(
                part,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
            )
            if (index < parts.size - 1) {
                Text(
                    ">",
                    style = MaterialTheme.typography.bodyMedium,
                    color = separatorColor,
                )
            }
        }
    }
}





@Composable
private fun ManualGuideRule(
    label: String,
    description: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                label,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            description,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}





private fun StructuredSyllabusPreview.withRecomputedStats(): StructuredSyllabusPreview {
    val chapters = subjects.sumOf { it.chapters.size }
    val topics = subjects.sumOf { subject -> subject.chapters.sumOf { it.topics.size } }
    return copy(stats = SyllabusStats(subjects.size, chapters, topics))
}

private fun StructuredSyllabusPreview.renameSubject(subjectIndex: Int, name: String) = copy(subjects = subjects.mapIndexed { index, subject -> if (index == subjectIndex) subject.copy(name = name) else subject }).withRecomputedStats()

private fun StructuredSyllabusPreview.renameChapter(subjectIndex: Int, chapterIndex: Int, name: String) = copy(subjects = subjects.mapIndexed { sIndex, subject -> if (sIndex != subjectIndex) subject else subject.copy(chapters = subject.chapters.mapIndexed { cIndex, chapter -> if (cIndex == chapterIndex) chapter.copy(name = name) else chapter }) }).withRecomputedStats()

private fun StructuredSyllabusPreview.renameTopic(subjectIndex: Int, chapterIndex: Int, topicIndex: Int, name: String) = copy(subjects = subjects.mapIndexed { sIndex, subject -> if (sIndex != subjectIndex) subject else subject.copy(chapters = subject.chapters.mapIndexed { cIndex, chapter -> if (cIndex != chapterIndex) chapter else chapter.copy(topics = chapter.topics.mapIndexed { tIndex, topic -> if (tIndex == topicIndex) name else topic }) }) }).withRecomputedStats()

private fun StructuredSyllabusPreview.deleteSubject(subjectIndex: Int) = copy(subjects = subjects.filterIndexed { index, _ -> index != subjectIndex }).withRecomputedStats()

private fun StructuredSyllabusPreview.deleteChapter(subjectIndex: Int, chapterIndex: Int) = copy(subjects = subjects.mapIndexed { sIndex, subject -> if (sIndex != subjectIndex) subject else subject.copy(chapters = subject.chapters.filterIndexed { cIndex, _ -> cIndex != chapterIndex }) }.filter { it.chapters.isNotEmpty() }).withRecomputedStats()

private fun StructuredSyllabusPreview.deleteTopic(subjectIndex: Int, chapterIndex: Int, topicIndex: Int) = copy(subjects = subjects.mapIndexed { sIndex, subject -> if (sIndex != subjectIndex) subject else subject.copy(chapters = subject.chapters.mapIndexed { cIndex, chapter -> if (cIndex != chapterIndex) chapter else chapter.copy(topics = chapter.topics.filterIndexed { tIndex, _ -> tIndex != topicIndex }) }.filter { it.topics.isNotEmpty() }) }.filter { it.chapters.isNotEmpty() }).withRecomputedStats()

private fun StructuredSyllabusPreview.addTopic(subjectIndex: Int, chapterIndex: Int, name: String): StructuredSyllabusPreview {
    val clean = name.trim()
    if (clean.isBlank()) return this
    return copy(subjects = subjects.mapIndexed { sIndex, subject -> if (sIndex != subjectIndex) subject else subject.copy(chapters = subject.chapters.mapIndexed { cIndex, chapter -> if (cIndex != chapterIndex) chapter else chapter.copy(topics = chapter.topics + clean) }) }).withRecomputedStats()
}

@Composable
fun PlannerContinueBuildingCard(
    drafts: List<com.safarparmar.app.data.remote.api.SavedSyllabus>,
    isLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (LocalPlannerWarmClarity.current) PlannerFlatColors.CardWhite else if (isLight) Color.White else Color(0xFF181B20)
    val border = if (LocalPlannerWarmClarity.current) PlannerFlatColors.BorderSoft else if (isLight) Color(0xFFE2E8F0) else Color(0xFF272C35)
    val textPrimary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextDark else if (isLight) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val textSecondary = if (LocalPlannerWarmClarity.current) PlannerFlatColors.TextMuted else if (isLight) Color(0xFF64748B) else Color(0xFF94A3B8)

    // Most recent draft
    val mostRecent = drafts.maxByOrNull { it.updatedAt.orEmpty() } ?: drafts.firstOrNull() ?: return
    val totalSubjects = maxOf(mostRecent.subjectCount, mostRecent.subjects.size)
    val totalChapters = maxOf(mostRecent.chapterCount, mostRecent.subjects.sumOf { it.chapters.size })
    val totalTopics = maxOf(mostRecent.topicCount, mostRecent.subjects.sumOf { s -> s.chapters.sumOf { it.topics.size } })
    val displayTitle = mostRecent.name.ifBlank { "Untitled syllabus" }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(1.dp, border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Badge & Title row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFF59E0B).copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.common_draft_upper),
                            color = Color(0xFFD97706),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Text(
                        text = displayTitle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Stats row
                val stats = mutableListOf<String>()
                if (totalSubjects > 0) stats.add("$totalSubjects subjects")
                if (totalChapters > 0) stats.add("$totalChapters chapters")
                if (totalTopics > 0) stats.add("$totalTopics topics")

                Text(
                    text = if (stats.isNotEmpty()) stats.joinToString(" · ") else "Tap to continue building",
                    fontSize = 13.sp,
                    color = textSecondary
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = textSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}


@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun plannerExamBounds(
    planId: String,
    sharedScope: SharedTransitionScope?,
    visibilityScope: AnimatedVisibilityScope?,
): Modifier {
    if (sharedScope == null || visibilityScope == null || !LocalMotionPolicy.current.decorationsEnabled) {
        return Modifier
    }
    return with(sharedScope) {
        Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState("planner-exam-$planId"),
            animatedVisibilityScope = visibilityScope,
            boundsTransform = { _, _ -> tween(320, easing = FastOutSlowInEasing) },
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(20.dp)),
        )
    }
}
