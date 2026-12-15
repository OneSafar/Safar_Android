package com.safarparmar.app.ui.ekagra

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safarparmar.app.data.remote.dto.EkagraSession
import com.safarparmar.app.data.remote.dto.FocusStatsResponse
import com.safarparmar.app.domain.model.EkagraAnalyticsFocusSession
import com.safarparmar.app.domain.model.EkagraAnalyticsRecentSession
import com.safarparmar.app.domain.model.EkagraAnalyticsStats
import com.safarparmar.app.domain.model.Goal
import com.safarparmar.app.domain.model.GoalLinkedSession
import com.safarparmar.app.domain.repository.EkagraRepository
import com.safarparmar.app.domain.repository.HomeRepository
import com.safarparmar.app.domain.repository.StudyPlannerRepository
import com.safarparmar.app.data.remote.api.TopicPatchRequest
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
import com.safarparmar.app.util.IstDateUtils
import com.safarparmar.app.util.Resource
import com.safarparmar.app.ui.studyplanner.logic.completedReviewDays
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.logic.reviewCompletionPatch
import com.safarparmar.app.ui.studyplanner.logic.todayKey
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

sealed class StatsUiState {
    object Loading : StatsUiState()
    data class Success(val data: FocusStatsResponse) : StatsUiState()
    data class Error(val message: String) : StatsUiState()
}

