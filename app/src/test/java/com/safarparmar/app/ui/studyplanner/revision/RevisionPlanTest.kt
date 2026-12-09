package com.safarparmar.app.ui.studyplanner.revision

import androidx.lifecycle.SavedStateHandle
import com.safarparmar.app.data.remote.api.PlanPreviewRequest
import com.safarparmar.app.data.remote.api.PlanPreviewResult
import com.safarparmar.app.data.remote.api.PlanPreviewSummary
import com.safarparmar.app.domain.model.studyplanner.ExamTemplate
import com.safarparmar.app.domain.model.studyplanner.StudyChapter
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.StudySubject
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TemplateChapter
import com.safarparmar.app.domain.model.studyplanner.TemplateSubject
import com.safarparmar.app.domain.model.studyplanner.TemplateTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.domain.repository.StudyPlannerRepository
import com.safarparmar.app.ui.studyplanner.logic.TopicRef
import com.safarparmar.app.util.Resource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RevisionPlanTest {
    @Before
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `study ranges include both endpoints and merge overlaps before the exam`() {
        val today = LocalDate.of(2026, 12, 30)
        val exam = today.plusDays(5)
        val ranges = listOf(
            today.minusDays(1)..today.plusDays(2),
            today.plusDays(2)..exam.plusDays(1),
        )
        assertEquals((0L..4L).map(today::plusDays), revisionRangeDates(ranges, today, exam))
        assertEquals(listOf(today), revisionRangeDates(listOf(today..today), today, exam))
    }

    @Test
    fun `range preview reflects moving and removing a scheduled topic`() {
        val today = LocalDate.of(2026, 12, 8)
        val last = today.plusDays(3)
        val repository = mockk<StudyPlannerRepository>()
        val model = RevisionPlanViewModel(repository)
        model.updateTitle("NTPC")
        model.updateDate(last.plusDays(1))
        model.addTopics("Maths", (1..13).joinToString("\n") { "Topic $it" })
        val existing = model.state.value.topics.first()
        model.setStudyDayTopics(listOf(existing), today, add = true)
        assertFalse(model.distributeSelectedTopics(today..last.plusDays(1), today))
        assertEquals(mapOf(existing to today), model.state.value.studyDates)

        assertTrue(model.distributeSelectedTopics(today..last, today))
        val assignments = model.state.value.studyDates
        assertEquals(today, assignments[existing])
        assertEquals(listOf(4, 3, 3, 3), (0L..3L).map { offset ->
            assignments.values.count { it == today.plusDays(offset) }
        })
        assertFalse(model.distributeSelectedTopics(today..last, today))

        val newDate = last.plusDays(2)
        model.updateDate(last.plusDays(3))
        model.buildPreview(today, manualDates = true)
        assertFalse(model.moveStudyTopic(existing, today.minusDays(1), today))
        assertFalse(model.moveStudyTopic(existing, today, today))
        assertFalse(model.moveStudyTopic(existing, last.plusDays(3), today))
        assertTrue(model.moveStudyTopic(existing, newDate, today))
        val preview = model.state.value.preview!!
        assertEquals(13, preview.summary.scheduleAssigned)
        assertTrue(preview.calendarPreview.getValue(newDate.toString()).any { it.topicName == existing.name })
        assertFalse(preview.calendarPreview.getValue(today.toString()).any { it.topicName == existing.name })

        model.unscheduleStudyTopic(existing)
        val updatedPreview = model.state.value.preview!!
        assertEquals(12, updatedPreview.summary.scheduleAssigned)
        assertFalse(newDate.toString() in updatedPreview.calendarPreview)
        assertFalse(existing in model.state.value.studyDates)
        assertTrue(existing in model.state.value.topics)
        model.unscheduleStudyTopic(existing)
        assertEquals(updatedPreview, model.state.value.preview)
    }

    @Test
    fun `study weeks start Monday and support a partial first week across months`() {
        val start = LocalDate.of(2026, 12, 30)
        val followingMonday = LocalDate.of(2027, 1, 4)
        assertEquals(1L, revisionWeekNumber(start, followingMonday.minusDays(1)))
        assertEquals(2L, revisionWeekNumber(start, followingMonday))
        assertEquals(start..followingMonday.minusDays(1), revisionStudyWeek(start, start, followingMonday.plusDays(2)))
        val exam = start.plusDays(3)
        assertEquals(start..exam.minusDays(1), revisionStudyWeek(start, start, exam))
    }

    @Test
    fun `day first preview uses chosen dates and excludes unassigned topics`() {
        val repository = mockk<StudyPlannerRepository>()
        val today = LocalDate.of(2026, 12, 5)
        val handle = SavedStateHandle()
        var model = RevisionPlanViewModel(repository, handle)
        model.updateTitle("NTPC")
        model.updateDate(today.plusDays(3))
        model.addTopics("Maths", "Fractions\nPercentages\nRatios", "Arithmetic")
        val (fractions, percentages) = model.state.value.topics
        model.buildPreview(today, manualDates = true)
        coVerify(exactly = 0) { repository.previewPlan(any()) }
        model.setStudyDayTopics(listOf(fractions, percentages), today, true)
        model.setStudyDayTopics(listOf(percentages), today.plusDays(1), true)
        model = RevisionPlanViewModel(repository, handle)
        model.buildPreview(today, manualDates = true)
        coVerify(exactly = 0) { repository.previewPlan(any()) }
        val preview = model.state.value.preview!!
        assertEquals(listOf("Fractions"), preview.calendarPreview[today.toString()]!!.map { it.topicName })
        assertEquals(listOf("Percentages"), preview.calendarPreview[today.plusDays(1).toString()]!!.map { it.topicName })
        assertEquals(2, preview.summary.scheduleAssigned)
    }

    @Test
    fun `unsupported server leaves the dated preview available without confirming a draft`() {
        val repository = mockk<StudyPlannerRepository>()
        coEvery { repository.previewPlan(any()) } returns Resource.Success(
            PlanPreviewResult("server-draft", "draft", summary = PlanPreviewSummary(1, 1, 1, 0), revisionPlan = true),
        )
        coEvery { repository.deletePlan("server-draft") } returns Resource.Success(Unit)
        val today = LocalDate.now()
        val model = RevisionPlanViewModel(repository)
        model.updateTitle("NTPC")
        model.updateDate(today.plusDays(2))
        model.addTopics("Maths", "Fractions")
        model.setStudyDayTopics(model.state.value.topics, today, true)
        model.buildPreview(today, manualDates = true)
        model.save()
        assertEquals("", model.state.value.preview?.draftId)
        assertFalse(model.state.value.saving)
        coVerify(exactly = 1) { repository.deletePlan("server-draft") }
        coVerify(exactly = 0) { repository.confirmPlan(any()) }
    }

    @Test
    fun `RRB exam choices expire independently`() {
        val lastGraduateDay = LocalDate.of(2026, 12, 31)
        assertTrue(RrbRevisionWindow.isOpen(NtpcRevisionExam.GRADUATE, lastGraduateDay))
        assertFalse(RrbRevisionWindow.isOpen(NtpcRevisionExam.GRADUATE, lastGraduateDay.plusDays(1)))
        assertTrue(RrbRevisionWindow.isOpen(NtpcRevisionExam.UNDERGRADUATE, lastGraduateDay.plusDays(1)))
        assertFalse(RrbRevisionWindow.isOpen(NtpcRevisionExam.UNDERGRADUATE, LocalDate.of(2027, 1, 8)))
    }

    @Test
    fun `both NTPC entries show the same syllabus and preview only explicit picks`() {
        val today = LocalDate.of(2026, 12, 5)
        val template = ExamTemplate(subjects = listOf(
            TemplateSubject(name = "Mathematics", chapters = listOf(
                TemplateChapter(name = "Arithmetic", topics = listOf(TemplateTopic("Percentages"), TemplateTopic("Ratios"))),
            )),
        ))
        NtpcRevisionExam.entries.forEach { exam ->
            val repository = mockk<StudyPlannerRepository>()
            coEvery { repository.getTemplateDetail("rrb-ntpc-atomic-syllabus") } returns Resource.Success(template)
            val request = slot<PlanPreviewRequest>()
            coEvery { repository.previewPlan(capture(request)) } returns Resource.Error("Test response")
            val viewModel = RevisionPlanViewModel(repository)
            viewModel.openNtpcSyllabus(exam, exam.name)

            assertEquals(listOf("Percentages", "Ratios"), viewModel.state.value.topics.map { it.name })
            assertTrue(viewModel.state.value.selectedTopics.isEmpty())
            viewModel.updateDate(today.plusDays(4))
            assertFalse(viewModel.state.value.canPreview(today))
            viewModel.buildPreview(today)
            coVerify(exactly = 0) { repository.previewPlan(any()) }

            viewModel.toggleTopic(viewModel.state.value.topics.last())
            assertTrue(viewModel.state.value.canPreview(today))
            viewModel.buildPreview(today)
            assertEquals(exam.presetId, request.captured.revisionPreset)
            assertEquals(listOf("Ratios"), request.captured.subjects!!.single().chapters.single().topics.map { it.name })
        }
    }

    @Test
    fun `select all and clear all apply to one chapter across pages`() {
        val topics = (1..12).map { TemplateTopic("Topic $it") }
        val template = ExamTemplate(subjects = listOf(
            TemplateSubject(name = "Reasoning", chapters = listOf(
                TemplateChapter(name = "Practice", topics = topics),
                TemplateChapter(name = "Visual", topics = listOf(TemplateTopic("Patterns"))),
            )),
            TemplateSubject(name = "Maths", chapters = listOf(
                TemplateChapter(name = "Practice", topics = listOf(TemplateTopic("Fractions"))),
            )),
        ))
        val repository = mockk<StudyPlannerRepository>()
        coEvery { repository.getTemplateDetail("rrb-ntpc-atomic-syllabus") } returns Resource.Success(template)
        val viewModel = RevisionPlanViewModel(repository)
        viewModel.openNtpcSyllabus(NtpcRevisionExam.GRADUATE, "NTPC")

        viewModel.toggleTopic(RevisionTopic("Maths", "Practice", "Fractions"))
        viewModel.setChapterSelected("Reasoning", "Practice", true)
        assertEquals(13, viewModel.state.value.selected.size)

        viewModel.addTopics("Reasoning", "Custom exercise", "Visual")
        viewModel.setChapterSelected("Reasoning", "Practice", false)
        assertEquals(setOf(
            RevisionTopic("Maths", "Practice", "Fractions"),
            RevisionTopic("Reasoning", "Visual", "Custom exercise"),
        ), viewModel.state.value.selected)
    }

    @Test
    fun `saved syllabus imports choices and keeps existing picks`() {
        val plan = StudyPlan(id = "saved", title = "My exam", subjects = listOf(
            StudySubject(name = "Maths", chapters = listOf(
                StudyChapter(name = "Number System", topics = listOf(
                    StudyTopic(name = "Remainders", status = TopicStatus.REVISION_NEEDED),
                    StudyTopic(name = "Fractions"),
                )),
            )),
        ))
        val repository = mockk<StudyPlannerRepository>()
        coEvery { repository.getPlan("saved") } returns Resource.Success(plan)
        val viewModel = RevisionPlanViewModel(repository)
        viewModel.addTopics("My topics", "Notes")

        viewModel.importFromPlan("saved")

        assertEquals("My exam", viewModel.state.value.title)
        assertEquals(listOf("Notes", "Remainders", "Fractions"), viewModel.state.value.topics.map { it.name })
        assertEquals(listOf("Notes"), viewModel.state.value.selectedTopics.map { it.name })
    }

    @Test
    fun `renaming draft topics and chapters keeps picks and prevents duplicate names`() {
        val viewModel = RevisionPlanViewModel(mockk<StudyPlannerRepository>())
        viewModel.addTopics("Maths", "Fractions\nDecimals", "Arithmetic")
        viewModel.addTopics("Maths", "Equations", "Algebra")
        val fractions = RevisionTopic("Maths", "Arithmetic", "Fractions")
        viewModel.toggleTopic(fractions)
        viewModel.renameTopic(fractions, "decimals")
        viewModel.renameChapter("Maths", "Arithmetic", "algebra")
        assertEquals(fractions, viewModel.state.value.topics.first())

        viewModel.renameTopic(fractions, "Mixed fractions")
        viewModel.renameChapter("Maths", "Arithmetic", "Number practice")

        assertEquals(
            listOf(RevisionTopic("Maths", "Number practice", "Mixed fractions"),
                RevisionTopic("Maths", "Number practice", "Decimals"),
                RevisionTopic("Maths", "Algebra", "Equations")),
            viewModel.state.value.topics,
        )
        assertEquals(listOf("Decimals", "Equations"), viewModel.state.value.selectedTopics.map { it.name })
    }

    @Test
    fun `undo restores removed chapter and its selections without reverting later additions`() {
        val viewModel = RevisionPlanViewModel(mockk<StudyPlannerRepository>())
        viewModel.addTopics("Maths", "Fractions\nDecimals", "Arithmetic")
        viewModel.addTopics("Maths", "Equations", "Algebra")
        viewModel.toggleTopic(RevisionTopic("Maths", "Arithmetic", "Decimals"))
        viewModel.removeChapter("Maths", "Arithmetic")
        val deletion = checkNotNull(viewModel.state.value.removal)
        viewModel.addTopics("Maths", "Graphs", "Algebra")
        viewModel.finishRemoval(deletion.id, undo = true)

        assertEquals(listOf("Fractions", "Decimals", "Equations", "Graphs"), viewModel.state.value.topics.map { it.name })
        assertEquals(listOf("Fractions", "Equations", "Graphs"), viewModel.state.value.selectedTopics.map { it.name })
    }

    @Test
    fun `undo restores a topic under its renamed chapter`() {
        val viewModel = RevisionPlanViewModel(mockk<StudyPlannerRepository>())
        viewModel.addTopics("Maths", "Fractions\nDecimals", "Arithmetic")
        viewModel.removeTopic(RevisionTopic("Maths", "Arithmetic", "Fractions"))
        val deletion = checkNotNull(viewModel.state.value.removal)
        viewModel.renameChapter("Maths", "Arithmetic", "Number practice")
        viewModel.finishRemoval(deletion.id, undo = true)

        assertEquals(listOf("Fractions", "Decimals"), viewModel.state.value.selectedTopics.map { it.name })
        assertTrue(viewModel.state.value.selectedTopics.all { it.chapter == "Number practice" })
    }

    @Test
    fun `save recovers a confirmed plan after a server error`() {
        val repository = mockk<StudyPlannerRepository>()
        val viewModel = draftWithFailedConfirmation(repository)
        coEvery { repository.getPlan("draft") } returns Resource.Success(StudyPlan(id = "draft", status = "active"))

        viewModel.save()
        viewModel.save()

        assertEquals("draft", viewModel.state.value.savedPlanId)
        coVerify(exactly = 1) { repository.confirmPlan("draft") }
    }

    @Test
    fun `editing after an uncertain save does not delete a possibly active plan`() {
        val repository = mockk<StudyPlannerRepository>()
        val viewModel = draftWithFailedConfirmation(repository)
        coEvery { repository.getPlan("draft") } returns Resource.Error("Network unavailable")

        viewModel.save()
        viewModel.editSetup()

        assertEquals(null, viewModel.state.value.preview)
        assertEquals(1, viewModel.state.value.selectedTopics.size)
        coVerify(exactly = 0) { repository.deletePlan(any()) }
    }

    private fun draftWithFailedConfirmation(repository: StudyPlannerRepository): RevisionPlanViewModel {
        val today = LocalDate.of(2026, 12, 5)
        coEvery { repository.previewPlan(any()) } returns Resource.Success(
            PlanPreviewResult("draft", "draft", summary = PlanPreviewSummary(1, 1, 1, 0), revisionPlan = true),
        )
        coEvery { repository.confirmPlan("draft") } returns Resource.Error("Server error", code = 500)
        return RevisionPlanViewModel(repository).apply {
            updateTitle("Exam")
            updateDate(today.plusDays(2))
            addTopics("Maths", "Fractions")
            buildPreview(today)
        }
    }

    @Test
    fun `restored draft keeps exam settings and edited selections`() {
        val repository = mockk<StudyPlannerRepository>()
        val handle = SavedStateHandle()
        val examDate = LocalDate.of(2026, 12, 23)
        val original = RevisionPlanViewModel(repository, handle).apply {
            updateTitle("Railway exam")
            updateDate(examDate)
            updatePace(5)
            toggleRestDay(1)
            addTopics("Maths", "Fractions\nDecimals", "Arithmetic")
            renameTopic(RevisionTopic("Maths", "Arithmetic", "Fractions"), "Mixed fractions")
            toggleTopic(RevisionTopic("Maths", "Arithmetic", "Decimals"))
        }
        val restored = RevisionPlanViewModel(repository, handle).state.value

        assertEquals("Railway exam", restored.title)
        assertEquals(examDate, restored.examDate)
        assertEquals(setOf(1), restored.offDays)
        assertEquals(5, restored.dailyGoal)
        assertEquals(original.state.value.topics, restored.topics)
        assertEquals(listOf("Mixed fractions"), restored.selectedTopics.map { it.name })
        assertFalse(restored.busy)
    }

    @Test
    fun `restored draft checks an interrupted save without confirming twice`() {
        val repository = mockk<StudyPlannerRepository>()
        val handle = SavedStateHandle()
        val today = LocalDate.of(2026, 12, 5)
        coEvery { repository.previewPlan(any()) } returns Resource.Success(
            PlanPreviewResult("draft", "draft", summary = PlanPreviewSummary(1, 1, 1, 0), revisionPlan = true),
        )
        coEvery { repository.confirmPlan("draft") } coAnswers { kotlinx.coroutines.awaitCancellation() }
        coEvery { repository.getPlan("draft") } returns Resource.Success(StudyPlan(id = "draft", status = "active"))
        RevisionPlanViewModel(repository, handle).apply {
            updateTitle("Exam")
            updateDate(today.plusDays(2))
            addTopics("Maths", "Fractions")
            buildPreview(today)
            save()
        }

        assertEquals("draft", RevisionPlanViewModel(repository, handle).state.value.savedPlanId)
        coVerify(exactly = 1) { repository.confirmPlan("draft") }
    }

    @Test
    fun `a topic reaches completion when all scheduled follow ups are done`() {
        val today = "2026-12-05"
        val subject = StudySubject(name = "Maths")
        val chapter = StudyChapter(name = "Arithmetic")
        val topic = StudyTopic(
            status = TopicStatus.REVISION_NEEDED,
            revisionReminderDates = listOf("2026-12-04", today, today, "2026-12-07"),
            revisionCompletedDates = listOf(today),
        )
        val progress = revisionProgress(listOf(TopicRef(subject, chapter, topic)), today)

        assertEquals(0, progress.percent)
        assertEquals(2, progress.followUpsLeft)
        assertEquals(1, progress.todayLeft)
        assertEquals(1, progress.overdue)
        assertEquals(1, progress.studyDaysLeft)
        assertEquals(100, revisionProgress(listOf(TopicRef(subject, chapter, topic.copy(status = TopicStatus.DONE, revisionReminderDates = emptyList()))), today).percent)
    }

    @Test
    fun `tracker includes unscheduled work in remaining without adding study days`() {
        val today = "2026-12-05"
        val subject = StudySubject(name = "Mathematics")
        val chapter = StudyChapter(name = "Arithmetic")
        val topics = listOf(
            StudyTopic(name = "Done", status = TopicStatus.DONE, plannedDate = today),
            StudyTopic(name = "Review today", plannedDate = today),
            StudyTopic(name = "Review tomorrow", plannedDate = "2026-12-06"),
            StudyTopic(name = "Also tomorrow", plannedDate = "2026-12-06"),
            StudyTopic(name = "Overdue", plannedDate = "2026-12-04"),
            StudyTopic(name = "Unscheduled"),
        )

        val progress = revisionProgress(topics.map { TopicRef(subject, chapter, it) }, today)

        assertEquals(1, progress.done)
        assertEquals(5, progress.remaining)
        assertEquals(1, progress.todayLeft)
        assertEquals(2, progress.studyDaysLeft)
        assertEquals(1, progress.overdue)
        assertEquals(1, progress.undated)
        assertEquals(16, progress.percent)
    }

    @Test
    fun `today counts scheduled topics even when completed early and excludes catch-up work`() {
        val today = "2026-12-07"
        val yesterday = "2026-12-06"
        val subject = StudySubject(name = "Maths")
        val chapter = StudyChapter(name = "Arithmetic")
        val topics = listOf(
            StudyTopic(plannedDate = today),
            StudyTopic(plannedDate = today, completedDate = today, status = TopicStatus.DONE),
            StudyTopic(plannedDate = today, completedDate = yesterday, status = TopicStatus.DONE),
            StudyTopic(plannedDate = yesterday, completedDate = today, status = TopicStatus.DONE),
            StudyTopic(plannedDate = yesterday, completedDate = yesterday, status = TopicStatus.DONE),
            StudyTopic(plannedDate = "2026-12-08"),
        )
        val scheduled = revisionTopicsScheduledFor(topics.map { TopicRef(subject, chapter, it) }, today)

        assertEquals(3, scheduled.size)
        assertEquals(2, scheduled.count { it.topic.status.isStudied })
    }

    @Test
    fun `subject progress counts completed topics against all selected topics for the subject`() {
        val subject = StudySubject(name = "Maths")
        val chapter = StudyChapter(name = "Arithmetic")
        val topics = listOf(
            StudyTopic(status = TopicStatus.DONE),
            StudyTopic(plannedDate = "2026-12-08"),
            StudyTopic(status = TopicStatus.REVISION_NEEDED, revisionReminderDates = listOf("2026-12-09")),
            StudyTopic(),
        )
        val count = revisionSubjectProgress(topics.map { TopicRef(subject, chapter, it) })

        assertEquals(RevisionCompletionCount(done = 1, total = 4), count)
        assertEquals(25, count.percent)
        assertEquals(0, revisionSubjectProgress(emptyList()).percent)
    }

    @Test
    fun `NTPC progress groups science static GK and current affairs into General Awareness`() {
        val plan = StudyPlan(
            revisionPreset = NtpcRevisionExam.GRADUATE.presetId,
            subjects = listOf("Mathematics", "General Intelligence and Reasoning", "General Science",
                "General Awareness - Static GK", "Current Affairs").map { name ->
                StudySubject(name = name, chapters = listOf(StudyChapter(topics = listOf(StudyTopic()))))
            },
        )

        val groups = plan.revisionSubjects()

        assertEquals(setOf("Mathematics", "General Intelligence and Reasoning", "General Awareness"), groups.keys)
        assertEquals(3, groups.getValue("General Awareness").size)
        assertEquals(5, plan.copy(revisionPreset = null).revisionSubjects().size)
    }
}
