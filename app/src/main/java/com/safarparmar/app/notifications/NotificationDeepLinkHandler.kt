package com.safarparmar.app.notifications

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.safarparmar.app.BuildConfig
import com.safarparmar.app.MainActivity
import com.safarparmar.app.ui.navigation.Routes
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object NotificationDeepLinkHandler {
    const val EXTRA_ROUTE = "notification_route"
    const val EXTRA_DEEP_LINK = "notification_deep_link"

    fun activityIntent(
        context: Context,
        deepLink: String?,
    ): Intent {
        val uri = deepLink?.trim()?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (isExternalWebLink(uri)) {
            return Intent(Intent.ACTION_VIEW, uri)
        }

        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEEP_LINK, deepLink)
            putExtra(EXTRA_ROUTE, routeFor(deepLink))
            data = uri
        }
    }

    fun isExternalWebLink(uri: Uri?): Boolean =
        uri?.scheme.equals("https", ignoreCase = true) && !uri?.host.isNullOrBlank() && !isToppersBatchLink(uri) && !isGk5BatchLink(uri)

    fun isExternalWebLink(urlStr: String?): Boolean {
        val trimmed = urlStr?.trim().orEmpty()
        return isExternalWebLink(runCatching { Uri.parse(trimmed) }.getOrNull())
    }

    fun routeFor(deepLink: String?): String {
        val trimmed = deepLink?.trim().orEmpty()
        if (isGk5BatchLink(runCatching { Uri.parse(trimmed) }.getOrNull())) return Routes.GK5_BATCH
        if (isToppersBatchLink(runCatching { Uri.parse(trimmed) }.getOrNull())) return Routes.TOPPERS_BATCH
        if (!trimmed.startsWith("safar://")) return Routes.HOME

        // Query params (e.g. planId/tab) are used by some hosts and stripped by the
        // path-only split below, so parse them up front.
        val queryUri = runCatching { Uri.parse(trimmed) }.getOrNull()

        val parts = trimmed
            .substringBefore('?')
            .removePrefix("safar://")
            .trimStart('/')
            .split('/')
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return Routes.HOME

        val host = parts[0]
        val segments = parts.drop(1)
        val firstSegment = segments.firstOrNull().orEmpty()

        return when (host) {
            "ekagra" -> when (firstSegment) {
                "app_picker" -> Routes.APP_PICKER
                else -> Routes.EKAGRA
            }
            "gk_5", "gk-5" -> Routes.GK5_BATCH
            "toppers_batch" -> Routes.TOPPERS_BATCH
            "titli" -> if (firstSegment == "queries") Routes.TITLI_QUERIES else Routes.HOME
            "revision_buddy" -> Routes.REVISION_BUDDY + "?topic=" + Uri.encode(firstSegment) +
                "&edit=" + (queryUri?.getQueryParameter("edit") == "true")
            "habits" -> Routes.HABIT_TRACKER
            "home" -> Routes.HOME
            "dashboard" -> Routes.DASHBOARD
            "nishtha" -> when (firstSegment) {
                "checkin"   -> Routes.nishthaTab(0)
                "journal"   -> Routes.nishthaTab(1)
                "goals"     -> Routes.nishthaTab(2)
                "streaks"   -> Routes.nishthaTab(3)
                "analytics" -> Routes.nishthaTab(4)
                else        -> Routes.nishthaRoot()
            }
            "streaks" -> Routes.nishthaTab(3)
            "goals"   -> Routes.nishthaTab(2)
            "mehfil" -> when (firstSegment) {
                "dm_chat" -> Routes.DM_CHAT
                else -> Routes.MEHFIL
            }
            "profile" -> Routes.PROFILE
            "settings" -> Routes.SETTINGS
            "achievements" -> Routes.ACHIEVEMENTS
            "dhyan" -> Routes.DHYAN
            "dhyan_courses", "courses" -> Routes.COURSES
            "focus_shield" -> Routes.FOCUS_SHIELD
            "kavach" -> when (firstSegment) {
                "about" -> Routes.KAVACH_ABOUT
                "app_categories" -> Routes.KAVACH_APP_CATEGORIES
                "schedules" -> if (BuildConfig.KAVACH_STUDY_SCHEDULES_ENABLED) {
                    Routes.KAVACH_STUDY_SCHEDULES
                } else Routes.FOCUS_SHIELD
                else -> Routes.FOCUS_SHIELD
            }
            "youtube_study_mode", "youtube_study_v2", "youtube_focus" -> Routes.YOUTUBE_STUDY_MODE_V2
            "course" -> Routes.COURSES
            "studyplanner", "study_planner" -> {
                val planId = queryUri?.getQueryParameter("planId").orEmpty()
                val tab = queryUri?.getQueryParameter("tab").orEmpty()
                when {
                    firstSegment == "create" -> Routes.CREATE_PLAN
                    tab.equals("revision", ignoreCase = true) && planId.isNotBlank() -> Routes.studyPlannerRevision(planId)
                    else -> Routes.STUDY_PLANNER
                }
            }
            "admin" -> when (firstSegment) {
                "notifications" -> Routes.ADMIN_NOTIFICATIONS
                else -> Routes.HOME
            }
            "premium" -> Routes.PREMIUM
            "leaderboard" -> Routes.LEADERBOARD
            "live" -> when (firstSegment) {
                "session" -> segments.getOrNull(1)?.let { sessionId ->
                    "live/session/${decodePathSegment(sessionId)}"
                } ?: Routes.LIVE_SESSIONS_ROOT
                "sessions" -> {
                    val view = queryUri?.getQueryParameter("view")?.let { decodePathSegment(it) }
                    val courseId = queryUri?.getQueryParameter("courseId")?.let { decodePathSegment(it) }
                    if (!view.isNullOrBlank() || !courseId.isNullOrBlank()) {
                        "live/sessions?courseId=${courseId.orEmpty()}&view=${view.orEmpty()}"
                    } else {
                        Routes.LIVE_SESSIONS_ROOT
                    }
                }
                else -> Routes.LIVE_SESSIONS_ROOT
            }
            "study_circles" -> when {
                firstSegment.isNotBlank() -> Routes.studyCircleDetail(decodePathSegment(firstSegment))
                else -> Routes.STUDY_CIRCLES
            }
            else -> Routes.HOME
        }
    }

    private fun isGk5BatchLink(uri: Uri?): Boolean =
        uri?.scheme.equals("https", ignoreCase = true) &&
            uri?.host.equals("safar.parmarssc.in", ignoreCase = true) &&
            uri?.path?.trimEnd('/') == "/study/gk-5"

    private fun isToppersBatchLink(uri: Uri?): Boolean =
        uri?.scheme.equals("https", ignoreCase = true) &&
            uri?.host.equals("safar.parmarssc.in", ignoreCase = true) &&
            uri?.path?.trimEnd('/') == "/study/toppers-batch"

    private fun decodePathSegment(value: String): String =
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
}
