package com.safarparmar.app.ui.studyplanner.revision

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Icon
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.PlannerSection
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.studyplanner.StudyPlannerViewModel
import com.safarparmar.app.ui.studyplanner.components.PlannerWarmClarityTheme
import com.safarparmar.app.ui.studyplanner.logic.parsePlannerDate
import com.safarparmar.app.ui.studyplanner.logic.plannerDay
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.screens.CalendarTab
import java.time.LocalDate
import java.time.ZoneId

internal object RrbRevisionWindow {
    private val india = ZoneId.of("Asia/Kolkata")
    private val graduateLastDay = LocalDate.of(2026, 12, 31)
    // Provisional campaign cutoff for the first week of January.
    private val undergraduateLastDay = LocalDate.of(2027, 1, 7)

    fun isOpen(exam: NtpcRevisionExam, date: LocalDate = LocalDate.now(india)): Boolean =
        date <= if (exam == NtpcRevisionExam.GRADUATE) graduateLastDay else undergraduateLastDay
}

@Composable
internal fun RevisionPlannerScreen(
    planId: String?,
    dark: Boolean,
    onBack: () -> Unit,
    onOpenPlan: (String) -> Unit,
    onChooseExam: (NtpcRevisionExam) -> Unit,
    viewModel: StudyPlannerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val plan = state.selectedPlan?.takeIf { it.id == planId && it.revisionPlan == true }
    var showDetails by rememberSaveable(planId, state.section) { mutableStateOf(false) }
    BackHandler(enabled = showDetails) { showDetails = false }
    PlannerWarmClarityTheme(dark) {
        if (planId == null) {
            RevisionPlannerLanding(
                savedPlans = state.plans,
                loading = state.loading,
                error = state.error,
                dark = dark,
                onBack = onBack,
                onChooseExam = onChooseExam,
                onOpenPlan = onOpenPlan,
                onRetry = viewModel::refreshPlans,
            )
            return@PlannerWarmClarityTheme
        }
        val colors = MaterialTheme.colorScheme
        Scaffold(
            containerColor = colors.background,
            topBar = {
                val title = when {
                    !showDetails -> R.string.revision_planner_nav
                    state.section == PlannerSection.CALENDAR -> R.string.revision_plan_log
                    else -> R.string.revision_progress_by_subject
                }
                RevisionPlannerToolbar(title, onBack = { if (showDetails) showDetails = false else onBack() })
            },
            bottomBar = {
                if (plan != null) RevisionBottomBar(state.section, viewModel::setSection)
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                if (plan != null) {
                    when (state.section) {
                        PlannerSection.CALENDAR -> if (showDetails) RevisionLog(plan) else {
                            CalendarTab(plan, state, viewModel, onOpenRevisionLog = { showDetails = true })
                        }
                        PlannerSection.INSIGHTS -> if (showDetails) RevisionSubjectDetails(plan) else {
                            RevisionProgressScreen(
                                plan, onOpenToday = { viewModel.setSection(PlannerSection.PLAN) },
                                onOpenDetails = { showDetails = true },
                            )
                        }
                        else -> RevisionTodayChecklist(plan, viewModel, state.mutating, state.error)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when {
                            state.loading -> item { CircularProgressIndicator() }
                            else -> item {
                                Text(state.error ?: stringResource(R.string.revision_planner_load_error))
                                Button(
                                    onClick = { viewModel.openPlan(planId) },
                                    style = ButtonStyle.Outlined,
                                ) { UiText(stringResource(R.string.revision_plan_retry)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevisionBottomBar(selected: PlannerSection, onSelect: (PlannerSection) -> Unit) {
    val tabs = listOf(
        Triple(PlannerSection.PLAN, Icons.Default.Today, R.string.planner_warm_today),
        Triple(PlannerSection.CALENDAR, Icons.Default.CalendarMonth, R.string.planner_warm_calendar),
        Triple(PlannerSection.INSIGHTS, Icons.Default.BarChart, R.string.planner_warm_progress),
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        tabs.forEach { (section, icon, label) ->
            NavigationBarItem(
                selected = section == selected,
                onClick = { onSelect(section) },
                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) },
                label = { Text(stringResource(label), maxLines = 1) },
            )
        }
    }
}

@Composable
private fun RevisionTodayChecklist(plan: StudyPlan, viewModel: StudyPlannerViewModel, busy: Boolean, error: String?) {
    val today = LocalDate.parse(rememberRevisionToday())
    val day = remember(plan, today) { plan.plannerDay(today) }
    val scheduled = remember(plan.subjects, today) { revisionTopicsScheduledFor(plan.flattenTopics(), today.toString()) }
    val displayed = remember(day, scheduled) { (scheduled + day.studies).distinctBy { it.topic.id } }
    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { RevisionExamHeading(plan.title, parsePlannerDate(plan.examDate)) }
        if (error != null) item { Text(error, color = MaterialTheme.colorScheme.error) }
        item { RevisionSectionHeading(stringResource(R.string.revision_planner_today), revisionShortDate(today)) }
        if (scheduled.isNotEmpty()) item {
            val done = scheduled.count { it.topic.status.isStudied }
            Text(stringResource(R.string.planner_ready_topics_done, done, scheduled.size), style = MaterialTheme.typography.titleSmall)
            if (done == scheduled.size && day.pendingReviews.isEmpty()) {
                Text(stringResource(R.string.revision_progress_day_complete), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (displayed.isEmpty() && day.pendingReviews.isEmpty() && day.completedReviews.isEmpty()) item {
            Text(stringResource(R.string.revision_planner_nothing_today))
        }
        items(displayed, key = { "topic-${it.topic.id}" }) { ref ->
            val done = ref.topic.status.isStudied
            RevisionTask(ref.topic.name, ref.subject.name, done, !busy && ref.topic.status != TopicStatus.REVISION_NEEDED) {
                viewModel.updateTopic(ref.topic.id, status = if (done) TopicStatus.TODO else TopicStatus.DONE)
            }
        }
        if (day.pendingReviews.isNotEmpty() || day.completedReviews.isNotEmpty()) item {
            RevisionSectionHeading(stringResource(R.string.revision_planner_follow_ups), null)
        }
        items(day.pendingReviews, key = { "pending-${it.ref.topic.id}-${it.date}" }) { review ->
            RevisionTask(review.ref.topic.name, review.ref.subject.name, false, !busy) {
                viewModel.completeRevisionSession(review.ref.topic.id, review.date)
            }
        }
        items(day.completedReviews, key = { "done-${it.ref.topic.id}-${it.date}" }) { review ->
            RevisionTask(review.ref.topic.name, review.ref.subject.name, true, !busy) {
                viewModel.uncompleteRevisionSession(review.ref.topic.id, review.date)
            }
        }
        if (day.missed.isNotEmpty()) item {
            RevisionSectionHeading(stringResource(R.string.revision_plan_log_missed), null)
        }
        items(day.missed, key = { "missed-${it.topic.id}" }) { ref ->
            RevisionTask(ref.topic.name, ref.subject.name, false, !busy) {
                viewModel.updateTopic(ref.topic.id, status = TopicStatus.DONE)
            }
        }
    }
}

@Composable
private fun RevisionTask(title: String, subject: String, done: Boolean, enabled: Boolean, onChange: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp)
                .toggleable(done, enabled = enabled, role = Role.Checkbox, onValueChange = { onChange() })
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = done, onCheckedChange = null, enabled = enabled)
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subject, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
