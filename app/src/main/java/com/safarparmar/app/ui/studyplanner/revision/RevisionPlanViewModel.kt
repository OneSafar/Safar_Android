package com.safarparmar.app.ui.studyplanner.revision

import androidx.annotation.Keep
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.CalendarTopicItem
import com.safarparmar.app.data.remote.api.PlanPreviewSummary
import com.safarparmar.app.data.remote.api.ImportSyllabusChapterRequest
import com.safarparmar.app.data.remote.api.ImportSyllabusSubjectRequest
import com.safarparmar.app.data.remote.api.ImportSyllabusTopicRequest
import com.safarparmar.app.data.remote.api.PlanPreviewRequest
import com.safarparmar.app.data.remote.api.RevisionStudyDateRequest
import com.safarparmar.app.data.remote.api.PlanPreviewResult
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.repository.StudyPlannerRepository
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val NTPC_SYLLABUS_ID = "rrb-ntpc-atomic-syllabus"

@Keep
internal enum class NtpcRevisionExam(val routeKey: String, val presetId: String, val title: Int) {
    GRADUATE("graduate", "rrb-ntpc-graduate-cbt-1", R.string.revision_plan_ntpc_graduate),
    UNDERGRADUATE("undergraduate", "rrb-ntpc-undergraduate-cbt-1", R.string.revision_plan_ntpc_undergraduate),
}

internal fun hasNtpcAwarenessResource(presetId: String?, subjects: Iterable<String>): Boolean =
    NtpcRevisionExam.entries.any { it.presetId == presetId } && subjects.any {
        it.startsWith("General Awareness") || it == "General Science" || it == "Current Affairs"
    }

@Keep
internal data class RevisionTopic(val subject: String, val chapter: String, val name: String)

internal data class RevisionPlanState(
    val title: String = "",
    val examDate: LocalDate? = null,
    val preset: NtpcRevisionExam? = null,
    val topics: List<RevisionTopic> = emptyList(),
    val selected: Set<RevisionTopic> = emptySet(),
    val studyDates: Map<RevisionTopic, LocalDate> = emptyMap(),
    val loadingSyllabus: Boolean = false,
    val syllabusLoaded: Boolean = false,
    val syllabusError: String? = null,
    val dailyGoal: Int = 3,
    val offDays: Set<Int> = emptySet(),
    val preview: PlanPreviewResult? = null,
    val saving: Boolean = false,
    val confirmationAttempted: Boolean = false,
    val pendingConfirmationId: String? = null,
    val savedPlanId: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val errorLabel: Int? = null,
    val removal: RevisionDraftRemoval? = null,
    val sourcePlans: List<StudyPlan> = emptyList(),
    val sourcePlansLoading: Boolean = false,
    val sourcePlansError: String? = null,
) {
    val selectedTopics get() = topics.filter(selected::contains)

    fun hasChapterName(subject: String, chapter: String, newName: String) = topics.any {
        it.subject == subject && it.chapter != chapter && it.chapter.equals(newName, ignoreCase = true)
    }

    fun hasTopicName(topic: RevisionTopic, newName: String) = topics.any {
        it != topic && it.subject == topic.subject && it.chapter == topic.chapter &&
            it.name.equals(newName, ignoreCase = true)
    }

    fun canPreview(today: LocalDate): Boolean =
        !busy && pendingConfirmationId == null && title.isNotBlank() && examDate?.isAfter(today) == true && selected.isNotEmpty()
}

internal data class RemovedRevisionTopic(val index: Int, val topic: RevisionTopic, val wasSelected: Boolean, val studyDate: LocalDate? = null)

internal data class RevisionDraftRemoval(
    val id: Any,
    val entries: List<RemovedRevisionTopic>,
    val wasChapter: Boolean,
)

private const val REVISION_DRAFT_KEY = "revision_draft"

