package com.safarparmar.app.ui.studyplanner.logic

import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal data class PlannerReview(val ref: TopicRef, val date: String)

internal fun StudyTopic.completedReviewDays(): Map<String, String> =
    revisionCompletedDates.orEmpty().mapNotNull { parsePlannerDate(it)?.toString() }.associateWith { it } +
        revisionCompletionLog.orEmpty().mapNotNull {
            val scheduled = parsePlannerDate(it.sessionDate) ?: return@mapNotNull null
            val completed = parsePlannerDate(it.completedDate) ?: return@mapNotNull null
            scheduled.toString() to completed.toString()
        }.toMap()

internal fun StudyTopic.pendingReviewDays(): List<String> {
    if (status != TopicStatus.REVISION_NEEDED) return emptyList()
    val completed = completedReviewDays()
    return revisionReminderDates.orEmpty().mapNotNull { parsePlannerDate(it)?.toString() }
        .distinct().filterNot(completed::containsKey).sorted()
}

internal fun StudyPlan.reviewsWithoutDates(): List<TopicRef> = flattenTopics().filter {
    it.topic.status == TopicStatus.REVISION_NEEDED && it.topic.pendingReviewDays().isEmpty()
}

internal fun StudyPlan.scheduledReviews(): List<PlannerReview> =
    flattenTopics().flatMap { ref -> ref.topic.pendingReviewDays().map { PlannerReview(ref, it) } }
        .sortedBy { it.date }

internal data class PlannerDay(
    val studies: List<TopicRef>,
    val studied: Int,
    val pendingReviews: List<PlannerReview>,
    val completedReviews: List<PlannerReview>,
    val missed: List<TopicRef>,
    val week: List<Pair<LocalDate, Boolean>>,
    val nextTask: TopicRef?,
    val closed: Boolean,
    val rest: Boolean,
) {
    val remainingStudies = studies.filterNot { it.topic.status.isStudied }
    val complete = !closed && studied + completedReviews.size > 0 &&
        remainingStudies.isEmpty() && pendingReviews.isEmpty()
}

internal fun StudyPlan.plannerDay(today: LocalDate): PlannerDay {
    val date = today.toString()
    val topics = flattenTopics()
    val studies = topics.filter {
        val completion = it.topic.studyDate()
        if (it.topic.status.isStudied) completion == date else it.topic.plannedDate?.take(10) == date
    }
    val pendingReviews = topics.flatMap { ref ->
        ref.topic.pendingReviewDays().filter { it <= date }.map { PlannerReview(ref, it) }
    }.sortedBy { it.date }
    val completed = topics.flatMap { ref ->
        ref.topic.completedReviewDays()
            .map { (session, completedOn) -> PlannerReview(ref, session) to completedOn }
    }
    val studiedDates = (topics.mapNotNull { it.topic.studyDate() } + completed.map { it.second }).toSet()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val nextTask = topics.mapNotNull { ref ->
        val topic = ref.topic
        val nextDate = if (!topic.status.isStudied) topic.plannedDate?.take(10)
        else if (topic.status == TopicStatus.REVISION_NEEDED) {
            topic.pendingReviewDays().firstOrNull { it > date }
        } else null
        nextDate?.takeIf { it > date }?.let { it to ref }
    }.minByOrNull { it.first }?.second
    return PlannerDay(
        studies = studies,
        studied = studies.count { it.topic.status.isStudied },
        pendingReviews = pendingReviews,
        completedReviews = completed.filter { it.second == date }.map { it.first },
        missed = topics.filter { it.topic.isMissed(date) },
        week = (0L..6L).map { monday.plusDays(it) }.map { it to (it.toString() in studiedDates) },
        nextTask = nextTask,
        closed = date in closedStudyDays,
        rest = jsDayOfWeek(today) in offDays || date in offDates,
    )
}

internal fun StudyTopic.studyDate(): String? =
    if (status.isStudied) (completedDate ?: if (status == TopicStatus.REVISION_NEEDED) revisionMarkedAt else plannedDate)?.take(10) else null
