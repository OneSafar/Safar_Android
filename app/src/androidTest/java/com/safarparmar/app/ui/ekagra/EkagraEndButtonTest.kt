package com.safarparmar.app.ui.ekagra

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.safarparmar.app.R
import com.safarparmar.app.ui.ekagra.focusshield.FocusShieldUiState
import com.safarparmar.app.ui.theme.SafarTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class EkagraEndButtonTest {
    @get:Rule val compose = createComposeRule()

    @Test fun endIsDisabledUntilASessionExistsAndCanEndAPausedSession() {
        val active = mutableStateOf(false)
        var endRequests = 0
        compose.setContent {
            SafarTheme {
                TimerFocusTab(
                    modifier = Modifier,
                    timerMode = TimerMode.FOCUS,
                    secondsLeft = 25 * 60,
                    isRunning = false,
                    progress = 0f,
                    hasProgress = false,
                    mottoText = "",
                    onModeChange = {},
                    onPlayPause = {},
                    canStartBreak = false,
                    canEndSession = active.value,
                    onStartBreak = {},
                    onReset = { endRequests++ },
                    shieldState = FocusShieldUiState(),
                    isDarkTheme = false,
                    themeAccent = MaterialTheme.colorScheme.primary,
                    onToggleKavach = {},
                    onOpenAppPicker = {},
                    onNavigate = {},
                    summaryContent = {},
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val end = compose.onNodeWithContentDescription(context.getString(R.string.common_end))
        end.assertIsNotEnabled()
        compose.runOnIdle { active.value = true }
        end.assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(1, endRequests)
            active.value = false
        }
        end.assertIsNotEnabled()
    }
}
