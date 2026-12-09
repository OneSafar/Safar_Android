package com.safarparmar.app.ui.studyplanner.revision

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Icon
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.studyplanner.logic.TopicRef
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.logic.isMissed
import com.safarparmar.app.ui.studyplanner.logic.parsePlannerDate
import com.safarparmar.app.ui.theme.RoyalPurple
import com.safarparmar.app.ui.theme.RoyalPurpleSoft
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class RevisionProgress(
    val total: Int,
    val done: Int,
    val todayLeft: Int,
    val studyDaysLeft: Int,
    val overdue: Int = 0,
    val undated: Int = 0,
    val followUpsLeft: Int = 0,
) {
    val remaining get() = total - done
    val fraction get() = if (total == 0) 0f else done.toFloat() / total
    val percent get() = if (total == 0) 0 else (done.toLong() * 100 / total).toInt()
}

internal data class RevisionCompletionCount(val done: Int, val total: Int) {
    val fraction get() = if (total == 0) 0f else done.toFloat() / total
    val percent get() = if (total == 0) 0 else (done.toLong() * 100 / total).toInt()
}

private fun StudyTopic.pendingRevisionDates(): Set<LocalDate> {
    if (status != TopicStatus.REVISION_NEEDED) return emptySet()
    val completed = (revisionCompletedDates.orEmpty() +
        revisionCompletionLog.orEmpty().map { it.sessionDate }).mapNotNull(::parsePlannerDate).toSet()
    return revisionReminderDates.mapNotNull(::parsePlannerDate).toSet().minus(completed)
}

private fun StudyTopic.isRevisionComplete() = status.isStudied && pendingRevisionDates().isEmpty()

internal fun revisionSubjectProgress(refs: List<TopicRef>): RevisionCompletionCount =
    RevisionCompletionCount(refs.count { it.topic.isRevisionComplete() }, refs.size)

internal fun StudyPlan.revisionSubjects(): Map<String, List<TopicRef>> {
    val ntpc = NtpcRevisionExam.entries.any { it.presetId == revisionPreset }
    return flattenTopics().groupBy { ref ->
        val name = ref.subject.name
        if (ntpc && (name.startsWith("General Awareness") || name == "General Science" || name == "Current Affairs")) {
            "General Awareness"
        } else name
    }
}

internal fun revisionTopicsScheduledFor(refs: List<TopicRef>, date: String): List<TopicRef> =
    refs.filter { (_, _, topic) ->
        val studyDate = if (topic.status == TopicStatus.REVISION_NEEDED) topic.originalPlannedDate ?: topic.plannedDate
            else topic.plannedDate
        parsePlannerDate(studyDate)?.toString() == date
    }

internal fun revisionProgress(refs: List<TopicRef>, today: String): RevisionProgress {
    val pendingFirstPass = refs.filterNot { it.topic.status.isStudied }
    val pendingFollowUps = refs.map { it.topic.pendingRevisionDates() }.filter { it.isNotEmpty() }
    val firstPassDates = pendingFirstPass.mapNotNull { parsePlannerDate(it.topic.plannedDate)?.toString() }
    val followUpDates = pendingFollowUps.flatten().map { it.toString() }
    val scheduledDates = firstPassDates + followUpDates
    return RevisionProgress(
        total = refs.size,
        done = refs.size - pendingFirstPass.size - pendingFollowUps.size,
        todayLeft = firstPassDates.count { it == today } + followUpDates.count { it <= today },
        studyDaysLeft = scheduledDates.filter { it >= today }.toSet().size,
        overdue = pendingFirstPass.count { it.topic.isMissed(today) } + followUpDates.count { it < today },
        undated = pendingFirstPass.count { parsePlannerDate(it.topic.plannedDate) == null && !it.topic.isMissed(today) },
        followUpsLeft = followUpDates.size,
    )
}

@Composable
internal fun RevisionProgressScreen(
    plan: StudyPlan,
    onOpenToday: () -> Unit,
    onOpenDetails: () -> Unit,
    today: String = rememberRevisionToday(),
) {
    val refs = remember(plan.subjects) { plan.flattenTopics() }
    val progress = remember(refs, today) { revisionProgress(refs, today) }
    val day = remember(refs, today) {
        val scheduled = revisionTopicsScheduledFor(refs, today)
        RevisionCompletionCount(scheduled.count { it.topic.status.isStudied }, scheduled.size)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { RevisionExamHeading(plan.title, parsePlannerDate(plan.examDate)) }
            item { RevisionProgressSummary(progress, plan.id, onOpenDetails) }
            item { RevisionTodayCard(today, day, progress.todayLeft, onOpenToday) }
        }
    }
}

