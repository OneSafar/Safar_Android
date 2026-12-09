package com.safarparmar.app.ui.ekagra

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.composables.ui.components.BottomSheetDetent
import com.composables.ui.components.rememberBottomSheetState
import com.safarparmar.app.R
import com.safarparmar.app.ui.theme.SafarTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EkagraSaveSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun midnightBlueSheetInLightMode() = verifySheet(dark = false)

    @Test fun midnightBlueSheetInDarkMode() = verifySheet(dark = true)

    private fun verifySheet(dark: Boolean) {
        val theme = visualThemes.first { it.name == "Focus" }
        var saved = false
        var discarded = false
        compose.setContent {
            SafarTheme(darkTheme = dark) {
                MaterialTheme(colorScheme = ekagraWarmColorScheme(theme, dark)) {
                    OrganizeFreeFocusSheet(
                        sheetState = rememberBottomSheetState(initialDetent = BottomSheetDetent.FullyExpanded),
                        pending = PendingEndedEkagraSession("test", 60, 50, "focus", null),
                        todayGoals = emptyList(),
                        titleInput = "Untitled",
                        onTitleChange = {},
                        onDismiss = {},
                        onSaveFree = { saved = true },
                        onLinkGoal = { _, _ -> },
                        onDiscard = { discarded = true },
                        selectedTheme = theme,
                        isDarkTheme = dark,
                        availableTags = listOf("Study", "Work"),
                        onAddTag = { _, _ -> },
                    )
                }
            }
        }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val save = compose.onNodeWithText(context.getString(R.string.ekagra_save_session))
        val discard = compose.onNodeWithText(context.getString(R.string.common_discard))
        compose.onNodeWithText(context.getString(R.string.ekagra_session_complete)).assertIsDisplayed()
        compose.onNodeWithText("Untitled").assertIsDisplayed()
        compose.onNodeWithText("Study").assertIsDisplayed()
        save.assertIsDisplayed()
        discard.assertIsDisplayed()
        File(context.getExternalFilesDir(null), "ekagra-save-dark-$dark.png").outputStream().use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        save.performClick()
        discard.performClick()
        compose.runOnIdle {
            assertTrue(saved)
            assertTrue(discarded)
        }
    }
}