@Keep
private data class RevisionDraftSnapshot(
    val title: String,
    val examDate: String?,
    val preset: NtpcRevisionExam?,
    val topics: List<RevisionTopic>,
    val selectedIndexes: List<Int>,
    val studyDatesByIndex: Map<Int, String>? = null,
    val syllabusLoaded: Boolean,
    val dailyGoal: Int,
    val offDays: Set<Int>,
    val pendingConfirmationId: String?,
    val savedPlanId: String?,
) {
    fun restore() = RevisionPlanState(
        title = title,
        examDate = examDate?.let(LocalDate::parse),
        preset = preset,
        topics = topics,
        selected = selectedIndexes.mapNotNull(topics::getOrNull).toSet(),
        studyDates = studyDatesByIndex.orEmpty().mapNotNull { (index, date) ->
            topics.getOrNull(index)?.let { it to LocalDate.parse(date) }
        }.toMap(),
        syllabusLoaded = syllabusLoaded,
        dailyGoal = dailyGoal,
        offDays = offDays,
        pendingConfirmationId = pendingConfirmationId,
        savedPlanId = savedPlanId,
    )

    companion object {
        fun from(state: RevisionPlanState) = RevisionDraftSnapshot(
            title = state.title,
            examDate = state.examDate?.toString(),
            preset = state.preset,
            topics = state.topics,
            selectedIndexes = state.topics.indices.filter { state.topics[it] in state.selected },
            studyDatesByIndex = state.topics.mapIndexedNotNull { index, topic ->
                state.studyDates[topic]?.let { index to it.toString() }
            }.toMap(),
            syllabusLoaded = state.syllabusLoaded,
            dailyGoal = state.dailyGoal,
            offDays = state.offDays,
            pendingConfirmationId = state.pendingConfirmationId,
            savedPlanId = state.savedPlanId,
        )
    }
}