@Composable
private fun RevisionProgressSummary(progress: RevisionProgress, planId: String, onOpenDetails: () -> Unit) {
    var target by remember(planId) { mutableFloatStateOf(0f) }
    LaunchedEffect(planId, progress.fraction) { target = progress.fraction }
    val animatedProgress by animateFloatAsState(target, tween(650), label = "Revision progress")
    Surface(onClick = onOpenDetails, color = RoyalPurple, contentColor = Color.White, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.padding(end = 12.dp)) {
                    Text(stringResource(R.string.revision_plan_complete), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.revision_plan_percent, progress.percent),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(R.string.planner_ready_topics_done, progress.done, progress.total), style = MaterialTheme.typography.bodyMedium)
                    if (progress.followUpsLeft > 0) {
                        Text(
                            pluralStringResource(R.plurals.revision_plan_follow_ups_left, progress.followUpsLeft, progress.followUpsLeft),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (progress.overdue > 0) {
                        Text(stringResource(R.string.revision_plan_overdue_count, progress.overdue), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (progress.undated > 0) {
                        Text(stringResource(R.string.revision_plan_undated_count, progress.undated), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        pluralStringResource(R.plurals.revision_plan_study_days_left, progress.studyDaysLeft, progress.studyDaysLeft),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = RoyalPurpleSoft,
                trackColor = Color.White.copy(alpha = 0.20f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.revision_progress_tap_details), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
            }
        }
    }
}

@Composable
private fun RevisionTodayCard(today: String, day: RevisionCompletionCount, tasksLeft: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalLocale.current.platformLocale
    val date = parsePlannerDate(today)?.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
    val message = when {
        day.total > 0 && day.done == day.total && tasksLeft == 0 -> R.string.revision_progress_day_complete
        day.total == 0 && tasksLeft == 0 -> R.string.revision_planner_nothing_today
        else -> R.string.revision_progress_day_encouragement
    }
    Surface(onClick = onClick, color = colors.surface, shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(21.dp), tint = colors.primary)
                Text(stringResource(R.string.planner_warm_today), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                date?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.primary)
            }
            if (day.total > 0) {
                Text(stringResource(R.string.planner_ready_topics_done, day.done, day.total), style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(
                    progress = { day.fraction }, modifier = Modifier.fillMaxWidth().height(5.dp),
                    gapSize = 0.dp, drawStopIndicator = {},
                )
            }
            if (day.total == 0 && tasksLeft > 0) {
                Text(pluralStringResource(R.plurals.revision_plan_tasks_left, tasksLeft, tasksLeft),
                    style = MaterialTheme.typography.titleSmall)
            }
            Text(stringResource(message), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun RevisionSubjectDetails(plan: StudyPlan) {
    val refs = remember(plan.subjects, plan.revisionPreset) { plan.revisionSubjects() }
    var expandedSubject by rememberSaveable(plan.id) { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(refs.entries.toList(), key = { it.key }) { (subject, topics) ->
            val progress = remember(topics) { revisionSubjectProgress(topics) }
            val label = revisionSubjectLabel(subject, plan.revisionPreset != null)
            val accent = revisionSubjectAccent(subject)
            val expanded = expandedSubject == subject
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = .32f))) {
                Column {
                    Surface(onClick = { expandedSubject = if (expanded) null else subject }, color = Color.Transparent) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(revisionSubjectIcon(subject), contentDescription = null, modifier = Modifier.size(23.dp), tint = accent)
                                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.revision_plan_percent, progress.percent), color = accent)
                                Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(if (expanded) R.string.drawer_collapse else R.string.drawer_expand))
                            }
                            LinearProgressIndicator(
                                progress = { progress.fraction }, modifier = Modifier.fillMaxWidth().height(5.dp),
                                color = accent, gapSize = 0.dp, drawStopIndicator = {},
                            )
                            Text(stringResource(R.string.planner_ready_topics_done, progress.done, progress.total),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (expanded) {
                        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                            topics.groupBy { it.subject.name to it.chapter.name }.forEach { (chapter, chapterTopics) ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val (sourceSubject, chapterName) = chapter
                                val chapterLabel = if (sourceSubject == subject) chapterName
                                    else stringResource(R.string.revision_progress_chapter_context, revisionSubjectLabel(sourceSubject, true), chapterName)
                                Text(chapterLabel, Modifier.padding(top = 10.dp),
                                    style = MaterialTheme.typography.labelLarge)
                                chapterTopics.forEach { ref ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val done = ref.topic.isRevisionComplete()
                                        Text(ref.topic.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Text(stringResource(if (done) R.string.revision_plan_log_done else R.string.revision_plan_log_pending),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
