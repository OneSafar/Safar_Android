package com.safarparmar.app.ui.studyplanner.revision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Icon
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

internal fun revisionRangeDates(
    ranges: List<ClosedRange<LocalDate>>,
    today: LocalDate,
    examDate: LocalDate,
): List<LocalDate> = ranges.asSequence().flatMap { range ->
    val last = minOf(range.endInclusive, examDate.minusDays(1))
    generateSequence(maxOf(range.start, today)) { it.plusDays(1) }.takeWhile { it <= last }
}.distinct().toList()

internal fun revisionWeekMonday(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

internal fun revisionWeekNumber(start: LocalDate, date: LocalDate): Long =
    ChronoUnit.WEEKS.between(revisionWeekMonday(start), revisionWeekMonday(date)) + 1

internal fun revisionStudyWeek(start: LocalDate, today: LocalDate, examDate: LocalDate): ClosedRange<LocalDate>? {
    val first = maxOf(start, today)
    val last = minOf(revisionWeekMonday(start).plusDays(6), examDate.minusDays(1))
    return if (first <= last) first..last else null
}

@Composable
internal fun RevisionStudyDays(
    state: RevisionPlanState,
    rangeDates: List<LocalDate>,
    examDate: LocalDate?,
    ntpc: Boolean,
    onTitleChange: (String) -> Unit,
    onEditExamDate: () -> Unit,
    onAddDay: () -> Unit,
    onEditDay: (LocalDate, Boolean) -> Unit,
) {
    val days = remember(state.studyDates, rangeDates) {
        val topicsByDate = state.studyDates.entries.groupBy({ it.value }, { it.key })
        (rangeDates + topicsByDate.keys).distinct().sorted().map { it to topicsByDate[it].orEmpty() }
    }
    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        item {
            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(if (rangeDates.isEmpty()) R.string.revision_plan_study_days else R.string.revision_plan_review_split),
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (rangeDates.isNotEmpty()) {
                    Text(stringResource(R.string.revision_plan_review_split_hint), style = MaterialTheme.typography.bodyMedium)
                }
                if (!ntpc) {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = onTitleChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.revision_plan_exam_name)) },
                        singleLine = true,
                    )
                }
                if (examDate != null) {
                    Button(onClick = onEditExamDate, style = ButtonStyle.Ghost) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        UiText(stringResource(R.string.revision_plan_exam_on, readableDate(examDate.toString())))
                    }
                }
            }
        }
        itemsIndexed(days, key = { _, day -> day.first.toString() }) { index, (date, topics) ->
            val firstDate = days.first().first
            val week = revisionWeekNumber(firstDate, date)
            val startsWeek = index == 0 ||
                (rangeDates.isNotEmpty() && week != revisionWeekNumber(firstDate, days[index - 1].first))
            if (startsWeek && rangeDates.isNotEmpty()) {
                val count = days.count { revisionWeekMonday(it.first) == revisionWeekMonday(date) }
                Text(
                    stringResource(
                        R.string.revision_plan_week_heading, week,
                        androidx.compose.ui.res.pluralStringResource(R.plurals.revision_plan_study_days, count, count),
                    ),
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            StudyDayTimelineRow(first = startsWeek) {
                val colors = MaterialTheme.colorScheme
                val chaptersBySubject = remember(topics) {
                    topics.groupBy(RevisionTopic::subject, RevisionTopic::chapter)
                }
                Surface(
                    onClick = { onEditDay(date, topics.isNotEmpty()) },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.surface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(readableDate(date.toString()), style = MaterialTheme.typography.titleMedium)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.primary)
                        }
                        if (topics.isEmpty()) {
                            Text(
                                stringResource(R.string.revision_plan_add_topics),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary,
                            )
                        }
                        chaptersBySubject.forEach { (subject, chapters) ->
                            val accent = revisionSubjectAccent(subject)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(revisionSubjectIcon(subject), contentDescription = null, modifier = Modifier.size(18.dp), tint = accent)
                                Column(Modifier.weight(1f)) {
                                    Text(revisionSubjectLabel(subject, ntpc), style = MaterialTheme.typography.labelLarge, color = accent)
                                    Text(chapters.distinct().joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            StudyDayTimelineRow(first = days.isEmpty(), addDay = true) {
                Button(onClick = onAddDay, modifier = Modifier.fillMaxWidth(), style = ButtonStyle.Outlined) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    UiText(stringResource(R.string.revision_plan_add_study_dates))
                }
            }
        }
    }
}


@Composable
private fun StudyDayTimelineRow(first: Boolean, addDay: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().drawBehind {
            val marker = Offset(6.dp.toPx(), 24.dp.toPx())
            drawLine(
                color = colors.primary.copy(alpha = 0.3f),
                start = if (first) marker else Offset(marker.x, 0f),
                end = if (addDay) marker else Offset(marker.x, size.height),
                strokeWidth = 2.dp.toPx(),
            )
            drawCircle(colors.primary, radius = 5.dp.toPx(), center = marker)
            if (addDay) drawCircle(colors.background, radius = 3.dp.toPx(), center = marker)
        }.padding(start = 22.dp, bottom = 12.dp),
    ) { content() }
}
