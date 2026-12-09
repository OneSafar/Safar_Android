package com.safarparmar.app.ui.studyplanner.revision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Disclosure
import com.composables.ui.components.DisclosureButton
import com.composables.ui.components.DisclosurePanel
import com.composables.ui.components.Icon
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.CalendarTopicItem
import com.safarparmar.app.ui.studyplanner.components.PlannerDialog
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogAction
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogText
import com.safarparmar.app.ui.studyplanner.components.PlannerDialogTextAction
import com.safarparmar.app.ui.studyplanner.components.subjectDotColor
import com.safarparmar.app.ui.studyplanner.logic.parsePlannerDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
internal fun RevisionSchedulePreview(
    state: RevisionPlanState,
    examDate: LocalDate,
    onMoveTopic: (CalendarTopicItem) -> Unit,
    canMoveFrom: (LocalDate) -> Boolean,
    onEditTopics: (CalendarTopicItem) -> Unit,
) {
    val preview = state.preview ?: return
    val summary = preview.summary
    val colors = MaterialTheme.colorScheme
    val days = remember(preview) {
        preview.calendarPreview.mapNotNull { (key, topics) ->
            parsePlannerDate(key)?.takeIf { topics.isNotEmpty() }?.let { it to topics }
        }.sortedBy { it.first }
    }
    val first = days.firstOrNull()?.first
    val last = days.lastOrNull()?.first
    val scheduleRange = if (first != null && last != null && first != last) {
        val start = if (first.month == last.month && first.year == last.year) {
            first.format(DateTimeFormatter.ofPattern("d", LocalLocale.current.platformLocale))
        } else revisionShortDate(first)
        stringResource(R.string.revision_plan_date_range, start, revisionShortDate(last))
    } else first?.let { revisionShortDate(it) }
    var topicDetails by remember(preview.draftId) { mutableStateOf<CalendarTopicItem?>(null) }

    LazyColumn(
        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { RevisionExamHeading(preview.title ?: state.title, examDate) }
        item {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PreviewStat(summary.scheduleAssigned, stringResource(R.string.revision_plan_preview_topics), Modifier.weight(1f))
                    PreviewStatDivider()
                    PreviewStat(days.size, stringResource(R.string.revision_plan_preview_study_days), Modifier.weight(1f))
                    if (state.studyDates.isEmpty()) {
                        PreviewStatDivider()
                        PreviewStat(preview.dailyGoal ?: state.dailyGoal, stringResource(R.string.revision_plan_preview_daily), Modifier.weight(1f))
                    }
                }
            }
        }
        if (summary.scheduleSkipped > 0 || summary.scheduleAssigned == 0) {
            item {
                Text(
                    if (summary.scheduleAssigned == 0) stringResource(R.string.revision_plan_no_days) else
                        stringResource(R.string.revision_plan_unscheduled, summary.scheduleSkipped),
                    color = colors.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (days.isNotEmpty()) item {
            RevisionSectionHeading(stringResource(R.string.revision_plan_schedule), scheduleRange, Modifier.padding(top = 6.dp))
        }
        items(days, key = { it.first.toString() }) { (date, topics) ->
            val showMove = canMoveFrom(date)
            PreviewDayCard(
                date, topics, preview.draftId, date == first,
                onTopic = { if (state.canMoveStudyTopics) onMoveTopic(it) else topicDetails = it },
                showMove = showMove,
            )
        }
    }
    topicDetails?.let { topic ->
        PlannerDialog(
            onDismissRequest = { topicDetails = null },
            title = topic.topicName,
            text = {
                val details = listOf(topic.subjectName, topic.chapterName)
                    .filter(String::isNotBlank).distinct().joinToString(" · ")
                if (details.isNotBlank()) PlannerDialogText(details)
            },
            dismissButton = {
                PlannerDialogTextAction(stringResource(R.string.revision_plan_edit_topics), enabled = !state.saving) {
                    topicDetails = null
                    onEditTopics(topic)
                }
            },
            confirmButton = {
                PlannerDialogAction(stringResource(R.string.common_ok)) { topicDetails = null }
            },
        )
    }
}

@Composable
internal fun RevisionExamHeading(title: String, examDate: LocalDate?) {
    val colors = MaterialTheme.colorScheme
    val displayTitle = title.removeSuffix(" CBT-1")
    val dateLabel = examDate?.let { stringResource(R.string.revision_plan_exam_on, revisionShortDate(it)) }
    val subtitle = listOfNotNull("CBT-1".takeIf { displayTitle != title }, dateLabel).joinToString(" · ")
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(color = colors.primaryContainer, shape = MaterialTheme.shapes.medium) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(21.dp), tint = colors.primary)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(displayTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun revisionShortDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMM", LocalLocale.current.platformLocale))

@Composable
internal fun RevisionSectionHeading(title: String, detail: String?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (detail != null) Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PreviewStat(value: Int, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, color = colors.primary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PreviewStatDivider() {
    Box(Modifier.fillMaxHeight().width(1.dp).padding(vertical = 3.dp)
        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)))
}

@Composable
internal fun PreviewDayCard(
    date: LocalDate,
    topics: List<CalendarTopicItem>,
    draftId: String,
    initiallyExpanded: Boolean,
    onTopic: (CalendarTopicItem) -> Unit,
    dayLabel: String? = null,
    showMove: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalLocale.current.platformLocale
    var expanded by rememberSaveable(draftId, date.toString()) { mutableStateOf(initiallyExpanded) }
    val topicCount = pluralStringResource(R.plurals.revision_plan_day_topics, topics.size, topics.size)
    val subjects = remember(topics) { topics.map { it.subjectName }.filter(String::isNotBlank).distinct().joinToString(" · ") }
    Surface(color = colors.surface, shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Disclosure(expanded = expanded, onExpandedChange = { expanded = it }, modifier = Modifier.fillMaxWidth()) {
            DisclosureButton(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = colors.primaryContainer, shape = MaterialTheme.shapes.small) {
                        Column(Modifier.widthIn(min = 36.dp).padding(horizontal = 5.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = colors.primary, fontWeight = FontWeight.Bold)
                            Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), style = MaterialTheme.typography.labelSmall, color = colors.primary)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(dayLabel ?: date.dayOfWeek.getDisplayName(TextStyle.FULL, locale), style = MaterialTheme.typography.titleMedium)
                        Text(if (expanded || subjects.isEmpty()) topicCount else subjects, style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant, maxLines = if (expanded) 2 else 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (!expanded && subjects.isNotEmpty()) Text(topics.size.toString(), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    Icon(
                        if (expanded) Icons.Default.ExpandMore else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = colors.primary,
                    )
                }
            }
            DisclosurePanel(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 4.dp)) {
                Column {
                    topics.forEach { topic ->
                        HorizontalDivider(color = colors.outlineVariant)
                        Surface(onClick = { onTopic(topic) }, color = colors.surface, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.padding(horizontal = 8.dp, vertical = 8.dp).heightIn(min = 34.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(7.dp).background(subjectDotColor(topic.subjectColor), CircleShape))
                                Column(Modifier.weight(1f)) {
                                    Text(topic.topicName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    if (topic.subjectName.isNotBlank()) Text(topic.subjectName, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                if (showMove) {
                                    Text(stringResource(R.string.common_move), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
                                        modifier = Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
