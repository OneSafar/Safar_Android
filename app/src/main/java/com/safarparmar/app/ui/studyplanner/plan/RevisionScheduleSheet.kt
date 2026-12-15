package com.safarparmar.app.ui.studyplanner.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.components.popups.SafarDatePickerDialog
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet
import com.safarparmar.app.ui.studyplanner.logic.completedReviewDays
import com.safarparmar.app.ui.studyplanner.logic.parsePlannerDate
import com.safarparmar.app.ui.studyplanner.logic.pendingReviewDays
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import com.safarparmar.app.ui.studyplanner.revision.rememberRevisionToday
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val reviewIntervals = listOf(1L, 3L, 7L, 14L, 30L)

fun computeSpacedRevisionDates(
    fromDate: LocalDate = LocalDate.now(),
    examDate: LocalDate? = null,
): List<String> = reviewIntervals.map(fromDate::plusDays)
    .filter { examDate == null || it <= examDate }.map(LocalDate::toString)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevisionScheduleSheet(
    topic: StudyTopic,
    examDate: String?,
    onRevisionScheduled: (List<String>, String, (String?) -> Unit) -> Unit,
    onMoveRevision: (String, String, (String?) -> Unit) -> Unit,
    onRemoveSchedule: ((String?) -> Unit) -> Unit,
    onFinishWithoutReview: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val today = LocalDate.parse(rememberRevisionToday())
    val exam = parsePlannerDate(examDate)
    val history = remember(topic) { topic.completedReviewDays().keys }
    val pending = remember(topic) { topic.pendingReviewDays() }
    val needsDate = topic.status == TopicStatus.REVISION_NEEDED && pending.isEmpty()
    val suggested = remember(today, exam, history) {
        computeSpacedRevisionDates(today, exam).filterNot(history::contains)
    }
    var count by remember(suggested) { mutableStateOf(suggested.size) }
    var pickCustom by remember { mutableStateOf(false) }
    var customDate by remember { mutableStateOf<String?>(null) }
    var moveDate by remember { mutableStateOf<String?>(null) }
    var confirmRemoval by remember { mutableStateOf(false) }
    val save = remember(topic.id) { ReviewEditState() }
    val selected = customDate?.let(::listOf) ?: suggested.take(count)

    SafarModalBottomSheet(
        onDismissRequest = { if (!save.saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 520.dp)
                .navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (pending.isEmpty()) R.string.planner_schedule_review else R.string.planner_edit_review_dates),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(topic.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (pending.isNotEmpty()) {
                pending.forEach { date ->
                    TextButton(onClick = { moveDate = date }, enabled = !save.saving, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.planner_move_review_on, readableDate(date)))
                    }
                }
                TextButton(onClick = { confirmRemoval = true }, enabled = !save.saving) {
                    Text(stringResource(R.string.planner_remove_review_schedule), color = MaterialTheme.colorScheme.error)
                }
            } else {
                if (selected.isEmpty()) {
                    Text(stringResource(R.string.planner_no_review_slots))
                } else {
                    Text(
                        stringResource(if (customDate == null) R.string.planner_suggested_review_dates else R.string.planner_custom_date),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    selected.forEach { Text(readableDate(it), style = MaterialTheme.typography.bodyMedium) }
                }
                exam?.let {
                    Text(
                        stringResource(R.string.planner_reviews_exam_cutoff, readableDate(it.toString())),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (suggested.isNotEmpty()) {
                    Text(stringResource(R.string.planner_how_many_reviews), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..suggested.size).forEach { size ->
                            FilterChip(
                                selected = customDate == null && count == size,
                                enabled = !save.saving,
                                onClick = { count = size; customDate = null },
                                label = { Text(size.toString()) },
                            )
                        }
                    }
                }
                if (exam == null || today < exam) {
                    TextButton(onClick = { pickCustom = true }, enabled = !save.saving) {
                        Text(stringResource(R.string.planner_custom_date))
                    }
                }
                save.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selected.isNotEmpty() && !save.saving,
                    onClick = {
                        save.submit(onDismiss) { result ->
                            onRevisionScheduled(selected, if (customDate == null) "spaced" else "custom", result)
                        }
                    },
                ) {
                    Text(stringResource(if (save.saving) R.string.planner_review_saving else R.string.common_schedule))
                }
                if (needsDate) {
                    TextButton(onClick = { confirmRemoval = true }, enabled = !save.saving) {
                        Text(stringResource(R.string.planner_clear_review_flag), color = MaterialTheme.colorScheme.error)
                    }
                }
                if (onFinishWithoutReview != null) {
                    TextButton(onClick = onFinishWithoutReview, enabled = !save.saving) {
                        Text(stringResource(R.string.planner_finish_without_review))
                    }
                }
            }
        }
    }

    if (pickCustom) {
        ReviewDatePicker(
            first = today.plusDays(1),
            last = exam,
            unavailable = history,
            initial = parsePlannerDate(customDate),
            action = stringResource(R.string.planner_set_date),
            onDismiss = { pickCustom = false },
            onSelect = { date, success -> customDate = date; success(null) },
            onSaved = { pickCustom = false },
        )
    }
    moveDate?.let { date ->
        MoveReviewDialog(
            topic, date, examDate,
            onDismiss = { moveDate = null },
            onSaved = onDismiss,
        ) { next, result -> onMoveRevision(date, next, result) }
    }
    if (confirmRemoval) {
        ReviewRemovalDialog(
            title = stringResource(if (needsDate) R.string.planner_clear_review_flag else R.string.planner_remove_review_schedule),
            body = stringResource(if (needsDate) R.string.planner_clear_review_flag_body else R.string.planner_remove_review_schedule_body),
            onDismiss = { confirmRemoval = false },
            onSaved = onDismiss,
            onRemove = onRemoveSchedule,
        )
    }
}