@HiltViewModel
internal class RevisionPlanViewModel @Inject constructor(
    private val repository: StudyPlannerRepository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val gson: Gson = Gson(),
    private val bundledSyllabus: RrbRevisionSyllabus? = null,
) : ViewModel() {
    private val restoredState = runCatching {
        savedStateHandle.get<String>(REVISION_DRAFT_KEY)
            ?.let { gson.fromJson(it, RevisionDraftSnapshot::class.java).restore() }
    }.getOrNull() ?: RevisionPlanState()
    private val _state = MutableStateFlow(restoredState)
    private var snapshot = RevisionDraftSnapshot.from(restoredState)
    val state = _state.asStateFlow()

    init {
        if (restoredState.pendingConfirmationId != null) recoverSave()
    }

    private inline fun updateState(transform: (RevisionPlanState) -> RevisionPlanState) {
        _state.update(transform)
        val next = RevisionDraftSnapshot.from(_state.value)
        if (next != snapshot) {
            savedStateHandle[REVISION_DRAFT_KEY] = gson.toJson(next)
            snapshot = next
        }
    }

    fun recoverSave() {
        val current = _state.value
        val id = current.pendingConfirmationId ?: return
        if (current.busy || current.saving || current.preview != null) return
        updateState { it.copy(busy = true, error = null, errorLabel = null) }
        viewModelScope.launch {
            when (val result = repository.getPlan(id)) {
                is Resource.Success -> updateState {
                    it.copy(
                        busy = false,
                        pendingConfirmationId = null,
                        savedPlanId = result.data.id.takeIf { result.data.status == "active" },
                    )
                }
                is Resource.Error -> updateState {
                    it.copy(busy = false, pendingConfirmationId = id.takeUnless { result.code == 404 })
                }
                is Resource.Loading -> updateState { it.copy(busy = false) }
            }
        }
    }

    fun updateTitle(title: String) = updateState { it.copy(title = title, error = null, errorLabel = null) }

    fun updateDate(date: LocalDate) = updateState {
        it.copy(examDate = date, error = null, errorLabel = null)
    }

    fun openNtpcSyllabus(exam: NtpcRevisionExam, title: String) {
        if (_state.value.let { it.loadingSyllabus || it.syllabusLoaded || it.topics.isNotEmpty() }) return
        updateState { it.copy(title = title, preset = exam, loadingSyllabus = true, syllabusError = null) }
        viewModelScope.launch {
            val local = bundledSyllabus?.load()?.takeIf { it.subjects.isNotEmpty() }
            when (val result = local?.let { Resource.Success(it) } ?: repository.getTemplateDetail(NTPC_SYLLABUS_ID)) {
                is Resource.Success -> {
                    val topics = result.data.subjects.flatMap { subject ->
                        subject.chapters.flatMap { chapter ->
                            chapter.topics.map { RevisionTopic(subject.name, chapter.name, it.name) }
                        }
                    }.filter { it.name.isNotBlank() }.distinctBy(RevisionTopic::deduplicationKey)
                    updateState { it.copy(topics = topics, loadingSyllabus = false, syllabusLoaded = topics.isNotEmpty()) }
                }
                is Resource.Error -> updateState { it.copy(loadingSyllabus = false, syllabusError = result.message) }
                is Resource.Loading -> updateState { it.copy(loadingSyllabus = false) }
            }
        }
    }

    fun addTopics(subject: String, names: String, chapter: String = subject) = updateState { current ->
        val existingSubject = current.topics.firstOrNull { it.subject.equals(subject, ignoreCase = true) }?.subject ?: subject
        val existingChapter = current.topics.firstOrNull {
            it.subject == existingSubject && it.chapter.equals(chapter, ignoreCase = true)
        }?.chapter ?: chapter
        val additions = names.lineSequence()
            .map { it.trim().replace(Regex("\\s+"), " ").take(160) }
            .filter(String::isNotBlank)
            .map { RevisionTopic(existingSubject, existingChapter, it) }
            .toList()
        val addedKeys = additions.mapTo(mutableSetOf(), RevisionTopic::deduplicationKey)
        val topics = (current.topics + additions).distinctBy(RevisionTopic::deduplicationKey)
        current.copy(
            topics = topics,
            selected = current.selected + topics.filter { it.deduplicationKey() in addedKeys },
            error = null,
            errorLabel = null,
        )
    }

    fun toggleTopic(topic: RevisionTopic) = updateState {
        it.copy(selected = if (topic in it.selected) it.selected - topic else it.selected + topic)
    }

    fun clearTopicSelection() = updateState { it.copy(selected = emptySet()) }

    fun distributeSelectedTopics(range: ClosedRange<LocalDate>, today: LocalDate): Boolean {
        val current = _state.value
        val examDate = current.examDate ?: return false
        if (current.busy || range.start < today || range.endInclusive >= examDate) return false
        val days = revisionRangeDates(listOf(range), today, examDate)
        val topics = current.selectedTopics.filterNot(current.studyDates::containsKey)
        if (days.isEmpty() || topics.isEmpty()) return false

        updateState {
            it.copy(
                studyDates = distributeRevisionTopics(topics, days, it.studyDates),
                selected = emptySet(),
                error = null,
                errorLabel = null,
            )
        }
        return true
    }

    fun setChapterSelected(subject: String, chapter: String, selected: Boolean) = updateState { current ->
        val topics = current.topics.filter { it.subject == subject && it.chapter == chapter }
        current.copy(selected = if (selected) current.selected + topics else current.selected - topics.toSet())
    }

    fun setRangeTopicsSelected(topics: List<RevisionTopic>, selected: Boolean) = updateState {
        it.copy(selected = if (selected) it.selected + topics else it.selected - topics.toSet())
    }

    fun setStudyDayTopics(topics: List<RevisionTopic>, day: LocalDate, add: Boolean) = updateState { current ->
        val dates = current.studyDates.toMutableMap()
        for (topic in topics) {
            if (add) dates[topic] = day
            else if (dates[topic] == day) dates.remove(topic)
        }
        current.copy(studyDates = dates, error = null, errorLabel = null)
    }

    fun moveStudyTopic(topic: RevisionTopic, date: LocalDate, today: LocalDate): Boolean {
        val current = _state.value
        val exam = current.examDate ?: return false
        val source = current.studyDates[topic] ?: return false
        if (date == source || date < today || date >= exam || !current.canMoveStudyTopics) return false

        updateState {
            val moved = it.copy(studyDates = it.studyDates + (topic to date), error = null, errorLabel = null)
            moved.refreshManualPreview()
        }
        return true
    }

    fun unscheduleStudyTopic(topic: RevisionTopic) = updateState { current ->
        if (!current.canMoveStudyTopics || topic !in current.studyDates) return@updateState current
        current.copy(
            studyDates = current.studyDates - topic,
            selected = current.selected - topic,
            error = null,
            errorLabel = null,
        ).refreshManualPreview()
    }

    fun renameChapter(subject: String, chapter: String, name: String) = updateState { current ->
        val newName = name.trim()
        if (newName.isBlank() || newName == chapter || current.hasChapterName(subject, chapter, newName)) return@updateState current
        fun rename(topic: RevisionTopic): RevisionTopic =
            if (topic.subject == subject && topic.chapter == chapter) topic.copy(chapter = newName) else topic

        current.copy(
            topics = current.topics.map(::rename),
            studyDates = current.studyDates.mapKeys { rename(it.key) },
            selected = current.selected.mapTo(mutableSetOf(), ::rename),
            removal = current.removal?.let { removal ->
                removal.copy(entries = removal.entries.map { it.copy(topic = rename(it.topic)) })
            },
        )
    }

    fun renameTopic(topic: RevisionTopic, name: String) = updateState { current ->
        val newName = name.trim()
        if (newName.isBlank() || topic !in current.topics || current.hasTopicName(topic, newName)) return@updateState current
        val renamed = topic.copy(name = newName)
        current.copy(
            topics = current.topics.map { if (it == topic) renamed else it },
            studyDates = current.studyDates.mapKeys { if (it.key == topic) renamed else it.key },
            selected = if (topic in current.selected) current.selected - topic + renamed else current.selected,
        )
    }

    fun removeChapter(subject: String, chapter: String) =
        removeDraftTopics(wasChapter = true) { it.subject == subject && it.chapter == chapter }

    fun removeTopic(topic: RevisionTopic) = removeDraftTopics(wasChapter = false) { it == topic }

    private fun removeDraftTopics(wasChapter: Boolean, matches: (RevisionTopic) -> Boolean) {
        val id = Any()
        updateState { current ->
            val removed = current.topics.mapIndexedNotNull { index, topic ->
                if (matches(topic)) RemovedRevisionTopic(index, topic, topic in current.selected, current.studyDates[topic]) else null
            }
            if (removed.isEmpty()) return@updateState current
            current.copy(
                topics = current.topics.filterNot(matches),
                selected = current.selected.filterNotTo(mutableSetOf(), matches),
                studyDates = current.studyDates.filterKeys { !matches(it) },
                removal = RevisionDraftRemoval(id, removed, wasChapter),
            )
        }
    }

    fun finishRemoval(id: Any, undo: Boolean) = updateState { current ->
        val removal = current.removal?.takeIf { it.id === id } ?: return@updateState current
        if (!undo) return@updateState current.copy(removal = null)
        val existing = current.topics.mapTo(mutableSetOf(), RevisionTopic::deduplicationKey)
        val topics = current.topics.toMutableList()
        val selected = current.selected.toMutableSet()
        val dates = current.studyDates.toMutableMap()
        removal.entries.forEach { entry ->
            if (existing.add(entry.topic.deduplicationKey())) {
                topics.add(entry.index.coerceAtMost(topics.size), entry.topic)
                entry.studyDate?.let { dates[entry.topic] = it }
                if (entry.wasSelected) selected.add(entry.topic)
            }
        }
        current.copy(topics = topics, selected = selected, studyDates = dates, removal = null)
    }

    fun updatePace(goal: Int) = updateState { it.copy(dailyGoal = goal.coerceIn(1, 30)) }

    fun toggleRestDay(day: Int) = updateState {
        val days = if (day in it.offDays) it.offDays - day else it.offDays + day
        if (days.size < 7) it.copy(offDays = days) else it
    }

    fun loadSourcePlans() {
        if (_state.value.sourcePlansLoading) return
        updateState { it.copy(sourcePlansLoading = true, sourcePlansError = null) }
        viewModelScope.launch {
            when (val result = repository.listPlans()) {
                is Resource.Success -> updateState {
                    it.copy(sourcePlans = result.data, sourcePlansLoading = false)
                }
                is Resource.Error -> updateState {
                    it.copy(sourcePlansLoading = false, sourcePlansError = result.message)
                }
                is Resource.Loading -> updateState { it.copy(sourcePlansLoading = false) }
            }
        }
    }

    fun importFromPlan(planId: String) {
        if (_state.value.busy) return
        updateState { it.copy(busy = true, error = null, errorLabel = null) }
        viewModelScope.launch {
            when (val result = repository.getPlan(planId)) {
                is Resource.Success -> {
                    val plan = result.data
                    val revisionTopics = plan.flattenTopics()
                        .map { RevisionTopic(it.subject.name, it.chapter.name, it.topic.name) }
                        .filter { it.name.isNotBlank() }
                    updateState {
                        it.copy(
                            title = it.title.ifBlank { plan.title },
                            topics = (it.topics + revisionTopics).distinctBy(RevisionTopic::deduplicationKey),
                            busy = false,
                            errorLabel = R.string.revision_plan_source_empty.takeIf { revisionTopics.isEmpty() },
                        )
                    }
                }
                is Resource.Error -> updateState { it.copy(busy = false, error = result.message) }
                is Resource.Loading -> updateState { it.copy(busy = false) }
            }
        }
    }

    fun buildPreview(today: LocalDate, manualDates: Boolean = false) =
        preparePreview(today, manualDates, saveAfterUpload = false)

    private fun preparePreview(today: LocalDate, manualDates: Boolean, saveAfterUpload: Boolean) {
        val current = _state.value
        if (manualDates) {
            val exam = current.examDate ?: return
            if (current.busy || current.pendingConfirmationId != null || current.title.isBlank() || current.studyDates.isEmpty()) return
            if (current.studyDates.values.any { it < today || it >= exam }) {
                updateState { it.copy(errorLabel = R.string.revision_plan_study_date_invalid) }
                return
            }
        } else if (!current.canPreview(today)) return
        val studyDates = current.studyDates.takeIf { manualDates }?.map { (topic, date) ->
            RevisionStudyDateRequest(topic.subject, topic.chapter, topic.name, date.toString())
        }
        val plannedTopics = if (manualDates) current.topics.filter(current.studyDates::containsKey) else current.selectedTopics
        val title = current.title.trim()
        if (manualDates && !saveAfterUpload) {
            updateState { it.copy(preview = it.manualPreview(), error = null, errorLabel = null, removal = null) }
            return
        }
        updateState { it.copy(busy = true, saving = saveAfterUpload, error = null, errorLabel = null, removal = null) }
        val subjects = plannedTopics.groupBy(RevisionTopic::subject).map { (subject, topics) ->
            ImportSyllabusSubjectRequest(subject, topics.groupBy(RevisionTopic::chapter).map { (chapter, items) ->
                ImportSyllabusChapterRequest(chapter, items.map { ImportSyllabusTopicRequest(it.name) })
            })
        }
        viewModelScope.launch {
            when (val result = repository.previewPlan(
                PlanPreviewRequest(
                    source = "manual",
                    title = title,
                    subjects = subjects,
                    examDate = current.examDate.toString(),
                    dailyGoal = current.dailyGoal,
                    offDays = current.offDays.sorted(),
                    weightedPlanning = false,
                    strategy = "interleaved",
                    revisionPlan = true,
                    revisionPreset = current.preset?.presetId,
                    today = today.toString(),
                    timezone = ZoneId.systemDefault().id,
                    revisionStudyDates = studyDates,
                ),
            )) {
                is Resource.Success -> {
                    if (result.data.revisionPlan == true && (studyDates == null || result.data.revisionStudyDatesApplied == studyDates.size)) {
                        updateState { it.copy(busy = false, saving = false, preview = result.data) }
                        if (saveAfterUpload) save()
                    } else {
                        repository.deletePlan(result.data.draftId)
                        updateState { it.copy(busy = false, saving = false, errorLabel = if (saveAfterUpload) R.string.revision_plan_save_server_unavailable else R.string.revision_plan_server_unavailable) }
                    }
                }
                is Resource.Error -> updateState { it.copy(busy = false, saving = false, error = result.message) }
                is Resource.Loading -> updateState { it.copy(busy = false, saving = false) }
            }
        }
    }

    fun editSetup() {
        val current = _state.value
        val draftId = current.preview?.draftId ?: return
        if (current.saving) return
        updateState { it.copy(preview = null, confirmationAttempted = false, error = null, errorLabel = null) }
        // Confirmation may have succeeded even if its response was lost.
        if (draftId.isNotEmpty() && !current.confirmationAttempted) viewModelScope.launch { repository.deletePlan(draftId) }
        if (current.pendingConfirmationId != null) recoverSave()
    }

    fun save() {
        val current = _state.value
        val preview = current.preview ?: return
        if (current.saving || current.savedPlanId != null || preview.summary.scheduleAssigned == 0) return
        if (preview.draftId.isEmpty()) {
            preparePreview(LocalDate.now(), manualDates = true, saveAfterUpload = true)
            return
        }
        updateState { it.copy(saving = true, errorLabel = null, confirmationAttempted = true, pendingConfirmationId = preview.draftId, error = null) }
        viewModelScope.launch {
            when (val result = repository.confirmPlan(preview.draftId)) {
                is Resource.Success -> updateState {
                    it.copy(saving = false, savedPlanId = result.data.id, pendingConfirmationId = null)
                }
                is Resource.Error -> {
                    val code = result.code
                    val existing = if (code == null || code == 409 || code in 500..599) repository.getPlan(preview.draftId) else null
                    val saved = (existing as? Resource.Success)?.data?.takeIf { it.status == "active" }
                    updateState {
                        it.copy(
                            saving = false,
                            savedPlanId = saved?.id,
                            pendingConfirmationId = preview.draftId.takeIf {
                                existing !is Resource.Success && (code == null || code == 409 || code in 500..599)
                            },
                            error = result.message.takeIf { saved == null },
                        )
                    }
                }
                is Resource.Loading -> updateState { it.copy(saving = false) }
            }
        }
    }
}

