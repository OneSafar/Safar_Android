package com.safarparmar.app.ui.studyplanner.revision

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Icon
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.logic.isMissed
import com.safarparmar.app.ui.studyplanner.logic.parsePlannerDate
import com.safarparmar.app.ui.studyplanner.logic.readableDate

@Composable
internal fun RevisionLog(plan: StudyPlan) {
    val days = remember(plan.subjects) {
        plan.flattenTopics().mapNotNull { ref ->
            parsePlannerDate(ref.topic.plannedDate ?: ref.topic.originalPlannedDate)?.toString()?.let { it to ref }
        }.groupBy({ it.first }, { it.second }).toSortedMap().entries.toList()
    }
    val today = rememberRevisionToday()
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
                    if (hasNtpcAwarenessResource(plan.revisionPreset, topics.map { it.subject.name })) {
                        RevisionResourceButton()
                    }
                }
            }
        }
    }
}

@Composable
private fun RevisionResourceButton() {
    val uriHandler = LocalUriHandler.current
    var failed by remember { mutableStateOf(false) }
    Button(
        onClick = {
            failed = try {
                uriHandler.openUri("https://www.youtube.com/@ParmarRailways")
                false
            } catch (_: ActivityNotFoundException) {
                true
            } catch (_: IllegalArgumentException) {
                true
            }
        },
        modifier = Modifier.padding(top = 6.dp).heightIn(min = 48.dp)
            .background(Color(0xFFC51111), CircleShape),
        style = ButtonStyle.Ghost,
        shape = CircleShape,
        contentColor = Color.White,
    ) {
        Icon(Icons.Default.SmartDisplay, modifier = Modifier.size(20.dp), contentDescription = null, tint = Color.White)
        UiText(stringResource(R.string.revision_plan_resource))
    }
    if (failed) Text(stringResource(R.string.revision_plan_link_unavailable), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun RevisionDayCard(date: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(readableDate(date), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.primary)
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
