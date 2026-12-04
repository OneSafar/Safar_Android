package com.safarparmar.app.ui.studyplanner.plan

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyListScope
import com.safarparmar.app.ui.adaptive.plannerPanesFit
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogTextAction
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogActionRow
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogAction
import com.safarparmar.app.ui.studyplanner.components.PlannerDialog
import com.safarparmar.app.ui.studyplanner.components.PlannerFlatColors
import androidx.compose.material3.BottomSheetDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet as ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.safarparmar.app.performance.adaptiveBlur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.safarparmar.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.FilterChip
import com.safarparmar.app.domain.model.studyplanner.PlannerSection
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.TopicSize
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.domain.model.studyplanner.effectiveSize
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.ui.theme.isLightBackground
import com.safarparmar.app.ui.studyplanner.PlannerActions
import com.safarparmar.app.ui.studyplanner.StudyPlannerTab
import com.safarparmar.app.ui.studyplanner.StudyPlannerOnboardingSteps
import com.safarparmar.app.ui.studyplanner.TopicSchedulingResult
import com.safarparmar.app.ui.studyplanner.importexport.StudyPlannerExportUtils
import com.safarparmar.app.ui.studyplanner.logic.TopicRef
import com.safarparmar.app.ui.studyplanner.logic.PlannerReferenceKey
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.logic.isUnscheduled
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import com.safarparmar.app.ui.studyplanner.logic.rollup
import com.safarparmar.app.ui.studyplanner.logic.todayKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.material3.DatePicker
import com.safarparmar.app.ui.components.popups.SafarDatePickerDialog as DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SelectableDates
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.CalendarMonth
import com.safarparmar.app.ui.studyplanner.components.flatCard

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlanTabScreen(
    plan: StudyPlan,
    actions: PlannerActions,
    activeTab: StudyPlannerTab,
    onSelectExam: (() -> Unit)? = null,
    onNavigate: (String) -> Unit,
    onboardingCompletedSteps: Set<String> = emptySet(),
    preferredStudyStrategy: String = "interleaved",
    pendingManualSubjectOrder: Boolean = false,
    pendingOpenUnscheduledTopics: Boolean = false,
    mutating: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val examBounds = com.safarparmar.app.ui.studyplanner.screens.plannerExamBounds(
        plan.id, sharedTransitionScope, animatedVisibilityScope,
    )
    val today = remember { todayKey() }
    val subjectsKey = PlannerReferenceKey(plan.subjects)
    val refs = remember(subjectsKey) { plan.flattenTopics() }
    val refsKey = PlannerReferenceKey(refs)
    
    val todayTopics = remember(refsKey, today) {
        refs.filter { ref ->
            ref.topic.plannedDate?.take(10) == today ||
                (ref.topic.status == TopicStatus.REVISION_NEEDED &&
                    today in ref.topic.revisionReminderDates.map { it.take(10) })
        }
    }
    val todayDoneCount = remember(PlannerReferenceKey(todayTopics)) {
        todayTopics.count { it.topic.status.isStudied }
    }
    val overdueTopics = remember(refsKey, today) {
        refs.filter { (it.topic.plannedDate?.take(10) ?: "9999") < today && !it.topic.status.isStudied }
    }
    val upcomingTopics = remember(refsKey, today) {
        refs
            .filter { (it.topic.plannedDate?.take(10) ?: "") > today && !it.topic.status.isStudied }
            .sortedWith(
                compareBy<TopicRef> { it.topic.plannedDate?.take(10).orEmpty() }
                    .thenBy { it.topic.name.lowercase() },
            )
    }
    val completedTopics = remember(refsKey) {
        refs.filter { it.topic.status.isStudied }
    }
    val hasTopics = refs.isNotEmpty()
    
    val progress = remember(
        plan.id,
        subjectsKey,
        PlannerReferenceKey(plan.dailyTodos),
        PlannerReferenceKey(plan.dailyTodoLogs),
    ) { plan.rollup() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            uri?.let {
                scope.launch(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(it)?.use { outputStream ->
                            StudyPlannerExportUtils.generateStudyPlanPdf(plan, outputStream)
                        }
                    } catch (e: Exception) {
                        actions.setError("PDF export failed: ${e.localizedMessage}")
                    }
                }
            }
        },
    )

    var showSettings by remember(plan.id) { mutableStateOf(false) }
    var returnToUnscheduledAfterSettings by remember(plan.id) { mutableStateOf(false) }
    var focusDailyGoalInSettings by remember(plan.id) { mutableStateOf(false) }
    var focusExamDateInSettings by remember(plan.id) { mutableStateOf(false) }
    // The student raised Topics per day specifically to make room for the
    // unscheduled list, so re-run the fit for them on the way back. Making them
    // tap "Give dates" a second time reads as the app having ignored the change.
    var autoScheduleAfterSettings by remember(plan.id) { mutableStateOf(false) }
    var showReschedule by remember(plan.id) { mutableStateOf(false) }
    var resetConfirm by remember { mutableStateOf(false) }
    var completionPromptTopic by remember { mutableStateOf<TopicRef?>(null) }

    // Editable Today's Study Plan state
    var replaceSheetTopic by remember { mutableStateOf<TopicRef?>(null) }
    var showPullTopicSheet by remember { mutableStateOf(false) }
    var dailyTodoExpanded by rememberSaveable { mutableStateOf(false) }
    // Boolean = lockExisting; null means sheet is closed
    var pendingDistributeAction by remember { mutableStateOf<Boolean?>(null) }
    var removeFromTodayConfirmTopic by remember { mutableStateOf<TopicRef?>(null) }
    var showAddCustomTopic by remember { mutableStateOf(false) }
    var editTopicRef by remember { mutableStateOf<TopicRef?>(null) }
    var revisionTopicRef by remember { mutableStateOf<TopicRef?>(null) }
    var showUnscheduledTopicsScreen by remember { mutableStateOf(false) }
    var showMissedTopicsScreen by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pendingOpenUnscheduledTopics) {
        if (pendingOpenUnscheduledTopics) {
            showUnscheduledTopicsScreen = true
            actions.clearPendingOpenUnscheduledTopics()
        }
    }
    var showManualOrderSheet by remember(plan.id) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pendingManualSubjectOrder, plan.subjects) {
        if (pendingManualSubjectOrder && plan.subjects.isNotEmpty()) {
            showManualOrderSheet = true
        }
    }
    val unscheduledTopics = remember(refsKey) {
        refs.filter { it.topic.isUnscheduled() }
    }
    fun exportPlan() {
        // Some devices (customised OEM ROMs, or ones where the system document picker
        // is disabled/removed) have no activity that handles ACTION_CREATE_DOCUMENT, so
        // launch() throws ActivityNotFoundException. Surface a message instead of crashing.
        try {
            exportLauncher.launch("${plan.title.replace(" ", "_")}_Syllabus.pdf")
        } catch (e: android.content.ActivityNotFoundException) {
            actions.setError("Couldn't open the file picker to export. Your device may not support saving files this way.")
        }
    }

    if (showSettings) {
        PlanSettingsSheet(
            plan = plan,
            actions = actions,
            onExport = ::exportPlan,
            onReset = { resetConfirm = true },
            onDismiss = {
                showSettings = false
                if (returnToUnscheduledAfterSettings) {
                    returnToUnscheduledAfterSettings = false
                    showUnscheduledTopicsScreen = true
                    // Only the "Study more each day" route changes capacity; the
                    // exam-date route hands off to the full rebuild flow instead.
                    if (focusDailyGoalInSettings) autoScheduleAfterSettings = true
                }
                focusDailyGoalInSettings = false
                focusExamDateInSettings = false
            },
            onExamDateChanged = {
                autoScheduleAfterSettings = false
                if (returnToUnscheduledAfterSettings) {
                    returnToUnscheduledAfterSettings = false
                    showUnscheduledTopicsScreen = false
                }
                showReschedule = true
            },
            focusDailyGoal = focusDailyGoalInSettings,
            focusExamDate = focusExamDateInSettings,
            preferredStrategy = preferredStudyStrategy,
        )
    }

    if (showReschedule) {
        RescheduleFlowSheet(
            subjects = plan.subjects,
            onRebuildNow = { strategy, priority, orderMode ->
                actions.rescheduleAfterExamDateChange(strategy, prioritySubjectNames = priority, priorityOrderMode = orderMode)
                showReschedule = false
            },
            onReorderFirst = { strategy, priority, orderMode ->
                actions.armRebuild(strategy, prioritySubjectNames = priority, priorityOrderMode = orderMode)
                actions.setSection(PlannerSection.SYLLABUS)
                showReschedule = false
            },
            onDismiss = { showReschedule = false },
        )
    }

    if (resetConfirm) {
        PlanConfirmDialog(
            title = stringResource(R.string.planner_reset_plan_question),
            body = stringResource(R.string.planner_reset_plan_body),
            onDismiss = { resetConfirm = false },
            onConfirm = {
                actions.resetPlan()
                resetConfirm = false
                showSettings = false
            },
        )
    }

    completionPromptTopic?.let { ref ->
        PlannerDialog(
            onDismissRequest = { completionPromptTopic = null },
            title = stringResource(R.string.planner_mark_topic_as),
            text = {
                Text(
                    text = ref.topic.name,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            dismissButton = {
                PlannerDialogTextAction(stringResource(R.string.common_cancel)) { completionPromptTopic = null }
            },
            confirmButton = {
                PlannerDialogActionRow {
                    PlannerDialogTextAction(stringResource(R.string.planner_to_revise)) {
                        // Open the revision scheduler instead of directly setting status
                        revisionTopicRef = ref
                        completionPromptTopic = null
                    }
                    PlannerDialogAction(text = stringResource(R.string.common_done)) {
                        actions.updateTopic(ref.topic.id, status = TopicStatus.DONE)
                        completionPromptTopic = null
                    }
                }
            },
        )
    }

    revisionTopicRef?.let { ref ->
        RevisionScheduleSheet(
            topicName = ref.topic.name,
            examDate = plan.examDate,
            onRevisionScheduled = { dates, scheduleType ->
                actions.markForRevision(ref.topic.id, dates, scheduleType)
            },
            onDismiss = { revisionTopicRef = null },
            isAlreadyRevisionNeeded = ref.topic.status == TopicStatus.REVISION_NEEDED,
            onCancelRevision = { actions.cancelRevision(ref.topic.id) }
        )
    }

    fun handleTopicDoneCheck(ref: TopicRef, checked: Boolean) {
        if (checked && ref.topic.status != TopicStatus.DONE) {
            if (ref.topic.status == TopicStatus.REVISION_NEEDED) {
                // Completing one revision must advance its cadence rather than mark
                // the whole topic done and silently remove revisions 2 and 3.
                actions.completeRevisionForDate(ref.topic.id, today)
            } else if (plan.revisionPlan == true) {
                actions.updateTopic(ref.topic.id, status = TopicStatus.DONE)
            } else {
                completionPromptTopic = ref
            }
        } else if (!checked && ref.topic.status == TopicStatus.DONE) {
            actions.updateTopic(ref.topic.id, status = TopicStatus.TODO)
        }
    }


    // ── Build Planner Strategy Sheet (Replacing Build Schedule Mode Sheet) ──
    pendingDistributeAction?.let { lockExisting ->
        // lockExisting=false is set only by the "Rebuild Plan" entry point (only shown
        // once a schedule already exists) — lockExisting=true is the first-ever build.
        val isRebuild = !lockExisting
        val currentStyleLabel = if (preferredStudyStrategy == "sequential") stringResource(R.string.planner_deep_focus_mode) else stringResource(R.string.planner_balanced_mode)
        ModalBottomSheet(
            onDismissRequest = { pendingDistributeAction = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = PlannerFlatColors.ComponentBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (isRebuild) stringResource(R.string.planner_rebuild_plan) else stringResource(R.string.planner_build_planner),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isRebuild) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = stringResource(R.string.planner_currently_style, currentStyleLabel),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = stringResource(R.string.planner_rebuild_explainer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.planner_choose_study_style),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                StudyStyleOption(
                    title = stringResource(R.string.planner_balanced_mode),
                    body = stringResource(R.string.planner_balanced_mode_body),
                    recommended = preferredStudyStrategy == "interleaved",
                    onClick = {
                        actions.autoDistribute(lockExisting = lockExisting, strategy = "interleaved")
                        pendingDistributeAction = null
                    },
                )
                StudyStyleOption(
                    title = stringResource(R.string.planner_deep_focus_mode),
                    body = stringResource(R.string.planner_deep_focus_mode_body),
                    recommended = preferredStudyStrategy == "sequential",
                    onClick = {
                        actions.autoDistribute(lockExisting = lockExisting, strategy = "sequential")
                        pendingDistributeAction = null
                    },
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // ── Manual mode: set subject priority order right after creation ──
    if (showManualOrderSheet) {
        ManualSubjectOrderSheet(
            subjects = plan.subjects,
            onConfirm = { orderedIds ->
                actions.reorderSyllabus(subjectIds = orderedIds)
                actions.clearPendingManualSubjectOrder()
                showManualOrderSheet = false
            },
            onSkip = {
                actions.clearPendingManualSubjectOrder()
                showManualOrderSheet = false
            },
        )
    }

    // ── Replace Topic Sheet ────────────────────────────────────────
    if (replaceSheetTopic != null || showPullTopicSheet) {
        ReplaceTopicSheet(
            currentRef = replaceSheetTopic,
            allRefs = refs,
            today = today,
            onSwap = { currentId, replacementId ->
                actions.swapTopicDates(currentId, replacementId)
            },
            onReplace = { currentId, replacementId, todayDate ->
                actions.replaceTopicToday(currentId, replacementId, todayDate)
            },
            onPull = { topicId ->
                actions.updateTopic(topicId = topicId, plannedDate = today, pinned = true)
            },
            onDismiss = {
                replaceSheetTopic = null
                showPullTopicSheet = false
            },
        )
    }

    // ── Remove from Today confirmation ─────────────────────────────
    removeFromTodayConfirmTopic?.let { ref ->
        PlanConfirmDialog(
            title = stringResource(R.string.planner_remove_today_question),
            body = stringResource(R.string.planner_remove_today_body, ref.topic.name),
            onDismiss = { removeFromTodayConfirmTopic = null },
            onConfirm = {
                actions.clearTopicDates(listOf(ref.topic.id))
                removeFromTodayConfirmTopic = null
            },
        )
    }

    // ── Add a brand-new custom topic to today ──────────────────────
    if (showAddCustomTopic) {
        AddCustomTopicDialog(
            onDismiss = { showAddCustomTopic = false },
            onConfirm = { name ->
                actions.addCustomTopicToToday(name)
                showAddCustomTopic = false
            },
        )
    }

    // ── Edit topic / chapter / subject names ───────────────────────
    editTopicRef?.let { ref ->
        EditTopicDialog(
            ref = ref,
            onDismiss = { editTopicRef = null },
            onSave = { topicName, chapterName, subjectName, size ->
                val nameToSend = topicName.takeIf { it != ref.topic.name && it.isNotBlank() }
                if (nameToSend != null || size != null) {
                    actions.updateTopic(ref.topic.id, name = nameToSend, size = size)
                }
                if (chapterName != ref.chapter.name && chapterName.isNotBlank()) {
                    actions.renameChapter(ref.subject.id, ref.chapter.id, chapterName)
                }
                if (subjectName != ref.subject.name && subjectName.isNotBlank()) {
                    actions.renameSubject(ref.subject.id, subjectName)
                }
                editTopicRef = null
            },
        )
    }

    var showCreatePlanSheet by remember { mutableStateOf(false) }

    if (showCreatePlanSheet) {
        CreatePlanPromptSheet(
            onGoToSyllabus = {
                showCreatePlanSheet = false
                onNavigate(Routes.ROUTE_SYLLABUS_SUBJECTS.replace("{planId}", plan.id))
            },
            onDismiss = { showCreatePlanSheet = false },
        )
    }

    val isDark = !MaterialTheme.colorScheme.background.isLightBackground()
    val isLight = !isDark
    val remainingToday = todayTopics.filter { !it.topic.status.isStudied }
    val todayCompleted = todayTopics.isNotEmpty() && remainingToday.isEmpty()

    val checklistEditorState = remember(plan.id) { DailyTodoEditorState() }

    val agendaItems: LazyListScope.() -> Unit = {
            when (activeTab) {
                StudyPlannerTab.TODAY -> {
                    if (plan.revisionPlan == true) {
                        item(key = "revision_actions") {
                            com.safarparmar.app.ui.studyplanner.revision.RevisionTodayActions(
                                showResource = com.safarparmar.app.ui.studyplanner.revision.isNtpcRevisionPreset(plan.revisionPreset) &&
                                    todayTopics.any { it.subject.name == com.safarparmar.app.ui.studyplanner.revision.NTPC_GENERAL_AWARENESS },
                                onOpenLog = { actions.setSection(com.safarparmar.app.domain.model.studyplanner.PlannerSection.CALENDAR) },
                            )
                        }
                    }
                    if (todayTopics.isEmpty()) {
                        item(key = "today_empty") {
                            PlanHomeEmptyNote(
                                "Nothing planned for today. Pull a topic in, or add a one-off.",
                            )
                            PlanHomeAddActions(
                                onAddFromSyllabus = { showPullTopicSheet = true },
                                onAddCustom = { showAddCustomTopic = true },
                                modifier = Modifier.padding(top = 0.dp),
                            )
                        }
                    } else {
                        if (todayCompleted) {
                            item(key = "today_conquered") {
                                val isDark = !MaterialTheme.colorScheme.background.isLightBackground()
                                val conqueredShape = RoundedCornerShape(20.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            brush = Brush.horizontalGradient(
                                                colors = if (isDark) {
                                                    listOf(Color(0xFF102A20), Color(0xFF153327))
                                                } else {
                                                    listOf(Color(0xFFDCFCE7), Color(0xFFA7F3D0))
                                                }
                                            ),
                                            shape = conqueredShape
                                        )
                                        .border(
                                            width = 0.5.dp,
                                            brush = if (isDark) {
                                                Brush.verticalGradient(colors = listOf(Color.White.copy(alpha = 0.2f), Color.White.copy(alpha = 0.02f)))
                                            } else {
                                                Brush.verticalGradient(colors = listOf(Color(0xFFDCFCE7), Color(0xFFA7F3D0)))
                                            },
                                            shape = conqueredShape
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .background(
                                                    color = if (isDark) Color(0xFF2D3732) else Color(0xFF4ADE80),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("🎉", fontSize = 24.sp)
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.planner_today_conquered),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Black,
                                                color = if (isDark) Color.White else Color(0xFF064E3B),
                                            )
                                            Text(
                                                text = stringResource(R.string.planner_today_conquered_body),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF047857),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "today_list_header") {
                            PlanHomeSectionHeader(
                                title = stringResource(R.string.planner_today_agenda),
                                trailing = stringResource(R.string.planner_count_planned, todayTopics.size),
                                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
                            )
                        }

                        items(
                            items = todayTopics,
                            key = { ref -> "today_${ref.topic.id}" },
                            contentType = { "todayTopic" }
                        ) { ref ->
                            PlanHairline(alpha = 0.6f)
                            PlanHomeTaskRow(
                                ref = ref,
                                onDoneChange = { done -> handleTopicDoneCheck(ref, done) },
                                onReplace = { replaceSheetTopic = ref },
                                onRemoveFromToday = { removeFromTodayConfirmTopic = ref },
                                onEdit = { editTopicRef = ref },
                                onFocus = { onNavigate(Routes.ekagraForTopic(ref.topic.id, ref.topic.name, plan.id)) },
                                onOpenChapter = { actions.openChapterInSyllabus(ref.subject.id, ref.chapter.id, ref.topic.id) },
                            )
                        }

                        item(key = "pull_extra_topic") {
                            PlanHomeAddActions(
                                onAddFromSyllabus = { showPullTopicSheet = true },
                                onAddCustom = { showAddCustomTopic = true },
                            )
                        }

                        if (todayCompleted) {
                            val bonusTopics = (overdueTopics + upcomingTopics).take(5)
                            if (bonusTopics.isNotEmpty()) {
                                item(key = "bonus_header") {
                                    PlanHomeSectionHeader(
                                        title = stringResource(R.string.planner_bonus_ahead),
                                        trailing = stringResource(R.string.planner_count_suggested, bonusTopics.size),
                                        modifier = Modifier.padding(top = 26.dp, bottom = 10.dp),
                                    )
                                }
                                items(
                                    items = bonusTopics,
                                    key = { ref -> "bonus_${ref.topic.id}" },
                                    contentType = { "bonusTopic" }
                                ) { ref ->
                                    PlanHairline(alpha = 0.6f)
                                    PlanHomeTaskRow(
                                        ref = ref,
                                        onDoneChange = { done -> handleTopicDoneCheck(ref, done) },
                                        onEdit = { editTopicRef = ref },
                                        onFocus = { onNavigate(Routes.ekagraForTopic(ref.topic.id, ref.topic.name, plan.id)) },
                                        onOpenChapter = { actions.openChapterInSyllabus(ref.subject.id, ref.chapter.id, ref.topic.id) },
                                        // No Replace / Remove-from-today here: a bonus
                                        // topic isn't on today's list, so neither applies.
                                    )
                                }
                            }
                        }
                    }
                }

                StudyPlannerTab.DAILY_TODO -> {
                    // Daily To-Do now lives in a bottom sheet (opened from the chip). If an old
                    // persisted selection lands here, recover to Today instead of a blank view.
                    item(key = "daily_todo_recover") {
                        androidx.compose.runtime.LaunchedEffect(Unit) { actions.setPlanTab(StudyPlannerTab.TODAY) }
                    }
                }

                // Missed now lives in Calendar's Missed topics list, Upcoming in
                // the Calendar month grid, and Revision in its own
                // PlannerSection.REVISION screen — none are Home sub-tabs anymore.
                // Handled together purely to keep this `when` exhaustive; all three
                // are unreachable via the (Today/Done) quick-links.
                StudyPlannerTab.OVERDUE,
                StudyPlannerTab.UPCOMING,
                StudyPlannerTab.REVISION -> Unit

                StudyPlannerTab.COMPLETED -> {
                    if (completedTopics.isEmpty()) {
                        item(key = "completed_empty") {
                            PlanHomeEmptyNote(
                                stringResource(R.string.planner_nothing_finished),
                            )
                        }
                    } else {
                        item(key = "completed_list_header") {
                            PlanHomeSectionHeader(
                                title = stringResource(R.string.common_completed),
                                trailing = stringResource(R.string.planner_count_total, completedTopics.size),
                                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
                            )
                        }
                        items(
                            items = completedTopics,
                            key = { ref -> "completed_${ref.topic.id}" },
                            contentType = { "completedTopic" }
                        ) { ref ->
                            PlanHairline(alpha = 0.6f)
                            PlanHomeTaskRow(
                                ref = ref,
                                onDoneChange = { done -> handleTopicDoneCheck(ref, done) },
                                // Completed topics only get Edit — the row itself
                                // already hides Focus and Remove-from-today once a
                                // topic is done, and Replace is meaningless here.
                                onEdit = { editTopicRef = ref },
                                onOpenChapter = { actions.openChapterInSyllabus(ref.subject.id, ref.chapter.id, ref.topic.id) },
                            )
                        }
                    }
                }
            }
    }
    val agendaListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val checklistScrollState = androidx.compose.foundation.rememberScrollState()
    val adaptive = com.safarparmar.app.ui.adaptive.rememberSafarAdaptiveState()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val tabletHome = adaptive.plannerPanesFit(maxWidth, maxHeight, 760.dp)
        if (tabletHome && hasTopics) {
            TabletPlanHomeLayout(
                agendaListState = agendaListState, checklistScrollState = checklistScrollState,
                summary = {
                    PlanHomeHero(plan, progress, Modifier.weight(0.32f))
                    Spacer(Modifier.width(20.dp))
                    PlanHomeStatStrip(
                        todayTopics.size, overdueTopics.size, upcomingTopics.size, completedTopics.size,
                        modifier = Modifier.weight(0.68f),
                        onTodayClick = { actions.setPlanTab(StudyPlannerTab.TODAY) },
                        onOverdueClick = { showMissedTopicsScreen = true },
                        onUpcomingClick = { actions.setSection(PlannerSection.CALENDAR) },
                        onDoneClick = { actions.setPlanTab(StudyPlannerTab.COMPLETED) },
                    )
                },
                warning = if (unscheduledTopics.isNotEmpty()) {
                    { UnscheduledWarningBanner(unscheduledTopics.size) { showUnscheduledTopicsScreen = true } }
                } else null,
                agendaHeader = {
                    PlanHomeHeader(plan.title, { showSettings = true }, modifier = examBounds, onSelectExam = onSelectExam)
                    PlanHomeTabs(activeTab, onTabSelected = { actions.setPlanTab(it) })
                },
                agendaItems = agendaItems,
                dailyTodo = { DailyTodoSection(plan, actions, today, editorState = checklistEditorState) },
                showFinishDay = activeTab == StudyPlannerTab.TODAY && !todayCompleted && todayTopics.isNotEmpty(),
                onFinishDay = { actions.finishDay(remainingToday.map { it.topic.id }) },
            )
        } else {
            if (!hasTopics) {
                EmptyPlanTabState(onCreateClick = { showCreatePlanSheet = true })
            } else {
                LazyColumn(
                    state = agendaListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    item(key = "status", contentType = "status") {
                        PlanHomeHeader(
                            planTitle = plan.title,
                            modifier = examBounds,
                            onSettingsClick = { showSettings = true },
                            onSelectExam = onSelectExam,
                        )
                        Spacer(Modifier.height(18.dp))
                        PlanHairline()
                        PlanHomeTodaySummary(
                            done = todayDoneCount, total = todayTopics.size,
                            revision = refs.count { it.topic.status == TopicStatus.REVISION_NEEDED },
                            missed = overdueTopics.size,
                            onRevision = { actions.openRevisionTopics() },
                            onMissed = { showMissedTopicsScreen = true },
                            onUpcoming = { actions.setSection(PlannerSection.CALENDAR) },
                        )
                        PlanHairline()
                        if (unscheduledTopics.isNotEmpty()) {
                            UnscheduledWarningBanner(
                                count = unscheduledTopics.size,
                                onClick = { showUnscheduledTopicsScreen = true }
                            )
                        }
                    }

                    item(key = "agenda_tabs") {
                        PlanHomeTabs(
                            activeTab = activeTab,
                            onTabSelected = { actions.setPlanTab(it) },
                            modifier = Modifier.padding(top = 22.dp),
                        )
                    }

                    // Tab Content Items
                    agendaItems()
                    item(key = "daily_todo_collapsible", contentType = "daily_todo_collapsible") {
                        val todos = plan.dailyTodos.orEmpty()
                        val logs = plan.dailyTodoLogs?.get(today).orEmpty()
                        PlanHomeDailyTodoRow(
                            doneCount = todos.count { it.id in logs },
                            totalCount = todos.size,
                            expanded = dailyTodoExpanded,
                            onToggleExpanded = { dailyTodoExpanded = !dailyTodoExpanded },
                        ) {
                            DailyTodoSection(plan, actions, today, editorState = checklistEditorState)
                        }
                        PlanHairline()
                    }

                }
            }
            if (hasTopics && activeTab == StudyPlannerTab.TODAY && !todayCompleted && todayTopics.isNotEmpty()) {
                DoneForTheDayBar(
                    onClick = {
                        if (remainingToday.isNotEmpty()) {
                            actions.finishDay(remainingToday.map { it.topic.id })
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        if (showUnscheduledTopicsScreen) {
            UnscheduledTopicsScreen(
                plan = plan,
                unscheduledTopics = unscheduledTopics,
                actions = actions,
                isWorking = mutating,
                autoRunBulkAction = autoScheduleAfterSettings,
                onAutoRunConsumed = { autoScheduleAfterSettings = false },
                onStudyMore = {
                    showUnscheduledTopicsScreen = false
                    returnToUnscheduledAfterSettings = true
                    focusDailyGoalInSettings = true
                    focusExamDateInSettings = false
                    showSettings = true
                },
                onChangeExamDate = {
                    showUnscheduledTopicsScreen = false
                    returnToUnscheduledAfterSettings = true
                    focusDailyGoalInSettings = false
                    focusExamDateInSettings = true
                    showSettings = true
                },
                onDismiss = { showUnscheduledTopicsScreen = false }
            )
        }
        if (showMissedTopicsScreen) {
            MissedTopicsScreen(
                plan = plan,
                missedTopics = overdueTopics,
                actions = actions,
                onDismiss = { showMissedTopicsScreen = false }
            )
        }
    }
}

@Composable
private fun EmptyPlanTabState(onCreateClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("📚", fontSize = 48.sp)
            Text(
                text = stringResource(R.string.planner_plan_empty),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.planner_plan_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onCreateClick,
                modifier = Modifier.heightIn(min = 52.dp),
                shape = ButtonDefaults.shape,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.planner_create_plan), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePlanPromptSheet(
    onGoToSyllabus: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = PlannerFlatColors.ComponentBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 560.dp)
                .padding(20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.planner_lets_setup), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                text = stringResource(R.string.planner_setup_first_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onGoToSyllabus,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = ButtonDefaults.shape,
            ) {
                Text(stringResource(R.string.planner_go_to_syllabus), fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    }
}

@Composable
private fun AddCustomTopicDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    PlannerDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.planner_add_topic_today),
        text = {
            Column {
                Text(
                    text = stringResource(R.string.planner_add_topic_today_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.planner_topic_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = { PlannerDialogTextAction(stringResource(R.string.common_cancel), onClick = onDismiss) },
        confirmButton = {
            PlannerDialogAction(
                text = stringResource(R.string.planner_add_to_today),
                enabled = name.trim().length >= 2,
            ) { onConfirm(name.trim()) }
        },
    )
}

@Composable
private fun EditTopicDialog(
    ref: TopicRef,
    onDismiss: () -> Unit,
    onSave: (topicName: String, chapterName: String, subjectName: String, size: String?) -> Unit,
) {
    var topicName by remember(ref.topic.id) { mutableStateOf(ref.topic.name) }
    var chapterName by remember(ref.topic.id) { mutableStateOf(ref.chapter.name) }
    var subjectName by remember(ref.topic.id) { mutableStateOf(ref.subject.name) }
    var selectedSize by remember(ref.topic.id) {
        mutableStateOf(ref.topic.effectiveSize(ref.chapter))
    }
    PlannerDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.common_edit),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = topicName,
                    onValueChange = { topicName = it },
                    label = { Text(stringResource(R.string.planner_topic)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.planner_topic_size_help),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TopicSize.entries.forEach { option ->
                        FilterChip(
                            selected = option == selectedSize,
                            onClick = { selectedSize = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = chapterName,
                    onValueChange = { chapterName = it },
                    label = { Text(stringResource(R.string.planner_chapter)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { subjectName = it },
                    label = { Text(stringResource(R.string.planner_subject)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = { PlannerDialogTextAction(stringResource(R.string.common_cancel), onClick = onDismiss) },
        confirmButton = {
            PlannerDialogAction(
                text = stringResource(R.string.common_save),
                enabled = topicName.trim().length >= 2,
            ) {
                // Only send a size when it actually changed from the current
                // effective size, so an untouched dialog stays a no-op patch.
                val sizeToSend = selectedSize.wireValue
                    .takeIf { selectedSize != ref.topic.effectiveSize(ref.chapter) }
                onSave(topicName.trim(), chapterName.trim(), subjectName.trim(), sizeToSend)
            }
        },
    )
}

@Composable
private fun UnscheduledWarningBanner(
    count: Int,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = scheme.errorContainer.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.2f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = stringResource(R.string.common_warning),
                tint = scheme.error,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$count Not Assigned Topics",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onErrorContainer
                )
                Text(
                    text = stringResource(R.string.planner_unassigned_topics_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onClick,
                colors = ButtonDefaults.textButtonColors(contentColor = scheme.error)
            ) {
                Text(stringResource(R.string.common_schedule), fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnscheduledTopicsScreen(
    plan: StudyPlan,
    unscheduledTopics: List<TopicRef>,
    actions: PlannerActions,
    isWorking: Boolean = false,
    autoRunBulkAction: Boolean = false,
    onAutoRunConsumed: () -> Unit = {},
    onStudyMore: () -> Unit = {},
    onChangeExamDate: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    TopicSchedulingScreen(
        plan = plan,
        unscheduledTopics = unscheduledTopics,
        actions = actions,
        onDismiss = onDismiss,
        autoRunBulkAction = autoRunBulkAction,
        onAutoRunConsumed = onAutoRunConsumed,
        screenTitle = "Topics without a date",
        searchPlaceholder = "Search topics...",
        subtitle = if (unscheduledTopics.size == 1) {
            "1 topic doesn't have a day yet."
        } else {
            "${unscheduledTopics.size} topics don't have a day yet."
        },
        bulkActionLabel = "Give dates to these topics",
        bulkActionHint = "We'll add them where there is space.",
        isWorking = isWorking,
        onStudyMore = { _ -> onStudyMore() },
        onChangeExamDate = onChangeExamDate,
        onBulkAction = { onResult ->
            actions.rescheduleMissedTopics(
                topicIds = unscheduledTopics.map { it.topic.id },
                onResult = onResult,
            )
        },
    )
}

@Composable
internal fun MissedTopicsScreen(
    plan: StudyPlan,
    missedTopics: List<TopicRef>,
    actions: PlannerActions,
    onDismiss: () -> Unit,
) {
    TopicSchedulingScreen(
        plan = plan,
        unscheduledTopics = missedTopics,
        actions = actions,
        onDismiss = onDismiss,
        screenTitle = "Missed topics",
        searchPlaceholder = "Search topics...",
        // Warm, not clinical. A student opening a list of their own failures
        // needs a way forward first, and blame never.
        subtitle = if (missedTopics.size == 1) {
            "You missed 1 topic. Life happens — let's fit it back in."
        } else {
            "You missed ${missedTopics.size} topics. Life happens — let's fit them back in."
        },
        bulkActionLabel = "Give new dates to these topics",
        bulkActionHint = "Today's topics will not change.",
        onStudyMore = { onResult ->
            actions.rescheduleMissedTopics(
                topicIds = missedTopics.map { it.topic.id },
                fitAll = true,
                onResult = onResult,
            )
        },
        onBulkAction = { onResult ->
            actions.rescheduleMissedTopics(
                topicIds = missedTopics.map { it.topic.id },
                onResult = onResult,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreTimeNeededSheet(
    addedCount: Int,
    notAddedCount: Int,
    onStudyMore: () -> Unit,
    onChangeExamDate: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = scheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 560.dp)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "These topics need more time",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onSurface,
            )
            Text(
                when {
                    addedCount > 0 ->
                        "${if (addedCount == 1) "1 topic now has a date." else "$addedCount topics now have dates."} " +
                            if (notAddedCount == 1) "1 topic still needs more time." else "$notAddedCount topics still need more time."
                    else ->
                        "Your study days are already full until the exam."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Text(
                "Choose what you want to do.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Button(
                onClick = onStudyMore,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.planner_study_more_daily), fontWeight = FontWeight.Bold)
            }
            Text(
                "Increase Topics per day to make room for these topics.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onChangeExamDate != null) {
                OutlinedButton(
                    onClick = onChangeExamDate,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.planner_change_exam_date), fontWeight = FontWeight.Bold)
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.common_not_now), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopicSchedulingScreen(
    plan: StudyPlan,
    unscheduledTopics: List<TopicRef>,
    actions: PlannerActions,
    onDismiss: () -> Unit,
    screenTitle: String,
    searchPlaceholder: String,
    subtitle: String,
    // The bulk action is what makes these screens a recovery tool rather than a
    // wall of shame: the engine can re-date thirty topics instantly, so the
    // student should never have to do it one calendar tap at a time.
    bulkActionLabel: String,
    bulkActionHint: String,
    isWorking: Boolean = false,
    // Set when the student has just changed something (e.g. Topics per day) in
    // order to make room. Fires the same bulk action their tap would have.
    autoRunBulkAction: Boolean = false,
    onAutoRunConsumed: () -> Unit = {},
    onStudyMore: (((TopicSchedulingResult) -> Unit) -> Unit)? = null,
    onChangeExamDate: (() -> Unit)? = null,
    onBulkAction: ((TopicSchedulingResult) -> Unit) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var selectedTopicForDatePicker by remember { mutableStateOf<TopicRef?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var moreTimeResult by remember { mutableStateOf<TopicSchedulingResult?>(null) }

    // Waits for the plan save to land before re-fitting, otherwise the server
    // would still be working from the old daily goal.
    androidx.compose.runtime.LaunchedEffect(autoRunBulkAction, isWorking, unscheduledTopics) {
        if (autoRunBulkAction && !isWorking) {
            onAutoRunConsumed()
            if (unscheduledTopics.isNotEmpty()) {
                onBulkAction { result ->
                    if (!result.failed && result.notAdded > 0) {
                        moreTimeResult = result
                    }
                }
            }
        }
    }

    val noSpace = moreTimeResult
    if (noSpace != null) {
        MoreTimeNeededSheet(
            addedCount = noSpace.added,
            notAddedCount = noSpace.notAdded,
            onStudyMore = {
                moreTimeResult = null
                onStudyMore?.invoke { result ->
                    if (!result.failed && result.notAdded > 0) {
                        moreTimeResult = result
                    }
                }
            },
            onChangeExamDate = onChangeExamDate?.let { changeDate ->
                {
                    moreTimeResult = null
                    changeDate()
                }
            },
            onDismiss = { moreTimeResult = null },
        )
    }

    val filteredTopics = remember(unscheduledTopics, searchQuery) {
        if (searchQuery.isBlank()) {
            unscheduledTopics
        } else {
            val q = searchQuery.lowercase()
            unscheduledTopics.filter { it.topic.name.lowercase().contains(q) }
        }
    }

    if (selectedTopicForDatePicker != null) {
        val today = LocalDate.now(ZoneOffset.UTC)
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val picked = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !picked.isBefore(today)
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { selectedTopicForDatePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val ld = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            selectedTopicForDatePicker?.let { ref ->
                                actions.updateTopic(topicId = ref.topic.id, plannedDate = ld.toString(), pinned = true)
                            }
                        }
                        selectedTopicForDatePicker = null
                    }
                ) {
                    Text(stringResource(R.string.common_ok), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTopicForDatePicker = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.safarparmar.app.ui.ekagra.focusshield.StudyPlannerCircularBackButton(onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = screenTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            // The way out, before the list of problems. Hidden while searching,
            // since the action always applies to every topic, not the filtered few.
            if (unscheduledTopics.isNotEmpty() && searchQuery.isBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.primary.copy(alpha = 0.10f),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Button(
                            onClick = {
                                onBulkAction { result ->
                                    if (!result.failed && result.notAdded > 0) {
                                        moreTimeResult = result
                                    }
                                }
                            },
                            enabled = !isWorking,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                if (isWorking) "Saving your changes…" else bulkActionLabel,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = bulkActionHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(searchPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear_search), modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            if (filteredTopics.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "Nothing here — every topic has a day." else "No topic matches '$searchQuery'",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredTopics, key = { it.topic.id }) { ref ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTopicForDatePicker = ref },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = ref.topic.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onSurface
                                    )
                                    Text(
                                        text = "${ref.subject.name} • ${ref.chapter.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = stringResource(R.string.common_schedule),
                                        tint = scheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DoneForTheDayBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLight = MaterialTheme.colorScheme.background.isLightBackground()
    val shape = RoundedCornerShape(20.dp)

    val bodyColor = if (isLight) Color(0xFFF9F9FB) else Color(0xFF2C2C2E).copy(alpha = 0.82f)
    val textColor = if (isLight) Color.Black else Color(0xFFA78BFA)
    val auraColor = if (isLight) Color.White.copy(alpha = 0.90f) else Color(0xFF131316).copy(alpha = 0.92f)

    val borderBrush = if (!isLight) {
        Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.02f))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFE5E5EA), Color(0xFFD1D1D6))
        )
    }

    val shadowElevation = if (isLight) 4.dp else 12.dp
    val shadowColor = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.8f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Blur aura protection scrim behind the glass button to occlude scrolling text
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .adaptiveBlur(16.dp)
                .background(auraColor, shape = shape)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    spotColor = shadowColor,
                    ambientColor = shadowColor,
                )
                .clip(shape)
                .background(bodyColor)
                .border(
                    width = 0.5.dp,
                    brush = borderBrush,
                    shape = shape,
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.planner_done_for_day),
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                fontSize = 15.sp,
                color = textColor,
            )
        }
    }
}
