package com.safarparmar.app.ui.studyplanner.revision

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonSize
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Icon
import com.composables.ui.components.IconButton
import com.composables.ui.components.TooltipPanel
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.ui.components.popups.SafarComposablesTooltip
import com.safarparmar.app.ui.studyplanner.components.PlannerWarmClarityTheme
import com.safarparmar.app.ui.studyplanner.components.TextInputDialog
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import com.safarparmar.app.ui.studyplanner.screens.ConfirmActionDialog
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevisionPlanScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    ntpcExam: NtpcRevisionExam? = null,
    onChooseNtpcExam: (NtpcRevisionExam) -> Unit = {},
    viewModel: RevisionPlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = LocalDate.parse(rememberRevisionToday())
    var studyDayKey by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingDayDetails by rememberSaveable { mutableStateOf(false) }
    var showStudyDays by rememberSaveable { mutableStateOf(false) }
    var choosingStudyDay by rememberSaveable { mutableStateOf(false) }
    var weekWise by rememberSaveable { mutableStateOf(false) }
    var weekStartKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRangeBounds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var pendingRangeBounds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var returnToStudyDays by rememberSaveable { mutableStateOf(false) }
    var choosingExamDate by rememberSaveable { mutableStateOf(false) }
    val studyDay = studyDayKey?.let(LocalDate::parse)
    val dayTopics = state.studyDates.filterValues { it == studyDay }.keys
    var showAddTopics by rememberSaveable { mutableStateOf(false) }
    var showRenamePlan by rememberSaveable { mutableStateOf(false) }
    var showRenameChapter by rememberSaveable { mutableStateOf(false) }
    var showRemoveChapter by rememberSaveable { mutableStateOf(false) }
    var topicToRename by remember { mutableStateOf<RevisionTopic?>(null) }
    var showPlans by rememberSaveable { mutableStateOf(false) }
    var showCustomSetup by rememberSaveable { mutableStateOf(false) }
    var openSubject by rememberSaveable { mutableStateOf<String?>(null) }
    var openChapter by rememberSaveable { mutableStateOf<String?>(null) }
    var chapterPage by rememberSaveable(openSubject) { mutableStateOf(0) }
    var topicPage by rememberSaveable(openSubject, openChapter) { mutableStateOf(0) }
    val setupListState = rememberLazyListState()
    val customSubject = stringResource(R.string.revision_plan_custom_subject)
    val examTitle = ntpcExam?.let { stringResource(it.title) }
    val examDate = state.examDate
    val pendingRange = pendingRangeBounds.takeIf { it.size == 2 }?.let {
        LocalDate.parse(it[0])..LocalDate.parse(it[1])
    }
    val selectingRangeTopics = pendingRange != null && !choosingStudyDay
    val pickerTopics = remember(state.topics, state.studyDates, selectingRangeTopics) {
        if (selectingRangeTopics) state.topics.filterNot(state.studyDates::containsKey) else state.topics
    }
    val pickedTopics = if (selectingRangeTopics) state.selected.intersect(pickerTopics.toSet()) else dayTopics
    val rangeDates = remember(selectedRangeBounds, today, examDate) {
        val ranges = selectedRangeBounds.chunked(2).map { (start, end) ->
            LocalDate.parse(start)..LocalDate.parse(end)
        }
        examDate?.let { revisionRangeDates(ranges, today, it) }.orEmpty()
    }
    var topicToMove by remember { mutableStateOf<RevisionTopic?>(null) }
    fun canMoveFrom(date: LocalDate): Boolean {
        val last = examDate?.minusDays(1) ?: return false
        return state.canMoveStudyTopics && (today < last || (today == last && date != today))
    }
    val syllabus = remember(pickerTopics) { pickerTopics.groupBy(RevisionTopic::subject) }
    val subject = openSubject?.takeIf(syllabus::containsKey)
    val chapters = remember(syllabus, subject) { syllabus[subject].orEmpty().groupBy(RevisionTopic::chapter) }
    val chapter = openChapter?.takeIf(chapters::containsKey)
    var editingChapter by rememberSaveable(subject, chapter) { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val removal = state.removal
    val removedLabel = stringResource(
        if (removal?.wasChapter == true) R.string.revision_plan_chapter_removed else R.string.revision_plan_topic_removed,
    )
    val undoLabel = stringResource(R.string.common_undo)
    LaunchedEffect(removal?.id) {
        if (removal != null) {
            val result = snackbar.showSnackbar(removedLabel, undoLabel, withDismissAction = true, duration = SnackbarDuration.Long)
            viewModel.finishRemoval(removal.id, undo = result == SnackbarResult.ActionPerformed)
        }
    }
    val pickerTotal = if (chapter == null) chapters.size else chapters.getValue(chapter).size
    val pickerPage = (if (chapter == null) chapterPage else topicPage)
        .coerceAtMost((pickerTotal - 1).coerceAtLeast(0) / REVISION_PICKER_PAGE_SIZE)

    LaunchedEffect(ntpcExam, examTitle) {
        if (ntpcExam != null && examTitle != null) viewModel.openNtpcSyllabus(ntpcExam, examTitle)
    }
    LaunchedEffect(state.savedPlanId) { state.savedPlanId?.let(onSaved) }
    val close: () -> Unit = {
        if (!state.busy && !state.saving) {
            when {
                state.preview != null -> { choosingExamDate = false; viewModel.editSetup() }
                editingChapter -> editingChapter = false
                chapter != null -> openChapter = null
                subject != null -> openSubject = null
                choosingExamDate -> {
                    choosingExamDate = false
                    if (studyDay == null && !showStudyDays) {
                        if (showCustomSetup) showCustomSetup = false else onBack()
                    }
                }
                choosingStudyDay -> choosingStudyDay = false
                selectingRangeTopics -> {
                    pendingRangeBounds = arrayListOf()
                    showStudyDays = returnToStudyDays
                    choosingStudyDay = showStudyDays
                }
                viewingDayDetails -> {
                    viewingDayDetails = false
                    showStudyDays = true
                }
                showStudyDays -> {
                    showStudyDays = false
                    if (returnToStudyDays || rangeDates.isNotEmpty()) {
                        studyDayKey = null
                        returnToStudyDays = false
                    }
                }
                returnToStudyDays -> showStudyDays = true
                studyDay != null -> {
                    studyDayKey = null
                    showStudyDays = false
                }
                examDate?.isAfter(today) == true && (ntpcExam != null || showCustomSetup) -> choosingExamDate = true
                showCustomSetup -> showCustomSetup = false
                else -> onBack()
            }
        }
    }
    BackHandler { close() }

    PlannerWarmClarityTheme {
        val colors = MaterialTheme.colorScheme
        val preview = state.preview
        val choosingExam = ntpcExam == null && !showCustomSetup
        val pickingExamDate = !choosingExam && (examDate?.isAfter(today) != true || choosingExamDate)
        val pickingStudyDay = !choosingExam && !pickingExamDate &&
            (choosingStudyDay || (studyDay == null && !showStudyDays && !selectingRangeTopics))
        val pickingDate = pickingStudyDay || pickingExamDate
        val dateState = when {
            preview != null -> null
            pickingStudyDay && !weekWise -> key("studyDay") {
                rememberRevisionDateState(today, studyDay, examDate)
            }
            pickingExamDate -> key("examDate") {
                val earliestExamDate = maxOf(today, state.studyDates.values.maxOrNull() ?: today).plusDays(1)
                rememberRevisionDateState(earliestExamDate, examDate)
            }
            else -> null
        }
        val pickingWeek = pickingStudyDay && weekWise
        val weekStart = weekStartKey?.let(LocalDate::parse)
        val selectedRange = if (pickingWeek && weekStart != null && examDate != null) {
            revisionStudyWeek(weekStart, today, examDate)?.takeIf { it.start == weekStart }
        } else null
        val previewHint = when {
            preview != null || state.busy -> null
            state.pendingConfirmationId != null -> R.string.revision_plan_check_save_hint
            viewingDayDetails || subject != null || pickingDate || state.loadingSyllabus -> null
            showStudyDays && state.title.isBlank() -> R.string.revision_plan_need_name
            selectingRangeTopics && pickedTopics.isEmpty() -> R.string.revision_plan_need_topics
            !selectingRangeTopics && state.studyDates.isEmpty() -> R.string.revision_plan_need_topics
            else -> null
        }
        val heading = if (preview == null) {
            examTitle?.let { state.title.ifBlank { it } } ?: stringResource(R.string.revision_plan_title)
        } else stringResource(R.string.revision_plan_preview_title)


        Scaffold(
            containerColor = colors.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconButton(
                        onClick = close,
                        enabled = !state.busy && !state.saving,
                        style = ButtonStyle.Outlined,
                        shape = CircleShape,
                    ) {
                        val backLabel = if (preview == null) R.string.common_back else R.string.revision_plan_edit
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(backLabel))
                    }
                    if (subject == null) {
                        Text(heading, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (ntpcExam != null && preview == null) {
                            RevisionActionIcon(Icons.Default.Edit, stringResource(R.string.revision_plan_edit_exam_name), !state.busy) {
                                showRenamePlan = true
                            }
                        }
                    } else {
                        Box(Modifier.weight(1f))
                        if (chapter != null) {
                            RevisionActionIcon(
                                if (editingChapter) Icons.Default.Check else Icons.Default.Edit,
                                stringResource(if (editingChapter) R.string.common_done else R.string.revision_plan_edit_chapter),
                                !state.busy,
                                active = editingChapter,
                            ) { editingChapter = !editingChapter }
                        }
                        RevisionActionIcon(
                            Icons.Default.Add,
                            stringResource(if (chapter == null) R.string.revision_plan_add_chapter else R.string.revision_plan_add_topics),
                            !state.busy,
                        ) { showAddTopics = true }
                    }
                }
            },
            bottomBar = {
                if (!choosingExam) Surface(color = colors.background) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding(), contentAlignment = Alignment.Center) {
                        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp)) {
                            val error = state.error ?: state.errorLabel?.let { stringResource(it) }
                            if (error != null) {
                                Text(error, color = colors.error, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            if (error == null && previewHint != null) {
                                Text(
                                    stringResource(previewHint),
                                    Modifier.padding(bottom = 6.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            when {
                                preview != null -> RevisionPreviewActions(
                                    saving = state.saving,
                                    canSave = preview.summary.scheduleAssigned > 0,
                                    onEdit = { choosingExamDate = false; viewModel.editSetup() },
                                    onSave = viewModel::save,
                                )
                                state.pendingConfirmationId != null -> Button(
                                    onClick = viewModel::recoverSave,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !state.busy,
                                    shape = CircleShape,
                                    buttonSize = ButtonSize.Large,
                                ) {
                                    UiText(stringResource(R.string.revision_plan_check_save))
                                }
                                viewingDayDetails && !pickingDate -> Button(
                                    onClick = { viewingDayDetails = false },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = CircleShape,
                                    buttonSize = ButtonSize.Large,
                                    style = ButtonStyle.Primary,
                                ) {
                                    UiText(stringResource(R.string.revision_plan_edit_day))
                                }
                                subject != null -> {
                                    RevisionPickerPagination(pickerPage, pickerTotal) { page ->
                                        if (chapter == null) chapterPage = page else topicPage = page
                                    }
                                    Button(
                                        onClick = {
                                            when {
                                                editingChapter -> editingChapter = false
                                                chapter != null -> openChapter = null
                                                else -> openSubject = null
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = CircleShape,
                                        buttonSize = ButtonSize.Large,
                                        style = if (chapter == null) ButtonStyle.Outlined else ButtonStyle.Primary,
                                        enabled = !state.busy,
                                    ) {
                                        UiText(
                                            stringResource(R.string.revision_plan_picker_done),
                                        )
                                    }
                                }
                                else -> {
                                    val selectedDate = dateState?.selectedDateMillis?.let(::utcDate)
                                    val actionEnabled = when {
                                        pickingWeek -> selectedRange != null
                                        pickingDate -> selectedDate != null
                                        selectingRangeTopics -> pickedTopics.isNotEmpty() &&
                                            pendingRange.start >= today && examDate != null && pendingRange.endInclusive < examDate
                                        !showStudyDays -> dayTopics.isNotEmpty() || state.studyDates.isNotEmpty()
                                        else -> state.studyDates.isNotEmpty() && state.title.isNotBlank()
                                    }
                                    Button(
                                        onClick = {
                                            when {
                                                selectedRange != null -> {
                                                    pendingRangeBounds = arrayListOf(
                                                        selectedRange.start.toString(), selectedRange.endInclusive.toString(),
                                                    )
                                                    viewModel.clearTopicSelection()
                                                    returnToStudyDays = showStudyDays
                                                    studyDayKey = null
                                                    choosingStudyDay = false
                                                    viewingDayDetails = false
                                                    showStudyDays = false
                                                }
                                                pickingStudyDay -> selectedDate?.let {
                                                    studyDayKey = it.toString()
                                                    returnToStudyDays = showStudyDays
                                                    choosingStudyDay = false
                                                    viewingDayDetails = false
                                                    showStudyDays = false
                                                }
                                                pickingExamDate -> selectedDate?.let {
                                                    viewModel.updateDate(it)
                                                    if (studyDay != null && studyDay >= it) studyDayKey = null
                                                    choosingExamDate = false
                                                }
                                                pendingRange != null -> {
                                                    if (viewModel.distributeSelectedTopics(pendingRange, today)) {
                                                        selectedRangeBounds = ArrayList(selectedRangeBounds + pendingRangeBounds)
                                                        pendingRangeBounds = arrayListOf()
                                                        showStudyDays = true
                                                    }
                                                }
                                                !showStudyDays -> showStudyDays = true
                                                else -> viewModel.buildPreview(today, manualDates = true)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = CircleShape,
                                        buttonSize = ButtonSize.Large,
                                        style = ButtonStyle.Primary,
                                        enabled = actionEnabled && !state.busy,
                                    ) {
                                        if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        val label = when {
                                            pickingDate -> R.string.common_continue
                                            selectingRangeTopics -> R.string.revision_plan_review_split
                                            showStudyDays -> R.string.revision_plan_preview
                                            else -> R.string.revision_plan_done_for_day
                                        }
                                        UiText(stringResource(label))
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                if (preview != null && examDate != null) {
                    RevisionSchedulePreview(state, examDate, onMoveTopic = { topic ->
                        topicToMove = state.studyDates.keys.firstOrNull {
                            it.subject == topic.subjectName && it.chapter == topic.chapterName && it.name == topic.topicName
                        }
                    }, canMoveFrom = ::canMoveFrom, onEditTopics = { topic ->
                        choosingExamDate = false
                        val target = state.studyDates.keys.firstOrNull {
                            it.subject == topic.subjectName && it.chapter == topic.chapterName && it.name == topic.topicName
                        }
                        studyDayKey = target?.let(state.studyDates::get)?.toString() ?: studyDayKey
                        returnToStudyDays = true
                        showStudyDays = false
                        openSubject = target?.subject
                        openChapter = target?.chapter
                        viewModel.editSetup()
                    })
                } else if (pickingDate) {
                    RevisionDateStep(
                        dateState, pickingWeek, if (pickingExamDate) 1 else 2,
                        onWeekWise = { weekWise = it },
                    ) {
                        if (examDate != null) RevisionWeekSelector(
                            today, examDate, weekStart, onSelect = { weekStartKey = it.toString() },
                        )
                    }
                } else if (showStudyDays) {
                    RevisionStudyDays(
                        state = state,
                        rangeDates = rangeDates,
                        examDate = examDate,
                        ntpc = ntpcExam != null,
                        onTitleChange = viewModel::updateTitle,
                        onEditExamDate = { choosingExamDate = true },
                        onAddDay = {
                            weekStartKey = null
                            choosingStudyDay = true
                        },
                        onEditDay = { date, hasTopics ->
                            studyDayKey = date.toString()
                            returnToStudyDays = true
                            showStudyDays = false
                            viewingDayDetails = hasTopics
                        },
                    )
                } else if (viewingDayDetails && studyDay != null) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        item {
                            PreviewDayCard(
                                date = studyDay,
                                topics = dayTopics.map { topic ->
                                    com.safarparmar.app.domain.model.studyplanner.CalendarTopicItem(
                                        topicName = topic.name,
                                        subjectName = revisionSubjectLabel(topic.subject, ntpcExam != null),
                                        chapterName = topic.chapter,
                                        subjectId = topic.subject,
                                    )
                                },
                                draftId = "study-day-detail",
                                initiallyExpanded = true,
                                dayLabel = readableDate(studyDay.toString()),
                                showMove = canMoveFrom(studyDay),
                                onTopic = { item ->
                                    val topic = dayTopics.firstOrNull {
                                        it.name == item.topicName && it.chapter == item.chapterName &&
                                            it.subject == item.subjectId
                                    }
                                    if (topic != null) {
                                        if (state.canMoveStudyTopics) {
                                            topicToMove = topic
                                        } else {
                                            viewingDayDetails = false
                                            openSubject = topic.subject
                                            openChapter = topic.chapter
                                        }
                                    }
                                },
                            )
                        }
                    }
                } else if (subject != null) {
                    RevisionSyllabusPicker(
                        subjectLabel = revisionSubjectLabel(subject, ntpcExam != null),
                        accent = revisionSubjectAccent(subject),
                        chapters = chapters,
                        chapter = chapter,
                        selected = pickedTopics,
                        studyDay = studyDay,
                        studyDates = state.studyDates,
                        page = pickerPage,
                        editing = editingChapter,
                        onRenameChapter = { showRenameChapter = true },
                        onRemoveChapter = { showRemoveChapter = true },
                        onRenameTopic = { topicToRename = it },
                        onRemoveTopic = viewModel::removeTopic,
                        onOpenChapter = { openChapter = it },
                        onToggleTopic = { topic ->
                            if (selectingRangeTopics) viewModel.toggleTopic(topic)
                            else studyDay?.let { viewModel.setStudyDayTopics(listOf(topic), it, topic !in dayTopics) }
                        },
                        onSetChapterSelected = { selected ->
                            if (selectingRangeTopics && chapter != null) {
                                viewModel.setRangeTopicsSelected(chapters.getValue(chapter), selected)
                            } else studyDay?.let { viewModel.setStudyDayTopics(chapters[chapter].orEmpty(), it, selected) }
                        },
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                    )
                } else {
                    LazyColumn(
                        state = setupListState,
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (choosingExam) {
                            items(NtpcRevisionExam.entries, key = { it.routeKey }) { exam ->
                                RevisionExamOption(exam, enabled = !state.busy, onClick = { onChooseNtpcExam(exam) })
                            }
                            item(key = "other_exam") {
                                RevisionExamOption(
                                    title = stringResource(R.string.revision_plan_other_exam),
                                    icon = Icons.Default.School,
                                    enabled = true,
                                    onClick = { showCustomSetup = true },
                                )
                            }
                            return@LazyColumn
                        }
                        item {
                            RevisionStepHeading(3, R.string.revision_plan_choose_topics)
                            if (examDate != null && !selectingRangeTopics) {
                                Button(
                                    onClick = { choosingExamDate = true },
                                    enabled = !state.busy,
                                    style = ButtonStyle.Ghost,
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    UiText(stringResource(R.string.revision_plan_exam_on, readableDate(examDate.toString())))
                                }
                            }
                        }
                        item {
                            val dateLabel = if (selectingRangeTopics) {
                                stringResource(
                                    R.string.revision_plan_week_starts,
                                    readableDate(pendingRange.start.toString()),
                                )
                            } else studyDay?.let { readableDate(it.toString()) }
                            dateLabel?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primary,
                                )
                            }
                        }
                        if (studyDay != null || selectingRangeTopics) item {
                            val chooseSourcePlan = {
                                showPlans = true
                                viewModel.loadSourcePlans()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (pickedTopics.isNotEmpty()) RevisionTopicCount(pickedTopics.size, pickerTopics.size)
                                }
                                if (state.topics.isNotEmpty()) {
                                    RevisionActionIcon(Icons.Default.Add, stringResource(R.string.revision_plan_add_topics), !state.busy) {
                                        showAddTopics = true
                                    }
                                }
                                if (ntpcExam == null && state.topics.isNotEmpty()) {
                                    RevisionActionIcon(Icons.Default.ContentCopy, stringResource(R.string.revision_plan_import), !state.busy, onClick = chooseSourcePlan)
                                }
                            }
                            if (ntpcExam == null && state.topics.isEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = chooseSourcePlan, enabled = !state.busy, style = ButtonStyle.Outlined) {
                                        Icon(Icons.Default.ContentCopy, modifier = Modifier.size(18.dp), contentDescription = null)
                                        UiText(stringResource(R.string.revision_plan_import))
                                    }
                                    Button(onClick = { showAddTopics = true }, enabled = !state.busy, style = ButtonStyle.Ghost, contentColor = colors.primary) {
                                        Icon(Icons.Default.Add, modifier = Modifier.size(18.dp), contentDescription = null)
                                        UiText(stringResource(R.string.revision_plan_add_topics))
                                    }
                                }
                            }
                        }
                        when {
                            state.loadingSyllabus || (ntpcExam != null && state.preset == null) ->
                                item { CircularProgressIndicator(Modifier.size(24.dp)) }
                            state.topics.isEmpty() && ntpcExam != null && examTitle != null && !state.syllabusLoaded -> item {
                                Text(state.syllabusError ?: stringResource(R.string.revision_plan_syllabus_unavailable))
                                Button(onClick = { viewModel.openNtpcSyllabus(ntpcExam, examTitle) }, style = ButtonStyle.Outlined) {
                                    UiText(stringResource(R.string.revision_plan_retry))
                                }
                            }
                            selectingRangeTopics && pickerTopics.isEmpty() && state.topics.isNotEmpty() -> item {
                                Text(stringResource(R.string.revision_plan_all_topics_scheduled))
                            }
                            studyDay != null || selectingRangeTopics -> items(syllabus.entries.toList(), key = { "subject_${it.key}" }) { (name, topics) ->
                                val selected = topics.count(pickedTopics::contains)
                                val chapterCount = topics.distinctBy(RevisionTopic::chapter).size
                                RevisionPickerCard(
                                    title = revisionSubjectLabel(name, ntpcExam != null),
                                    detail = if (selected > 0) stringResource(R.string.revision_plan_selected_count, selected)
                                        else pluralStringResource(R.plurals.revision_plan_picker_chapters, chapterCount, chapterCount),
                                    icon = revisionSubjectIcon(name),
                                    accent = revisionSubjectAccent(name),
                                    hasSelection = selected > 0,
                                    onClick = {
                                        openSubject = name
                                        openChapter = null
                                    },
                                    enabled = !state.busy,
                                )
                            }
                            else -> Unit
                        }
                        if (ntpcExam == null) item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = state.title,
                                    onValueChange = viewModel::updateTitle,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.revision_plan_exam_name)) },
                                    leadingIcon = { Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                    shape = MaterialTheme.shapes.large,
                                    singleLine = true,
                                    enabled = !state.busy,
                                )
                            }
                        }

                        if ((studyDay != null || selectingRangeTopics) && ntpcExam != null && state.syllabusLoaded && state.topics.isEmpty()) item {
                            Button(onClick = { showAddTopics = true }, style = ButtonStyle.Outlined) {
                                UiText(stringResource(R.string.revision_plan_add_topics))
                            }
                        }
                    }
                }
            }
        }

        val movingTopic = topicToMove
        val sourceDate = state.studyDates[movingTopic]
        if (movingTopic != null && sourceDate != null && examDate != null && state.canMoveStudyTopics) {
            val context = LocalContext.current
            val removeFromPlan = {
                viewModel.unscheduleStudyTopic(movingTopic)
                topicToMove = null
                snackbar.currentSnackbarData?.dismiss()
                snackbarScope.launch { snackbar.showSnackbar(context.getString(R.string.revision_plan_topic_unscheduled)) }
                Unit
            }
            MoveRevisionTopicDialog(
                movingTopic, sourceDate, today, examDate,
                canMove = canMoveFrom(sourceDate),
                onDismiss = { topicToMove = null },
                onRemove = removeFromPlan,
            ) { date ->
                if (viewModel.moveStudyTopic(movingTopic, date, today)) {
                    topicToMove = null
                    snackbar.currentSnackbarData?.dismiss()
                    val message = context.getString(R.string.revision_plan_topic_moved, readableDate(date.toString()))
                    snackbarScope.launch { snackbar.showSnackbar(message) }
                }
            }
        }
        if (showAddTopics) {
            AddRevisionTopicsDialog(
                subject = subject,
                chapter = chapter,
                onDismiss = { showAddTopics = false },
                onAdd = { subjectName, chapterName, topics ->
                    val targetSubject = subject ?: subjectName.ifBlank { customSubject }
                    val targetChapter = chapter ?: chapterName.ifBlank { targetSubject }
                    viewModel.addTopics(targetSubject, topics, targetChapter)
                    if (subject != null && chapter == null) {
                        openChapter = chapters.keys.firstOrNull { it.equals(targetChapter, ignoreCase = true) } ?: targetChapter
                    }
                    showAddTopics = false
                },
            )
        }
        if (showRenamePlan) {
            TextInputDialog(
                title = stringResource(R.string.revision_plan_edit_exam_name),
                label = stringResource(R.string.revision_plan_exam_name),
                initialValue = state.title.ifBlank { examTitle.orEmpty() },
                onDismiss = { showRenamePlan = false },
            ) { name ->
                viewModel.updateTitle(name)
                showRenamePlan = false
            }
        }
        if (subject != null && chapter != null) {
            val duplicateName = stringResource(R.string.revision_plan_name_conflict)
            if (showRenameChapter) {
                TextInputDialog(
                    title = stringResource(R.string.revision_plan_rename_chapter),
                    label = stringResource(R.string.revision_plan_chapter_name),
                    initialValue = chapter,
                    onDismiss = { showRenameChapter = false },
                    validationMessage = { name -> duplicateName.takeIf { state.hasChapterName(subject, chapter, name) } },
                ) { name ->
                    viewModel.renameChapter(subject, chapter, name)
                    openChapter = name
                    showRenameChapter = false
                }
            }
            if (showRemoveChapter) {
                ConfirmActionDialog(
                    title = stringResource(R.string.revision_plan_remove_chapter),
                    body = stringResource(R.string.revision_plan_remove_chapter_body, chapter),
                    onDismiss = { showRemoveChapter = false },
                ) {
                    viewModel.removeChapter(subject, chapter)
                    openChapter = null
                    showRemoveChapter = false
                }
            }
            topicToRename?.let { topic ->
                TextInputDialog(
                    title = stringResource(R.string.revision_plan_rename_topic),
                    label = stringResource(R.string.planner_topic_name),
                    initialValue = topic.name,
                    onDismiss = { topicToRename = null },
                    validationMessage = { name -> duplicateName.takeIf { state.hasTopicName(topic, name) } },
                ) { name ->
                    viewModel.renameTopic(topic, name)
                    topicToRename = null
                }
            }
        }
        if (showPlans) {
            RevisionSourceDialog(state, viewModel::loadSourcePlans, onDismiss = { showPlans = false }, onSelect = {
                showPlans = false
                viewModel.importFromPlan(it.id)
            })
        }
    }
}

