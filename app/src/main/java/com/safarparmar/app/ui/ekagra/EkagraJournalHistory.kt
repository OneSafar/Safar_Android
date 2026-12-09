package com.safarparmar.app.ui.ekagra

import com.safarparmar.app.domain.model.EkagraAnalyticsFocusSession
import com.safarparmar.app.domain.model.EkagraAnalyticsStats
import kotlin.math.roundToInt

/** Server/client identity is authoritative; never match unrelated sessions by duration/title. */
internal fun mergeJournalHistory(server: EkagraAnalyticsStats, local: List<PendingEkagraSessionSave>): EkagraAnalyticsStats {
    val ids = server.focusSessions.flatMap { listOfNotNull(it.id, it.sourceSessionId) }.toSet()
    val usedByDay = mutableMapOf<Long, Int>()
    fun credit(endedAt: String?, seconds: Int): Int {
        val end = focusEndMs(endedAt) ?: return seconds
        var day = focusDayStartMs(end - seconds * 1000L)
        var credited = 0
        while (day < end) {
            val used = usedByDay[day] ?: 0
            val added = minOf(focusSecondsInDay(end, seconds, day), DAILY_FOCUS_SECONDS - used)
            usedByDay[day] = used + added
            credited += added
            day += FOCUS_DAY_MS
        }
        return credited
    }
    server.focusSessions.forEach { credit(it.endedAt, it.actualSeconds.takeIf { value -> value > 0 } ?: it.actualMinutes * 60) }
    val additions = local.filter { it.mode !in listOf("short", "long") && it.clientSessionId !in ids && it.serverId !in ids }
        .distinctBy { it.clientSessionId }
        .sortedBy { it.endedAt }
        .mapNotNull { session ->
            val seconds = credit(session.endedAt, session.actualDurationSeconds ?: session.actualDurationMinutes * 60)
            if (seconds <= 0) return@mapNotNull null
            EkagraAnalyticsFocusSession(
                id = session.serverId ?: session.clientSessionId, sourceSessionId = session.clientSessionId,
                startedAt = session.startedAt, endedAt = session.endedAt,
                durationMinutes = session.plannedDurationMinutes, actualMinutes = (seconds / 60.0).roundToInt(),
                actualSeconds = seconds,
                taskText = session.taskTitle, associatedGoalId = session.goalId, isGoalLinked = session.goalId != null,
                timerMode = session.mode, endReason = session.endReason, pendingSync = session.serverId == null,
            )
        }
    return server.copy(focusSessions = (server.focusSessions + additions).sortedByDescending { it.endedAt },
        totalFocusMinutes = server.totalFocusMinutes + (additions.sumOf { it.actualSeconds } / 60.0).roundToInt(),
        totalSessions = server.totalSessions + additions.size)
}
