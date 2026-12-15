package com.safarparmar.app.ui.studyplanner.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.PlannerSection
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.ui.studyplanner.PlannerActions
import com.safarparmar.app.ui.studyplanner.logic.PlannerReview
import com.safarparmar.app.ui.studyplanner.logic.completedReviewDays
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import com.safarparmar.app.ui.studyplanner.logic.scheduledReviews
import com.safarparmar.app.ui.studyplanner.logic.pendingReviewDays
import com.safarparmar.app.ui.studyplanner.logic.reviewsWithoutDates
import com.safarparmar.app.ui.studyplanner.revision.rememberRevisionToday
import com.safarparmar.app.ui.studyplanner.logic.TopicRef

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevisionScreen(
    plan: StudyPlan,
    actions: PlannerActions,
    busy: Boolean,
    modifier: Modifier = Modifier,
) {
    val today = rememberRevisionToday()
    val (due, upcoming) = remember(plan, today) { plan.scheduledReviews().partition { it.date <= today } }
    val completed = remember(plan) {
        plan.flattenTopics().flatMap { ref ->
            ref.topic.completedReviewDays().map { (scheduled, finished) ->
                PlannerReview(ref, scheduled) to finished
            }
        }.sortedWith(compareByDescending<Pair<PlannerReview, String>> { it.second }.thenByDescending { it.first.date })
    }
    val topics = remember(plan) { plan.flattenTopics() }
    val undated = remember(plan) { plan.reviewsWithoutDates() }
    val eligible = remember(topics) { topics.filter { it.topic.status.isStudied && it.topic.pendingReviewDays().isEmpty() } }
    var showChooser by remember(plan.id) { mutableStateOf(false) }
    var schedulingId by remember(plan.id) { mutableStateOf<String?>(null) }
    var moving by remember(plan.id) { mutableStateOf<PlannerReview?>(null) }
    var removing by remember(plan.id) { mutableStateOf<PlannerReview?>(null) }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item("heading") {
                Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.planner_revisions_tab), style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() })
                    Text(plan.title, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(enabled = !busy, onClick = {
                        if (eligible.isEmpty()) actions.setSection(PlannerSection.SYLLABUS)
                        else showChooser = true
                    }) {
                        Text(stringResource(if (eligible.isEmpty()) R.string.planner_reviews_choose_topic else R.string.planner_add_review))
                    }
                }
            }
            item("due") { ReviewHeading(R.string.planner_reviews_due) }
            if (due.isEmpty()) item("no-due") {
                Text(stringResource(R.string.planner_no_reviews_due), Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(due, key = { "due-${it.ref.topic.id}-${it.date}" }) { review ->
                ReviewRow(
                    review = review,
                    detail = if (review.date < today) stringResource(R.string.planner_review_overdue_on, readableDate(review.date)) else readableDate(review.date),
                    enabled = !busy,
                    primaryAction = { actions.completeRevisionSession(review.ref.topic.id, review.date) },
                    onMove = { moving = review },
                    onRemove = { removing = review },
                )
            }
            if (undated.isNotEmpty()) {
                item("needs-date") { ReviewHeading(R.string.planner_reviews_need_date) }
                items(undated, key = { "undated-${it.topic.id}" }) { ref ->
                    ReviewTopicChoice(ref, enabled = !busy) { schedulingId = ref.topic.id }
                }
            }
            item("upcoming") { ReviewHeading(R.string.planner_reviews_upcoming) }
            if (upcoming.isEmpty()) item("no-upcoming") {
                Text(stringResource(R.string.planner_no_upcoming_reviews), Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(upcoming, key = { "upcoming-${it.ref.topic.id}-${it.date}" }) { review ->
                ReviewRow(
                    review = review,
                    detail = readableDate(review.date),
                    enabled = !busy,
                    onMove = { moving = review },
                    onRemove = { removing = review },
                )
            }
            item("completed") { ReviewHeading(R.string.planner_reviews_completed) }
            if (completed.isEmpty()) item("no-completed") {
                Text(stringResource(R.string.planner_no_completed_reviews), Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(completed, key = { "completed-${it.first.ref.topic.id}-${it.first.date}" }) { (review, finished) ->
                ReviewRow(
                    review = review,
                    detail = stringResource(R.string.planner_review_completed_on, readableDate(finished)),
                    enabled = !busy,
                    completed = true,
                    primaryAction = { actions.uncompleteRevisionSession(review.ref.topic.id, review.date) },
                )
            }

        }
    }

    if (showChooser) {
        SafarModalBottomSheet(
            onDismissRequest = { showChooser = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                item { ReviewHeading(R.string.planner_add_review) }
                items(eligible, key = { it.topic.id }) { ref ->
                    ReviewTopicChoice(ref, enabled = !busy) {
                        showChooser = false
                        schedulingId = ref.topic.id
                    }
                }
            }
        }
    }

    topics.firstOrNull { it.topic.id == schedulingId }?.topic?.let { topic ->
        RevisionScheduleSheet(
            topic = topic,
            examDate = plan.examDate,
            onRevisionScheduled = { dates, type, result -> actions.markForRevision(topic.id, dates, type, result) },
            onMoveRevision = { old, new, result -> actions.changeRevisionDate(topic.id, old, new, result) },
            onRemoveSchedule = { result -> actions.cancelRevision(topic.id, result) },
            onDismiss = { schedulingId = null },
        )
    }

    moving?.let { review ->
        val topic = topics.firstOrNull { it.topic.id == review.ref.topic.id }?.topic ?: review.ref.topic
        MoveReviewDialog(topic, review.date, plan.examDate,
            onDismiss = { moving = null }, onSaved = { moving = null }) { date, result ->
            actions.changeRevisionDate(topic.id, review.date, date, result)
        }
    }
    removing?.let { review ->
        ReviewRemovalDialog(
            title = stringResource(R.string.planner_remove_review_title),
            body = stringResource(R.string.planner_remove_review_on, readableDate(review.date)),
            onDismiss = { removing = null },
            onSaved = { removing = null },
            onRemove = { result -> actions.removeRevisionSession(review.ref.topic.id, review.date, result) },
        )
    }
}

@Composable
private fun ReviewTopicChoice(ref: TopicRef, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(ref.topic.name, style = MaterialTheme.typography.titleSmall)
            Text(ref.subject.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(enabled = enabled, onClick = onClick) { Text(stringResource(R.string.common_schedule)) }
    }
    PlanHairline(alpha = 0.6f)
}

@Composable
private fun ReviewHeading(label: Int) {
    Text(stringResource(label), Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium)
    PlanHairline()
}