@Composable
internal fun RevisionPreviewActions(saving: Boolean, canSave: Boolean, onEdit: () -> Unit, onSave: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = onEdit,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            enabled = !saving,
            style = ButtonStyle.Outlined,
            shape = CircleShape,
            buttonSize = ButtonSize.Large,
        ) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            UiText(stringResource(R.string.revision_plan_edit_settings))
        }
        Button(
            onClick = onSave,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            enabled = !saving && canSave,
            style = ButtonStyle.Primary,
            shape = CircleShape,
            buttonSize = ButtonSize.Large,
        ) {
            if (saving) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.primary)
            } else {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            UiText(stringResource(R.string.revision_plan_save))
        }
    }
}

@Composable
private fun RevisionExamOption(exam: NtpcRevisionExam, enabled: Boolean, onClick: () -> Unit) {
    RevisionExamOption(stringResource(exam.title), Icons.Default.Train, enabled, onClick)
}

@Composable
private fun RevisionExamOption(title: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        enabled = enabled,
        style = ButtonStyle.Outlined,
        shape = MaterialTheme.shapes.large,
    ) {
        Icon(icon, modifier = Modifier.size(19.dp), contentDescription = null, tint = colors.primary)
        UiText(title, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, modifier = Modifier.size(18.dp), contentDescription = null, tint = colors.primary)
    }
}

