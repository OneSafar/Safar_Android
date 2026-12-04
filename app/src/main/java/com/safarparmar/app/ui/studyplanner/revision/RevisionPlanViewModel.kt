package com.safarparmar.app.ui.studyplanner.revision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safarparmar.app.R
import com.safarparmar.app.data.remote.api.ImportSyllabusChapterRequest
import com.safarparmar.app.data.remote.api.ImportSyllabusSubjectRequest
import com.safarparmar.app.data.remote.api.ImportSyllabusTopicRequest
import com.safarparmar.app.data.remote.api.PlanPreviewRequest
import com.safarparmar.app.data.remote.api.PlanPreviewResult
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.domain.model.studyplanner.TopicStatus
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

internal enum class NtpcRevisionPreset(
    val id: String,
    val titleRes: Int,
    val suggestedDate: LocalDate?,
    val availableThrough: LocalDate,
) {
    GRADUATE("rrb-ntpc-graduate-cbt-1", R.string.revision_plan_ntpc_title, LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 31)),
    UNDERGRADUATE("rrb-ntpc-undergraduate-cbt-1", R.string.revision_plan_ntpc_ug_title, null, LocalDate.of(2027, 1, 7)),
}

internal fun isNtpcRevisionPreset(id: String?): Boolean = NtpcRevisionPreset.entries.any { it.id == id }

internal const val NTPC_GENERAL_AWARENESS = "General Awareness"

private val ntpcTopics = mapOf(
    NTPC_GENERAL_AWARENESS to listOf(
        "Current affairs", "Indian history & freedom struggle", "Geography", "Indian polity",
        "Economy", "General science", "Computer basics", "Art & culture",
    ),
    "Mathematics" to listOf(
        "Number system & fractions", "Percentages & ratios", "Profit & loss", "Interest",
        "Time & work", "Speed, time & distance", "Algebra", "Geometry & mensuration",
    ),
    "General Intelligence & Reasoning" to listOf(
        "Analogies & series", "Coding & decoding", "Syllogisms", "Venn diagrams",
        "Puzzles", "Data sufficiency", "Statement & conclusion", "Graph interpretation",
    ),
).flatMap { (subject, names) -> names.map { RevisionTopic(subject, subject, it) } }

internal data class RevisionTopic(val subject: String, val chapter: String, val name: String)

internal data class RevisionPlanState(
    val title: String = "",
    val examDate: LocalDate? = null,
    val provisionalDate: Boolean = false,
    val preset: String? = null,
    val topics: List<RevisionTopic> = emptyList(),
    val excluded: Set<RevisionTopic> = emptySet(),
    val dailyGoal: Int = 3,
    val offDays: Set<Int> = emptySet(),
    val preview: PlanPreviewResult? = null,
    val saving: Boolean = false,
    val savedPlanId: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val errorLabel: Int? = null,
    val sourcePlans: List<StudyPlan> = emptyList(),
    val sourcePlansLoading: Boolean = false,
    val sourcePlansError: String? = null,
) {
    val keptTopics get() = topics.filterNot(excluded::contains)

    fun canPreview(today: LocalDate): Boolean =
        !busy && title.isNotBlank() && examDate?.isAfter(today) == true && topics.size > excluded.size
}

