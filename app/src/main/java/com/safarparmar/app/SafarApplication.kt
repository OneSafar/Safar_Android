package com.safarparmar.app

import android.app.Application
import android.os.StrictMode
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.messaging.FirebaseMessaging
import com.safarparmar.app.BuildConfig
import com.safarparmar.app.data.local.SafarDataStore
import com.safarparmar.app.di.IoDispatcher
import com.safarparmar.app.notifications.SafarNotificationChannels
import androidx.work.ExistingPeriodicWorkPolicy
import com.safarparmar.app.notifications.PlannerAlertsWorker
import com.safarparmar.app.notifications.MorningNudgeWorker
import com.safarparmar.app.notifications.NotificationTokenRegistrar
import com.safarparmar.app.notifications.StudyReminderWorker
import com.safarparmar.app.feature.kavachanalytics.data.KavachAnalyticsRecorder
import com.safarparmar.app.feature.kavachanalytics.data.KavachAnalyticsRepository
import com.safarparmar.app.feature.kavachanalytics.work.KavachUsageCollectionWorker
import com.safarparmar.app.feature.youtubeinsights.YoutubeInsightsRepository
import com.safarparmar.app.ui.ekagra.EkagraPendingSessionSaveStore
import com.safarparmar.app.ui.ekagra.EkagraSessionSaveWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SafarApplication : Application(), coil.ImageLoaderFactory {

    override fun newImageLoader(): coil.ImageLoader {
        val constrained = com.safarparmar.app.performance.isConstrainedDevice(this)
        val maxBytes = minOf(
            if (constrained) 16L * 1024 * 1024 else 32L * 1024 * 1024,
            (Runtime.getRuntime().maxMemory() * if (constrained) 0.10 else 0.15).toLong(),
        )
        return coil.ImageLoader.Builder(this)
            .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizeBytes(maxBytes.toInt()).build() }
            .components {
                add(coil.map.Mapper<String, android.net.Uri> { data, _ ->
                    if (!data.startsWith("/")) return@Mapper null
                    if (data.startsWith("/avatars/")) {
                        val assetPath = data.removePrefix("/")
                        val exists = try {
                            assets.open(assetPath).use { true }
                        } catch (_: Exception) {
                            false
                        }
                        if (exists) {
                            return@Mapper android.net.Uri.parse("file:///android_asset$data")
                        }
                    }
                    val base = com.safarparmar.app.BuildConfig.BASE_URL.trimEnd('/')
                    val origin = try {
                        val parsed = android.net.Uri.parse(base)
                        val scheme = parsed.scheme
                        val host = parsed.host
                        if (!scheme.isNullOrEmpty() && !host.isNullOrEmpty()) {
                            val portPart = if (parsed.port != -1 && parsed.port != 80 && parsed.port != 443) ":${parsed.port}" else ""
                            "$scheme://$host$portPart"
                        } else {
                            base.replace(Regex("/api/?$", RegexOption.IGNORE_CASE), "")
                        }
                    } catch (_: Exception) {
                        base.replace(Regex("/api/?$", RegexOption.IGNORE_CASE), "")
                    }
                    android.net.Uri.parse("$origin$data")
                })
                if (android.os.Build.VERSION.SDK_INT >= 28) add(coil.decode.ImageDecoderDecoder.Factory())
                else add(coil.decode.GifDecoder.Factory())
            }
            .build()
    }


    @Inject lateinit var readSnapshots: com.safarparmar.app.data.repository.ReadSnapshotStore
    @Inject lateinit var habitRepository: com.safarparmar.app.feature.habits.data.HabitRepository
    @Inject internal lateinit var revisionBuddy: com.safarparmar.app.feature.revisionbuddy.RevisionBuddyReminders
    @Inject lateinit var habitReminders: com.safarparmar.app.feature.habits.reminders.HabitReminderScheduler
    @Inject lateinit var dataStore: SafarDataStore
    @Inject lateinit var notificationTokenRegistrar: NotificationTokenRegistrar
    @Inject lateinit var kavachAnalyticsRepository: KavachAnalyticsRepository
    @Inject lateinit var kavachAnalyticsRecorder: KavachAnalyticsRecorder
    @Inject lateinit var focusShieldRepository: com.safarparmar.app.ui.ekagra.focusshield.FocusShieldRepository
    @Inject lateinit var youtubeInsightsRepository: YoutubeInsightsRepository
    @Inject lateinit var referralManager: com.safarparmar.app.data.repository.ReferralManager
    @Inject @IoDispatcher lateinit var ioDispatcher: CoroutineDispatcher

    private val appExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("SAFAR_APP", "Unhandled application coroutine exception", throwable)
        runCatching { FirebaseCrashlytics.getInstance().recordException(throwable) }
            .onFailure { Log.w("SAFAR_APP", "Crash reporting unavailable", it) }
    }

    private val appScope by lazy { CoroutineScope(SupervisorJob() + ioDispatcher + appExceptionHandler) }

    override fun onCreate() {
        super.onCreate()
        com.safarparmar.app.util.AppForegroundTracker.init(this)
        configureDebugStrictMode()
        configureCrashReporting()
        appScope.launch { habitReminders.observeAccountAndSettings() }
        appScope.launch { revisionBuddy.observeSettings() }
        appScope.launch {
            // Existing reminder settings also take effect after an upgrade/login,
            // without requiring the student to open Habit Tracker first.
            combine(dataStore.userId, dataStore.isLoggedIn) { id, loggedIn -> id?.takeIf { loggedIn && it.isNotBlank() } }
                .distinctUntilChanged().collectLatest { owner ->
                    if (owner != null) {
                        try { habitRepository.refresh() }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { Log.w("HabitReminder", "Using cached habit reminders while refresh is unavailable", e) }
                    }
                }
        }
        // A cold start may be for KavachAlwaysOnService. Keep notification-manager
        // Binder calls and Firebase token initialization off the main thread so
        // the service can reach startForeground() within Android's deadline.
        // Kavach creates its own status channel before startForegroundService().
        appScope.launch {
            SafarNotificationChannels.createAll(this@SafarApplication)
            fetchAndStoreFcmToken()
            referralManager.checkAndCaptureInstallReferrer()
            KavachUsageCollectionWorker.schedule(this@SafarApplication)
        }
        appScope.launch {
            if (EkagraPendingSessionSaveStore.getAll(this@SafarApplication).isNotEmpty()) {
                EkagraSessionSaveWorker.enqueue(this@SafarApplication)
                runCatching { EkagraSessionSaveWorker.drainPendingSaves(this@SafarApplication) }
            }
        }
        appScope.launch {
            // A Kavach session still marked active at launch never reached a normal
            // end — the process or the device died under it. Finalise it as
            // interrupted, then reconcile any usage the OS collected while SAFAR
            // wasn't running.
            runCatching { kavachAnalyticsRecorder.recoverStaleSessions() }
            runCatching { youtubeInsightsRepository.recoverStaleInterval() }
            // A protection window left open by a killed Always On service would
            // otherwise keep counting toward "During Kavach" forever. Closing it
            // here leaves it ending at its last heartbeat, which is the last moment
            // Kavach was demonstrably running. The service reopens one if it is
            // genuinely still on.
            runCatching {
                kavachAnalyticsRecorder.closeStaleProtectionWindows(
                    com.safarparmar.app.feature.kavachanalytics.data.local.ProtectionSource.ALWAYS_ON,
                )
            }
            runCatching { kavachAnalyticsRepository.refresh() }
        }
        // Note: Foreground services must NEVER be started from Application.onCreate()
        // because Application.onCreate() runs for background processes (WorkManager,
        // FCM receivers, etc.). On Android 12+, calling startForegroundService()
        // from background triggers ForegroundServiceStartNotAllowedException and fatal
        // ForegroundServiceDidNotStartInTimeException crashes.
        // Active Kavach is cleanly restored in MainActivity.onStart() when in foreground.

        appScope.launch {
            notificationTokenRegistrar.registerStoredTokenIfNeeded()
            if (dataStore.notificationsEnabled.first() && dataStore.dailyStudyReminderEnabled.first()) {
                val keep = ExistingPeriodicWorkPolicy.KEEP
                StudyReminderWorker.schedule(
                    this@SafarApplication,
                    dataStore.dailyReminderTime.first(),
                    keep,
                )
                PlannerAlertsWorker.schedule(
                    this@SafarApplication,
                    dataStore.dailyReminderTime.first(),
                    keep,
                )
                MorningNudgeWorker.schedule(this@SafarApplication, 6, 30, keep)
            } else {
                StudyReminderWorker.cancel(this@SafarApplication)
                PlannerAlertsWorker.cancel(this@SafarApplication)
                MorningNudgeWorker.cancel(this@SafarApplication)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) readSnapshots.clear()
    }

    private fun configureDebugStrictMode() {
        if (!BuildConfig.DEBUG) return
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectActivityLeaks()
                .detectLeakedClosableObjects()
                .detectLeakedRegistrationObjects()
                .penaltyLog()
                .build(),
        )
    }

    private fun configureCrashReporting() {
        val crashlytics = runCatching {
            FirebaseCrashlytics.getInstance().also {
                it.setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
            }
        }.onFailure { Log.w("SAFAR_APP", "Crash reporting initialization failed", it) }.getOrNull()
        appScope.launch {
            dataStore.userId.collect { userId ->
                readSnapshots.clear()
                runCatching { crashlytics?.setUserId(userId.orEmpty()) }
                    .onFailure { Log.w("SAFAR_APP", "Could not update crash reporting user", it) }
            }
        }
    }

    private fun fetchAndStoreFcmToken() {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                if (BuildConfig.DEBUG) Log.d("SAFAR_FCM", "FCM token fetched")
                appScope.launch {
                    notificationTokenRegistrar.saveAndRegister(token)
                }
            }
            .addOnFailureListener {
                if (BuildConfig.DEBUG) Log.e("SAFAR_FCM", "FCM token fetch failed", it)
            }
            .addOnCompleteListener { task ->
                if (BuildConfig.DEBUG) {
                    Log.d("SAFAR_FCM", "FCM token task complete. success=${task.isSuccessful}")
                }
            }
    }

}