@Composable
private fun RevisionTopicCount(kept: Int, total: Int) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.revision_plan_topic_count_description, kept, total)
    Surface(shape = CircleShape, color = colors.primaryContainer) {
        Text(
            stringResource(R.string.revision_plan_selected_count, kept),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).clearAndSetSemantics {
                contentDescription = description
            },
            style = MaterialTheme.typography.labelMedium,
            color = colors.onPrimaryContainer,
        )
    }
}

@Composable
private fun RevisionActionIcon(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    SafarComposablesTooltip(
        enabled = enabled,
        panel = { TooltipPanel { UiText(label) } },
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp),
            enabled = enabled,
            style = if (active) ButtonStyle.Primary else ButtonStyle.Outlined,
            shape = CircleShape,
            contentColor = if (active) colors.onPrimary else colors.primary,
        ) {
            Icon(icon, modifier = Modifier.size(19.dp), contentDescription = label)
        }
    }
}

@Composable
private fun RevisionStepHeading(step: Int, title: Int) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.revision_plan_step, step), style = MaterialTheme.typography.labelLarge, color = colors.primary)
        LinearProgressIndicator(progress = { step / 3f }, modifier = Modifier.fillMaxWidth().height(4.dp))
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RevisionDateStep(
    state: DatePickerState?,
    pickingWeek: Boolean,
    step: Int,
    onWeekWise: (Boolean) -> Unit,
    weekSelector: @Composable () -> Unit,
) {
    val studyDay = step == 2
    Column(
        Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RevisionStepHeading(step, if (studyDay) R.string.revision_plan_choose_study_dates else R.string.revision_plan_exam_date)
            if (studyDay) {
                val labels = listOf(R.string.revision_plan_day_wise, R.string.revision_plan_week_wise)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    labels.forEachIndexed { index, label ->
                        val isWeek = index == 1
                        SegmentedButton(
                            selected = pickingWeek == isWeek,
                            onClick = { onWeekWise(isWeek) },
                            shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                            label = { Text(stringResource(label)) },
                        )
                    }
                }
            }
            Text(
                stringResource(when {
                    pickingWeek -> R.string.revision_plan_week_hint
                    studyDay -> R.string.revision_plan_study_day_hint
                    else -> R.string.revision_plan_exam_date_first_hint
                }),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (pickingWeek) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { weekSelector() }
        } else if (state != null) {
            Surface(
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().align(Alignment.CenterHorizontally),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
            ) {
                DatePicker(state = state, title = null, headline = null, showModeToggle = false)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberRevisionDateState(first: LocalDate, current: LocalDate?, before: LocalDate? = null): DatePickerState {
    val selected = current?.takeIf { it >= first && (before == null || it < before) }
    val selectedMillis = selected?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
    val monthMillis = (selected ?: first).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    return rememberDatePickerState(
        initialSelectedDateMillis = selectedMillis,
        initialDisplayedMonthMillis = monthMillis,
        selectableDates = rememberRevisionSelectableDates(first, before),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberRevisionSelectableDates(first: LocalDate, before: LocalDate?): SelectableDates =
    remember(first, before) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = utcDate(utcTimeMillis)
                return date >= first && (before == null || date < before)
            }
            override fun isSelectableYear(year: Int): Boolean = year >= first.year && (before == null || year <= before.year)
        }
    }

internal fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoveRevisionTopicDialog(
    topic: RevisionTopic,
    source: LocalDate,
    today: LocalDate,
    examDate: LocalDate,
    canMove: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onMove: (LocalDate) -> Unit,
) {
    if (!canMove) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(topic.name) },
            confirmButton = { RemoveScheduledTopicButton(onRemove) },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            },
        )
        return
    }
    val picker = rememberRevisionDateState(today, source, examDate)
    val destination = picker.selectedDateMillis?.let(::utcDate)?.takeIf {
        it != source && it >= today && it < examDate
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { destination?.let(onMove) },
                enabled = destination != null,
            ) { Text(stringResource(R.string.common_move)) }
        },
        dismissButton = {
            RemoveScheduledTopicButton(onRemove)
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    ) {
        DatePicker(
            state = picker,
            title = {
                Column(Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp)) {
                    Text(stringResource(R.string.revision_plan_move_topic), style = MaterialTheme.typography.titleLarge)
                    Text(topic.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            },
            headline = null,
            showModeToggle = false,
        )
    }
}

