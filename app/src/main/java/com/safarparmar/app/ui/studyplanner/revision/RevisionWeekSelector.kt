package com.safarparmar.app.ui.studyplanner.revision

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.safarparmar.app.R
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevisionWeekSelector(
    today: LocalDate,
    examDate: LocalDate,
    start: LocalDate?,
    onSelect: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val firstMonth = YearMonth.from(revisionWeekMonday(today))
    val lastMonth = YearMonth.from(revisionWeekMonday(examDate.minusDays(1)))
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.from(revisionWeekMonday(start ?: today)).toString()) }
    val month = YearMonth.parse(monthKey).coerceIn(firstMonth, lastMonth)
    val firstMonday = revisionWeekMonday(month.atDay(1).plusDays(6))
    val weeks = generateSequence(firstMonday) { it.plusWeeks(1) }
        .takeWhile { YearMonth.from(it) == month && it < examDate }
        .filter { it >= revisionWeekMonday(today) }
        .toList()
    val selectedMonday = start?.let(::revisionWeekMonday)
    var changeStart by rememberSaveable { mutableStateOf(false) }

    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy")), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { monthKey = month.minusMonths(1).toString() }, enabled = month > firstMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.revision_plan_previous_month))
                }
                IconButton(onClick = { monthKey = month.plusMonths(1).toString() }, enabled = month < lastMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.revision_plan_next_month))
                }
            }
            for (monday in weeks) {
                val selected = monday == selectedMonday
                val startDate = if (selected) maxOf(today, requireNotNull(start)) else maxOf(today, monday)
                val studyWeek = revisionStudyWeek(startDate, today, examDate) ?: continue
                val days = ChronoUnit.DAYS.between(studyWeek.start, studyWeek.endInclusive).toInt() + 1
                Surface(
                    modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton) {
                        onSelect(startDate)
                    },
                    shape = MaterialTheme.shapes.large,
                    color = if (selected) colors.primary else colors.surface,
                    contentColor = if (selected) colors.onPrimary else colors.onSurface,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.revision_plan_week_number, revisionWeekNumber(today, monday)),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (selected) Icon(Icons.Default.Check, contentDescription = null)
                        }
                        Text(
                            stringResource(R.string.revision_plan_week_starts, readableDate(startDate.toString())),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(pluralStringResource(R.plurals.revision_plan_study_days, days, days))
                        if (selected && maxOf(today, monday) < studyWeek.endInclusive) {
                            TextButton(onClick = { changeStart = true }) {
                                Text(stringResource(R.string.revision_plan_change_start_day), color = colors.onPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (changeStart && start != null && selectedMonday != null) {
        val first = maxOf(selectedMonday, today)
        val before = minOf(selectedMonday.plusWeeks(1), examDate)
        val picker = rememberRevisionDateState(first, start, before)
        val chosen = picker.selectedDateMillis?.let(::utcDate)?.takeIf { it >= first && it < before }
        DatePickerDialog(
            onDismissRequest = { changeStart = false },
            confirmButton = {
                TextButton(
                    onClick = { chosen?.let(onSelect); changeStart = false },
                    enabled = chosen != null,
                ) { Text(stringResource(R.string.common_done)) }
            },
            dismissButton = {
                TextButton(onClick = { changeStart = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        ) {
            DatePicker(
                state = picker,
                title = {
                    Text(stringResource(R.string.revision_plan_change_start_day), Modifier.padding(16.dp))
                },
                headline = null,
                showModeToggle = false,
            )
        }
    }
}
