package com.safarparmar.app.ui.calmcentre

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safarparmar.app.domain.repository.HomeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Records finished Calm Centre practices through the existing Dhyan session endpoint
 * (`POST achievements/dhyan-session`, which stores `source`). Only completed sessions are sent,
 * because that endpoint records every call as completed. No mood, note or reflection is sent.
 */
@HiltViewModel
class CalmCentreViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
) : ViewModel() {
    fun trackCompleted(minutes: Int, source: String) {
        viewModelScope.launch {
            // Best effort: a failure (for example offline) must never affect the practice itself.
            runCatching { homeRepository.trackDhyanSession(minutes.coerceAtLeast(1), calmTrackingSource(source)) }
        }
    }
}

/** Only known sources reach the server; anything else is reported as plain Calm Centre. */
internal fun calmTrackingSource(source: String?): String = when (source) {
    "checkin", "checkin_saved" -> "calm_centre_checkin"
    else -> "calm_centre"
}
