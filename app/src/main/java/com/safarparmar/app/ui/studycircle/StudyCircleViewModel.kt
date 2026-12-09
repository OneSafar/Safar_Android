package com.safarparmar.app.ui.studycircle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safarparmar.app.data.local.SafarDataStore
import com.safarparmar.app.data.remote.api.StudyCircleApi
import com.safarparmar.app.data.remote.dto.*
import com.safarparmar.app.data.remote.socket.MehfilSocketManager
import com.safarparmar.app.util.Resource
import com.safarparmar.app.util.safeApiCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.Response

data class StudyCircleHubState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val circles: List<StudyCircleSummaryDto> = emptyList(),
    val creationEligibility: StudyCircleCreationEligibilityDto = StudyCircleCreationEligibilityDto(),
    val publicCircles: List<PublicStudyCircleDto> = emptyList(),
    val pinnedCircles: List<PublicStudyCircleDto> = emptyList(),
    val publicPage: Int = 1,
    val publicTotal: Int = 0,
    val publicHasMore: Boolean = false,
    val loadingMorePublic: Boolean = false,
    val error: String? = null,
    val busyId: String? = null,
)

data class StudyCircleDetailState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val circle: StudyCircleDetailDto? = null,
    val leaderboard: StudyCircleLeaderboardResponse? = null,
    val error: String? = null,
    val actionInProgress: Boolean = false,
)

data class PendingStudyCircleDmRequest(
    val userId: String,
    val userName: String,
    val requestId: String,
    val userAvatar: String? = null,
)