@HiltViewModel
class EkagraViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repo: EkagraRepository,
    private val homeRepo: HomeRepository,
    private val plannerRepo: StudyPlannerRepository,
    val dataStore: com.safarparmar.app.data.local.SafarDataStore,
    val focusShieldRepo: com.safarparmar.app.ui.ekagra.focusshield.FocusShieldRepository,
    private val historyStore: EkagraHistoryStore,
    private val studyCircleApi: com.safarparmar.app.data.remote.api.StudyCircleApi,
) : ViewModel() {

    sealed interface StudyTimeSaveResult {
        data object Saved : StudyTimeSaveResult
        data object SavedOnPhone : StudyTimeSaveResult
    }

    sealed interface TopicDoneResult {
        data object Done : TopicDoneResult
        data class Error(val message: String) : TopicDoneResult
    }

    private val _stats = MutableStateFlow<StatsUiState>(StatsUiState.Loading)
    val stats = _stats.asStateFlow()

    // Kept for screen compatibility, but active/open sessions are now local-only drafts.
    private val _openSessions = MutableStateFlow<List<EkagraSession>>(emptyList())
    val openSessions = _openSessions.asStateFlow()

    private val _studyCircleLiveSummary = MutableStateFlow<com.safarparmar.app.data.remote.dto.StudyCircleLiveSummaryDto?>(null)
    val studyCircleLiveSummary = _studyCircleLiveSummary.asStateFlow()

    private val _myCircles = MutableStateFlow<List<com.safarparmar.app.data.remote.dto.StudyCircleSummaryDto>>(emptyList())
    val myCircles = _myCircles.asStateFlow()

    private val _selectedStudyCircle = MutableStateFlow<com.safarparmar.app.data.remote.dto.StudyCircleSummaryDto?>(null)
    val selectedStudyCircle = _selectedStudyCircle.asStateFlow()

    private val _activeSession = MutableStateFlow<EkagraSession?>(null)
    val activeSession = _activeSession.asStateFlow()

    private val _ekagraAnalytics = MutableStateFlow(EkagraAnalyticsStats())
    private var accountId: String? = null
    private val _draftOwner = MutableStateFlow<String?>(null)
    internal val draftOwner = _draftOwner.asStateFlow()
    private val journal = EkagraSessionJournal.get(appContext)
    val saveError = journal.errors.asStateFlow()
    val historyState = historyStore.state
    val ekagraAnalytics = combine(_ekagraAnalytics, journal.observe(), historyState) { server, local, history ->
        if (history.owner != accountId) return@combine EkagraAnalyticsStats()
        val cachedById = history.data.focusSessions.associateBy { it.id }
        val recentById = history.data.recentSessions.associateBy { it.id }
        val visible = server.copy(
            focusSessions = server.focusSessions.filter {
                it.id !in history.suppressedSessionIds && it.sourceSessionId !in history.suppressedSessionIds
            }.map { row ->
                val cached = cachedById[row.id] ?: row
                pendingTitleOverrides[row.id]?.let { cached.copy(taskText = it) } ?: cached
            },
            recentSessions = server.recentSessions.filter { it.id !in history.suppressedSessionIds }
                .map { recentById[it.id] ?: it },
        )
        mergeJournalHistory(visible, local.filter { it.ownerId == accountId && it.clientSessionId !in history.suppressedSessionIds && it.serverId !in history.suppressedSessionIds })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EkagraAnalyticsStats())

    fun retryPendingSaves() {
        EkagraSessionSaveWorker.enqueue(appContext)
        viewModelScope.launch {
            runCatching { journal.retryWrites().await(); EkagraSessionSaveWorker.drainPendingSaves(appContext) }
            TimerService.live?.retryRecovery()
            loadEkagraAnalytics()
        }
    }

    private val _tasks = MutableStateFlow<List<Goal>>(emptyList())
    val tasks = _tasks.asStateFlow()

    private val _allGoals = MutableStateFlow<List<Goal>>(emptyList())
    val allGoals = _allGoals.asStateFlow()

    private val _linkedSessions = MutableStateFlow<List<GoalLinkedSession>>(emptyList())
    val linkedSessions = _linkedSessions.asStateFlow()

    fun loadLinkedSessions() {
        viewModelScope.launch {
            when (val r = repo.getLinkedSessions()) {
                is Resource.Success -> _linkedSessions.value = r.data
                is Resource.Error, is Resource.Loading -> Unit
            }
        }
    }

    private val _topicLinkedSessions = MutableStateFlow<List<com.safarparmar.app.domain.model.TopicLinkedSession>>(emptyList())
    val topicLinkedSessions = _topicLinkedSessions.asStateFlow()

    fun loadTopicLinkedSessions(planId: String? = null) {
        viewModelScope.launch {
            when (val r = repo.getTopicLinkedSessions(planId)) {
                is Resource.Success -> _topicLinkedSessions.value = r.data
                is Resource.Error, is Resource.Loading -> Unit
            }
        }
    }

    private var activeSessionId: String? = null
    private var sessionStartedAt: String? = null

    val showDurationPrompt = dataStore.showEkagraDurationPrompt.stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val ekagraTags = dataStore.ekagraTags.stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = DEFAULT_EKAGRA_TAGS,
    )

    val ekagraTagColors = dataStore.ekagraTagColors.stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = DEFAULT_TAG_COLORS,
    )

    fun addTag(tag: String, colorHex: String? = null) {
        viewModelScope.launch {
            dataStore.addEkagraTag(tag, colorHex)
        }
    }

    fun setTagColor(tag: String, colorHex: String) {
        viewModelScope.launch {
            dataStore.setEkagraTagColor(tag, colorHex)
        }
    }

    fun removeTag(tag: String) {
        viewModelScope.launch {
            dataStore.removeEkagraTag(tag)
        }
    }

    fun updateTag(oldTag: String, newTag: String) {
        viewModelScope.launch {
            dataStore.updateEkagraTag(oldTag, newTag)
        }
    }

    fun disableDurationPrompt() {
        viewModelScope.launch {
            dataStore.setShowEkagraDurationPrompt(false)
        }
    }

    fun setAutoStartBreak(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setAutoStartBreak(enabled)
        }
    }

    fun setTimerAlertStyle(style: com.safarparmar.app.data.local.TimerAlertStyle) {
        viewModelScope.launch {
            dataStore.setTimerAlertStyle(style)
        }
    }

    fun setFocusDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            dataStore.setFocusDurationMinutes(minutes)
        }
    }

    fun setBreakDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            dataStore.setBreakDurationMinutes(minutes)
        }
    }

    private val pendingTitleOverrides = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val pendingSessionIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    init {
        viewModelScope.launch {
            dataStore.userId.collect { id ->
                if (accountId != id) {
                    accountId = id
                    _ekagraAnalytics.value = EkagraAnalyticsStats()
                    clearLocalDraft()
                    _draftOwner.value = id
                    pendingSessionIds.clear()
                    pendingTitleOverrides.clear()
                    val cached = historyStore.activate(id)
                    if (accountId == id) _ekagraAnalytics.value = cached.data
                    if (id != null) loadEkagraAnalytics()
                }
            }
        }
        // Initial fetch; periodic refresh is now driven from the screen via
        // repeatOnLifecycle so polling pauses when Ekagra is not on top.
        loadStats()
        refreshEkagra()
        loadTasks()
    }

    fun loadStats() {
        viewModelScope.launch {
            _stats.value = StatsUiState.Loading
            _stats.value = when (val r = repo.getStats()) {
                is Resource.Success -> StatsUiState.Success(r.data)
                is Resource.Error -> StatsUiState.Error(r.message ?: "Error")
                is Resource.Loading -> StatsUiState.Loading
            }
        }
    }

    fun refreshEkagra() {
        _openSessions.value = emptyList()
        loadEkagraAnalytics()
        loadStudyCircleLiveSummary()
    }

    fun loadStudyCircleLiveSummary() {
        viewModelScope.launch {
            try {
                val res = studyCircleApi.getLiveSummary()
                if (res.isSuccessful && res.body() != null) {
                    _studyCircleLiveSummary.value = res.body()
                }
            } catch (_: Exception) {
                // Ignore network error gracefully
            }
            try {
                val circlesRes = studyCircleApi.getMyCircles()
                if (circlesRes.isSuccessful && circlesRes.body() != null) {
                    val circles = circlesRes.body()!!.circles
                    _myCircles.value = circles
                    val savedId = dataStore.selectedStudyCircleId.firstOrNull()
                    val matching = circles.find { it.id == savedId }
                    _selectedStudyCircle.value = matching ?: circles.firstOrNull()
                }
            } catch (_: Exception) {
                // Ignore network error gracefully
            }
        }
    }

    fun selectStudyCircle(circle: com.safarparmar.app.data.remote.dto.StudyCircleSummaryDto) {
        _selectedStudyCircle.value = circle
        viewModelScope.launch {
            dataStore.setSelectedStudyCircleId(circle.id)
        }
    }

    fun loadOpenSessions() {
        _openSessions.value = emptyList()
    }


    fun loadEkagraAnalytics() {
        viewModelScope.launch {
            val requestingAccount = accountId ?: return@launch
            val request = historyStore.beginRefresh(requestingAccount) ?: return@launch
            when (val r = repo.getEkagraAnalytics()) {
                is Resource.Success -> {
                    if (requestingAccount != accountId) return@launch
                    val commit = historyStore.commit(request, r.data)
                    if (commit == HistoryCommit.REJECTED || requestingAccount != accountId) return@launch
                    val raw = historyStore.state.value.data
                    if (commit == HistoryCommit.STORED) journal.reconcile(raw.focusSessions.flatMap { listOfNotNull(it.id, it.sourceSessionId) }.toSet(), requestingAccount)
                    val serverIds = raw.focusSessions.map { it.id }.toSet()
                    pendingSessionIds.removeIf { serverIds.contains(it) }

                    val pendingOptimisticFocus = _ekagraAnalytics.value.focusSessions.filter {
                        !serverIds.contains(it.id) && pendingSessionIds.contains(it.id)
                    }
                    val pendingOptimisticRecent = _ekagraAnalytics.value.recentSessions.filter {
                        !serverIds.contains(it.id) && pendingSessionIds.contains(it.id)
                    }

                    val updatedFocus = (pendingOptimisticFocus + raw.focusSessions).map { session ->
                        val override = pendingTitleOverrides[session.id]
                        if (override != null) {
                            if (session.taskText == override) {
                                pendingTitleOverrides.remove(session.id)
                            }
                            session.copy(taskText = override)
                        } else session
                    }
                    val updatedRecent = (pendingOptimisticRecent + raw.recentSessions).map { session ->
                        val override = pendingTitleOverrides[session.id]
                        if (override != null) {
                            session.copy(taskText = override)
                        } else session
                    }
                    _ekagraAnalytics.value = raw.copy(
                        totalFocusMinutes = raw.totalFocusMinutes,
                        focusSessions = updatedFocus,
                        recentSessions = updatedRecent,
                    )
                }
                is Resource.Error -> historyStore.failed(request)
                is Resource.Loading -> historyStore.failed(request)
            }
        }
    }

    fun loadTasks() {
        viewModelScope.launch {
            when (val r = homeRepo.getGoals()) {
                is Resource.Success -> {
                    _allGoals.value = r.data
                    _tasks.value = r.data.filter { it.source == "ekagra" }
                }
                is Resource.Error -> Unit
                is Resource.Loading -> Unit
            }
        }
    }

    /** A recreated screen attaches to the existing service; it must not create a new ID. */
    internal fun restoreActiveSessionDraft(draft: EkagraSession) {
        if (_activeSession.value != null || accountId.isNullOrBlank() || draft.userId != accountId) return
        activeSessionId = draft.id
        sessionStartedAt = draft.sessionStartedAt
        _activeSession.value = draft
    }

    fun onSessionStarted(
        taskText: String,
        totalSeconds: Int,
        goalId: String? = null,
        goalTitle: String? = null,
        mode: String = "Timer",
        remainingSeconds: Int = totalSeconds,
        clientSessionId: String? = null,
    ) {
        val service = TimerService.live ?: return
        val id = clientSessionId ?: return
        // A Start tap can arrive while storage recovery or foreground promotion
        // is still pending. It must not create a second, unsaved screen identity.
        if (id != service.currentSessionId() || !service.isRunning.value) return
        val now = service.currentSessionStartedAt() ?: Instant.now().toString()
        activeSessionId = id
        sessionStartedAt = now
        _activeSession.value = EkagraSession(
            id = id,
            goalId = goalId,
            goalTitle = goalTitle,
            sessionType = if (goalId.isNullOrBlank()) "named" else "goal",
            sessionTitle = taskText.ifBlank { goalTitle ?: "Untitled" },
            source = if (goalId.isNullOrBlank()) "manual" else "goal_continue",
            status = "active",
            mode = mode,
            totalSeconds = totalSeconds,
            remainingSeconds = remainingSeconds,
            isRunning = true,
            sessionStartedAt = now,
            createdAt = now,
            updatedAt = now,
        )
    }

    fun pauseActiveSession(totalSeconds: Int, secondsLeft: Int, mode: String, goalTitle: String? = null) {
        updateLocalDraft(totalSeconds, secondsLeft, mode, false, goalTitle)
    }

    fun resumeSession(session: EkagraSession, totalSeconds: Int, secondsLeft: Int, mode: String) {
        activeSessionId = session.id
        sessionStartedAt = session.sessionStartedAt ?: Instant.now().toString()
        _activeSession.value = session.copy(
            status = "active",
            mode = mode,
            totalSeconds = totalSeconds,
            remainingSeconds = secondsLeft,
            isRunning = true,
            sessionStartedAt = sessionStartedAt,
            updatedAt = Instant.now().toString(),
        )
    }

    fun syncActiveSession(totalSeconds: Int, secondsLeft: Int, mode: String, isRunning: Boolean, goalTitle: String? = null) {
        updateLocalDraft(totalSeconds, secondsLeft, mode, isRunning, goalTitle)
    }

    private fun updateLocalDraft(totalSeconds: Int, secondsLeft: Int, mode: String, isRunning: Boolean, goalTitle: String?) {
        val current = _activeSession.value ?: return
        val isStopwatch = mode.equals("stopwatch", ignoreCase = true)
        val normalizedTotalSeconds = if (isStopwatch) secondsLeft.coerceAtLeast(0) else totalSeconds
        val normalizedRemainingSeconds = if (isStopwatch) secondsLeft.coerceAtLeast(0)
            else secondsLeft.coerceIn(0, totalSeconds.coerceAtLeast(1))
        _activeSession.value = current.copy(
            status = if (isRunning) "active" else "paused",
            mode = mode,
            totalSeconds = normalizedTotalSeconds,
            remainingSeconds = normalizedRemainingSeconds,
            isRunning = isRunning,
            goalTitle = goalTitle ?: current.goalTitle,
            updatedAt = Instant.now().toString(),
        )
    }

    fun addTitleToActiveSession(title: String) {
        val cleanTitle = title.trim().ifBlank { return }
        val current = _activeSession.value ?: return
        _activeSession.value = current.copy(
            sessionType = if (current.goalId.isNullOrBlank()) "named" else current.sessionType,
            sessionTitle = cleanTitle,
            goalTitle = current.goalTitle,
            source = if (current.goalId.isNullOrBlank()) "manual" else current.source,
            updatedAt = Instant.now().toString(),
        )
    }

    fun linkActiveSessionToGoal(goal: Goal) {
        val current = _activeSession.value ?: return
        _activeSession.value = current.copy(
            goalId = goal.id,
            goalTitle = goal.title,
            sessionType = "goal",
            source = "goal_continue",
            importedFromGoal = goal.importedFromGoal,
            updatedAt = Instant.now().toString(),
        )
    }

    fun createGoalAndCompleteSession(sessionId: String, title: String, totalSeconds: Int, secondsLeft: Int, mode: String, startedAt: String?) {
        val cleanTitle = title.trim().ifBlank { return }
        viewModelScope.launch {
            val today = IstDateUtils.todayKey()
            val nowIso = LocalDateTime.now(ZoneOffset.ofHoursMinutes(5, 30))
                .toInstant(ZoneOffset.ofHoursMinutes(5, 30)).toString()
            when (val created = homeRepo.addGoal(
                title = cleanTitle,
                description = null,
                priority = "medium",
                scheduledDate = today,
                startedAt = nowIso,
                subtasks = emptyList(),
                source = "manual",
                linkedFocusEnabled = false,
                unitType = "binary",
                plannedFocusMinutes = null,
            )) {
                is Resource.Success -> completeSession(
                    sessionId = sessionId,
                    totalSeconds = totalSeconds,
                    secondsLeft = secondsLeft,
                    mode = mode,
                    startedAt = startedAt,
                    taskTitle = cleanTitle,
                    goalId = created.data.id,
                    goalTitle = created.data.title,
                )
                is Resource.Error -> Unit
                is Resource.Loading -> Unit
            }
        }
    }

    fun linkGoalAndSaveSession(
        sessionId: String,
        goal: Goal,
        totalSeconds: Int,
        secondsLeft: Int,
        mode: String,
        startedAt: String?,
        markGoalComplete: Boolean = false,
        endedAt: String? = null,
    ) {
        completeSession(
            sessionId = sessionId,
            totalSeconds = totalSeconds,
            secondsLeft = secondsLeft,
            mode = mode,
            startedAt = startedAt,
            goalId = goal.id,
            goalTitle = goal.title,
            markGoalComplete = markGoalComplete,
            endedAt = endedAt
        )
    }

    fun onSessionCompleted(totalSeconds: Int, secondsLeft: Int, mode: String = "Timer") {
        val id = activeSessionId ?: _activeSession.value?.id ?: "local-${java.util.UUID.randomUUID()}"
        completeSession(id, totalSeconds, secondsLeft, mode, sessionStartedAt)
    }

    fun onSessionStopped(totalSeconds: Int, secondsLeft: Int) {
        pauseActiveSession(totalSeconds, secondsLeft, "Timer")
    }

    /**
     * Renames / re-associates an EXISTING history session in place (keeps its id).
     *
     * This replaces the old "completeSession → save a new row + delete the old one"
     * approach for editing a session that is already saved. That copy-and-delete
     * minted a new id every edit and produced a duplicate whenever the delete half
     * didn't land — the "renamed session clones itself and rotates in pairs" bug.
     * A real in-place update can't duplicate because the row keeps its identity.
     */
    fun updateExistingSession(
        sessionId: String,
        taskTitle: String? = null,
        goalId: String? = null,
        goalTitle: String? = null,
        topicId: String? = null,
        planId: String? = null,
        topicTitle: String? = null,
        markGoalComplete: Boolean = false,
        markTopicDone: Boolean = false,
        studiedMinutes: Int = 0,
        studiedSeconds: Int = 0,
    ) {
        // Optimistic update: instantly reflect the new task title or goal in local UI state
        if (taskTitle != null || goalId != null) {
            taskTitle?.let { pendingTitleOverrides[sessionId] = it }
            val current = _ekagraAnalytics.value
            val updatedFocus = current.focusSessions.map { session ->
                if (session.id == sessionId) {
                    session.copy(
                        taskText = taskTitle ?: session.taskText,
                        associatedGoalId = goalId ?: session.associatedGoalId,
                        isGoalLinked = if (goalId != null) true else session.isGoalLinked,
                    )
                } else session
            }
            val updatedRecent = current.recentSessions.map { session ->
                if (session.id == sessionId) {
                    session.copy(
                        taskText = taskTitle ?: session.taskText,
                        associatedGoalId = goalId ?: session.associatedGoalId,
                        isGoalLinked = if (goalId != null) true else session.isGoalLinked,
                    )
                } else session
            }
            _ekagraAnalytics.value = current.copy(
                focusSessions = updatedFocus,
                recentSessions = updatedRecent,
            )
        }

        viewModelScope.launch {
            when (repo.updateSession(sessionId, taskTitle, goalId, goalTitle, topicId, planId, topicTitle)) {
                is Resource.Success -> {
                    if (markGoalComplete && !goalId.isNullOrBlank()) {
                        val min = if (studiedMinutes > 0) studiedMinutes else studiedSeconds / 60
                        homeRepo.completeGoal(
                            goalId,
                            studiedMinutes = min,
                            studiedSeconds = studiedSeconds,
                            completedViaFocus = true,
                        )
                        homeRepo.invalidateReadSnapshots()
                        com.safarparmar.app.ui.nishtha.goals.GoalEventBus.postGoalUpdated(goalId)
                    } else if (!goalId.isNullOrBlank()) {
                        homeRepo.invalidateReadSnapshots()
                        com.safarparmar.app.ui.nishtha.goals.GoalEventBus.postGoalUpdated(goalId)
                    }
                    if (markTopicDone && !topicId.isNullOrBlank() && !planId.isNullOrBlank()) {
                        plannerRepo.updateTopic(
                            planId,
                            topicId,
                            TopicPatchRequest(status = TopicStatus.DONE, clientDateKey = IstDateUtils.todayKey()),
                        )
                        com.safarparmar.app.ui.studyplanner.PlannerTopicEventBus.postTopicCompleted(planId)
                    }
                    loadStats()
                    loadEkagraAnalytics()
                    loadTasks()
                }
                is Resource.Error, is Resource.Loading -> Unit
            }
        }
    }

    fun linkSavedSessionToGoal(
        sessionId: String,
        goal: Goal,
        markGoalComplete: Boolean,
        onResult: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = if (sessionId.startsWith("local-")) {
                EkagraSessionSaveWorker.linkLocalSession(appContext, sessionId, goal.id, goal.title.ifBlank { goal.text }, markGoalComplete)
            } else repo.linkSessionToGoal(sessionId, goal.id, markGoalComplete)
            when (result) {
                is Resource.Success -> {
                    onResult(true)
                    com.safarparmar.app.ui.nishtha.goals.GoalEventBus.postGoalUpdated(goal.id)
                    homeRepo.invalidateReadSnapshots()
                    loadStats()
                    refreshEkagra()
                    loadTasks()
                }
                is Resource.Error, is Resource.Loading -> onResult(false)
            }
        }
    }

    fun completeSession(
        sessionId: String,
        totalSeconds: Int,
        secondsLeft: Int,
        mode: String = "Timer",
        startedAt: String? = null,
        taskTitle: String? = null,
        goalId: String? = null,
        goalTitle: String? = null,
        markGoalComplete: Boolean = false,
        endedAt: String? = null,
        topicId: String? = null,
        planId: String? = null,
        topicTitle: String? = null,
        markTopicDone: Boolean = false,
    ) {
        // A non-local id identifies a history row that has already been persisted.
        // Organizing it must never mint a replacement row: save-then-delete is not
        // atomic and a failed delete leaves duplicate history entries.
        if (!sessionId.startsWith("local-")) {
            updateExistingSession(
                sessionId = sessionId,
                taskTitle = taskTitle,
                goalId = goalId,
                goalTitle = goalTitle,
                topicId = topicId,
                planId = planId,
                topicTitle = topicTitle,
                markGoalComplete = markGoalComplete,
                markTopicDone = markTopicDone,
            )
            return
        }

        val current = _activeSession.value
        val actualSeconds = if (mode == "stopwatch") secondsLeft else (totalSeconds - secondsLeft)

        // Never persist a zero-length session.
        //
        // actualSeconds is derived as (totalSeconds - secondsLeft), so it is 0 whenever
        // this runs while the timer is still full — most notably the instant an
        // auto-break starts (break is at full length, hasn't ticked yet). Without this
        // guard we POST a `completed: true` session of 0 minutes, which the user reads
        // as "my session didn't save" and which pollutes history and analytics.
        //
        // TimerService's own save path already had this guard (`if (actual == 0) return`);
        // this path did not, which is why the corrupt rows all came from here.
        if (actualSeconds <= 0) return

        // Kept for the backend's older minute-level fields and for planned-vs-actual
        // fallbacks — actualSeconds is the precise value now used for aggregation.
        val actualMinutes = (actualSeconds / 60.0).roundToInt()
        val plannedMinutes = if (mode == "stopwatch") 0 else (totalSeconds / 60.0).roundToInt()
        val started = startedAt ?: current?.sessionStartedAt ?: sessionStartedAt ?: if (mode == "stopwatch") {
            Instant.now().minusSeconds(secondsLeft.toLong()).toString()
        } else {
            Instant.now().minusSeconds((totalSeconds - secondsLeft).toLong()).toString()
        }
        val cleanGoalId = goalId ?: current?.goalId
        val cleanGoalTitle = goalTitle ?: current?.goalTitle
        val cleanTitle = taskTitle?.trim()?.takeIf { it.isNotBlank() && it != "Untitled" }
            ?: current?.sessionTitle?.trim()?.takeIf { it.isNotBlank() && it != "Untitled" }
            ?: cleanGoalTitle
            ?: topicTitle
            ?: "Untitled"
        val shieldWasActive = focusShieldRepo.sessionActive.value || focusShieldRepo.isEnabled.value


        val saveOwner = accountId ?: return
        val pendingSave = PendingEkagraSessionSave(
                ownerId = saveOwner,
                clientSessionId = sessionId,
                mode = mode,
                startedAt = started,
                endedAt = endedAt ?: Instant.now().toString(),
                plannedDurationMinutes = plannedMinutes,
                actualDurationMinutes = actualMinutes,
                actualDurationSeconds = actualSeconds,
                goalId = cleanGoalId?.takeIf { it.isNotBlank() && !it.startsWith("named:") },
                goalTitle = cleanGoalTitle,
                topicId = topicId,
                planId = planId,
                topicTitle = topicTitle,
                markTopicDone = markTopicDone,
                taskTitle = cleanTitle,
                markGoalComplete = markGoalComplete,
                shieldEnabled = shieldWasActive,
                    endReason = if (actualSeconds >= totalSeconds && !mode.equals("stopwatch", true)) "completed" else "user-ended",
        )
        val queuedSave = EkagraPendingSessionSaveStore.enqueue(appContext, pendingSave)
        viewModelScope.launch {
            // Save the new record before touching the old one — if the save fails (no
            // network, process death), we must not have already deleted the original.
            try { queuedSave.await() } catch (_: Exception) { return@launch }
            val saveResult = EkagraSessionSaveWorker.uploadOne(appContext, pendingSave)
            focusShieldRepo.deactivateSession()
            when (saveResult) {
                is Resource.Success -> {
                    if (activeSessionId == sessionId || current?.id == sessionId) clearLocalDraft()
                    val savedId = saveResult.data.id.ifBlank { sessionId }
                    if (savedId != sessionId) {
                        pendingSessionIds.remove(sessionId)
                        pendingSessionIds.add(savedId)
                        pendingTitleOverrides[savedId] = cleanTitle
                        val curr = _ekagraAnalytics.value
                        val updatedFocus = curr.focusSessions.map { if (it.id == sessionId) it.copy(id = savedId) else it }
                        val updatedRecent = curr.recentSessions.map { if (it.id == sessionId) it.copy(id = savedId) else it }
                        _ekagraAnalytics.value = curr.copy(focusSessions = updatedFocus, recentSessions = updatedRecent)
                    }
                    // Fresh goal-linked saves must refresh Goals just like linking
                    // an existing session does, including the keep-open choice.
                    if (!goalId.isNullOrBlank()) {
                        homeRepo.invalidateReadSnapshots()
                        com.safarparmar.app.ui.nishtha.goals.GoalEventBus.postGoalUpdated(goalId)
                    }
                    // Tell the Study Planner (if open in another ViewModel) to reload
                    // this plan so the just-completed topic flips to done live, rather
                    // than only on the planner's next cold load.
                    if (markTopicDone && !topicId.isNullOrBlank() && !planId.isNullOrBlank()) {
                        com.safarparmar.app.ui.studyplanner.PlannerTopicEventBus.postTopicCompleted(planId)
                    }
                    loadStats()
                    loadEkagraAnalytics()
                    loadTasks()
                }
                is Resource.Error, is Resource.Loading -> {
                    // Preserve a confirmed session across process death or lost network.
                    // The worker retries with the same client ID, so the server deduplicates it.
                    EkagraSessionSaveWorker.enqueue(appContext)
                }
            }
        }
    }

    /**
     * Safely records a planner-topic study session before asking whether the
     * topic itself is finished. The local queue is written first, so closing
     * the app or losing internet cannot erase the student's study time.
     */
    internal fun saveTopicStudyTime(
        pending: PendingEndedEkagraSession,
        onResult: (StudyTimeSaveResult) -> Unit,
    ) {
        val actualSeconds = topicStudyActualSeconds(pending)
        if (actualSeconds <= 0) return

        val clientSessionId = pending.sessionId
        val startedAt = pending.startedAt
            ?: Instant.now().minusSeconds(actualSeconds.toLong()).toString()
        val endedAt = pending.endedAt ?: Instant.now().toString()
        val plannedMinutes = if (pending.mode.equals("stopwatch", ignoreCase = true)) {
            0
        } else {
            (pending.totalSeconds / 60.0).roundToInt()
        }
        val shieldWasActive = focusShieldRepo.sessionActive.value || focusShieldRepo.isEnabled.value

        val saveOwner = accountId ?: return
        val queuedTopicSave = EkagraPendingSessionSaveStore.enqueue(
            appContext,
            PendingEkagraSessionSave(
                clientSessionId = clientSessionId,
                ownerId = saveOwner,
                mode = pending.mode,
                startedAt = startedAt,
                endedAt = endedAt,
                plannedDurationMinutes = plannedMinutes,
                actualDurationMinutes = (actualSeconds / 60.0).roundToInt(),
                actualDurationSeconds = actualSeconds,
                goalId = null,
                goalTitle = null,
                topicId = pending.topicId,
                planId = pending.planId,
                topicTitle = pending.topicTitle,
                reviewDate = pending.reviewDate,
                taskTitle = pending.topicTitle ?: "Study from Exam Planner",
                shieldEnabled = shieldWasActive,
                endReason = "user-ended",
            ),
        )
        EkagraSessionSaveWorker.enqueue(appContext)

        viewModelScope.launch {
            try { queuedTopicSave.await() } catch (_: Exception) { return@launch }
            val uploaded = EkagraSessionSaveWorker.drainPendingSaves(appContext)
            if (activeSessionId == clientSessionId || _activeSession.value?.id == clientSessionId) {
                clearLocalDraft()
            }
            focusShieldRepo.deactivateSession()
            loadStats()
            refreshEkagra()
            onResult(if (uploaded) StudyTimeSaveResult.Saved else StudyTimeSaveResult.SavedOnPhone)
        }
    }

    fun markPlannerTopicDone(
        planId: String,
        topicId: String,
        reviewDate: String?,
        onResult: (TopicDoneResult) -> Unit,
    ) {
        viewModelScope.launch {
            suspend fun finishSelectedTask(): Resource<StudyPlan> {
                val plan = when (val result = plannerRepo.getPlan(planId)) {
                    is Resource.Success -> result.data
                    is Resource.Error -> return result
                    is Resource.Loading -> return Resource.Error(appContext.getString(R.string.planner_review_save_error))
                }
                val topic = plan.flattenTopics().firstOrNull { it.topic.id == topicId }?.topic
                    ?: return Resource.Error(appContext.getString(R.string.planner_review_changed))
                val today = todayKey()
                if (reviewDate == null) {
                    if (topic.status.isStudied) return Resource.Success(plan)
                    return plannerRepo.updateTopic(planId, topicId, TopicPatchRequest(status = TopicStatus.DONE, clientDateKey = today))
                }
                if (reviewDate in topic.completedReviewDays()) return Resource.Success(plan)
                if (reviewDate > today) return Resource.Error(appContext.getString(R.string.planner_review_changed))
                val patch = topic.reviewCompletionPatch(reviewDate, today, complete = true)
                    ?: return Resource.Error(appContext.getString(R.string.planner_review_changed))
                return plannerRepo.updateTopic(planId, topicId, patch.copy(expectedPlanVersion = plan.version))
            }
            var result = finishSelectedTask()
            if (result is Resource.Error && result.code == 409) result = finishSelectedTask()
            when (result) {
                is Resource.Success -> {
                    com.safarparmar.app.ui.studyplanner.PlannerTopicEventBus.postTopicCompleted(planId)
                    onResult(TopicDoneResult.Done)
                }
                is Resource.Error -> onResult(
                    TopicDoneResult.Error(
                        if (result.message.isBlank()) "Couldn't mark this topic as done." else result.message,
                    ),
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun discardSession(sessionId: String) {
        if (activeSessionId == sessionId || _activeSession.value?.id == sessionId) {
            clearLocalDraft()
        }
    }

    /**
     * Phase-1 of the new two-phase session end flow.
     *
     * Saves the completed session to the backend immediately with no goal
     * association. On success the callback receives the *server-assigned*
     * session ID (or the client ID if the save only hit the local queue).
     * The caller can then present the goal-linking sheet using that ID.
     *
     * @param isAutoComplete  true when the timer ran out naturally (auto-save
     *                        as "Untitled • <date/time>"); false when the user
     *                        pressed "End" and typed a name.
     */
    fun saveSessionImmediately(
        sessionId: String,
        totalSeconds: Int,
        secondsLeft: Int,
        mode: String = "Timer",
        startedAt: String? = null,
        endedAt: String? = null,
        taskTitle: String? = null,
        isAutoComplete: Boolean = false,
        onSaved: (savedSessionId: String, actualSeconds: Int) -> Unit,
    ) {
        val current = _activeSession.value
        val actualSeconds = if (mode.equals("stopwatch", ignoreCase = true)) secondsLeft else (totalSeconds - secondsLeft)
        if (actualSeconds <= 0) return

        val actualMinutes = (actualSeconds / 60.0).roundToInt()
        val plannedMinutes = if (mode.equals("stopwatch", ignoreCase = true)) 0 else (totalSeconds / 60.0).roundToInt()
        val started = startedAt ?: current?.sessionStartedAt ?: if (mode.equals("stopwatch", ignoreCase = true)) {
            Instant.now().minusSeconds(secondsLeft.toLong()).toString()
        } else {
            Instant.now().minusSeconds((totalSeconds - secondsLeft).toLong()).toString()
        }
        val ended = endedAt ?: Instant.now().toString()

        // Build the title: user-typed name, or auto-generated "Untitled • date/time".
        val cleanTitle = if (isAutoComplete || taskTitle.isNullOrBlank()) {
            val formatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
                .withZone(ZoneId.systemDefault())
            "Untitled \u2022 ${formatter.format(Instant.now())}"
        } else {
            taskTitle.trim()
        }

        val shieldWasActive = focusShieldRepo.sessionActive.value || focusShieldRepo.isEnabled.value


        val saveOwner = accountId ?: return
        val pendingSave = PendingEkagraSessionSave(
                ownerId = saveOwner,
                clientSessionId = sessionId,
                mode = mode,
                startedAt = started,
                endedAt = ended,
                plannedDurationMinutes = plannedMinutes,
                actualDurationMinutes = actualMinutes,
                actualDurationSeconds = actualSeconds,
                goalId = null,          // No goal — phase 1 saves without linking
                goalTitle = null,
                topicId = null,
                planId = null,
                topicTitle = null,
                markTopicDone = false,
                taskTitle = cleanTitle,
                markGoalComplete = false,
                shieldEnabled = shieldWasActive,
                    endReason = if (actualSeconds >= totalSeconds && !mode.equals("stopwatch", true)) "completed" else "user-ended",
        )
        val queuedSave = EkagraPendingSessionSaveStore.enqueue(appContext, pendingSave)
        viewModelScope.launch {
            try { queuedSave.await() } catch (_: Exception) { return@launch }
            val saveResult = EkagraSessionSaveWorker.uploadOne(appContext, pendingSave)
            focusShieldRepo.deactivateSession()
            when (saveResult) {
                is Resource.Success -> {
                    if (activeSessionId == sessionId || current?.id == sessionId) clearLocalDraft()
                    val savedId = saveResult.data.id.ifBlank { sessionId }
                    if (savedId != sessionId) {
                        pendingSessionIds.remove(sessionId)
                        pendingSessionIds.add(savedId)
                        pendingTitleOverrides[savedId] = cleanTitle
                        val curr = _ekagraAnalytics.value
                        val updatedFocus = curr.focusSessions.map { if (it.id == sessionId) it.copy(id = savedId) else it }
                        val updatedRecent = curr.recentSessions.map { if (it.id == sessionId) it.copy(id = savedId) else it }
                        _ekagraAnalytics.value = curr.copy(focusSessions = updatedFocus, recentSessions = updatedRecent)
                    }
                    loadStats()
                    loadEkagraAnalytics()
                    loadTasks()
                    // Return the server-persisted session ID (if available) or the client ID.
                    onSaved(savedId, actualSeconds)
                }
                is Resource.Error, is Resource.Loading -> {
                    // Preserve the session before clearing the active draft. This path
                    // previously claimed the row was queued without actually writing it,
                    // so an offline completion could disappear after process death.
                    EkagraSessionSaveWorker.enqueue(appContext)
                    if (activeSessionId == sessionId || current?.id == sessionId) clearLocalDraft()
                    pendingTitleOverrides[sessionId] = cleanTitle
                    loadStats()
                    loadEkagraAnalytics()
                    loadTasks()
                    onSaved(sessionId, actualSeconds)
                }
            }
        }
    }

    fun deleteSession(sessionId: String) {
        discardSession(sessionId)
    }

    fun clearLocalDraft() {
        activeSessionId = null
        sessionStartedAt = null
        _activeSession.value = null
        _openSessions.value = emptyList()
    }

    fun createTaskAsGoal(taskText: String) {
        viewModelScope.launch {
            val today = IstDateUtils.todayKey()
            val nowIso = LocalDateTime.now(ZoneOffset.ofHoursMinutes(5, 30))
                .toInstant(ZoneOffset.ofHoursMinutes(5, 30)).toString()
            homeRepo.addGoal(
                title = taskText,
                description = null,
                priority = "medium",
                scheduledDate = today,
                startedAt = nowIso,
                subtasks = emptyList(),
                source = "manual",
                linkedFocusEnabled = false,
            )
            loadTasks()
        }
    }

    fun completeTask(task: Goal) {
        viewModelScope.launch {
            homeRepo.completeGoal(task.id, studiedMinutes = 0)
            loadTasks()
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            homeRepo.deleteGoal(taskId)
            loadTasks()
        }
    }
}