@HiltViewModel
internal class RevisionPlanViewModel @Inject constructor(
    private val repository: StudyPlannerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(RevisionPlanState())
    val state = _state.asStateFlow()

    fun updateTitle(title: String) = _state.update { it.copy(title = title, error = null, errorLabel = null) }

    fun updateDate(date: LocalDate) = _state.update {
        it.copy(examDate = date, provisionalDate = false, error = null, errorLabel = null)
    }

    fun applyNtpcPreset(preset: NtpcRevisionPreset, title: String, today: LocalDate) = _state.update {
        if (it.preset != null) return@update it
        val suggestedDate = preset.suggestedDate?.takeIf { date -> date.isAfter(today) }
        it.copy(
            title = it.title.ifBlank { title },
            examDate = it.examDate ?: suggestedDate,
            provisionalDate = it.examDate == null && suggestedDate != null,
            topics = (it.topics + ntpcTopics).distinctBy(RevisionTopic::deduplicationKey),
            preset = preset.id,
            error = null,
            errorLabel = null,
        )
    }

    fun addTopics(subject: String, names: String) = _state.update { current ->
        val additions = names.lineSequence()
            .map { it.trim().replace(Regex("\\s+"), " ").take(160) }
            .filter(String::isNotBlank)
            .map { RevisionTopic(subject, subject, it) }
            .toList()
        val addedKeys = additions.mapTo(mutableSetOf(), RevisionTopic::deduplicationKey)
        current.copy(
            topics = (current.topics + additions).distinctBy(RevisionTopic::deduplicationKey),
            excluded = current.excluded.filterNot { it.deduplicationKey() in addedKeys }.toSet(),
            error = null,
            errorLabel = null,
        )
    }

    fun toggleTopic(topic: RevisionTopic) = _state.update {
        it.copy(excluded = if (topic in it.excluded) it.excluded - topic else it.excluded + topic)
    }

    fun updatePace(goal: Int) = _state.update { it.copy(dailyGoal = goal.coerceIn(1, 30)) }

    fun toggleRestDay(day: Int) = _state.update {
        val days = if (day in it.offDays) it.offDays - day else it.offDays + day
        if (days.size < 7) it.copy(offDays = days) else it
    }

    fun loadSourcePlans() {
        if (_state.value.sourcePlansLoading) return
        _state.update { it.copy(sourcePlansLoading = true, sourcePlansError = null) }
        viewModelScope.launch {
            when (val result = repository.listPlans()) {
                is Resource.Success -> _state.update {
                    it.copy(sourcePlans = result.data, sourcePlansLoading = false)
                }
                is Resource.Error -> _state.update {
                    it.copy(sourcePlansLoading = false, sourcePlansError = result.message)
                }
                is Resource.Loading -> _state.update { it.copy(sourcePlansLoading = false) }
            }
        }
    }

    fun importFromPlan(planId: String) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null, errorLabel = null) }
        viewModelScope.launch {
            when (val result = repository.getPlan(planId)) {
                is Resource.Success -> {
                    val plan = result.data
                    val topics = plan.flattenTopics()
                    val revisionTopics = topics.filter { it.topic.status == TopicStatus.REVISION_NEEDED }
                        .ifEmpty { topics }
                        .map { RevisionTopic(it.subject.name, it.chapter.name, it.topic.name) }
                    val importedKeys = revisionTopics.mapTo(mutableSetOf(), RevisionTopic::deduplicationKey)
                    _state.update {
                        it.copy(
                            title = it.title.ifBlank { plan.title },
                            topics = (it.topics + revisionTopics).distinctBy(RevisionTopic::deduplicationKey),
                            excluded = it.excluded.filterNot { topic -> topic.deduplicationKey() in importedKeys }.toSet(),
                            busy = false,
                            errorLabel = R.string.revision_plan_source_empty.takeIf { revisionTopics.isEmpty() },
                        )
                    }
                }
                is Resource.Error -> _state.update { it.copy(busy = false, error = result.message) }
                is Resource.Loading -> _state.update { it.copy(busy = false) }
            }
        }
    }

    fun buildPreview(today: LocalDate) {
        val current = _state.value
        if (!current.canPreview(today)) return
        _state.update { it.copy(busy = true, error = null, errorLabel = null) }
        val title = current.title.trim()
        val subjects = current.keptTopics.groupBy(RevisionTopic::subject).map { (subject, topics) ->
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
                    revisionPreset = current.preset,
                    today = today.toString(),
                    timezone = ZoneId.systemDefault().id,
                ),
            )) {
                is Resource.Success -> {
                    if (result.data.revisionPlan == true) {
                        _state.update { it.copy(busy = false, preview = result.data) }
                    } else {
                        repository.deletePlan(result.data.draftId)
                        _state.update { it.copy(busy = false, errorLabel = R.string.revision_plan_server_unavailable) }
                    }
                }
                is Resource.Error -> _state.update { it.copy(busy = false, error = result.message) }
                is Resource.Loading -> _state.update { it.copy(busy = false) }
            }
        }
    }

    fun editSetup() {
        val current = _state.value
        val draftId = current.preview?.draftId ?: return
        if (current.saving) return
        _state.update { it.copy(preview = null, error = null, errorLabel = null) }
        viewModelScope.launch { repository.deletePlan(draftId) }
    }

    fun save() {
        val current = _state.value
        val preview = current.preview ?: return
        if (current.saving || preview.summary.scheduleAssigned == 0) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.confirmPlan(preview.draftId)) {
                is Resource.Success -> _state.update { it.copy(saving = false, savedPlanId = result.data.id) }
                is Resource.Error -> {
                    val existing = if (result.code == null || result.code == 409) repository.getPlan(preview.draftId) else null
                    val saved = (existing as? Resource.Success)?.data?.takeIf { it.status == "active" }
                    _state.update {
                        it.copy(saving = false, savedPlanId = saved?.id, error = result.message.takeIf { saved == null })
                    }
                }
                is Resource.Loading -> _state.update { it.copy(saving = false) }
            }
        }
    }
}

private fun RevisionTopic.deduplicationKey() = Triple(subject.lowercase(), chapter.lowercase(), name.lowercase())
