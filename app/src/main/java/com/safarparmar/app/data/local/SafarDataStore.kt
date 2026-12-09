package com.safarparmar.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.safarparmar.app.ui.ekagra.focusshield.KavachContentFeature
import com.safarparmar.app.ui.ekagra.focusshield.KavachContentRules
import com.safarparmar.app.ui.ekagra.focusshield.KavachWebsiteHost
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Installed on the single store so reads and edits recover through the same path. */
internal fun safarPreferencesCorruptionHandler() = ReplaceFileCorruptionHandler<Preferences> { error ->
    android.util.Log.e("SafarDataStore", "Corrupt local preferences; restoring defaults", error)
    emptyPreferences()
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "safar_prefs",
    corruptionHandler = safarPreferencesCorruptionHandler(),
)

@Singleton
class SafarDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private fun tourDoneKey(section: String): Preferences.Key<Boolean> =
        if (section == "nishtha") Keys.TOUR_DONE
        else booleanPreferencesKey("tour_done_${section.lowercase()}")

    private fun studyPlannerOnboardingCompletedStepsKey(planId: String): Preferences.Key<Set<String>> =
        stringSetPreferencesKey("study_planner_onboarding_v2_${planId}_completed_steps")

    private fun plannerPlanningModeKey(planId: String): Preferences.Key<String> =
        stringPreferencesKey("study_planner_planning_mode_$planId")

    private fun plannerPreferredStrategyKey(planId: String?): Preferences.Key<String> =
        stringPreferencesKey("study_planner_preferred_strategy_${planId ?: "default"}")

    private val securePrefs: SharedPreferences by lazy {
        try {
            createSecurePrefs()
        } catch (e: Exception) {
            try {
                val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore")
                keyStore.load(null)
                keyStore.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
            } catch (_: Exception) {}
            try {
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    context.deleteSharedPreferences("safar_secure_auth")
                } else {
                    context.getSharedPreferences("safar_secure_auth", Context.MODE_PRIVATE).edit().clear().commit()
                }
            } catch (_: Exception) {}
            try {
                createSecurePrefs()
            } catch (e2: Exception) {
                context.getSharedPreferences("safar_secure_auth_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    private fun createSecurePrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            "safar_secure_auth",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private object SecureKeys {
        const val AUTH_TOKEN = "auth_token"
        const val REFRESH_TOKEN = "refresh_token"
    }

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            migratePlainAuthTokensToEncryptedStorage()
        }
    }

    private object Keys {
        val IS_LOGGED_IN          = booleanPreferencesKey("is_logged_in")
        val AUTH_TOKEN            = stringPreferencesKey("auth_token")
        val REFRESH_TOKEN         = stringPreferencesKey("refresh_token")
        val USER_ID               = stringPreferencesKey("user_id")
        val USER_NAME             = stringPreferencesKey("user_name")
        val USER_EMAIL            = stringPreferencesKey("user_email")
        val USER_AVATAR           = stringPreferencesKey("user_avatar")
        val IS_ADMIN              = booleanPreferencesKey("is_admin")
        val IS_ONBOARDING_DONE    = booleanPreferencesKey("is_onboarding_done")
        val IS_DARK_THEME         = booleanPreferencesKey("is_dark_theme")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_REMINDER_TIME   = stringPreferencesKey("daily_reminder_time")
        val FCM_TOKEN             = stringPreferencesKey("fcm_token")
        val FOCUS_TIMER_NOTIFICATIONS_ENABLED = booleanPreferencesKey("focus_timer_notifications_enabled")
        val SHOW_EKAGRA_DURATION_PROMPT = booleanPreferencesKey("show_ekagra_duration_prompt")
        val DAILY_STUDY_REMINDER_ENABLED      = booleanPreferencesKey("daily_study_reminder_enabled")
        val STREAK_REMINDER_ENABLED           = booleanPreferencesKey("streak_reminder_enabled")
        val COURSE_UPDATES_ENABLED            = booleanPreferencesKey("course_updates_enabled")
        val ACHIEVEMENTS_ENABLED              = booleanPreferencesKey("achievements_enabled")
        val COMMUNITY_REPLIES_ENABLED         = booleanPreferencesKey("community_replies_enabled")
        val ANNOUNCEMENTS_ENABLED             = booleanPreferencesKey("announcements_enabled")
        val WEEKLY_SUMMARY_ENABLED            = booleanPreferencesKey("weekly_summary_enabled")
        val QUIET_HOURS_START                 = stringPreferencesKey("quiet_hours_start")
        val QUIET_HOURS_END                   = stringPreferencesKey("quiet_hours_end")
        val DEVICE_TOKEN_LAST_SYNC_AT         = longPreferencesKey("device_token_last_sync_at")
        val LAST_REGISTERED_FCM_TOKEN         = stringPreferencesKey("last_registered_fcm_token")
        val LAST_SYNC             = longPreferencesKey("last_sync")
        val TOUR_DONE             = booleanPreferencesKey("tour_done")
        val WELCOME_SEEN          = booleanPreferencesKey("welcome_seen")
        val HOME_WELCOME_SEEN     = booleanPreferencesKey("home_welcome_seen")
        val NOTIFIED_ACHIEVEMENTS = stringSetPreferencesKey("notified_achievements")
        val PLANNER_ALERT_DEDUPE_KEYS = stringSetPreferencesKey("planner_alert_dedupe_keys")
        val IS_PREMIUM = booleanPreferencesKey("is_premium")
        val PREMIUM_PLAN_TYPE = stringPreferencesKey("premium_plan_type")
        val PREMIUM_EXPIRES_AT = stringPreferencesKey("premium_expires_at")
        val PREMIUM_FEATURE_MEHFIL_DM = booleanPreferencesKey("premium_feature_mehfil_dm")
        val PREMIUM_FEATURE_STUDY_PLANNER_INSIGHTS = booleanPreferencesKey("premium_feature_study_planner_insights")
        val PREMIUM_FEATURE_NISHTHA_ANALYTICS = booleanPreferencesKey("premium_feature_nishtha_analytics")
        val PREMIUM_FEATURE_FOCUS_ANALYTICS = booleanPreferencesKey("premium_feature_focus_analytics")
        val PREMIUM_FEATURE_LIVE_SESSIONS = booleanPreferencesKey("premium_feature_live_sessions")

        // Referral & Attribution
        val REFERRAL_UTM_SOURCE   = stringPreferencesKey("referral_utm_source")
        val REFERRAL_UTM_MEDIUM   = stringPreferencesKey("referral_utm_medium")
        val REFERRAL_UTM_CAMPAIGN = stringPreferencesKey("referral_utm_campaign")
        val REFERRAL_RAW          = stringPreferencesKey("referral_raw")
        val REFERRAL_SYNCED       = booleanPreferencesKey("referral_synced")
        val REFERRAL_SYNCED_USER = stringPreferencesKey("referral_synced_user")
        val DEVICE_INSTALL_ID     = stringPreferencesKey("device_install_id")

        // Focus Shield
        val FOCUS_SHIELD_ENABLED          = booleanPreferencesKey("focus_shield_enabled")
        val FOCUS_SHIELD_STRICT_MODE      = booleanPreferencesKey("focus_shield_strict_mode")
        val FOCUS_SHIELD_ALWAYS_ON_MODE   = booleanPreferencesKey("focus_shield_always_on_mode")
        val FOCUS_SHIELD_EMERGENCY_UNLOCK = booleanPreferencesKey("focus_shield_allow_emergency_unlock")
        val FOCUS_SHIELD_BLOCKED_PACKAGES = stringPreferencesKey("focus_shield_blocked_packages")
        val KAVACH_REELS_ENABLED = booleanPreferencesKey("kavach_reels_enabled")
        val KAVACH_WEBSITES_ENABLED = booleanPreferencesKey("kavach_websites_enabled")
        val KAVACH_REELS_CONSENT = booleanPreferencesKey("kavach_reels_disclosure_v1")
        val KAVACH_WEBSITES_CONSENT = booleanPreferencesKey("kavach_websites_allowlist_disclosure_v2")
        val KAVACH_ALLOWED_DOMAINS = stringSetPreferencesKey("kavach_allowed_domains")
        val FOCUS_SHIELD_LAST_BLOCK_COUNT = intPreferencesKey("focus_shield_last_block_count")
        val FOCUS_SHIELD_EMERGENCY_UNLOCKS_PER_SESSION = intPreferencesKey("focus_shield_emergency_unlocks_per_session")
        val FOCUS_SHIELD_EMERGENCY_UNLOCK_SECONDS      = intPreferencesKey("focus_shield_emergency_unlock_seconds")
        val FOCUS_SHIELD_SCHEDULE_ENABLED              = booleanPreferencesKey("focus_shield_schedule_enabled")
        val FOCUS_SHIELD_SCHEDULE_START_MINUTE         = intPreferencesKey("focus_shield_schedule_start_minute")
        val FOCUS_SHIELD_SCHEDULE_END_MINUTE           = intPreferencesKey("focus_shield_schedule_end_minute")
        val YOUTUBE_INSIGHTS_ENABLED = booleanPreferencesKey("youtube_insights_enabled")
        val YOUTUBE_SHORTS_BLOCK_SCOPE = stringPreferencesKey("youtube_shorts_block_scope")
        val YOUTUBE_CHANNEL_BLOCK_SCOPE = stringPreferencesKey("youtube_channel_block_scope")
        val YOUTUBE_ACCESSIBILITY_CONSENT_VERSION = intPreferencesKey("youtube_accessibility_consent_version")
        val SELECTED_STUDY_CIRCLE_ID = stringPreferencesKey("selected_study_circle_id")
        val YOUTUBE_ACCESSIBILITY_CONSENT_AT = longPreferencesKey("youtube_accessibility_consent_at")
        val YOUTUBE_STUDY_ONBOARDING_DONE = booleanPreferencesKey("youtube_study_onboarding_done_v1")
        val YOUTUBE_CHANNEL_NOTIFICATIONS = stringSetPreferencesKey("youtube_channel_notifications_v1")

        val LAUNCH_USAGE_QUESTIONNAIRE_COMPLETED = booleanPreferencesKey("launch_usage_questionnaire_completed")
        val AUTO_REPEAT_GOALS                    = booleanPreferencesKey("auto_repeat_goals_daily")
        val APP_USAGE_MODE = stringPreferencesKey("app_usage_mode")
        val AUTO_START_BREAK = booleanPreferencesKey("ekagra_auto_start_break")
        val TIMER_ALERT_STYLE = stringPreferencesKey("ekagra_timer_alert_style")
        val FOCUS_DURATION_MINUTES = intPreferencesKey("ekagra_focus_duration_minutes")
        val BREAK_DURATION_MINUTES = intPreferencesKey("ekagra_break_duration_minutes")
        val EKAGRA_TAGS            = stringPreferencesKey("ekagra_custom_tags_v1")
        val EKAGRA_TAG_COLORS     = stringPreferencesKey("ekagra_tag_colors_v1")

        val NOTIFICATION_BELL_LAST_SEEN_AT = stringPreferencesKey("notification_bell_last_seen_at")
        val NOTIFICATION_BELL_DISMISSED_IDS = stringSetPreferencesKey("notification_bell_dismissed_ids")
        val OVERLAY_PERMISSION_ASKED = booleanPreferencesKey("overlay_permission_asked")
        val VIDEO_GUIDE_TOOLTIP_DISMISSED = booleanPreferencesKey("video_guide_tooltip_dismissed")
        val PLANNER_ACTIVE_PLAN_ID = stringPreferencesKey("planner_active_plan_id")
    }

    // ── Flows ─────────────────────────────────────────────────────────────────

    val isLoggedIn: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.IS_LOGGED_IN] ?: false }

    val authToken: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> securePrefs.getString(SecureKeys.AUTH_TOKEN, null) ?: prefs[Keys.AUTH_TOKEN] }
        .flowOn(Dispatchers.IO)

    val refreshToken: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> securePrefs.getString(SecureKeys.REFRESH_TOKEN, null) ?: prefs[Keys.REFRESH_TOKEN] }
        .flowOn(Dispatchers.IO)

    val userId: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.USER_ID] }

    val userName: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.USER_NAME] }

    val userEmail: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.USER_EMAIL] }

    val userAvatar: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.USER_AVATAR] }

    val isAdmin: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.IS_ADMIN] ?: false }

    val isOnboardingDone: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.IS_ONBOARDING_DONE] ?: false }

    val isDarkTheme: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.IS_DARK_THEME] ?: false }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.NOTIFICATIONS_ENABLED] ?: true }

    val fcmToken: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FCM_TOKEN] }

    val dailyReminderTime: Flow<String> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.DAILY_REMINDER_TIME] ?: "19:00" }

    val focusTimerNotificationsEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_TIMER_NOTIFICATIONS_ENABLED] ?: true }

    val showEkagraDurationPrompt: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.SHOW_EKAGRA_DURATION_PROMPT] ?: true }

    val dailyStudyReminderEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.DAILY_STUDY_REMINDER_ENABLED] ?: false }

    val streakReminderEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.STREAK_REMINDER_ENABLED] ?: true }

    val courseUpdatesEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.COURSE_UPDATES_ENABLED] ?: true }

    val achievementsEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.ACHIEVEMENTS_ENABLED] ?: false }

    val communityRepliesEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.COMMUNITY_REPLIES_ENABLED] ?: true }

    val announcementsEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.ANNOUNCEMENTS_ENABLED] ?: true }

    val weeklySummaryEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.WEEKLY_SUMMARY_ENABLED] ?: false }

    val quietHoursStart: Flow<String> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.QUIET_HOURS_START] ?: "22:00" }

    val quietHoursEnd: Flow<String> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.QUIET_HOURS_END] ?: "06:00" }

    val deviceTokenLastSyncAt: Flow<Long> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.DEVICE_TOKEN_LAST_SYNC_AT] ?: 0L }

    val lastRegisteredFcmToken: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.LAST_REGISTERED_FCM_TOKEN] }

    val isTourDone: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.TOUR_DONE] ?: false }

    /** Whether Titli's tutorial prompt has been answered for a specific app section. */
    fun isTourDone(section: String): Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[tourDoneKey(section)] ?: false }

    fun titliIntroductionSeen(key: String = "titli_introduction_v1"): Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[booleanPreferencesKey(key)] ?: false }

    suspend fun setTitliIntroductionSeen(key: String = "titli_introduction_v1") {
        context.dataStore.edit { it[booleanPreferencesKey(key)] = true }
    }

    /** Feature guides are versioned independently of the retired butterfly tours. */
    fun featureTutorialInvitationSeen(feature: String, version: Int): Flow<Boolean> =
        context.dataStore.data.catch { emit(emptyPreferences()) }
            .map { it[booleanPreferencesKey("feature_tutorial_${feature}_v${version}_invitation")] ?: false }

    fun featureTutorialCompletedLessons(feature: String, version: Int): Flow<Set<String>> =
        context.dataStore.data.catch { emit(emptyPreferences()) }
            .map { it[stringSetPreferencesKey("feature_tutorial_${feature}_v${version}_lessons")] ?: emptySet() }

    suspend fun setFeatureTutorialInvitationSeen(feature: String, version: Int) {
        context.dataStore.edit { it[booleanPreferencesKey("feature_tutorial_${feature}_v${version}_invitation")] = true }
    }

    suspend fun completeFeatureTutorialLesson(feature: String, version: Int, lesson: String) {
        val key = stringSetPreferencesKey("feature_tutorial_${feature}_v${version}_lessons")
        context.dataStore.edit { it[key] = (it[key] ?: emptySet()) + lesson }
    }

    val isWelcomeSeen: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.WELCOME_SEEN] ?: false }

    val homeWelcomeSeen: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.HOME_WELCOME_SEEN] ?: false }

    val notifiedAchievements: Flow<Set<String>> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.NOTIFIED_ACHIEVEMENTS] ?: emptySet() }

    val selectedStudyCircleId: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.SELECTED_STUDY_CIRCLE_ID] }

    // ── Referral & Attribution Flows ──────────────────────────────────────────

    val referralUtmSource: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.REFERRAL_UTM_SOURCE] }

    val referralUtmMedium: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.REFERRAL_UTM_MEDIUM] }

    val referralUtmCampaign: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.REFERRAL_UTM_CAMPAIGN] }

    val referralRaw: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.REFERRAL_RAW] }

    val referralSynced: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.REFERRAL_SYNCED] ?: false }

    val referralSyncedUser: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.REFERRAL_SYNCED_USER] }

    suspend fun saveReferralInfo(source: String?, medium: String?, campaign: String?, raw: String?) {
        context.dataStore.edit { prefs ->
            if (source != null) prefs[Keys.REFERRAL_UTM_SOURCE] = source
            if (medium != null) prefs[Keys.REFERRAL_UTM_MEDIUM] = medium
            if (campaign != null) prefs[Keys.REFERRAL_UTM_CAMPAIGN] = campaign
            if (raw != null) prefs[Keys.REFERRAL_RAW] = raw
            prefs[Keys.REFERRAL_SYNCED] = false
        }
    }

    suspend fun setReferralSynced(synced: Boolean, userId: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REFERRAL_SYNCED] = synced
            if (synced) prefs[Keys.REFERRAL_SYNCED_USER] = userId ?: ""
        }
    }

    suspend fun getOrCreateDeviceInstallId(): String {
        // Read and create in one transaction: auth and install capture run concurrently.
        val prefs = context.dataStore.edit { current ->
            if (current[Keys.DEVICE_INSTALL_ID].isNullOrBlank()) {
                current[Keys.DEVICE_INSTALL_ID] = java.util.UUID.randomUUID().toString()
            }
        }
        return requireNotNull(prefs[Keys.DEVICE_INSTALL_ID])
    }

    // ── Focus Shield Flows ────────────────────────────────────────────────────

    val focusShieldEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_ENABLED] ?: false }

    val focusShieldStrictMode: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            prefs[Keys.FOCUS_SHIELD_STRICT_MODE]
                // Before activation and protection were separated, always_on meant
                // Beast. Preserve that choice until the student explicitly changes it.
                ?: (prefs[Keys.APP_USAGE_MODE] == "always_on")
        }

    val focusShieldAlwaysOnMode: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_ALWAYS_ON_MODE] ?: false }

    val focusShieldEmergencyUnlock: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_EMERGENCY_UNLOCK] ?: true }

    val focusShieldBlockedPackages: Flow<Set<String>> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val raw = prefs[Keys.FOCUS_SHIELD_BLOCKED_PACKAGES] ?: ""
            if (raw.isBlank()) emptySet() else raw.split(",").toSet()
        }

    val kavachContentRules: Flow<KavachContentRules> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map {
            KavachContentRules(
                reelsEnabled = it[Keys.KAVACH_REELS_ENABLED] == true,
                websitesEnabled = it[Keys.KAVACH_WEBSITES_ENABLED] == true && it[Keys.KAVACH_WEBSITES_CONSENT] == true,
                reelsConsent = it[Keys.KAVACH_REELS_CONSENT] == true,
                websitesConsent = it[Keys.KAVACH_WEBSITES_CONSENT] == true,
                domains = it[Keys.KAVACH_ALLOWED_DOMAINS].orEmpty(),
            )
        }.distinctUntilChanged()

    suspend fun setKavachContentRule(feature: KavachContentFeature, enabled: Boolean, acceptDisclosure: Boolean) {
        val (enabledKey, consentKey) = when (feature) {
            KavachContentFeature.INSTAGRAM_REELS -> Keys.KAVACH_REELS_ENABLED to Keys.KAVACH_REELS_CONSENT
            KavachContentFeature.WEBSITES -> Keys.KAVACH_WEBSITES_ENABLED to Keys.KAVACH_WEBSITES_CONSENT
        }
        context.dataStore.edit {
            if (enabled && acceptDisclosure) it[consentKey] = true
            it[enabledKey] = enabled && it[consentKey] == true
        }
    }

    suspend fun addKavachAllowedDomain(input: String) {
        val host = KavachWebsiteHost.parse(input) ?: return
        context.dataStore.edit { it[Keys.KAVACH_ALLOWED_DOMAINS] = it[Keys.KAVACH_ALLOWED_DOMAINS].orEmpty() + host }
    }

    suspend fun removeKavachAllowedDomain(host: String) {
        context.dataStore.edit { it[Keys.KAVACH_ALLOWED_DOMAINS] = it[Keys.KAVACH_ALLOWED_DOMAINS].orEmpty() - host }
    }

    val focusShieldScheduleEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_SCHEDULE_ENABLED] ?: false }

    val focusShieldScheduleStartMinute: Flow<Int> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_SCHEDULE_START_MINUTE] ?: 540 } // 09:00 AM

    val focusShieldScheduleEndMinute: Flow<Int> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_SCHEDULE_END_MINUTE] ?: 1320 } // 10:00 PM

    val focusShieldEmergencyUnlocksPerSession: Flow<Int> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_EMERGENCY_UNLOCKS_PER_SESSION] ?: 3 }

    val focusShieldEmergencyUnlockSeconds: Flow<Int> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_SHIELD_EMERGENCY_UNLOCK_SECONDS] ?: 60 }

    val youtubeInsightsEnabled: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.YOUTUBE_INSIGHTS_ENABLED] ?: false }

    val youtubeStudyOnboardingDone: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.YOUTUBE_STUDY_ONBOARDING_DONE] ?: false }

    val youtubeShortsBlockScope: Flow<String> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.YOUTUBE_SHORTS_BLOCK_SCOPE] ?: "off" }

    val youtubeChannelBlockScope: Flow<String> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.YOUTUBE_CHANNEL_BLOCK_SCOPE] ?: "off" }

    val youtubeAccessibilityConsentVersion: Flow<Int> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.YOUTUBE_ACCESSIBILITY_CONSENT_VERSION] ?: 0 }

    val launchUsageQuestionnaireCompleted: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.LAUNCH_USAGE_QUESTIONNAIRE_COMPLETED] ?: false }

    val appUsageMode: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.APP_USAGE_MODE] }

    val notificationBellLastSeenAt: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.NOTIFICATION_BELL_LAST_SEEN_AT] }

    val notificationBellDismissedIds: Flow<Set<String>> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.NOTIFICATION_BELL_DISMISSED_IDS] ?: emptySet() }

    val plannerAlertDedupeKeys: Flow<Set<String>> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PLANNER_ALERT_DEDUPE_KEYS] ?: emptySet() }

    val autoStartBreak: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.AUTO_START_BREAK] ?: true }

    val timerAlertStyle: Flow<TimerAlertStyle> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { TimerAlertStyle.fromStoredValue(it[Keys.TIMER_ALERT_STYLE]) }

    val focusDurationMinutes: Flow<Int> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.FOCUS_DURATION_MINUTES] ?: 25 }

    val breakDurationMinutes: Flow<Int> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.BREAK_DURATION_MINUTES] ?: 5 }

    val ekagraTags: Flow<List<String>> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val raw = prefs[Keys.EKAGRA_TAGS]
            if (raw.isNullOrBlank()) {
                com.safarparmar.app.ui.ekagra.DEFAULT_EKAGRA_TAGS
            } else {
                val list = raw.split("|||").map { it.trim() }.filter { it.isNotEmpty() }
                if (list.isEmpty()) com.safarparmar.app.ui.ekagra.DEFAULT_EKAGRA_TAGS else list
            }
        }

    val ekagraTagColors: Flow<Map<String, String>> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val raw = prefs[Keys.EKAGRA_TAG_COLORS]
            if (raw.isNullOrBlank()) {
                com.safarparmar.app.ui.ekagra.DEFAULT_TAG_COLORS
            } else {
                try {
                    val json = org.json.JSONObject(raw)
                    val map = mutableMapOf<String, String>()
                    val keys = json.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        map[k] = json.getString(k)
                    }
                    com.safarparmar.app.ui.ekagra.DEFAULT_TAG_COLORS + map
                } catch (e: Exception) {
                    com.safarparmar.app.ui.ekagra.DEFAULT_TAG_COLORS
                }
            }
        }

    val isPremium: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.IS_PREMIUM] ?: false }

    val autoRepeatGoals: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.AUTO_REPEAT_GOALS] ?: false }

    suspend fun setAutoRepeatGoals(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_REPEAT_GOALS] = enabled }
    }

    val premiumPlanType: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PREMIUM_PLAN_TYPE] }

    val premiumExpiresAt: Flow<String?> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PREMIUM_EXPIRES_AT] }

    val premiumFeatureMehfilDm: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PREMIUM_FEATURE_MEHFIL_DM] ?: false }

    val premiumFeatureStudyPlannerInsights: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PREMIUM_FEATURE_STUDY_PLANNER_INSIGHTS] ?: false }

    val premiumFeatureNishthaAnalytics: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PREMIUM_FEATURE_NISHTHA_ANALYTICS] ?: false }

    val premiumFeatureFocusAnalytics: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PREMIUM_FEATURE_FOCUS_ANALYTICS] ?: false }

    val premiumFeatureLiveSessions: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.PREMIUM_FEATURE_LIVE_SESSIONS] ?: false }

    val overlayPermissionAsked: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.OVERLAY_PERMISSION_ASKED] ?: false }

    val videoGuideTooltipDismissed: Flow<Boolean> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.VIDEO_GUIDE_TOOLTIP_DISMISSED] ?: false }

    // ── Setters ───────────────────────────────────────────────────────────────

    suspend fun setLoggedIn(value: Boolean) = context.dataStore.edit { it[Keys.IS_LOGGED_IN] = value }
    suspend fun setAuthToken(token: String) {
        withContext(Dispatchers.IO) {
            securePrefs.edit().putString(SecureKeys.AUTH_TOKEN, token).apply()
        }
        context.dataStore.edit { it.remove(Keys.AUTH_TOKEN) }
    }

    suspend fun setRefreshToken(token: String) {
        withContext(Dispatchers.IO) {
            securePrefs.edit().putString(SecureKeys.REFRESH_TOKEN, token).apply()
        }
        context.dataStore.edit { it.remove(Keys.REFRESH_TOKEN) }
    }
    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[Keys.IS_ONBOARDING_DONE] = done }
    suspend fun setDarkTheme(enabled: Boolean) = context.dataStore.edit { it[Keys.IS_DARK_THEME] = enabled }
    suspend fun setNotificationsEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    suspend fun setFcmToken(token: String) = context.dataStore.edit { it[Keys.FCM_TOKEN] = token }
    suspend fun setDailyReminderTime(time: String) = context.dataStore.edit { it[Keys.DAILY_REMINDER_TIME] = time }
    suspend fun setFocusTimerNotificationsEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.FOCUS_TIMER_NOTIFICATIONS_ENABLED] = enabled }
    suspend fun setShowEkagraDurationPrompt(show: Boolean) = context.dataStore.edit { it[Keys.SHOW_EKAGRA_DURATION_PROMPT] = show }
    suspend fun setDailyStudyReminderEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.DAILY_STUDY_REMINDER_ENABLED] = enabled }
    suspend fun setStreakReminderEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.STREAK_REMINDER_ENABLED] = enabled }
    suspend fun setCourseUpdatesEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.COURSE_UPDATES_ENABLED] = enabled }
    suspend fun setAchievementsEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.ACHIEVEMENTS_ENABLED] = enabled }
    suspend fun setCommunityRepliesEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.COMMUNITY_REPLIES_ENABLED] = enabled }
    suspend fun setAnnouncementsEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.ANNOUNCEMENTS_ENABLED] = enabled }
    suspend fun setWeeklySummaryEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.WEEKLY_SUMMARY_ENABLED] = enabled }
    suspend fun setQuietHours(start: String, end: String) = context.dataStore.edit {
        it[Keys.QUIET_HOURS_START] = start
        it[Keys.QUIET_HOURS_END] = end
    }
    suspend fun setDeviceTokenLastSyncAt(time: Long) = context.dataStore.edit {
        it[Keys.DEVICE_TOKEN_LAST_SYNC_AT] = time
    }
    suspend fun setLastRegisteredFcmToken(token: String) = context.dataStore.edit {
        it[Keys.LAST_REGISTERED_FCM_TOKEN] = token
    }
    suspend fun setLastSync(time: Long) = context.dataStore.edit { it[Keys.LAST_SYNC] = time }
    suspend fun setTourDone(done: Boolean) = context.dataStore.edit { it[Keys.TOUR_DONE] = done }
    suspend fun setNotificationBellLastSeenAt(iso: String) = context.dataStore.edit { it[Keys.NOTIFICATION_BELL_LAST_SEEN_AT] = iso }

    suspend fun addNotificationBellDismissedId(id: String) = context.dataStore.edit { prefs ->
        val next = (prefs[Keys.NOTIFICATION_BELL_DISMISSED_IDS] ?: emptySet()) + id
        prefs[Keys.NOTIFICATION_BELL_DISMISSED_IDS] = next
    }
    suspend fun setTourDone(section: String, done: Boolean) = context.dataStore.edit {
        it[tourDoneKey(section)] = done
    }

    fun studyPlannerOnboardingCompletedSteps(planId: String): Flow<Set<String>> =
        context.dataStore.data
            .catch { emit(emptyPreferences()) }
            .map { it[studyPlannerOnboardingCompletedStepsKey(planId)] ?: emptySet() }

    /**
     * Per-plan planning mode: "flex" (allow over-goal days when building the
     * schedule) or "strict" (keep exactly to the daily goal). Stored on-device
     * so it persists without a server round-trip. Defaults to "flex".
     */
    fun plannerPlanningMode(planId: String): Flow<String> =
        context.dataStore.data
            .catch { emit(emptyPreferences()) }
            .map { it[plannerPlanningModeKey(planId)] ?: "flex" }

    suspend fun setPlannerPlanningMode(planId: String, mode: String) =
        context.dataStore.edit { it[plannerPlanningModeKey(planId)] = mode }

    /**
     * "How do you like to study" preference: "interleaved" (mix subjects daily) or
     * "sequential" (finish topics in order). Stored on-device, same pattern as
     * [plannerPlanningMode] — purely a UI default for the Build Planner strategy
     * picker, not a new server-side field. Defaults to "interleaved".
     *
     * [planId] is null for the choice made during plan *creation* (no plan exists yet,
     * so it's recorded under a shared "default" bucket) and set once a plan exists, so
     * the Build Planner sheet for that specific plan can remember its own choice
     * afterwards.
     */
    fun plannerPreferredStrategy(planId: String? = null): Flow<String> =
        context.dataStore.data
            .catch { emit(emptyPreferences()) }
            .map { it[plannerPreferredStrategyKey(planId)] ?: "interleaved" }

    suspend fun setPlannerPreferredStrategy(planId: String?, strategy: String) =
        context.dataStore.edit { it[plannerPreferredStrategyKey(planId)] = strategy }

    /** Last plan the user opened in Exam Planner (red-dot "active" anchor). */
    fun plannerActivePlanId(): Flow<String?> =
        context.dataStore.data
            .catch { emit(emptyPreferences()) }
            .map { it[Keys.PLANNER_ACTIVE_PLAN_ID] }

    suspend fun setPlannerActivePlanId(planId: String) =
        context.dataStore.edit { it[Keys.PLANNER_ACTIVE_PLAN_ID] = planId }

    suspend fun clearPlannerActivePlanId() =
        context.dataStore.edit { it.remove(Keys.PLANNER_ACTIVE_PLAN_ID) }

    suspend fun setStudyPlannerOnboardingStepDone(planId: String, step: String, done: Boolean) =
        context.dataStore.edit { prefs ->
            val key = studyPlannerOnboardingCompletedStepsKey(planId)
            val current = prefs[key].orEmpty()
            prefs[key] = if (done) current + step else current - step
        }

    suspend fun setWelcomeSeen(seen: Boolean) = context.dataStore.edit { it[Keys.WELCOME_SEEN] = seen }

    suspend fun setHomeWelcomeSeen(seen: Boolean) =
        context.dataStore.edit { it[Keys.HOME_WELCOME_SEEN] = seen }

    suspend fun setPremiumStatus(
        isPremium: Boolean,
        planType: String?,
        expiresAt: String?,
        mehfilDm: Boolean = false,
        studyPlannerInsights: Boolean = false,
        nishthaAnalytics: Boolean = false,
        focusAnalytics: Boolean = false,
        liveSessions: Boolean = false,
    ) = context.dataStore.edit { prefs ->
        prefs[Keys.IS_PREMIUM] = isPremium
        if (planType.isNullOrBlank()) prefs.remove(Keys.PREMIUM_PLAN_TYPE) else prefs[Keys.PREMIUM_PLAN_TYPE] = planType
        if (expiresAt.isNullOrBlank()) prefs.remove(Keys.PREMIUM_EXPIRES_AT) else prefs[Keys.PREMIUM_EXPIRES_AT] = expiresAt
        prefs[Keys.PREMIUM_FEATURE_MEHFIL_DM] = mehfilDm
        prefs[Keys.PREMIUM_FEATURE_STUDY_PLANNER_INSIGHTS] = studyPlannerInsights
        prefs[Keys.PREMIUM_FEATURE_NISHTHA_ANALYTICS] = nishthaAnalytics
        prefs[Keys.PREMIUM_FEATURE_FOCUS_ANALYTICS] = focusAnalytics
        prefs[Keys.PREMIUM_FEATURE_LIVE_SESSIONS] = liveSessions
    }

    suspend fun addNotifiedAchievement(achievementId: String) = context.dataStore.edit { prefs ->
        val current = prefs[Keys.NOTIFIED_ACHIEVEMENTS] ?: emptySet()
        prefs[Keys.NOTIFIED_ACHIEVEMENTS] = current + achievementId
    }

    suspend fun hasPlannerAlertDedupeKey(key: String): Boolean {
        val keys = plannerAlertDedupeKeys.first()
        return key in keys
    }

    suspend fun addPlannerAlertDedupeKey(key: String, maxKeys: Int = 500) = context.dataStore.edit { prefs ->
        val current = (prefs[Keys.PLANNER_ALERT_DEDUPE_KEYS] ?: emptySet()).toMutableSet()
        current += key
        if (current.size > maxKeys) {
            val trimmed = current.toList().takeLast(maxKeys).toSet()
            prefs[Keys.PLANNER_ALERT_DEDUPE_KEYS] = trimmed
        } else {
            prefs[Keys.PLANNER_ALERT_DEDUPE_KEYS] = current
        }
    }

    // ── Focus Shield Setters ─────────────────────────────────────────────────

    suspend fun setFocusShieldEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_ENABLED] = enabled }
    suspend fun setFocusShieldStrictMode(enabled: Boolean) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_STRICT_MODE] = enabled }
    suspend fun setFocusShieldAlwaysOnMode(enabled: Boolean) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_ALWAYS_ON_MODE] = enabled }
    suspend fun setFocusShieldEmergencyUnlock(allow: Boolean) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_EMERGENCY_UNLOCK] = allow }
    suspend fun setFocusShieldBlockedPackages(packages: Set<String>) = context.dataStore.edit {
        it[Keys.FOCUS_SHIELD_BLOCKED_PACKAGES] = packages.joinToString(",")
    }
    suspend fun setFocusShieldLastBlockCount(count: Int) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_LAST_BLOCK_COUNT] = count }
    suspend fun setFocusShieldEmergencyUnlocksPerSession(count: Int) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_EMERGENCY_UNLOCKS_PER_SESSION] = count.coerceAtLeast(0) }
    suspend fun setFocusShieldScheduleEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_SCHEDULE_ENABLED] = enabled }
    suspend fun setFocusShieldScheduleRange(startMinute: Int, endMinute: Int) = context.dataStore.edit {
        it[Keys.FOCUS_SHIELD_SCHEDULE_START_MINUTE] = startMinute.coerceIn(0, 1439)
        it[Keys.FOCUS_SHIELD_SCHEDULE_END_MINUTE] = endMinute.coerceIn(0, 1439)
    }
    suspend fun setFocusShieldEmergencyUnlockSeconds(seconds: Int) = context.dataStore.edit { it[Keys.FOCUS_SHIELD_EMERGENCY_UNLOCK_SECONDS] = seconds.coerceAtLeast(10) }
    suspend fun setYoutubeInsightsEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.YOUTUBE_INSIGHTS_ENABLED] = enabled }
    suspend fun setYoutubeStudyOnboardingDone(done: Boolean) = context.dataStore.edit {
        it[Keys.YOUTUBE_STUDY_ONBOARDING_DONE] = done
    }

    /** Returns true once per normalized channel key, even across process restarts. */
    suspend fun hasYoutubeChannelNotificationShown(channelKey: String): Boolean =
        channelKey in (context.dataStore.data.first()[Keys.YOUTUBE_CHANNEL_NOTIFICATIONS] ?: emptySet())

    /** Records a notification only after NotificationManager accepted the post. */
    suspend fun markYoutubeChannelNotificationShown(channelKey: String): Boolean {
        var first = false
        context.dataStore.edit { prefs ->
            val shown = prefs[Keys.YOUTUBE_CHANNEL_NOTIFICATIONS] ?: emptySet()
            first = channelKey !in shown
            if (first) prefs[Keys.YOUTUBE_CHANNEL_NOTIFICATIONS] = shown + channelKey
        }
        return first
    }
    suspend fun setYoutubeShortsBlockScope(scope: String) = context.dataStore.edit { it[Keys.YOUTUBE_SHORTS_BLOCK_SCOPE] = scope }
    suspend fun setYoutubeChannelBlockScope(scope: String) = context.dataStore.edit { it[Keys.YOUTUBE_CHANNEL_BLOCK_SCOPE] = scope }
    suspend fun recordYoutubeAccessibilityConsent(version: Int, atMs: Long = System.currentTimeMillis()) = context.dataStore.edit {
        it[Keys.YOUTUBE_ACCESSIBILITY_CONSENT_VERSION] = version
        it[Keys.YOUTUBE_ACCESSIBILITY_CONSENT_AT] = atMs
    }

    suspend fun setLaunchUsageQuestionnaireCompleted(completed: Boolean) = context.dataStore.edit {
        it[Keys.LAUNCH_USAGE_QUESTIONNAIRE_COMPLETED] = completed
    }

    suspend fun setAppUsageMode(mode: String?) = context.dataStore.edit { prefs ->
        if (mode != null) prefs[Keys.APP_USAGE_MODE] = mode else prefs.remove(Keys.APP_USAGE_MODE)
    }

    suspend fun setOverlayPermissionAsked(asked: Boolean) = context.dataStore.edit { it[Keys.OVERLAY_PERMISSION_ASKED] = asked }

    suspend fun setVideoGuideTooltipDismissed(dismissed: Boolean) = context.dataStore.edit {
        it[Keys.VIDEO_GUIDE_TOOLTIP_DISMISSED] = dismissed
    }

    suspend fun setAutoStartBreak(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_START_BREAK] = enabled }

    suspend fun setTimerAlertStyle(style: TimerAlertStyle) = context.dataStore.edit {
        it[Keys.TIMER_ALERT_STYLE] = style.storedValue
    }

    suspend fun setFocusDurationMinutes(minutes: Int) = context.dataStore.edit {
        it[Keys.FOCUS_DURATION_MINUTES] = minutes.coerceAtLeast(1)
    }

    suspend fun setBreakDurationMinutes(minutes: Int) = context.dataStore.edit {
        it[Keys.BREAK_DURATION_MINUTES] = minutes.coerceAtLeast(1)
    }

    suspend fun setEkagraTags(tags: List<String>) = context.dataStore.edit { prefs ->
        prefs[Keys.EKAGRA_TAGS] = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|||")
    }

    suspend fun setEkagraTagColor(tag: String, colorHex: String) {
        val cleanTag = tag.trim()
        val cleanColor = colorHex.trim()
        if (cleanTag.isEmpty() || cleanColor.isEmpty()) return
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.EKAGRA_TAG_COLORS]
            val json = if (!raw.isNullOrBlank()) {
                try { org.json.JSONObject(raw) } catch (e: Exception) { org.json.JSONObject() }
            } else {
                org.json.JSONObject()
            }
            json.put(cleanTag, cleanColor)
            prefs[Keys.EKAGRA_TAG_COLORS] = json.toString()
        }
    }

    suspend fun removeEkagraTagColor(tag: String) {
        val cleanTag = tag.trim()
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.EKAGRA_TAG_COLORS] ?: return@edit
            try {
                val json = org.json.JSONObject(raw)
                val keys = json.keys()
                var matchKey: String? = null
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k.equals(cleanTag, ignoreCase = true)) {
                        matchKey = k
                        break
                    }
                }
                if (matchKey != null) {
                    json.remove(matchKey)
                    prefs[Keys.EKAGRA_TAG_COLORS] = json.toString()
                }
            } catch (e: Exception) { }
        }
    }

    suspend fun addEkagraTag(tag: String, colorHex: String? = null) {
        val clean = tag.trim()
        if (clean.isEmpty()) return
        if (!colorHex.isNullOrBlank()) {
            setEkagraTagColor(clean, colorHex)
        }
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.EKAGRA_TAGS]
            val current = if (raw.isNullOrBlank()) {
                com.safarparmar.app.ui.ekagra.DEFAULT_EKAGRA_TAGS
            } else {
                raw.split("|||").map { it.trim() }.filter { it.isNotEmpty() }
            }
            if (!current.any { it.equals(clean, ignoreCase = true) }) {
                prefs[Keys.EKAGRA_TAGS] = (current + clean).joinToString("|||")
            }
        }
    }

    suspend fun removeEkagraTag(tag: String) {
        val clean = tag.trim()
        removeEkagraTagColor(clean)
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.EKAGRA_TAGS]
            val current = if (raw.isNullOrBlank()) {
                com.safarparmar.app.ui.ekagra.DEFAULT_EKAGRA_TAGS
            } else {
                raw.split("|||").map { it.trim() }.filter { it.isNotEmpty() }
            }
            prefs[Keys.EKAGRA_TAGS] = current.filterNot { it.equals(clean, ignoreCase = true) }.joinToString("|||")
        }
    }

    suspend fun updateEkagraTag(oldTag: String, newTag: String) {
        val cleanOld = oldTag.trim()
        val cleanNew = newTag.trim()
        if (cleanNew.isEmpty()) return
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.EKAGRA_TAGS]
            val current = if (raw.isNullOrBlank()) {
                com.safarparmar.app.ui.ekagra.DEFAULT_EKAGRA_TAGS
            } else {
                raw.split("|||").map { it.trim() }.filter { it.isNotEmpty() }
            }
            prefs[Keys.EKAGRA_TAGS] = current.map { if (it.equals(cleanOld, ignoreCase = true)) cleanNew else it }
                .distinct()
                .joinToString("|||")
        }
    }

    suspend fun setUserId(id: String?) {
        id?.let { context.dataStore.edit { prefs -> prefs[Keys.USER_ID] = it } }
    }

    suspend fun setUserName(name: String) = context.dataStore.edit { it[Keys.USER_NAME] = name }

    suspend fun setUserEmail(email: String?) {
        context.dataStore.edit { prefs ->
            if (email != null) prefs[Keys.USER_EMAIL] = email else prefs.remove(Keys.USER_EMAIL)
        }
    }

    suspend fun setUserAvatar(avatar: String?) {
        context.dataStore.edit { prefs ->
            if (avatar != null) prefs[Keys.USER_AVATAR] = avatar else prefs.remove(Keys.USER_AVATAR)
        }
    }

    suspend fun setIsAdmin(isAdmin: Boolean) = context.dataStore.edit { it[Keys.IS_ADMIN] = isAdmin }

    suspend fun setSelectedStudyCircleId(id: String?) {
        context.dataStore.edit { prefs ->
            if (id != null) prefs[Keys.SELECTED_STUDY_CIRCLE_ID] = id
            else prefs.remove(Keys.SELECTED_STUDY_CIRCLE_ID)
        }
    }

    suspend fun clearSession() {
        withContext(Dispatchers.IO) {
            securePrefs.edit()
                .remove(SecureKeys.AUTH_TOKEN)
                .remove(SecureKeys.REFRESH_TOKEN)
                .apply()
        }
        context.dataStore.edit {
            it.remove(Keys.IS_LOGGED_IN)
            it.remove(Keys.AUTH_TOKEN)
            it.remove(Keys.REFRESH_TOKEN)
            it.remove(Keys.USER_ID)
            it.remove(Keys.USER_EMAIL)
            it.remove(Keys.IS_ADMIN)
            it.remove(Keys.IS_PREMIUM)
            it.remove(Keys.PREMIUM_PLAN_TYPE)
            it.remove(Keys.PREMIUM_EXPIRES_AT)
            it.remove(Keys.PREMIUM_FEATURE_MEHFIL_DM)
            it.remove(Keys.PREMIUM_FEATURE_STUDY_PLANNER_INSIGHTS)
            it.remove(Keys.PREMIUM_FEATURE_NISHTHA_ANALYTICS)
            it.remove(Keys.PREMIUM_FEATURE_FOCUS_ANALYTICS)
            it.remove(Keys.PREMIUM_FEATURE_LIVE_SESSIONS)
        }
        com.safarparmar.app.widget.SafarWidgetStore.clear(context)
        com.safarparmar.app.widget.SafarTodayWidget.render(context, null)
        com.safarparmar.app.widget.SafarBentoWidget.render(context, null)
    }

    private suspend fun migratePlainAuthTokensToEncryptedStorage() {
        val prefs = context.dataStore.data.catch { emit(emptyPreferences()) }.first()
        val plainAuthToken = prefs[Keys.AUTH_TOKEN]
        val plainRefreshToken = prefs[Keys.REFRESH_TOKEN]
        if (!plainAuthToken.isNullOrBlank() && securePrefs.getString(SecureKeys.AUTH_TOKEN, null).isNullOrBlank()) {
            securePrefs.edit().putString(SecureKeys.AUTH_TOKEN, plainAuthToken).apply()
        }
        if (!plainRefreshToken.isNullOrBlank() && securePrefs.getString(SecureKeys.REFRESH_TOKEN, null).isNullOrBlank()) {
            securePrefs.edit().putString(SecureKeys.REFRESH_TOKEN, plainRefreshToken).apply()
        }
        if (!plainAuthToken.isNullOrBlank() || !plainRefreshToken.isNullOrBlank()) {
            context.dataStore.edit {
                it.remove(Keys.AUTH_TOKEN)
                it.remove(Keys.REFRESH_TOKEN)
            }
        }
    }
}
