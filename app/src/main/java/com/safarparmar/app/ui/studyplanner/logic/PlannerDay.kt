package com.safarparmar.app.ui.studyplanner.logic

import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal data class PlannerReview(val ref: TopicRef, val date: String)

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
        if (ref.topic.status != TopicStatus.REVISION_NEEDED) return@flatMap emptyList()
        ref.topic.revisionReminderDates.mapNotNull { parsePlannerDate(it)?.toString() }
            .distinct().filter { it <= date }.map { PlannerReview(ref, it) }
    }.sortedBy { it.date }
    val completed = topics.flatMap { ref ->
        val logged = ref.topic.revisionCompletionLog.orEmpty().associate {
            it.sessionDate.take(10) to it.completedDate.take(10)
        }
        (ref.topic.revisionCompletedDates.orEmpty().map { it.take(10) }.distinct().associateWith { it } + logged)
            .map { (session, completedOn) -> PlannerReview(ref, session) to completedOn }
    }
    val studiedDates = (topics.mapNotNull { it.topic.studyDate() } + completed.map { it.second }).toSet()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val nextTask = topics.mapNotNull { ref ->
        val topic = ref.topic
        val nextDate = if (!topic.status.isStudied) topic.plannedDate?.take(10)
        else if (topic.status == TopicStatus.REVISION_NEEDED) {
            topic.revisionReminderDates.map { it.take(10) }.filter { it > date }.minOrNull()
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

private fun com.safarparmar.app.domain.model.studyplanner.StudyTopic.studyDate(): String? =
    if (status.isStudied) (completedDate ?: plannedDate)?.take(10) else null
