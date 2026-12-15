package com.safarparmar.app.ui.studyplanner.plan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyChapter
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.StudySubject
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.ui.studyplanner.PlannerActions
import com.safarparmar.app.ui.studyplanner.StudyPlannerTab
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import com.safarparmar.app.ui.studyplanner.logic.todayKey
import com.safarparmar.app.ui.theme.SafarTheme
import java.lang.reflect.Proxy
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RevisionFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun undatedRevisionCanOpenTheSharedScheduler() {
        val plan = StudyPlan(
            id = "exam",
            title = "Exam",
            subjects = listOf(StudySubject(name = "Geometry", chapters = listOf(
                StudyChapter(topics = listOf(StudyTopic(id = "chords", name = "Chords", status = TopicStatus.REVISION_NEEDED))),
            ))),
        )

        compose.setContent { SafarTheme { RevisionScreen(plan, actions(), busy = false) } }
        compose.onNodeWithText(text(R.string.planner_reviews_need_date)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.common_schedule)).performClick()
        compose.onNodeWithText(text(R.string.planner_suggested_review_dates)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.planner_custom_date)).assertIsDisplayed()
    }

    @Test fun failedSaveRetainsDateAndAllowsRetry() {
        val tomorrow = LocalDate.parse(todayKey()).plusDays(1).toString()
        var pendingResult: ((String?) -> Unit)? = null
        var submittedDates: List<String> = emptyList()
        var dismissed = false
        compose.setContent {
            SafarTheme {
                RevisionScheduleSheet(
                    topic = StudyTopic(id = "chords", name = "Chords"),
                    examDate = tomorrow,
                    onRevisionScheduled = { dates, _, result ->
                        submittedDates = dates
                        pendingResult = result
                    },
                    onMoveRevision = { _, _, _ -> error("No move expected") },
                    onRemoveSchedule = { error("No removal expected") },
                    onDismiss = { dismissed = true },
                )
            }
        }
        compose.onNodeWithText(text(R.string.common_schedule)).performClick()
        compose.onNodeWithText(text(R.string.planner_review_saving)).assertIsNotEnabled()
        compose.runOnIdle { requireNotNull(pendingResult)("Try again after reconnecting") }
        compose.onNodeWithText("Try again after reconnecting").assertIsDisplayed()
        compose.onNodeWithText(readableDate(tomorrow)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.common_schedule)).performClick()
        compose.runOnIdle {
            assertEquals(listOf(tomorrow), submittedDates)
            requireNotNull(pendingResult)(null)
            assertEquals(true, dismissed)
        }
    }

    @Test fun todayCountsTwoReviewsForTheSameTopicAlongsideTheStudyCompletion() {
        val today = LocalDate.parse(todayKey())
        val topic = StudyTopic(
            id = "chords", name = "Chords", status = TopicStatus.REVISION_NEEDED,
            completedDate = today.toString(),
            revisionReminderDates = listOf(today.minusDays(2).toString(), today.toString()),
        )
        val plan = StudyPlan(id = "exam", title = "Exam", subjects = listOf(
            StudySubject(name = "Geometry", chapters = listOf(StudyChapter(topics = listOf(topic)))),
        ))
        compose.setContent {
            SafarTheme {
                PlanTabScreen(plan, actions(), StudyPlannerTab.TODAY, onNavigate = {})
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.planner_reviews_due_count, 2, 2))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.planner_warm_tasks_done, 1, 3)).assertIsDisplayed()
    }

    @Test fun examDayStillLetsTheStudentFinishStudying() {
        var finished = false
        compose.setContent {
            SafarTheme {
                RevisionScheduleSheet(
                    topic = StudyTopic(id = "chords", name = "Chords"),
                    examDate = todayKey(),
                    onRevisionScheduled = { _, _, _ -> error("No dates available") },
                    onMoveRevision = { _, _, _ -> error("No move expected") },
                    onRemoveSchedule = { error("No removal expected") },
                    onFinishWithoutReview = { finished = true },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText(text(R.string.planner_no_review_slots)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.common_schedule)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.planner_finish_without_review)).performClick()
        compose.runOnIdle { assertEquals(true, finished) }
    }

    private fun actions(): PlannerActions = Proxy.newProxyInstance(
        PlannerActions::class.java.classLoader,
        arrayOf(PlannerActions::class.java),
    ) { proxy, method, args ->
        when (method.name) {
            "equals" -> proxy === args?.singleOrNull()
            "hashCode" -> System.identityHashCode(proxy)
            "toString" -> "Test planner actions"
            else -> null
        }
    } as PlannerActions

    private fun text(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
