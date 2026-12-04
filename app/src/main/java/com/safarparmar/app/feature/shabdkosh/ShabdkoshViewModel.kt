package com.safarparmar.app.feature.shabdkosh

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safarparmar.app.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

internal const val SHABDKOSH_TOOL = "shabdkosh"

internal data class ShabdkoshState(
    val day: ShabdkoshDay? = null,
    val deadlineElapsed: Long? = null,
    val loading: Boolean = true,
    val voting: Boolean = false,
    val closed: Boolean = false,
    val message: Int? = null,
)

@HiltViewModel
internal class ShabdkoshViewModel @Inject constructor(private val api: ShabdkoshApi) : ViewModel() {
    private val mutableState = MutableStateFlow(ShabdkoshState())
    val state = mutableState.asStateFlow()
    private var loadingRequest = false

    fun refresh() {
        if (loadingRequest || state.value.voting) return
        loadingRequest = true
        mutableState.update { it.copy(loading = true, message = null) }
        viewModelScope.launch {
            try {
                val day = api.today().body()
                if (day == null) loadFailed()
                else {
                    val remaining = Duration.between(Instant.parse(day.serverTime), Instant.parse(day.closesAt))
                        .toMillis().coerceIn(1_000L, 86_400_000L)
                    mutableState.value = ShabdkoshState(
                        day = day,
                        deadlineElapsed = SystemClock.elapsedRealtime() + remaining,
                        loading = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                loadFailed()
            } finally {
                loadingRequest = false
            }
        }
    }

    fun closeDay() {
        mutableState.update { it.copy(closed = true) }
        refresh()
    }

    fun vote(word: ShabdkoshWord) {
        val current = state.value
        val day = current.day ?: return
        if (current.closed || current.loading || current.voting || day.votedWordId != null || word !in day.words) return
        mutableState.update { it.copy(voting = true, message = null) }
        viewModelScope.launch {
            try {
                val response = api.vote(ShabdkoshVoteRequest(day.date, word.id))
                val recorded = response.body()?.votedWordId
                when {
                    response.code() == 409 || response.code() == 422 -> {
                        mutableState.update { it.copy(voting = false, closed = true) }
                        refresh()
                    }
                    recorded != null && day.words.any { it.id == recorded } -> {
                        mutableState.update {
                            it.copy(day = day.copy(votedWordId = recorded), voting = false)
                        }
                    }
                    else -> voteFailed()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                voteFailed()
            }
        }
    }

    private fun loadFailed() {
        mutableState.update { it.copy(loading = false, message = R.string.shabdkosh_load_failed) }
    }

    private fun voteFailed() {
        mutableState.update { it.copy(voting = false, message = R.string.shabdkosh_vote_failed) }
    }
}