@HiltViewModel
class StudyCircleViewModel @Inject constructor(
    private val api: StudyCircleApi,
    val dataStore: SafarDataStore,
    val socketManager: MehfilSocketManager,
) : ViewModel() {
    private val _hub = MutableStateFlow(StudyCircleHubState())
    val hub = _hub.asStateFlow()
    private val _detail = MutableStateFlow(StudyCircleDetailState())
    val detail = _detail.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    private val _pendingDmRequests = MutableStateFlow<List<PendingStudyCircleDmRequest>>(emptyList())
    val pendingDmRequests = _pendingDmRequests.asStateFlow()

    val currentUserId = dataStore.userId.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")
    val isAdmin = dataStore.isAdmin.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val mehfilDm = dataStore.premiumFeatureMehfilDm.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val isPremium = dataStore.isPremium.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadHub()
        observeDmEvents()
    }

    private fun observeDmEvents() {
        viewModelScope.launch {
            val token = dataStore.authToken.firstOrNull() ?: ""
            val userId = dataStore.userId.firstOrNull() ?: ""
            val userName = dataStore.userName.firstOrNull() ?: "Safarite"
            val avatar = dataStore.userAvatar.firstOrNull()
            if (token.isNotEmpty() && userId.isNotEmpty() && !socketManager.isConnected()) {
                socketManager.connect(token, userId, userName, avatar)
            }

            socketManager.dmEvent.collect { event ->
                when (event.type) {
                    "incoming_request" -> {
                        _pendingDmRequests.update { list ->
                            listOf(
                                PendingStudyCircleDmRequest(
                                    userId = event.fromUserId,
                                    userName = event.fromUserName.ifBlank { event.fromUserId },
                                    requestId = event.requestId.ifBlank { event.fromUserId },
                                    userAvatar = event.fromUserAvatar,
                                )
                            ) + list.filterNot { it.userId == event.fromUserId }
                        }
                    }
                    "sync_pending" -> {
                        _pendingDmRequests.update {
                            event.pendingList.map { id ->
                                PendingStudyCircleDmRequest(
                                    userId = id,
                                    userName = id,
                                    requestId = id,
                                )
                            }
                        }
                    }
                    "declined", "accepted" -> {
                        _pendingDmRequests.update { list ->
                            list.filterNot { it.userId == event.fromUserId }
                        }
                    }
                }
            }
        }
    }

    fun acceptDmRequest(fromUserId: String, onAccepted: (userId: String, userName: String) -> Unit) {
        viewModelScope.launch {
            val token = dataStore.authToken.firstOrNull() ?: ""
            val userId = dataStore.userId.firstOrNull() ?: ""
            val userName = dataStore.userName.firstOrNull() ?: "Safarite"
            val avatar = dataStore.userAvatar.firstOrNull()
            if (token.isNotEmpty() && userId.isNotEmpty() && !socketManager.isConnected()) {
                socketManager.connect(token, userId, userName, avatar)
                withTimeoutOrNull(4000) {
                    while (!socketManager.isConnected()) delay(150)
                }
            }
            val pending = _pendingDmRequests.value.firstOrNull { it.userId == fromUserId }
            val requestId = pending?.requestId.orEmpty()
            val uName = pending?.userName.orEmpty().ifBlank { fromUserId }
            socketManager.emitDmAccept(requestId = requestId, fromUserId = fromUserId)
            _pendingDmRequests.update { list -> list.filterNot { it.userId == fromUserId } }
            onAccepted(fromUserId, uName)
        }
    }

    fun declineDmRequest(fromUserId: String) {
        viewModelScope.launch {
            val pending = _pendingDmRequests.value.firstOrNull { it.userId == fromUserId }
            val requestId = pending?.requestId.orEmpty()
            socketManager.emitDmDecline(requestId = requestId, fromUserId = fromUserId)
            _pendingDmRequests.update { list -> list.filterNot { it.userId == fromUserId } }
        }
    }

    fun consumeMessage() { _message.value = null }

    fun connectWithMember(
        targetUserId: String,
        targetUserName: String,
        circleName: String,
        onRequirePremium: () -> Unit,
        onConnected: () -> Unit,
    ) {
        viewModelScope.launch {
            val userId = dataStore.userId.firstOrNull() ?: ""
            val hasDmAccess = (dataStore.premiumFeatureMehfilDm.firstOrNull() ?: false) || (dataStore.isPremium.firstOrNull() ?: false)
            if (targetUserId.isBlank() || targetUserId == userId) {
                _message.value = "Cannot connect with yourself"
                return@launch
            }
            if (!hasDmAccess) {
                onRequirePremium()
                return@launch
            }
            if (!socketManager.isConnected()) {
                val token = dataStore.authToken.firstOrNull() ?: ""
                val userName = dataStore.userName.firstOrNull() ?: "Safarite"
                val avatar = dataStore.userAvatar.firstOrNull()
                if (token.isNotEmpty() && userId.isNotEmpty()) {
                    socketManager.connect(token, userId, userName, avatar)
                }
            }
            socketManager.emitDmRequest(
                targetUserId = targetUserId,
                contextPreview = "Study Circle: $circleName",
            )
            _message.value = "Connection request sent to $targetUserName"
            onConnected()
        }
    }

    fun loadHub(refresh: Boolean = false) = viewModelScope.launch {
        val previous = _hub.value
        _hub.value = _hub.value.copy(loading = !refresh, refreshing = refresh, error = null)
        try {
            val mine = async { timedApiCall("Your circles") { api.getMyCircles() } }
            val public = async { timedApiCall("Public circles") { api.getPublicCircles(page = 1, limit = 15) } }
            val pinned = async { timedApiCall("Official circles") { api.getPinnedCircles() } }
            val mineResult = mine.await()
            val publicResult = public.await()
            val pinnedResult = pinned.await()
            val mineData = (mineResult as? Resource.Success)?.data?.circles
            val creationEligibility = (mineResult as? Resource.Success)?.data?.creationEligibility
            val publicResponse = (publicResult as? Resource.Success)?.data
            val pinnedResponse = (pinnedResult as? Resource.Success)?.data

            if (mineData != null || publicResponse != null || pinnedResponse != null) {
                _hub.value = _hub.value.copy(
                    circles = mineData ?: previous.circles,
                    creationEligibility = creationEligibility ?: previous.creationEligibility,
                    publicCircles = publicResponse?.circles ?: previous.publicCircles,
                    pinnedCircles = pinnedResponse?.circles ?: previous.pinnedCircles,
                    publicPage = 1,
                    publicTotal = publicResponse?.total ?: previous.publicTotal,
                    publicHasMore = publicResponse?.hasMore ?: false,
                    loadingMorePublic = false,
                    error = null,
                )
            } else {
                _hub.value = _hub.value.copy(
                    error = (mineResult as? Resource.Error)?.message
                        ?: (publicResult as? Resource.Error)?.message
                        ?: "Study Circles could not be loaded.",
                )
            }
        } finally {
            _hub.value = _hub.value.copy(loading = false, refreshing = false)
        }
    }

    fun loadMorePublicCircles() = viewModelScope.launch {
        val state = _hub.value
        if (state.loading || state.refreshing || state.loadingMorePublic || !state.publicHasMore) return@launch
        _hub.update { it.copy(loadingMorePublic = true) }
        try {
            val nextPage = state.publicPage + 1
            when (val result = safeApiCall { api.getPublicCircles(page = nextPage, limit = 15) }) {
                is Resource.Success -> {
                    val data = result.data
                    _hub.update { current ->
                        val existingIds = current.publicCircles.mapTo(HashSet()) { it.id }
                        val newItems = data.circles.filterNot { it.id in existingIds }
                        current.copy(
                            publicCircles = current.publicCircles + newItems,
                            publicPage = nextPage,
                            publicTotal = data.total,
                            publicHasMore = data.hasMore,
                            loadingMorePublic = false,
                        )
                    }
                }
                is Resource.Error -> {
                    _hub.update { it.copy(loadingMorePublic = false) }
                }
                else -> {
                    _hub.update { it.copy(loadingMorePublic = false) }
                }
            }
        } catch (_: Exception) {
            _hub.update { it.copy(loadingMorePublic = false) }
        }
    }

    fun createCircle(name: String, visibility: String, onOpened: (String) -> Unit) = action("create") {
        when (val result = safeApiCall { api.createCircle(CreateStudyCircleRequest(name.trim(), visibility)) }) {
            is Resource.Success -> { _message.value = "Study Circle created"; onOpened(result.data.circle.id) }
            is Resource.Error -> _message.value = result.message
            else -> Unit
        }
    }

    fun joinWithCode(code: String, onOpened: (String) -> Unit) = action("code") {
        when (val result = safeApiCall { api.joinWithCode(JoinStudyCircleRequest(code.trim().uppercase())) }) {
            is Resource.Success -> { _message.value = if (result.data.alreadyMember) "You are already in this circle" else "Joined Study Circle"; onOpened(result.data.circleId) }
            is Resource.Error -> _message.value = result.message
            else -> Unit
        }
    }

    fun joinPublic(circle: PublicStudyCircleDto, onOpened: (String) -> Unit) {
        if (circle.joined) { onOpened(circle.id); return }
        action(circle.id) {
            when (val result = safeApiCall { api.joinPublic(circle.id) }) {
                is Resource.Success -> {
                    _message.value = "Joined public Study Circle"
                    _hub.update { hub ->
                        hub.copy(
                            publicCircles = hub.publicCircles.map {
                                if (it.id == circle.id) it.copy(joined = true, memberCount = it.memberCount + 1)
                                else it
                            }
                        )
                    }
                    onOpened(result.data.circleId)
                }
                is Resource.Error -> _message.value = result.message
                else -> Unit
            }
        }
    }

    fun joinDetailCircle(onJoined: () -> Unit) {
        val circle = _detail.value.circle ?: return
        detailAction {
            when (val result = safeApiCall { api.joinPublic(circle.id) }) {
                is Resource.Success -> {
                    _message.value = "Joined public Study Circle"
                    loadDetail(circle.id, refresh = true)
                    loadHub(refresh = true)
                    onJoined()
                }
                is Resource.Error -> _message.value = result.message
                else -> Unit
            }
        }
    }

    fun loadDetail(circleId: String, refresh: Boolean = false) = viewModelScope.launch {
        if (_detail.value.actionInProgress) return@launch
        _detail.value = _detail.value.copy(loading = !refresh, refreshing = refresh, error = null)
        try {
            val circle = async { timedApiCall("Study Circle") { api.getCircle(circleId) } }
            val board = async { timedApiCall("Leaderboard") { api.getLeaderboard(circleId) } }
            val circleResult = circle.await()
            if (circleResult is Resource.Success) {
                _detail.update { current ->
                    if (current.actionInProgress) current else current.copy(
                        circle = circleResult.data.circle,
                        leaderboard = current.leaderboard.takeIf { current.circle?.id == circleId },
                        loading = false,
                    )
                }
            }
            val boardResult = board.await()
            _detail.update { current ->
                if (current.actionInProgress) current
                else if (circleResult is Resource.Error) current.copy(error = circleResult.message)
                else if (boardResult is Resource.Success && current.circle?.id == circleId) {
                    current.copy(leaderboard = boardResult.data)
                } else current
            }
        } finally {
            _detail.value = _detail.value.copy(loading = false, refreshing = false)
        }
    }

    fun toggleVisibility() {
        val circle = _detail.value.circle ?: return
        val next = if (circle.visibility == "public") "private" else "public"
        detailAction {
            when (val result = safeApiCall { api.setVisibility(circle.id, SetStudyCircleVisibilityRequest(next)) }) {
                is Resource.Success -> {
                    _detail.value = _detail.value.copy(circle = circle.copy(visibility = result.data.visibility))
                    _message.value = if (next == "public") "Anyone can now find and join this circle" else "Circle is now private and code-only"
                }
                is Resource.Error -> _message.value = result.message
                else -> Unit
            }
        }
    }

    fun leaveCircle(onLeft: () -> Unit, onError: (String) -> Unit) {
        val circle = _detail.value.circle ?: return
        val circleId = circle.id
        detailAction {
            val result = withTimeoutOrNull(REQUEST_TIMEOUT_MS) { safeApiCall { api.leaveCircle(circleId) } }
            when (result) {
                is Resource.Success -> {
                    if (result.data.left != true) {
                        onError("Could not confirm that you left. Please try again.")
                        return@detailAction
                    }
                    _message.value = if (circle.memberCount <= 1) "Circle archived" else "You left the circle"
                    _hub.update { hub ->
                        hub.copy(
                            circles = hub.circles.filterNot { it.id == circleId },
                            publicCircles = hub.publicCircles.map {
                                if (it.id == circleId) it.copy(joined = false, memberCount = (it.memberCount - 1).coerceAtLeast(0))
                                else it
                            },
                        )
                    }
                    _detail.value = StudyCircleDetailState()
                    onLeft()
                    loadHub(refresh = true)
                }
                is Resource.Error -> onError(result.message)
                else -> onError("Could not confirm that you left. Please try again.")
            }
        }
    }

    fun renameCircle(newName: String, onRenamed: ((previousName: String) -> Unit)? = null) {
        val circle = _detail.value.circle ?: return
        val trimmed = newName.trim()
        if (trimmed.length < 3 || trimmed.length > 50) {
            _message.value = "Circle name must be between 3 and 50 characters."
            return
        }
        val previousName = circle.name
        if (trimmed == previousName) return

        detailAction {
            when (val result = safeApiCall { api.updateCircleName(circle.id, UpdateStudyCircleNameRequest(trimmed)) }) {
                is Resource.Success -> {
                    _detail.value = _detail.value.copy(circle = circle.copy(name = result.data.name))
                    _message.value = "Circle name updated to \"${result.data.name}\""
                    onRenamed?.invoke(previousName)
                }
                is Resource.Error -> _message.value = result.message
                else -> Unit
            }
        }
    }

    fun deleteCircle(onDeleted: () -> Unit) {
        val circle = _detail.value.circle ?: return
        val circleId = circle.id
        detailAction {
            when (val result = safeApiCall { api.deleteCircle(circleId) }) {
                is Resource.Success -> {
                    _message.value = "Study circle deleted"
                    _hub.update { hub ->
                        hub.copy(
                            circles = hub.circles.filterNot { it.id == circleId },
                            publicCircles = hub.publicCircles.filterNot { it.id == circleId },
                        )
                    }
                    _detail.value = StudyCircleDetailState()
                    onDeleted()
                    loadHub(refresh = true)
                }
                is Resource.Error -> _message.value = result.message
                else -> Unit
            }
        }
    }

    fun removeMember(userId: String, name: String) {
        val circle = _detail.value.circle ?: return
        detailAction {
            when (val result = safeApiCall { api.removeMember(circle.id, userId) }) {
                is Resource.Success -> { _message.value = "$name was removed"; loadDetail(circle.id, refresh = true) }
                is Resource.Error -> _message.value = result.message
                else -> Unit
            }
        }
    }

    fun togglePinCircle(circleId: String, currentPinned: Boolean) {
        detailAction {
            val target = !currentPinned
            when (val result = safeApiCall { api.togglePinCircle(circleId, PinStudyCircleRequest(target)) }) {
                is Resource.Success -> {
                    val newPinned = result.data.isPinned
                    _message.value = if (newPinned) "Circle pinned as Official Circle" else "Circle unpinned from Official Circles"
                    _detail.update { detail ->
                        detail.copy(
                            circle = detail.circle?.copy(isPinned = newPinned),
                        )
                    }
                    loadHub(refresh = true)
                }
                is Resource.Error -> _message.value = result.message
                else -> Unit
            }
        }
    }

    private fun action(id: String, block: suspend () -> Unit) = viewModelScope.launch {
        _hub.value = _hub.value.copy(busyId = id)
        try { block() } finally { _hub.value = _hub.value.copy(busyId = null) }
    }

    private fun detailAction(block: suspend () -> Unit) = viewModelScope.launch {
        if (_detail.value.actionInProgress) return@launch
        _detail.value = _detail.value.copy(actionInProgress = true)
        try { block() } finally { _detail.value = _detail.value.copy(actionInProgress = false) }
    }

    private suspend fun <T> timedApiCall(
        label: String,
        call: suspend () -> Response<T>,
    ): Resource<T> = withTimeoutOrNull(REQUEST_TIMEOUT_MS) {
        safeApiCall(call)
    } ?: Resource.Error("$label took too long to load. Please try again.")

    private companion object {
        const val REQUEST_TIMEOUT_MS = 15_000L
    }
}
