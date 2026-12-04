package com.safarparmar.app.ui.studyplanner.revision

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Icon
import com.composables.ui.components.Tab
import com.composables.ui.components.TabList
import com.composables.ui.components.TabPanel
import com.composables.ui.components.Tabs
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.logic.isMissed
import com.safarparmar.app.ui.studyplanner.logic.parsePlannerDate
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import com.safarparmar.app.ui.studyplanner.logic.todayKey
import java.time.LocalDate

private enum class RevisionCalendarTab(val label: Int) {
    LOG(R.string.revision_plan_log),
    CALENDAR(R.string.planner_warm_calendar),
}

@Composable
internal fun RevisionCalendarViews(plan: StudyPlan, openMissedTopics: Boolean, calendar: @Composable () -> Unit) {
    var selected by rememberSaveable(plan.id) { mutableStateOf(RevisionCalendarTab.LOG) }
    LaunchedEffect(openMissedTopics) {
        if (openMissedTopics) selected = RevisionCalendarTab.CALENDAR
    }
    Tabs(
        selectedTab = selected,
        onSelectedTabChange = { selected = it },
        orderedTabs = RevisionCalendarTab.entries,
    ) {
        Column(Modifier.fillMaxSize()) {
            TabList(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                RevisionCalendarTab.entries.forEach { tab ->
                    Tab(key = tab, modifier = Modifier.weight(1f), text = { UiText(stringResource(tab.label)) })
                }
            }
            TabPanel(RevisionCalendarTab.LOG, modifier = Modifier.weight(1f)) { RevisionLog(plan) }
            TabPanel(RevisionCalendarTab.CALENDAR, modifier = Modifier.weight(1f)) { calendar() }
        }
    }
}

@Composable
internal fun RevisionSchedulePreview(state: RevisionPlanState, examDate: LocalDate) {
    val preview = state.preview ?: return
    val summary = preview.summary
    val colors = MaterialTheme.colorScheme
    val days = remember(preview) { preview.calendarPreview.toSortedMap().filterValues { it.isNotEmpty() } }
    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(state.title, style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
                    Text(stringResource(R.string.revision_plan_coverage, summary.scheduleAssigned, summary.totalTopics),
                        style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
                    Text(stringResource(R.string.revision_plan_before_exam, readableDate(examDate.toString())),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
                }
            }
        }
        if (summary.scheduleSkipped > 0 || summary.scheduleAssigned == 0) {
            item {
                Text(
                    if (summary.scheduleAssigned == 0) stringResource(R.string.revision_plan_no_days) else
                        stringResource(R.string.revision_plan_unscheduled, summary.scheduleSkipped),
                    color = colors.error,
                )
            }
        }
        items(days.entries.toList(), key = { it.key }) { (date, topics) ->
            RevisionDayCard(date) {
                topics.forEachIndexed { index, topic ->
                    if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                    RevisionScheduleRow(topic.topicName, topic.subjectName, status = null)
                }
            }
        }
    }
}

@Composable
private fun RevisionLog(plan: StudyPlan) {
    val days = remember(plan.subjects) {
        plan.flattenTopics().mapNotNull { ref ->
            parsePlannerDate(ref.topic.plannedDate ?: ref.topic.originalPlannedDate)?.toString()?.let { it to ref }
        }.groupBy({ it.first }, { it.second }).toSortedMap().entries.toList()
    }
    val today = todayKey()
    val startIndex = remember(plan.id, today, days) {
        val upcoming = days.indexOfFirst { it.key >= today }
        if (upcoming >= 0) upcoming else days.indices.lastOrNull() ?: 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        LazyColumn(
            state = listState,
            modifier = Modifier.widthIn(max = 660.dp).fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (days.isEmpty()) item { Text(stringResource(R.string.revision_plan_log_empty)) }
            items(days, key = { it.key }) { (date, topics) ->
                RevisionDayCard(date) {
                    topics.forEachIndexed { index, ref ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        RevisionScheduleRow(ref.topic.name, ref.subject.name, ref.topic.status, ref.topic.isMissed(today))
                    }
                    if (isNtpcRevisionPreset(plan.revisionPreset) &&
                        topics.any { it.subject.name == NTPC_GENERAL_AWARENESS }
                    ) {
                        RevisionResourceButton()
                    }
                }
            }
        }
    }
}

@Composable
internal fun RevisionTodayActions(showResource: Boolean, onOpenLog: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onOpenLog, style = ButtonStyle.Outlined, shape = CircleShape) {
            Icon(Icons.Default.CalendarMonth, modifier = Modifier.size(18.dp), contentDescription = null)
            UiText(stringResource(R.string.revision_plan_log))
        }
    }
    if (showResource) RevisionResourceButton()
}

@Composable
private fun RevisionResourceButton() {
    val uriHandler = LocalUriHandler.current
    var failed by remember { mutableStateOf(false) }
    Button(onClick = {
        failed = try {
            uriHandler.openUri("https://www.youtube.com/@ParmarSSC")
            false
        } catch (_: ActivityNotFoundException) {
            true
        } catch (_: IllegalArgumentException) {
            true
        }
    }, style = ButtonStyle.Ghost, contentColor = MaterialTheme.colorScheme.primary) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, modifier = Modifier.size(16.dp), contentDescription = null)
        UiText(stringResource(R.string.revision_plan_resource))
    }
    if (failed) Text(stringResource(R.string.revision_plan_link_unavailable), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun RevisionDayCard(date: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(readableDate(date), style = MaterialTheme.typography.titleMedium, color = colors.primary)
            }
            HorizontalDivider(color = colors.outlineVariant)
            content()
        }
    }
}

@Composable
private fun RevisionScheduleRow(name: String, subject: String, status: TopicStatus?, missed: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(subject, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (status != null) {
            val label = when {
                status.isStudied -> R.string.revision_plan_log_done
                missed -> R.string.revision_plan_log_missed
                else -> R.string.revision_plan_log_pending
            }
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium,
                color = if (status.isStudied) colors.secondary else colors.onSurfaceVariant)
        }
    }
}
