package com.safarparmar.app.feature.youtubestudyv2

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.unit.Density
import com.safarparmar.app.ui.theme.SafarTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Isolates guide presentation and callbacks; never launches Settings or grants permissions. */
class YoutubeFocusGuideDiagnosticTest {
    @get:Rule val compose = createComposeRule()

    @Test fun darkGuideGotItDismissesAndRequestsSettings() {
        compose.mainClock.autoAdvance = false
        var dismissed = 0
        var opened = 0
        compose.setContent {
            SafarTheme(darkTheme = true) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.45f)) {
                    YoutubeFocusAccessibilityTutorialSheet(
                        onDismiss = { dismissed++ },
                        onOpenAccessibilitySettings = { opened++ },
                        isLight = false,
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("YouTube Focus").assertIsDisplayed()
        compose.onNodeWithText("Got it").assertIsDisplayed().performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Got it").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(1, dismissed)
            assertEquals(1, opened)
        }
    }

    @Test fun expandedGuideOnlyRequestsContinuation() {
        compose.mainClock.autoAdvance = false
        var continued = 0
        var dismissed = 0
        var opened = 0
        compose.setContent {
            SafarTheme(darkTheme = false) {
                YoutubeFocusAccessibilityTutorialSheet(
                    onDismiss = { dismissed++ },
                    onOpenAccessibilitySettings = { opened++ },
                    onContinueGuide = { continued++ },
                    isLight = true,
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Got it").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(1, continued)
            assertEquals(0, dismissed)
            assertEquals(0, opened)
        }
    }

}
