package com.safarparmar.app.ui.navigation

object Routes {
    const val TITLI_QUERIES = "titli/queries"
    const val SPLASH  = "splash"
    const val AUTH    = "auth"
    const val STUDY_HUB = "study_hub"
    const val WELLBEING_HUB = "wellbeing_hub"
    const val COMMUNITY_HUB = "community_hub"
    const val PROGRESS_HUB = "progress_hub"
    const val PATH_CHOICE = "path_choice"
    const val HOME      = "home"
    const val DASHBOARD = "dashboard"
    const val PROFILE   = "profile"
    const val SETTINGS  = "settings"
    const val ACHIEVEMENTS = "achievements"
    const val NISHTHA           = "nishtha"
    const val ANALYTICS = "analytics"
    const val ANALYTICS_ROUTE = "analytics?section={section}"
    // Nishtha tabs share one destination. Legacy tab-4 links normalize to Analytics.
    const val NISHTHA_ROUTE     = "nishtha?tab={tab}&section={section}"
    const val EKAGRA = "ekagra"
    // Single Ekagra destination — goal-linked, topic-linked, and plain launches all
    // resolve here (one ViewModel / TimerService binding).
    const val EKAGRA_ROUTE = "ekagra?goalId={goalId}&goalTitle={goalTitle}&view={view}&topicId={topicId}&topicTitle={topicTitle}&planId={planId}&reviewDate={reviewDate}"
    const val STUDY_PLANNER = "study_planner"
    const val GK5_BATCH = "study_planner/gk_5"
    const val TOPPERS_BATCH = "study_planner/toppers_batch"
    const val STUDY_PLANNER_ROUTE = "study_planner?planId={planId}&showDailyTodoSetup={showDailyTodoSetup}&openTab={openTab}"
    const val CREATE_PLAN = "study_planner/create"
    const val REVISION_PLANNER = "revision_planner"
    const val REVISION_PLANNER_ROUTE = "revision_planner?planId={planId}"
    const val CREATE_REVISION_PLAN = "revision_planner/create"
    fun revisionPlan(planId: String): String = "$REVISION_PLANNER?planId=${encodeParam(planId)}"
    const val MEHFIL = "mehfil"
    const val LEADERBOARD = "leaderboard"
    const val STUDY_CIRCLES = "study_circles"
    const val STUDY_CIRCLE_DETAIL = "study_circles/{circleId}"
    const val DM_CHAT = "mehfil/dm_chat"
    /** Full route pattern for DM_CHAT that accepts optional deep-link args. */
    const val DM_CHAT_ROUTE = "mehfil/dm_chat?targetUserId={targetUserId}&targetUserName={targetUserName}&contextPreview={contextPreview}&autoRequest={autoRequest}"
    const val DHYAN  = "dhyan"
    const val CALM_CENTRE = "calm_centre"
    const val CALM_CENTRE_ROUTE = "calm_centre?practice={practice}"
    /** Child route used from the check-in: not top-level, so Back returns to the check-in. */
    const val CALM_PRACTICE = "calm_practice"
    const val CALM_PRACTICE_ROUTE = "calm_practice?practice={practice}&technique={technique}&source={source}&start={start}"
    const val COURSES = "dhyan_courses"
    const val APP_PICKER = "ekagra/app_picker"
    const val KAVACH_ABOUT = "kavach/about"
    /** App-category editor behind Kavach analytics and Kavach setup. */
    const val KAVACH_APP_CATEGORIES = "kavach/app_categories"
    const val LAUNCH_USAGE_QUESTIONNAIRE = "launch_usage_questionnaire"
    const val KAVACH_STUDY_SCHEDULES = "kavach_study_schedules"
    const val REVISION_BUDDY = "revision_buddy"
    const val REVISION_BUDDY_ROUTE = "revision_buddy?topic={topic}&edit={edit}"
    const val FOCUS_SHIELD = "focus_shield"
    const val FOCUS_SHIELD_ROUTE = "focus_shield?tab={tab}&fromOnboarding={fromOnboarding}"
    const val FOCUS_SHIELD_ONBOARDING = "focus_shield?tab=0&fromOnboarding=true"
    const val YOUTUBE_STUDY_MODE_V2 = "youtube_study_mode_v2"
    const val LIVE_SESSIONS_ROOT = "live/sessions"
    const val LIVE_SESSIONS = "live/sessions?courseId={courseId}&view={view}"
    const val LIVE_SESSION = "live/session/{sessionId}"
    const val ADMIN_NOTIFICATIONS = "admin/notifications"
    const val PREMIUM = "premium"
    const val HABIT_TRACKER = "habit_tracker"
    const val TIMETABLE = "habit_timetable"
    const val HABIT_INSIGHTS = "habit_insights"
    const val SUPPORT = "support"

    // Syllabus route — single unified accordion-tree screen (subjects/chapters/topics expand in place)
    const val ROUTE_SYLLABUS_SUBJECTS = "syllabus/subjects/{planId}"

    fun focusShieldTab(tab: Int = 0): String = "focus_shield?tab=$tab"

    fun dhyanTab(tab: String = "DHYAN"): String = "$DHYAN?tab=$tab"

    fun calmCentreWithPractice(practice: String? = null): String =
        if (practice != null) "$CALM_CENTRE?practice=${encodeParam(practice)}" else CALM_CENTRE

