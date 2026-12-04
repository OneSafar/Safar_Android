package com.safarparmar.app.ui.calmcentre

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * Focused Calm Centre opened from the check-in: no Dhyan tabs or drawer, and a child of the check-in
 * on the back stack, so Back returns there with the draft intact.
 */
@Composable
fun CalmPracticeScreen(
    practice: String?,
    technique: String?,
    source: String?,
    start: String?,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onOpenSupport: () -> Unit,
    viewModel: CalmCentreViewModel = hiltViewModel(),
) {
    val suggestion = remember(practice, technique) { parseCalmArgs(practice, technique) }
    if (suggestion == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    CalmCentreFlow(
        isDarkTheme = isDarkTheme,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        onExit = onBack,
        suggestion = suggestion,
        entry = CalmEntry.CHECK_IN,
        startReady = start == "ready",
        onOpenSupport = onOpenSupport,
        onSessionComplete = { minutes -> viewModel.trackCompleted(minutes, source ?: "checkin") },
    )
}
