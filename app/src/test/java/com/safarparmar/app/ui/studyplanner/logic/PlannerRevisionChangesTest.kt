package com.safarparmar.app.ui.studyplanner.logic

import com.safarparmar.app.data.remote.api.TopicPatchRequest
import com.safarparmar.app.domain.model.studyplanner.RevisionCompletion
import com.safarparmar.app.domain.model.studyplanner.StudyChapter
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.StudySubject
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.studyplanner.plan.computeSpacedRevisionDates
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlannerRevisionChangesTest {
    private val start = LocalDate.parse("2026-12-11")
    private val dates = listOf("2026-12-12", "2026-12-14", "2026-12-18", "2026-12-25", "2027-01-10")

    @Test
    fun suggestedDatesPreviewOnlyAvailableReviews() {
        assertEquals(dates, computeSpacedRevisionDates(start))
        assertEquals(dates.take(1), computeSpacedRevisionDates(start, start.plusDays(2)))
        assertEquals(emptyList<String>(), computeSpacedRevisionDates(start, start))
    }

    @Test
    fun finishFiveReviewsAndUndoTheLast() {
        var topic = topic()
        dates.forEachIndexed { index, date ->
            topic = topic.applyRevision(requireNotNull(topic.reviewCompletionPatch(date, date, complete = true)))
            assertEquals(dates.drop(index + 1), topic.pendingReviewDays())
            assertEquals(dates.take(index + 1), topic.completedReviewDays().keys.toList())
            assertNull(topic.reviewCompletionPatch(date, date, complete = true))
        }
        assertEquals(TopicStatus.DONE, topic.status)
        val undone = topic.applyRevision(requireNotNull(topic.reviewCompletionPatch(dates.last(), dates.last(), complete = false)))
        assertEquals(TopicStatus.REVISION_NEEDED, undone.status)
        assertEquals(listOf(dates.last()), undone.pendingReviewDays())
        assertEquals(dates.dropLast(1), undone.completedReviewDays().keys.toList())
    }

    @Test
    fun retryAgainstFreshPlanKeepsOtherEditsAndLateCompletionDate() {
        val original = topic()
        val afterRemote = original.copy(
            revisionReminderDates = listOf(dates[0], dates[2], dates[3], "2027-01-11"),
            revisionCompletedDates = listOf(dates[1]),
            revisionCompletionLog = listOf(RevisionCompletion(dates[1], "2026-12-15")),
        )
        val patch = requireNotNull(afterRemote.reviewCompletionPatch(dates[0], "2026-12-16", complete = true))
        assertEquals(listOf(dates[2], dates[3], "2027-01-11"), patch.revisionReminderDates)
        assertEquals(listOf(
            RevisionCompletion(dates[0], "2026-12-16"),
            RevisionCompletion(dates[1], "2026-12-15"),
        ), patch.revisionCompletionLog)
        assertNull(afterRemote.reviewCompletionPatch(dates[1], "2026-12-16", complete = true))
    }

    @Test
    fun todayAndRevisionsUseTheSamePendingDates() {
        val topic = topic().copy(
            revisionReminderDates = listOf(dates[0], dates[0], dates[1], dates[2]),
            revisionCompletedDates = listOf(dates[1]),
            revisionCompletionLog = listOf(RevisionCompletion(dates[1], "2026-12-15")),
        )
        val plan = StudyPlan(subjects = listOf(StudySubject(chapters = listOf(StudyChapter(topics = listOf(topic))))))
        val today = LocalDate.parse("2026-12-15")
        val scheduled = plan.scheduledReviews()
        assertEquals(listOf(dates[0], dates[2]), scheduled.map { it.date })
        assertEquals(scheduled.take(1), plan.plannerDay(today).pendingReviews)
        assertEquals(listOf(dates[1]), plan.plannerDay(today).completedReviews.map { it.date })
    }

    @Test
    fun removingPendingReviewsKeepsHistory() {
        val topic = topic().applyRevision(requireNotNull(topic().reviewCompletionPatch(dates.first(), "2026-12-16", complete = true)))
        val remaining = topic.pendingReviewDays()
        val removeOne = topic.revisionPatch(remaining.drop(1), topic.completedReviewDays(), "2026-12-16")
        assertEquals(remaining.drop(1), removeOne.revisionReminderDates)
        val removeSchedule = topic.revisionPatch(emptyList(), topic.completedReviewDays(), "2026-12-16")
        assertEquals(TopicStatus.DONE, removeSchedule.status)
        assertEquals(listOf(RevisionCompletion(dates.first(), "2026-12-16")), removeSchedule.revisionCompletionLog)
    }

    @Test
    fun scheduledReviewsAndStudyCompletionEachKeepTheirDateInToday() {
        val today = LocalDate.parse("2026-12-18")
        val reviewed = topic().copy(completedDate = today.toString(), plannedDate = dates.first())
        val undated = StudyTopic(id = "legacy", status = TopicStatus.REVISION_NEEDED)
        val plan = StudyPlan(subjects = listOf(StudySubject(chapters = listOf(StudyChapter(topics = listOf(reviewed, undated))))))

        val day = plan.plannerDay(today)
        assertEquals(listOf(reviewed.id), day.studies.map { it.topic.id })
        assertEquals(1, day.studied)
        assertEquals(dates.take(3), day.pendingReviews.map { it.date })
        assertEquals(listOf(undated.id), plan.reviewsWithoutDates().map { it.topic.id })
    }

    private fun topic() = StudyTopic(id = "algebra", status = TopicStatus.REVISION_NEEDED, revisionReminderDates = dates)

    private fun StudyTopic.applyRevision(patch: TopicPatchRequest) = copy(
        status = requireNotNull(patch.status),
        plannedDate = patch.plannedDate,
        revisionReminderDates = patch.revisionReminderDates.orEmpty(),
        revisionCompletedDates = patch.revisionCompletedDates,
        revisionCompletionLog = patch.revisionCompletionLog,
    )
}