    /** [start] = "catalogue" shows the catalogue with the suggestion featured; "ready" opens the session paused. */
    fun calmPractice(practice: String, technique: String? = null, source: String = "checkin", start: String = "catalogue"): String =
        "$CALM_PRACTICE?practice=${encodeParam(practice)}" +
            (technique?.let { "&technique=${encodeParam(it)}" } ?: "") +
            "&source=${encodeParam(source)}&start=${encodeParam(start)}"

    fun nishthaTab(tab: Int, section: String = "overview"): String =
        "nishtha?tab=$tab&section=${encodeParam(section)}"

    /** Canonical entry route for drawer / HomeScreen launches. */
    fun nishthaRoot(): String = "nishtha?tab=0&section=overview"

    /** Canonical entry route for drawer / HomeScreen launches. */
    fun studyPlannerRoot(): String = "study_planner?showDailyTodoSetup=false"

    /** Normalize legacy/plain feature routes to their registered destination patterns. */
    fun normalizeFeatureRoute(route: String): String = when {
        route.substringBefore("?") == NISHTHA && Regex("(?:[?&])tab=4(?:&|$)").containsMatchIn(route) -> {
            val section = Regex("(?:[?&])section=([^&]+)").find(route)?.groupValues?.get(1)
                ?.let { decodeParam(it) } ?: "overview"
            nishthaAnalytics(section)
        }
        route == NISHTHA || (route.substringBefore("?") == NISHTHA && !route.contains("tab=")) ->
            nishthaRoot()
        route.startsWith("nishtha?") && !route.contains("section=") -> {
            val tab = Regex("tab=(\\d+)").find(route)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            nishthaTab(tab, "overview")
        }
        route == STUDY_PLANNER || (route.substringBefore("?") == STUDY_PLANNER && !route.contains("showDailyTodoSetup=")) ->
            studyPlannerRoot()
        else -> route
    }

    private fun encodeParam(value: String): String =
        runCatching {
            java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        }.getOrDefault(value)

    private fun decodeParam(value: String): String =
        runCatching {
            java.net.URLDecoder.decode(value.replace("+", " "), "UTF-8")
        }.getOrDefault(value.replace("+", " "))

    /** Deep-link target that opens a specific plan straight on its Revision tab. */
    fun studyPlannerRevision(planId: String): String =
        "study_planner?planId=${encodeParam(planId)}&showDailyTodoSetup=false&openTab=revision"

    fun ekagraForGoal(goalId: String, goalTitle: String): String =
        "ekagra?goalId=${encodeParam(goalId)}&goalTitle=${encodeParam(goalTitle)}"

    fun ekagraForTopic(topicId: String, topicTitle: String, planId: String, reviewDate: String? = null): String =
        "ekagra?topicId=${encodeParam(topicId)}&topicTitle=${encodeParam(topicTitle)}&planId=${encodeParam(planId)}" +
            reviewDate?.let { "&reviewDate=${encodeParam(it)}" }.orEmpty()

    /**
     * Context launches carry newly selected work. They must not restore an old
     * Ekagra back-stack entry with a previous topic/goal in its arguments.
     */
    fun isContextualEkagraLaunch(route: String): Boolean =
        route.substringBefore("?") == EKAGRA &&
            (route.contains("topicId=") || route.contains("goalId="))

    /**
     * True when a Nishtha route asks for a specific tab or analytics section.
     *
     * Nishtha is a single destination whose back-stack state is saved and restored,
     * so a deep link to "tab=4&section=kavach" would otherwise be answered with
     * whatever tab the student last had open — landing them on Check-In instead of
     * the analytics they tapped through to.
     */
    fun isContextualNishthaLaunch(route: String): Boolean {
        if (route.substringBefore("?") != NISHTHA) return false
        val wantsTab = Regex("tab=(\\d+)").find(route)?.groupValues?.get(1)?.toIntOrNull()
        val wantsSection = Regex("section=([^&]+)").find(route)?.groupValues?.get(1)
            ?.let { decodeParam(it) }
        return (wantsTab != null && wantsTab != 0) ||
            (wantsSection != null && wantsSection != "overview")
    }

    // Analytics has its own destination; this helper also supports existing callers.
    fun nishthaAnalytics(section: String = "overview"): String =
        "analytics?section=${encodeParam(section)}"

    fun ekagraAnalytics(): String = nishthaAnalytics("ekagra")

    fun liveSessions(courseId: String? = null, view: String = "live"): String =
        "live/sessions?courseId=${encodeParam(courseId.orEmpty())}&view=${encodeParam(view)}"

    fun liveSession(sessionId: String): String =
        "live/session/${encodeParam(sessionId)}"

    fun studyCircleDetail(circleId: String): String =
        "study_circles/${encodeParam(circleId)}"

    /**
     * Navigate directly into the DM chat screen for a specific user, bypassing the
     * Mehfil hub. Encodes the target's info so the DmChatScreen can fire the connect
     * request itself when no active DmSession already exists.
     */
    fun dmChatDirect(
        targetUserId: String,
        targetUserName: String,
        contextPreview: String = "",
        autoRequest: Boolean = true,
    ): String =
        "mehfil/dm_chat?targetUserId=${encodeParam(targetUserId)}" +
            "&targetUserName=${encodeParam(targetUserName)}" +
            "&contextPreview=${encodeParam(contextPreview)}" +
            "&autoRequest=$autoRequest"
}
