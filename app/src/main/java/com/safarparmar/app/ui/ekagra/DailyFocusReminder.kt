package com.safarparmar.app.ui.ekagra

import android.content.Context
import android.os.SystemClock
import com.google.gson.Gson
import com.safarparmar.app.data.remote.api.DailyFocusBudgetResponse
import com.safarparmar.app.data.remote.api.FocusApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.Instant

internal const val DAILY_FOCUS_SECONDS = 16 * 60 * 60
internal const val FOCUS_DAY_MS = 86_400_000L
private const val IST_OFFSET_MS = 19_800_000L

internal fun focusDayStartMs(nowMs: Long): Long =
    Math.floorDiv(nowMs + IST_OFFSET_MS, FOCUS_DAY_MS) * FOCUS_DAY_MS - IST_OFFSET_MS

internal fun focusSecondsInDay(endedMs: Long, seconds: Int, dayStartMs: Long): Int {
    val start = maxOf(endedMs - seconds.coerceAtLeast(0) * 1000L, dayStartMs)
    val end = minOf(endedMs, dayStartMs + FOCUS_DAY_MS)
    return ((end - start).coerceAtLeast(0L) / 1000L).toInt()
}

internal fun focusEndMs(endedAt: String?): Long? =
    endedAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

/** Uses server totals when available and locally finalized sessions while offline. */
internal class DailyFocusReminder(
    context: Context,
    private val api: FocusApi,
    private val scope: CoroutineScope,
    private val onLimitReached: () -> Unit,
) {
    private val preferences = context.getSharedPreferences("ekagra_daily_focus", Context.MODE_PRIVATE)
    private val gson = Gson()
    private var owner: String? = null
    private var serverBudget: DailyFocusBudgetResponse? = null
    private var localSessions = emptyList<PendingEkagraSessionSave>()
    private var lastRequestedAt: Long? = null
    private var request: Job? = null
    private var journalLoaded = false

    init {
        scope.launch {
            EkagraSessionJournal.get(context).observe().collect { sessions ->
                localSessions = sessions
                journalLoaded = true
            }
        }
    }

    fun setOwner(account: String?) {
        if (owner == account) return
        request?.cancel()
        owner = account
        lastRequestedAt = null
        serverBudget = account?.let { id ->
            runCatching { gson.fromJson(preferences.getString("budget:$id", null), DailyFocusBudgetResponse::class.java) }.getOrNull()
        }
    }

    fun check(nowMs: Long, activeSeconds: Int, activeId: String?, endingAtMs: Long = nowMs) {
        val account = owner ?: return
        val dayStart = focusDayStartMs(nowMs)
        if (preferences.getLong("notified:$account", -1L) == dayStart) return
        refresh(account)
        val budget = serverBudget?.takeIf { it.dayStartMs == dayStart }
        if (!journalLoaded && budget == null && activeSeconds < DAILY_FOCUS_SECONDS) return
        val knownIds = budget?.sessionIds.orEmpty()
        val savedSeconds = localSessions.asSequence()
            .filter { it.ownerId == account && it.mode !in listOf("short", "long") }
            .filter { it.clientSessionId != activeId && it.clientSessionId !in knownIds && it.serverId?.let(knownIds::contains) != true }
            .sumOf { session ->
                val end = focusEndMs(session.endedAt) ?: return@sumOf 0
                focusSecondsInDay(end, session.actualDurationSeconds ?: session.actualDurationMinutes * 60, dayStart)
            }
        val currentSeconds = if (activeId?.let(knownIds::contains) == true) 0 else focusSecondsInDay(endingAtMs, activeSeconds, dayStart)
        if ((budget?.creditedSeconds ?: 0) + savedSeconds + currentSeconds < (budget?.limitSeconds ?: DAILY_FOCUS_SECONDS)) return
        preferences.edit().putLong("notified:$account", dayStart).apply()
        onLimitReached()
    }

    private fun refresh(account: String) {
        val now = SystemClock.elapsedRealtime()
        if (request?.isActive == true || lastRequestedAt?.let { now - it < 60_000 } == true) return
        lastRequestedAt = now
        request = scope.launch {
            try {
                val newBudget = api.getDailyFocusBudget().body() ?: return@launch
                if (owner != account) return@launch
                serverBudget = newBudget
                preferences.edit().putString("budget:$account", gson.toJson(newBudget)).apply()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A network error leaves the last known budget and local journal available.
            }
        }
    }
}