@Composable
private fun RemoveScheduledTopicButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(stringResource(R.string.revision_plan_remove_from_plan), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun AddRevisionTopicsDialog(
    subject: String?,
    chapter: String?,
    onDismiss: () -> Unit,
    onAdd: (String, String, String) -> Unit,
) {
    var subjectName by rememberSaveable { mutableStateOf("") }
    var chapterName by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    val addingChapter = subject != null && chapter == null
    val title = stringResource(if (addingChapter) R.string.revision_plan_add_chapter else R.string.revision_plan_add_topics)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (subject == null) {
                    OutlinedTextField(
                        value = subjectName,
                        onValueChange = { subjectName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.revision_plan_subject_optional)) },
                        singleLine = true,
                    )
                }
                if (chapter == null) {
                    OutlinedTextField(
                        value = chapterName,
                        onValueChange = { chapterName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(stringResource(if (addingChapter) R.string.revision_plan_chapter_name else R.string.revision_plan_chapter_optional))
                        },
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.revision_plan_paste_hint)) },
                    minLines = 3,
                    maxLines = 6,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(subjectName.trim(), chapterName.trim(), text) },
                enabled = text.isNotBlank() && (!addingChapter || chapterName.isNotBlank()),
                style = ButtonStyle.Primary,
            ) {
                UiText(title)
            }
        },
        dismissButton = {
            Button(onClick = onDismiss, style = ButtonStyle.Ghost) { UiText(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun RevisionSourceDialog(
    state: RevisionPlanState,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (StudyPlan) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.revision_plan_import)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.revision_plan_import_tip))
                when {
                    state.sourcePlansLoading -> CircularProgressIndicator(Modifier.size(24.dp))
                    state.sourcePlansError != null -> {
                        Text(state.sourcePlansError, color = MaterialTheme.colorScheme.error)
                        Button(onClick = onRetry, style = ButtonStyle.Outlined) {
                            UiText(stringResource(R.string.revision_plan_retry))
                        }
                    }
                    state.sourcePlans.isEmpty() -> Text(stringResource(R.string.revision_plan_no_sources))
                    else -> LazyColumn(Modifier.heightIn(max = 260.dp)) {
                        items(state.sourcePlans, key = { it.id }) { plan ->
                            Button(onClick = { onSelect(plan) }, modifier = Modifier.fillMaxWidth(), style = ButtonStyle.Ghost) {
                                UiText(plan.title)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, style = ButtonStyle.Ghost) { UiText(stringResource(R.string.common_cancel)) }
        },
    )
}
