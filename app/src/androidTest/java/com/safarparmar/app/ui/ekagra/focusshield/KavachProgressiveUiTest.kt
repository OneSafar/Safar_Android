package com.safarparmar.app.ui.ekagra.focusshield

import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.safarparmar.app.MainActivity
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.ui.theme.SafarTheme
import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeFalse
import java.util.concurrent.atomic.AtomicReference

class KavachProgressiveUiTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test fun disabledScreenHasTwoSwitchesAndYoutubeEnableOpensSetup() {
        val route = AtomicReference<String?>(null)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    SafarTheme {
                        FocusShieldStandaloneScreen(onNavigate = { route.set(it) })
                    }
                }
            }
            await { switches().size == 2 }
            assertFalse(hasText("WHEN IT WORKS"))
            assertFalse(hasText("PROTECTION LEVEL"))
            assertFalse(hasText("Apps to block"))
            assertTrue(switches().none { it.isChecked })
            clickSwitch("YouTube Focus Mode")
            await { route.get() == Routes.YOUTUBE_STUDY_MODE_V2 }
        }
    }

    @Test fun kavachCanTurnOnWithoutBatteryOptimizationExemption() {
        // Reproduce phones whose background-usage switch does not grant
        // the separate Android battery-optimization exemption.
        assumeFalse(FocusShieldPermissionHelper.isIgnoringBatteryOptimizations(instrumentation.targetContext))
        val enabled = AtomicReference(false)
        withRequiredKavachAccess {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    SafarTheme {
                        FocusShieldSettingsContent(
                            state = FocusShieldUiState(
                                hasUsageStats = true,
                                hasOverlayPermission = true,
                                blockedPackages = setOf("com.example.blocked"),
                            ),
                            accent = KavachDesign.Primary,
                            onToggleEnabled = { enabled.set(it) },
                            onOpenAppPicker = { fail("Apps are already selected") },
                            onGoToEkagra = {}, onOpenOverlaySettings = {},
                            modifier = Modifier.statusBarsPadding(),
                        )
                    }
                }
            }
            clickSwitch("KAVACH")
            await { enabled.get() }
            assertFalse(hasText("Permissions & access"))
        }
        }
    }

    @Test fun turningKavachOffHidesItsConfiguration() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    SafarTheme {
                        var state by remember { mutableStateOf(FocusShieldUiState(isEnabled = true)) }
                        FocusShieldSettingsContent(
                            state = state, accent = KavachDesign.Primary,
                            onToggleEnabled = { state = state.copy(isEnabled = it) },
                            onOpenAppPicker = {}, onGoToEkagra = {}, onOpenOverlaySettings = {},
                            modifier = Modifier.statusBarsPadding(),
                        )
                    }
                }
            }
            await { hasText("WHEN IT WORKS") }
            clickSwitch("KAVACH")
            await { !hasText("WHEN IT WORKS") && switches().size == 2 }
            assertFalse(hasText("PROTECTION LEVEL"))
            assertFalse(hasText("Save"))
        }
    }

    @Test fun legacyYoutubeShortcutStillOpensYoutubeSetup() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    SafarTheme { FocusShieldStandaloneScreen(initialTab = 1) }
                }
            }
            await { hasText("YouTube Focus") }
            assertFalse(hasText("WHEN IT WORKS"))
        }
    }

    /** ON_RESUME correctly refreshes real OS grants, rather than trusting the UI fixture. */
    private fun withRequiredKavachAccess(block: () -> Unit) {
        val context = instrumentation.targetContext
        val pkg = context.packageName
        require(pkg.matches(Regex("[a-zA-Z0-9_.]+")))
        val operations = listOf("GET_USAGE_STATS", "SYSTEM_ALERT_WINDOW")
        val previous = operations.associateWith { op ->
            val result = shell("appops get --user current $pkg $op")
            Regex("\\b$op:\\s*(allow|ignore|deny|default|foreground|errored)")
                .find(result)?.groupValues?.get(1) ?: "default"
        }
        try {
            operations.forEach { shell("appops set --user current $pkg $it allow") }
            assertTrue(FocusShieldPermissionHelper.hasUsageStatsPermission(context))
            assertTrue(FocusShieldPermissionHelper.hasOverlayPermission(context))
            block()
        } finally {
            previous.forEach { (op, mode) -> shell("appops set --user current $pkg $op $mode") }
        }
    }

    private fun shell(command: String): String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand(command),
        ).bufferedReader().use { it.readText() }

    private fun nodes(node: AccessibilityNodeInfo? = instrumentation.uiAutomation.rootInActiveWindow): List<AccessibilityNodeInfo> {
        if (node == null) return emptyList()
        return listOf(node) + (0 until node.childCount).flatMap { nodes(node.getChild(it)) }
    }
    private fun switches() = nodes().filter {
        it.isCheckable && it.contentDescription?.toString() in setOf("KAVACH", "YouTube Focus Mode", "YouTube Study Mode")
    }
    private fun hasText(text: String) = nodes().any { it.text?.toString()?.contains(text) == true }
    private fun clickSwitch(label: String) {
        await { switches().any { it.contentDescription?.toString() == label } }
        val control = switches().single { it.contentDescription?.toString() == label }
        assertTrue(control.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
    private fun await(condition: () -> Boolean) {
        val deadline = android.os.SystemClock.elapsedRealtime() + 10_000
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            instrumentation.waitForIdleSync()
            if (condition()) return
            Thread.sleep(100)
        }
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            java.io.FileOutputStream(java.io.File(instrumentation.targetContext.cacheDir, "kavach-test-failure.png")).use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        fail("Screen did not reach the expected state. Nodes: " + nodes().joinToString("\n") {
            "${it.className}: text=${it.text}, description=${it.contentDescription}, checked=${it.isChecked}"
        }.take(6000))
    }
}
