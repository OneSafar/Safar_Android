package com.safarparmar.app.ui.ekagra.focusshield

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.safarparmar.app.MainActivity
import com.safarparmar.app.R
import com.safarparmar.app.feature.youtubestudyv2.YoutubeStudyV2AccessibilityService
import com.safarparmar.app.feature.youtubestudyv2.YoutubeStudyV2HealthMonitor
import com.safarparmar.app.feature.youtubestudyv2.YoutubeStudyV2ViewModel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in smoke test on a signed-in Instagram device with the Safar QA service enabled. */
class KavachContentDeviceTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val automation by lazy {
        instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).apply {
            serviceInfo = serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
        }
    }

    @Test
    fun contentProtectionWorksOnInstalledApps() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("contentSmoke") == "true")
        assumeTrue(context.packageName.endsWith(".qa"))
        assertTrue("Enable the Safar QA accessibility service first", YoutubeStudyV2HealthMonitor.isAccessibilityEnabled(context))
        if (!YoutubeStudyV2AccessibilityService.connection.value) {
            Log.i("SafarContentSmoke", "Waiting for Android to bind the QA service. Reconnect it in Accessibility settings if needed.")
            await("Safar QA accessibility service connection", timeoutMs = 45_000) {
                YoutubeStudyV2AccessibilityService.connection.value
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var repo: FocusShieldRepository
            lateinit var youtube: YoutubeStudyV2ViewModel
            scenario.onActivity { activity ->
                repo = activity.focusShieldRepository
                youtube = ViewModelProvider(activity)[YoutubeStudyV2ViewModel::class.java]
            }
            runBlocking {
                repo.setContentRule(KavachContentFeature.INSTAGRAM_REELS, enabled = true, acceptDisclosure = true)
            }
            try {
                runBlocking {
                    withTimeout(5_000) {
                        repo.contentRules.first { rules -> rules.canInspect(KavachContentFeature.INSTAGRAM_REELS) }
                    }
                }

                shell("am start -n com.instagram.android/.activity.MainTabActivity")
                clickNode("Instagram Reels tab") { it.viewIdResourceName == "com.instagram.android:id/clips_tab" }
                val reelsStarted = SystemClock.elapsedRealtime()
                await("Reels block sheet") { hasLabel(context.getString(R.string.kavach_reels_blocked)) }
                Log.i("SafarContentSmoke", "Reels sheet observed ${SystemClock.elapsedRealtime() - reelsStarted} ms after tap")
                click(R.string.common_ok)
                await("Instagram Profile or Safar after the Reels exit") {
                    val foreground = foregroundPackage()
                    !hasLabel(context.getString(R.string.kavach_reels_blocked)) &&
                        (foreground == context.packageName || foreground == "com.instagram.android" &&
                            nodes().any { it.viewIdResourceName == "com.instagram.android:id/profile_tab" &&
                                (it.isSelected || it.parent?.isSelected == true) })
                }

                instrumentation.runOnMainSync {
                    youtube.acceptDisclosure()
                    youtube.finishSetup()
                }
                runBlocking { withTimeout(5_000) { repo.youtubeFocusEnabled.first { it } } }
            } finally {
                instrumentation.runOnMainSync { youtube.setEnabled(false) }
                runBlocking {
                    repo.setContentRule(KavachContentFeature.INSTAGRAM_REELS, enabled = false, acceptDisclosure = false)
                }
            }
        }
    }

    @Test fun chromeAllowsListedSitesAndReturnsToSafarForUnlistedSites() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("chromeSmoke") == "true")
        assertTrue("Enable the Safar accessibility service first", YoutubeStudyV2HealthMonitor.isAccessibilityEnabled(context))
        await("Safar accessibility connection", timeoutMs = 45_000) {
            YoutubeStudyV2AccessibilityService.connection.value
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var repo: FocusShieldRepository
            scenario.onActivity { repo = it.focusShieldRepository }
            val initialRules = runBlocking { repo.contentRules.first() }
            assumeTrue("Run on a test profile with Chrome blocking off", !initialRules.websitesEnabled)
            assumeTrue("Run without an existing example.com entry", "example.com" !in initialRules.domains)
            runBlocking {
                repo.addAllowedDomain("example.com")
                repo.setContentRule(KavachContentFeature.WEBSITES, enabled = true, acceptDisclosure = true)
                withTimeout(5_000) {
                    repo.contentRules.first { it.canInspect(KavachContentFeature.WEBSITES) && "example.com" in it.domains }
                }
            }
            try {
                chrome("https://example.com/")
                await("allowed Chrome address") {
                    nodes().any { it.viewIdResourceName == "com.android.chrome:id/url_bar" &&
                        it.text?.toString()?.contains("example.com") == true }
                }
                SystemClock.sleep(1_200)
                assertTrue(foregroundPackage() == "com.android.chrome")

                chrome("https://example.org/")
                await("return to Safar for unlisted domain") { foregroundPackage() == context.packageName }

                runBlocking {
                    repo.removeAllowedDomain("example.com")
                    withTimeout(5_000) { repo.contentRules.first { "example.com" !in it.domains } }
                }
                chrome("https://example.com/")
                await("return to Safar after removing the allowed domain") { foregroundPackage() == context.packageName }
            } finally {
                runBlocking {
                    repo.setContentRule(KavachContentFeature.WEBSITES, enabled = false, acceptDisclosure = false)
                    repo.removeAllowedDomain("example.com")
                }
            }
        }
    }

    private fun foregroundPackage() = automation.rootInActiveWindow?.packageName?.toString()

    private fun chrome(url: String) = shell("am start -W -a android.intent.action.VIEW -d $url -p com.android.chrome")

    private fun shell(command: String) {
        val output = ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }
        if (output.lineSequence().any { it.startsWith("Error") }) {
            throw AssertionError("Android rejected a smoke-test shell action")
        }
    }

    private fun click(text: Int) = clickNode(context.getString(text)) {
        it.text?.toString() == context.getString(text) || it.contentDescription?.toString() == context.getString(text)
    }

    private fun clickNode(label: String, predicate: (AccessibilityNodeInfo) -> Boolean) {
        await(label) { nodes().filter(predicate).any { node ->
            val target = if (node.isClickable) node else node.parent
            target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        } }
    }

    private fun hasLabel(label: String) = nodes().any { it.text?.toString() == label }

    private fun nodes(): List<AccessibilityNodeInfo> {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val result = mutableListOf<AccessibilityNodeInfo>()
        automation.windows.filter { it.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY }
            .mapNotNullTo(queue) { it.root }
        automation.rootInActiveWindow?.let(queue::add)
        if (queue.none { it.packageName?.toString() == "com.google.android.youtube" }) {
            automation.windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }
                .mapNotNullTo(queue) { window ->
                    window.root?.takeIf { it.packageName?.toString() == "com.google.android.youtube" }
                }
        }
        while (queue.isNotEmpty() && result.size < 650) {
            val node = queue.removeFirst()
            result.add(node)
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
        return result
    }

    private fun await(label: String, timeoutMs: Long = 10_000, check: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            if (check()) return
            SystemClock.sleep(120)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw AssertionError("Timed out waiting for $label")
    }
}