private class ReviewEditState {
    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun submit(onSaved: () -> Unit, write: ((String?) -> Unit) -> Unit) {
        if (saving) return
        saving = true
        error = null
        write { failure ->
            saving = false
            error = failure
            if (failure == null) onSaved()
        }
    }
}

@Composable
internal fun ReviewRemovalDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onRemove: ((String?) -> Unit) -> Unit,
) {
    val save = remember { ReviewEditState() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!save.saving) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(body)
                save.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !save.saving) { Text(stringResource(R.string.common_cancel)) }
        },
        confirmButton = {
            TextButton(onClick = { save.submit(onSaved, onRemove) }, enabled = !save.saving) {
                Text(stringResource(if (save.saving) R.string.planner_review_saving else R.string.common_confirm),
                    color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

@Composable
internal fun MoveReviewDialog(
    topic: StudyTopic,
    date: String,
    examDate: String?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onMove: (String, (String?) -> Unit) -> Unit,
) {
    ReviewDatePicker(
        first = LocalDate.parse(rememberRevisionToday()),
        last = parsePlannerDate(examDate),
        unavailable = topic.completedReviewDays().keys + topic.pendingReviewDays(),
        initial = parsePlannerDate(date),
        action = stringResource(R.string.common_move),
        onDismiss = onDismiss,
        onSelect = onMove,
        onSaved = onSaved,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewDatePicker(
    first: LocalDate,
    last: LocalDate?,
    unavailable: Set<String>,
    initial: LocalDate?,
    action: String,
    onDismiss: () -> Unit,
    onSelect: (String, (String?) -> Unit) -> Unit,
    onSaved: () -> Unit,
) {
    val save = remember { ReviewEditState() }
    fun available(day: LocalDate) = day >= first && (last == null || day <= last) && day.toString() !in unavailable
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.takeIf(::available)?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        initialDisplayedMonthMillis = (initial?.takeIf { it >= first } ?: first).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = remember(first, last, unavailable) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    available(Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate())
            }
        },
    )
    val selected = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
    SafarDatePickerDialog(
        onDismissRequest = { if (!save.saving) onDismiss() },
        confirmButton = {
            TextButton(enabled = !save.saving && selected != null && available(selected), onClick = {
                selected?.takeIf(::available)?.let { date ->
                    save.submit(onSaved) { result -> onSelect(date.toString(), result) }
                }
            }) { Text(if (save.saving) stringResource(R.string.planner_review_saving) else action) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !save.saving) { Text(stringResource(R.string.common_cancel)) }
        },
    ) {
        Column {
            DatePicker(state)
            val message = save.error ?: if (last != null && last < first)
                stringResource(R.string.planner_no_review_slots)
            else if (last != null) stringResource(R.string.planner_reviews_exam_cutoff, readableDate(last.toString()))
            else null
            message?.let { Text(it, Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                color = if (save.error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error) }
        }
    }
}
