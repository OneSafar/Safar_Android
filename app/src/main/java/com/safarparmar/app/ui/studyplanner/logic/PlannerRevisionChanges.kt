package com.safarparmar.app.ui.studyplanner.logic

import com.safarparmar.app.data.remote.api.TopicPatchRequest
import com.safarparmar.app.domain.model.studyplanner.RevisionCompletion
import com.safarparmar.app.domain.model.studyplanner.StudyTopic
import com.safarparmar.app.domain.model.studyplanner.TopicStatus

/** A review is identified by its topic and scheduled day, even when completed late. */
internal fun StudyTopic.reviewCompletionPatch(
    date: String,
    today: String,
    complete: Boolean,
): TopicPatchRequest? {
    val history = completedReviewDays().toMutableMap()
    val pending = pendingReviewDays().toMutableList()
    if (complete) {
        if (!pending.remove(date)) return null
        history[date] = today
    } else {
        if (history.remove(date) == null) return null
        pending.add(date)
        pending.sort()
    }
    return revisionPatch(pending, history, today)
}

internal fun StudyTopic.revisionPatch(
    pending: List<String>,
    history: Map<String, String>,
    today: String,
    scheduleType: String? = revisionScheduleType,
): TopicPatchRequest = TopicPatchRequest(
    status = if (pending.isEmpty()) TopicStatus.DONE else TopicStatus.REVISION_NEEDED,
    plannedDate = pending.firstOrNull().orEmpty(),
    pinned = pending.isNotEmpty(),
    clientDateKey = today,
    revisionReminderDates = pending,
    revisionCompletedDates = history.keys.sorted(),
    revisionCompletionLog = history.toSortedMap().map { (date, completedOn) ->
        RevisionCompletion(sessionDate = date, completedDate = completedOn)
    },
    revisionScheduleType = scheduleType?.takeIf { pending.isNotEmpty() },
)