internal val RevisionPlanState.canMoveStudyTopics: Boolean
    get() = !busy && !saving && savedPlanId == null && pendingConfirmationId == null &&
        preview?.draftId.isNullOrEmpty()

private fun RevisionPlanState.refreshManualPreview(): RevisionPlanState =
    if (preview == null) this else copy(preview = manualPreview())

private fun RevisionPlanState.manualPreview(): PlanPreviewResult {
    val assigned = topics.filter(studyDates::containsKey)
    val calendar = assigned.withIndex().groupBy(
        keySelector = { studyDates.getValue(it.value).toString() },
        valueTransform = { (index, topic) ->
            CalendarTopicItem(
                topicId = "preview-$index", topicName = topic.name,
                subjectName = topic.subject, chapterName = topic.chapter,
            )
        },
    )
    return PlanPreviewResult(
        draftId = "", status = "draft", title = title.trim(), examDate = examDate.toString(),
        summary = PlanPreviewSummary(assigned.map { it.subject }.distinct().size, assigned.size, assigned.size, 0),
        calendarPreview = calendar, revisionPlan = true,
    )
}

internal fun distributeRevisionTopics(
    topics: List<RevisionTopic>,
    days: List<LocalDate>,
    existing: Map<RevisionTopic, LocalDate>,
): Map<RevisionTopic, LocalDate> {
    val assignments = existing.toMutableMap()
    val counts = existing.values.groupingBy { it }.eachCount().toMutableMap()
    for (topic in topics) {
        if (topic in assignments) continue
        val day = days.minByOrNull { counts[it] ?: 0 } ?: break
        assignments[topic] = day
        counts[day] = (counts[day] ?: 0) + 1
    }
    return assignments
}

private fun RevisionTopic.deduplicationKey() = Triple(subject.lowercase(), chapter.lowercase(), name.lowercase())
