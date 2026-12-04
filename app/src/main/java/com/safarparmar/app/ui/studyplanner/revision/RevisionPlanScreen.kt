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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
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
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import com.safarparmar.app.ui.studyplanner.logic.todayKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun RevisionPlanScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: RevisionPlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = LocalDate.parse(todayKey())
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showAddTopics by rememberSaveable { mutableStateOf(false) }
    var showPlans by rememberSaveable { mutableStateOf(false) }
    var showRestDays by rememberSaveable { mutableStateOf(false) }
    val customSubject = stringResource(R.string.revision_plan_custom_subject)
    val examDate = state.examDate

    LaunchedEffect(state.savedPlanId) { state.savedPlanId?.let(onSaved) }
    val close: () -> Unit = {
        if (!state.busy && !state.saving) {
            if (state.preview != null) viewModel.editSetup() else onBack()
        }
    }
    BackHandler { close() }

    PlannerWarmClarityTheme {
        val colors = MaterialTheme.colorScheme
        val preview = state.preview
        val heading = if (preview == null) R.string.revision_plan_title else R.string.revision_plan_preview

        Scaffold(
            containerColor = colors.background,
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
                    Text(stringResource(heading), style = MaterialTheme.typography.titleLarge)
                }
            },
            bottomBar = {
                Surface(color = colors.background) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding(), contentAlignment = Alignment.Center) {
                        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp)) {
                            val error = state.error ?: state.errorLabel?.let { stringResource(it) }
                            if (error != null) {
                                Text(error, color = colors.error, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            Button(
                                onClick = { if (preview == null) viewModel.buildPreview(today) else viewModel.save() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                                buttonSize = ButtonSize.Large,
                                style = ButtonStyle.Primary,
                                enabled = if (preview == null) state.canPreview(today) else
                                    !state.saving && preview.summary.scheduleAssigned > 0,
                            ) {
                                if (state.busy || state.saving) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.primary)
                                }
                                UiText(stringResource(if (preview == null) R.string.revision_plan_preview else R.string.revision_plan_save))
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                if (preview != null && examDate != null) {
                    RevisionSchedulePreview(state, examDate)
                } else {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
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
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Button(
                                        onClick = { showDatePicker = true },
                                        modifier = Modifier.align(Alignment.CenterVertically).heightIn(min = 48.dp),
                                        enabled = !state.busy,
                                        shape = CircleShape,
                                        style = ButtonStyle.Outlined,
                                    ) {
                                        Icon(
                                            Icons.Default.CalendarMonth,
                                            modifier = Modifier.size(19.dp),
                                            contentDescription = if (examDate == null) null else stringResource(R.string.revision_plan_exam_date),
                                        )
                                        UiText(if (examDate == null) stringResource(R.string.revision_plan_exam_date) else readableDate(examDate.toString()))
                                    }
                                    if (state.provisionalDate) {
                                        Text(
                                            stringResource(R.string.revision_plan_date_provisional),
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        if (state.preset == null) {
                            items(NtpcRevisionPreset.entries.filter { today <= it.availableThrough }, key = { it.id }) { preset ->
                                val presetTitle = stringResource(preset.titleRes)
                                Button(
                                    onClick = { viewModel.applyNtpcPreset(preset, presetTitle, today) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    enabled = !state.busy,
                                    style = ButtonStyle.Outlined,
                                    shape = MaterialTheme.shapes.large,
                                    contentColor = colors.primary,
                                ) {
                                    Icon(Icons.Default.Train, modifier = Modifier.size(19.dp), contentDescription = null)
                                    UiText(presetTitle, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.Add, modifier = Modifier.size(19.dp), contentDescription = stringResource(R.string.revision_plan_use_preset, presetTitle))
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(R.string.revision_plan_topics), style = MaterialTheme.typography.titleLarge)
                                    if (state.topics.isNotEmpty()) RevisionTopicCount(state.topics.size - state.excluded.size, state.topics.size)
                                }
                                if (state.topics.isNotEmpty()) {
                                    RevisionActionIcon(Icons.Default.Add, stringResource(R.string.revision_plan_add_topics), !state.busy) {
                                        showAddTopics = true
                                    }
                                }
                                RevisionActionIcon(Icons.Default.ContentCopy, stringResource(R.string.revision_plan_import), !state.busy) {
                                    showPlans = true
                                    viewModel.loadSourcePlans()
                                }
                            }
                            if (state.topics.isEmpty()) {
                                Button(
                                    onClick = { showAddTopics = true },
                                    enabled = !state.busy,
                                    style = ButtonStyle.Ghost,
                                    contentColor = colors.primary,
                                ) {
                                    Icon(Icons.Default.Add, modifier = Modifier.size(18.dp), contentDescription = null)
                                    UiText(stringResource(R.string.revision_plan_add_topics))
                                }
                            }
                        }
                        items(state.topics.groupBy(RevisionTopic::subject).entries.toList(), key = { it.key }) { (subject, topics) ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(subject, style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    topics.forEach { topic ->
                                        RevisionChoice(
                                            label = topic.name,
                                            checked = topic !in state.excluded,
                                            onToggle = { viewModel.toggleTopic(topic) },
                                            crossOut = true,
                                            enabled = !state.busy,
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            RevisionPace(
                                dailyGoal = state.dailyGoal,
                                offDays = state.offDays,
                                showRestDays = showRestDays,
                                enabled = !state.busy,
                                onGoalChange = viewModel::updatePace,
                                onShowRestDays = { showRestDays = !showRestDays },
                                onToggleRestDay = viewModel::toggleRestDay,
                            )
                        }
                    }
                }
            }
        }

        if (showDatePicker) {
            RevisionDatePicker(today, examDate, onDismiss = { showDatePicker = false }, onSelect = {
                viewModel.updateDate(it)
                showDatePicker = false
            })
        }
        if (showAddTopics) {
            AddRevisionTopicsDialog(onDismiss = { showAddTopics = false }, onAdd = { subject, topics ->
                viewModel.addTopics(subject.ifBlank { customSubject }, topics)
                showAddTopics = false
            })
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
private fun RevisionTopicCount(kept: Int, total: Int) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.revision_plan_topic_count_description, kept, total)
    Surface(shape = CircleShape, color = colors.primaryContainer) {
        Text(
            stringResource(R.string.revision_plan_topic_count, kept, total),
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
private fun RevisionChoice(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean,
    crossOut: Boolean = false,
    accessibleLabel: String = label,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (checked) colors.primaryContainer else colors.surface,
        border = BorderStroke(1.dp, if (checked) colors.primary.copy(alpha = 0.24f) else colors.outlineVariant),
    ) {
        Row(
            Modifier.heightIn(min = 48.dp)
                .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (crossOut && !checked) {
                Icon(Icons.Default.Close, modifier = Modifier.size(16.dp), contentDescription = null, tint = colors.onSurfaceVariant)
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (checked) colors.onPrimaryContainer else colors.onSurfaceVariant,
                textDecoration = if (crossOut && !checked) TextDecoration.LineThrough else null,
                modifier = if (accessibleLabel == label) Modifier else Modifier.clearAndSetSemantics {
                    contentDescription = accessibleLabel
                },
            )
        }
    }
}

@Composable
private fun RevisionPace(
    dailyGoal: Int,
    offDays: Set<Int>,
    showRestDays: Boolean,
    enabled: Boolean,
    onGoalChange: (Int) -> Unit,
    onShowRestDays: () -> Unit,
    onToggleRestDay: (Int) -> Unit,
) {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    pluralStringResource(R.plurals.revision_plan_pace_value, dailyGoal, dailyGoal),
                    Modifier.align(Alignment.CenterVertically).padding(start = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RevisionActionIcon(Icons.Default.Remove, stringResource(R.string.revision_plan_pace_less), enabled && dailyGoal > 1) {
                        onGoalChange(dailyGoal - 1)
                    }
                    RevisionActionIcon(Icons.Default.Add, stringResource(R.string.revision_plan_pace_more), enabled && dailyGoal < 30) {
                        onGoalChange(dailyGoal + 1)
                    }
                    val restLabel = if (offDays.isEmpty()) stringResource(R.string.revision_plan_rest_days) else
                        stringResource(R.string.revision_plan_rest_days_count, offDays.size)
                    RevisionActionIcon(Icons.Default.EventBusy, restLabel, enabled, active = showRestDays || offDays.isNotEmpty(), onClick = onShowRestDays)
                }
            }
            if (showRestDays) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val key = day.value % 7
                        RevisionChoice(
                            label = day.getDisplayName(TextStyle.SHORT, locale),
                            checked = key in offDays,
                            onToggle = { onToggleRestDay(key) },
                            enabled = enabled && (key in offDays || offDays.size < 6),
                            accessibleLabel = day.getDisplayName(TextStyle.FULL, locale),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RevisionDatePicker(
    today: LocalDate,
    examDate: LocalDate?,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val start = remember(examDate, today) {
        (examDate?.takeIf { it.isAfter(today) } ?: today.plusDays(1)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    }
    val allowedDates = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcDate(utcTimeMillis).isAfter(today)
            override fun isSelectableYear(year: Int): Boolean = year >= today.year
        }
    }
    val state = rememberDatePickerState(initialSelectedDateMillis = start, selectableDates = allowedDates)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = { state.selectedDateMillis?.let { onSelect(utcDate(it)) } },
                enabled = state.selectedDateMillis != null, style = ButtonStyle.Primary) {
                UiText(stringResource(R.string.revision_plan_use_date))
            }
        },
        dismissButton = {
            Button(onClick = onDismiss, style = ButtonStyle.Ghost) { UiText(stringResource(R.string.common_cancel)) }
        },
    ) { DatePicker(state = state) }
}

private fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate()

@Composable
private fun AddRevisionTopicsDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var subject by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.revision_plan_add_topics)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.revision_plan_subject_optional)) },
                    singleLine = true,
                )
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
            Button(onClick = { onAdd(subject.trim(), text) }, enabled = text.isNotBlank(), style = ButtonStyle.Primary) {
                UiText(stringResource(R.string.revision_plan_add_topics))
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
