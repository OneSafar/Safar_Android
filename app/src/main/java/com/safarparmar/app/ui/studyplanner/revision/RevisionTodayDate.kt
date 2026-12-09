package com.safarparmar.app.ui.studyplanner.revision

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.safarparmar.app.ui.studyplanner.logic.todayKey
import kotlinx.coroutines.delay

@Composable
internal fun rememberRevisionToday(): String {
    var today by remember { mutableStateOf(todayKey()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = todayKey() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            today = todayKey()
        }
    }
    return today
}
