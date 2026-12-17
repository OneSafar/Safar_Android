package com.safarparmar.app.ui.navigation

import android.content.Context
import android.content.ContextWrapper

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import com.safarparmar.app.BuildConfig
import com.safarparmar.app.feature.live.presentation.LiveMotionReplayKey
import com.safarparmar.app.feature.live.presentation.LiveMotionThumbnailKey
import com.safarparmar.app.feature.live.presentation.LiveSessionArtwork
import com.safarparmar.app.feature.live.presentation.LiveSessionMotion
import com.safarparmar.app.feature.live.presentation.LiveSessionMotionMillis
import com.safarparmar.app.feature.live.presentation.LocalLiveSessionMotion
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.safarparmar.app.MainActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safarparmar.app.data.local.SafarDataStore
import com.safarparmar.app.ui.achievements.AchievementsScreen
import com.safarparmar.app.ui.admin.AdminNotificationComposerScreen
import com.safarparmar.app.ui.auth.AuthScreen
import com.safarparmar.app.ui.components.ExitConfirmationHandler
import com.safarparmar.app.ui.dashboard.DashboardScreen
import com.safarparmar.app.ui.dhyan.DhyanCoursesScreen
import com.safarparmar.app.ui.dhyan.DhyanScreen
import com.safarparmar.app.ui.dhyan.DhyanTab
import com.safarparmar.app.ui.ekagra.EkagraScreen
import com.safarparmar.app.ui.home.HomeScreen
import com.safarparmar.app.ui.mehfil.DmChatScreen
import com.safarparmar.app.ui.mehfil.MehfilScreen
import com.safarparmar.app.ui.nishtha.NishthaScreen
import com.safarparmar.app.ui.ekagra.LocalTimerService
import com.safarparmar.app.ui.profile.ProfileScreen
import com.safarparmar.app.ui.settings.SettingsScreen
import com.safarparmar.app.ui.splash.SplashScreen
import com.safarparmar.app.ui.studyplanner.StudyPlannerScreen
import com.safarparmar.app.feature.toppersbatch.ToppersBatchScreen
import com.safarparmar.app.ui.launch.LaunchUsageQuestionnaireScreen
import com.safarparmar.app.ui.studyplanner.screens.SyllabusSubjectsScreen
import com.safarparmar.app.ui.ekagra.focusshield.FocusShieldStandaloneScreen
import com.safarparmar.app.ui.ekagra.focusshield.KavachAboutScreen
import com.safarparmar.app.feature.youtubestudyv2.YoutubeStudyV2Screen
import com.safarparmar.app.feature.live.presentation.LiveSessionScreen
import com.safarparmar.app.feature.live.presentation.LiveSessionsHubScreen
import com.safarparmar.app.feature.habits.ui.HabitScreen
import com.safarparmar.app.feature.habits.ui.insights.HabitInsightsScreen
import com.safarparmar.app.ui.premium.PremiumPaywallScreen
import com.safarparmar.app.ui.premium.PremiumViewModel
import com.safarparmar.app.ui.leaderboard.LeaderboardScreen
import com.safarparmar.app.ui.studycircle.StudyCircleDetailScreen
import com.safarparmar.app.ui.studycircle.StudyCircleScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DEEP_LINK_BASE = "safar://app"

private val ADMIN_NOTIFICATION_ALLOWED_EMAILS = setOf(
    "safarparmar0@gmail.com",
    "steve123@example.com",
    "thatkindchic@gmail.com",
)

private fun androidx.navigation.NavController.studyPlannerBackStackEntry() =
    runCatching { getBackStackEntry(Routes.STUDY_PLANNER) }.getOrNull()
        ?: runCatching { getBackStackEntry(Routes.STUDY_PLANNER_ROUTE) }.getOrNull()

private fun androidx.navigation.NavController.popToStudyPlanner(): Boolean =
    popBackStack(Routes.STUDY_PLANNER, false) || popBackStack(Routes.STUDY_PLANNER_ROUTE, false)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SafarNavGraph(
    dataStore: SafarDataStore,
    isDarkTheme       : Boolean = false,
    onToggleDarkTheme : () -> Unit = {},
) {
    val motion = com.safarparmar.app.performance.LocalMotionPolicy.current
    val navController = rememberNavController()
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route ?: Routes.SPLASH
    val isLoggedIn by dataStore.isLoggedIn.collectAsStateWithLifecycle(initialValue = null)
    val isAdmin by dataStore.isAdmin.collectAsStateWithLifecycle(initialValue = false)
    val currentUserEmail by dataStore.userEmail.collectAsStateWithLifecycle(initialValue = null)
    val premiumViewModel = androidx.hilt.navigation.compose.hiltViewModel<PremiumViewModel>()
    val premiumStatus by premiumViewModel.premiumStatus.collectAsStateWithLifecycle()
    val studyPlannerPremiumUnlocked = premiumStatus.hasAnyPaidAccess || premiumStatus.canUseStudyPlannerInsights
    val scope = rememberCoroutineScope()
    val canAccessAdminComposer = remember(isAdmin, currentUserEmail) {
        isAdmin || (currentUserEmail?.trim()?.lowercase() in ADMIN_NOTIFICATION_ALLOWED_EMAILS)
    }

    // ── Navigation helper ────────────────────────────────────────────────────
    //
    // All top-level destinations (sidebar drawer & home tiles) pop up to HOME
    // with single-top semantics. This guarantees:
    // 1. Tapping any drawer item opens that destination cleanly without jumbling.
    // 2. Pressing Back on any top-level screen returns straight to Home.
    // 3. Pressing Back on Home returns to the path chooser.
    // 4. Sub-screens and child flows (e.g. Premium, Circle Detail, DM Chat)
    //    push directly onto the current stack, so pressing Back returns the student
    //    directly to the exact screen they came from.

    val topLevelDestinations = setOf(
        Routes.STUDY_HUB, Routes.WELLBEING_HUB, Routes.COMMUNITY_HUB, Routes.PROGRESS_HUB,
        Routes.HOME,
        Routes.DASHBOARD,
        Routes.STUDY_PLANNER,
        Routes.REVISION_PLANNER,
        Routes.FOCUS_SHIELD,
        Routes.NISHTHA,
        Routes.ANALYTICS,
        Routes.EKAGRA,
        Routes.MEHFIL,
        Routes.STUDY_CIRCLES,
        Routes.DHYAN,
        Routes.CALM_CENTRE,
        Routes.COURSES,
        Routes.LEADERBOARD,
        Routes.PROFILE,
        Routes.SETTINGS,
        Routes.ADMIN_NOTIFICATIONS,
        Routes.HABIT_TRACKER,
        Routes.TIMETABLE,
    )

    fun navigate(route: String) {
        val resolvedRoute = Routes.normalizeFeatureRoute(route)
        val routeBase = resolvedRoute.substringBefore("?")

        try {
            when {
                // Top-level drawer or home destination
                routeBase in topLevelDestinations -> {
                    if (routeBase == Routes.HOME) {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.HOME) { inclusive = false }
                            launchSingleTop = true
                        }
                    } else {
                        navController.navigate(resolvedRoute) {
                            popUpTo(Routes.HOME) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }

                // Child / detail / sub-screens (e.g. PREMIUM, STUDY_CIRCLE_DETAIL, DM_CHAT, etc.)
                // Push directly so pressing Back returns straight to the calling parent.
                else -> {
                    navController.navigate(resolvedRoute) {
                        launchSingleTop = true
                    }
                }
            }
        } catch (e: IllegalArgumentException) {
            // Unknown/unregistered route (usually a stale deep link). Ignore rather than crash.
            android.util.Log.w("SafarNavGraph", "Ignoring navigation to unknown route: $route", e)
        }
    }

    fun navigateAndClear(route: String) {
        navController.navigate(route) { popUpTo(0) { inclusive = true } }
    }

    // Safe back — if there's no previous entry to pop to (e.g. user opened a
    // feature directly from the drawer with nothing behind it), go Home instead
    // of letting the system close the app.
    fun safeBack() {
        // Don't pop the only destination: a direct entry has no screen behind it.
        if (navController.previousBackStackEntry == null || !navController.popBackStack()) {
            navigateAndClear(Routes.HOME)
        }
    }

    fun navigateTowardHomeAfterLogin() {
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                dataStore.launchUsageQuestionnaireCompleted.first()
            }
            navigateAndClear(if (done) Routes.HOME else Routes.LAUNCH_USAGE_QUESTIONNAIRE)
        }
    }

    LaunchedEffect(isLoggedIn) {
        // null = DataStore not yet loaded, don't redirect yet
        if (isLoggedIn == false && currentRoute != Routes.SPLASH && currentRoute?.substringBefore("?") != Routes.AUTH) {
            navController.navigate(Routes.AUTH) { popUpTo(0) { inclusive = true } }
        }
    }

    // ── PiP restore: navigate to Ekagra when user taps the PiP window ────────
    val activityContext = LocalContext.current
    val activity = remember(activityContext) { activityContext.findMainActivity() }
    val navigateToEkagra = activity?.navigateToEkagra ?: false
    LaunchedEffect(navigateToEkagra) {
        if (navigateToEkagra) {
            // currentRoute may carry the EKAGRA_ROUTE query pattern, so compare the base.
            if (isLoggedIn != false && currentRoute.substringBefore("?") != Routes.EKAGRA) {
                navigate(Routes.EKAGRA)
            }
            activity?.resetNavigateToEkagra()
        }
    }

    val notificationRoute = activity?.notificationRoute
    LaunchedEffect(notificationRoute, isLoggedIn) {
        val route = notificationRoute ?: return@LaunchedEffect
        if (isLoggedIn != true) return@LaunchedEffect
        if (currentRoute != route) {
            navigate(route)
        }
        activity.resetNotificationRoute()
    }

    com.safarparmar.app.ui.tutorial.TitliHost(dataStore, currentRoute = currentRoute,
        onOpenEkagra = { navigate(Routes.EKAGRA) }, onOpenGoals = { navigate(Routes.nishthaTab(2)) },
        onOpenYoutube = { navigate(Routes.YOUTUBE_STUDY_MODE_V2) }, onOpenHabits = { navigate(Routes.HABIT_TRACKER) },
        onOpenBatch = { navigate(Routes.TOPPERS_BATCH) }, onOpenMehfil = { navigate(Routes.MEHFIL) },
        onOpenDhyan = { navigate(Routes.DHYAN) },
        onOpenCircle = { navigate(Routes.STUDY_CIRCLES) },
        onOpenCheckIn = { navigate(Routes.nishthaTab(0)) }, onOpenJournal = { navigate(Routes.nishthaTab(1)) },
        onOpenStreaks = { navigate(Routes.nishthaTab(3)) }, onOpenAnalytics = { navigate(Routes.ANALYTICS) },
        onOpenPlanner = { navigate(Routes.STUDY_PLANNER) }, onOpenRevisionBuddy = { navigate(Routes.REVISION_BUDDY) }, onOpenQueries = { navigate(Routes.TITLI_QUERIES) }) {
    val liveMotionDuration = if (motion.decorationsEnabled) LiveSessionMotionMillis else motion.navigationMillis
    val openLiveSessionFromCard: (LiveSessionArtwork) -> Unit = { artwork ->
        navigate(Routes.liveSession(artwork.sessionId))
        if (motion.decorationsEnabled) {
            navController.currentBackStackEntry?.takeIf {
                it.destination.route == Routes.LIVE_SESSION && it.arguments?.getString("sessionId") == artwork.sessionId
            }?.savedStateHandle?.apply {
                set(LiveMotionThumbnailKey, artwork.thumbnailUrl)
                set(LiveMotionReplayKey, artwork.replay)
            }
        }
    }
    val navSurface = if (currentRoute == Routes.HOME) {
        Modifier.background(MaterialTheme.colorScheme.background)
    } else {
        Modifier
    }
    SharedTransitionLayout(Modifier.fillMaxSize().then(navSurface)) {
    val liveSharedScope = this
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        enterTransition = {
            if (motion.constrained) fadeIn(tween(motion.navigationMillis)) else slideInHorizontally(tween(motion.navigationMillis)) { it / 12 } + fadeIn(tween(motion.navigationMillis))
        },
        exitTransition = {
            if (targetState.destination.route == Routes.LIVE_SESSION) fadeOut(tween(liveMotionDuration))
            else if (motion.constrained) fadeOut(tween(motion.navigationMillis)) else slideOutHorizontally(tween(motion.navigationMillis)) { -it / 16 } + fadeOut(tween(motion.navigationMillis))
        },
        popEnterTransition = {
            if (initialState.destination.route == Routes.LIVE_SESSION) fadeIn(tween(liveMotionDuration))
            else if (motion.constrained) fadeIn(tween(motion.navigationMillis)) else slideInHorizontally(tween(motion.navigationMillis)) { -it / 12 } + fadeIn(tween(motion.navigationMillis))
        },
        popExitTransition = {
            if (motion.constrained) fadeOut(tween(motion.navigationMillis)) else slideOutHorizontally(tween(motion.navigationMillis)) { it / 16 } + fadeOut(tween(motion.navigationMillis))
        },
    ) {

        // ── Auth / onboarding ─────────────────────────────────────────────────

        composable(Routes.SPLASH) {
            SplashScreen(
                onNavigateToAuth = { navigateAndClear(Routes.AUTH) },
                onNavigateToHome = { navigateTowardHomeAfterLogin() },
                isDarkTheme = isDarkTheme
            )
        }

        composable(Routes.AUTH) {
            AuthScreen(onNavigateToHome = { navigateTowardHomeAfterLogin() })
        }

        composable(Routes.LAUNCH_USAGE_QUESTIONNAIRE) {
            LaunchUsageQuestionnaireScreen(
                dataStore = dataStore,
                onNavigateHome = {
                    navigateAndClear(Routes.HOME)
                    navigate(Routes.PREMIUM)
                },
                onNavigateKavach = {
                    navigateAndClear(Routes.HOME)
                    navController.navigate(Routes.FOCUS_SHIELD_ONBOARDING)
                },
                onUnauthorized = { navigateAndClear(Routes.AUTH) },
            )
        }

        // ── Home ──────────────────────────────

        composable(Routes.PATH_CHOICE) {
            LaunchedEffect(Unit) { navigateAndClear(Routes.HOME) }
        }

        composable(
            route = Routes.HOME,
            deepLinks = listOf(navDeepLink { uriPattern = "$DEEP_LINK_BASE/home" }),
        ) {
            if (currentRoute == Routes.HOME && navController.previousBackStackEntry == null) {
                ExitConfirmationHandler(onConfirmExit = { activity?.finish() })
            }
            HomeScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
                onNavigateToAuth = { navigateAndClear(Routes.AUTH) },
                dataStore = dataStore,
                onPostShabdkoshWord = { draft ->
                    navController.getBackStackEntry(Routes.HOME).savedStateHandle["shabdkoshMehfilDraft"] = draft
                    navigate(Routes.MEHFIL)
                },
            )
        }

        // ── Dashboard ─────────────────────────────────────────────────────────

        listOf(Routes.STUDY_HUB, Routes.WELLBEING_HUB, Routes.COMMUNITY_HUB, Routes.PROGRESS_HUB).forEach { hubRoute ->
            composable(hubRoute) {
                if (hubRoute == Routes.PROGRESS_HUB) {
                    LaunchedEffect(Unit) { navigate(Routes.ANALYTICS) }
                } else {
                    com.safarparmar.app.ui.drawer.NavigationHubScreen(
                        hubRoute, isDarkTheme, ::navigate, onToggleDarkTheme,
                    )
                }
            }
        }

        composable(Routes.DASHBOARD) {
            DashboardScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(Routes.ACHIEVEMENTS) { achievementsEntry ->
            // Reuse Dashboard state when available. Analytics and direct entry also
            // open this screen, so absence of Dashboard must not suppress rendering.
            val stateOwner = remember(achievementsEntry) {
                runCatching { navController.getBackStackEntry(Routes.DASHBOARD) }.getOrNull()
                    ?: achievementsEntry
            }
            val dashVm = androidx.hilt.navigation.compose.hiltViewModel<com.safarparmar.app.ui.dashboard.DashboardViewModel>(stateOwner)
            val uiState by dashVm.uiState.collectAsStateWithLifecycle()
            AchievementsScreen(
                achievements = uiState.allAchievements,
                selectedAchievementId = uiState.activeTitleId,
                onSelectAchievement = dashVm::selectAchievement,
                onBack = ::safeBack,
            )
        }

        // ── Nishtha (single composable — tab selected via initialTab arg) ─────
        // Sub-tabs are managed by FeatureTabBackStack inside NishthaScreen.
        // They are NOT separate nav destinations — this is intentional to avoid
        // the back-stack pollution that previously occurred.

        composable(Routes.NISHTHA) {
            NishthaScreen(
                currentRoute = Routes.NISHTHA,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
                initialTab = 0,
                analyticsInitialSection = "overview",
            )
        }

        composable(
            route = Routes.NISHTHA_ROUTE,
            arguments = listOf(
                navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = "overview" },
            )
        ) { entry ->
            NishthaScreen(
                currentRoute = Routes.NISHTHA,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
                initialTab = entry.arguments?.getInt("tab") ?: 0,
                analyticsInitialSection = entry.arguments?.getString("section") ?: "overview",
            )
        }

        composable(
            route = Routes.ANALYTICS_ROUTE,
            arguments = listOf(
                navArgument("section") { type = NavType.StringType; defaultValue = "overview" },
            ),
        ) { entry ->
            com.safarparmar.app.ui.nishtha.analytics.AnalyticsScreen(
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
                initialSection = entry.arguments?.getString("section") ?: "overview",
            )
        }

        // ── Ekagra ───────────────────────────────────────────────────────────

        composable(
            route = Routes.EKAGRA_ROUTE,
            arguments = listOf(
                navArgument("goalId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("goalTitle") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("view") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("topicId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("topicTitle") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("reviewDate") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("planId") { type = NavType.StringType; nullable = true; defaultValue = null },
            )
        ) { entry ->
            EkagraScreen(
                currentRoute = Routes.EKAGRA,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleNightMode = onToggleDarkTheme,
                linkedGoalId = entry.arguments?.getString("goalId"),
                linkedGoalTitle = entry.arguments?.getString("goalTitle"),
                initialView = entry.arguments?.getString("view"),
                linkedTopicId = entry.arguments?.getString("topicId"),
                linkedTopicTitle = entry.arguments?.getString("topicTitle"),
                linkedPlanId = entry.arguments?.getString("planId"),
                linkedReviewDate = entry.arguments?.getString("reviewDate"),
            )
        }

        composable(
            route = Routes.FOCUS_SHIELD,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_BASE/kavach" },
                navDeepLink { uriPattern = "$DEEP_LINK_BASE/focus_shield" },
            ),
        ) { entry ->
            val skipSetup: (() -> Unit)? = if (entry.savedStateHandle.get<Boolean>("kavachSetupFromOnboarding") == true) {
                {
                    if (navController.currentBackStackEntry == entry) {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                }
            } else null
            FocusShieldStandaloneScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                initialTab = 0,
                onNavigate = ::navigate,
                onBack = ::safeBack,
                onSkipSetup = skipSetup,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(
            route = Routes.FOCUS_SHIELD_ROUTE,
            arguments = listOf(
                navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                navArgument("fromOnboarding") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            FocusShieldStandaloneScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                initialTab = entry.arguments?.getInt("tab") ?: 0,
                onNavigate = ::navigate,
                onBack = ::safeBack,
                onSkipSetup = if (entry.arguments?.getBoolean("fromOnboarding") == true) {
                    {
                        if (navController.currentBackStackEntry == entry &&
                            !navController.popBackStack(Routes.HOME, inclusive = false)
                        ) safeBack()
                    }
                } else null,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(
            Routes.KAVACH_STUDY_SCHEDULES,
            deepLinks = if (BuildConfig.KAVACH_STUDY_SCHEDULES_ENABLED) {
                listOf(navDeepLink { uriPattern = "$DEEP_LINK_BASE/kavach/schedules" })
            } else emptyList(),
        ) {
            if (BuildConfig.KAVACH_STUDY_SCHEDULES_ENABLED) {
                com.safarparmar.app.ui.ekagra.focusshield.KavachStudyScheduleScreen(onBack = ::safeBack)
            } else {
                // A restored navigation stack may still contain the old destination.
                LaunchedEffect(Unit) { navigate(Routes.FOCUS_SHIELD) }
            }
        }

        composable(
            Routes.REVISION_BUDDY_ROUTE,
            arguments = listOf(
                navArgument("topic") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("edit") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            com.safarparmar.app.feature.revisionbuddy.RevisionBuddyScreen(
                onBack = ::safeBack,
                initialId = entry.arguments?.getString("topic"),
                initialEdit = entry.arguments?.getBoolean("edit") ?: false,
            )
        }
        composable(Routes.APP_PICKER) {
            com.safarparmar.app.ui.ekagra.focusshield.AppPickerScreen(
                onBack = ::safeBack,
            )
        }

        composable(Routes.KAVACH_ABOUT) {
            KavachAboutScreen(onBack = ::safeBack)
        }

        composable(Routes.KAVACH_APP_CATEGORIES) {
            com.safarparmar.app.feature.kavachanalytics.ui.AppCategoryEditorScreen(onBack = ::safeBack)
        }

        composable(
            route = Routes.YOUTUBE_STUDY_MODE_V2,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_BASE/youtube_focus" },
                navDeepLink { uriPattern = "$DEEP_LINK_BASE/youtube_study_mode" },
            ),
        ) {
            YoutubeStudyV2Screen(
                onBack = ::safeBack,
                isDarkTheme = isDarkTheme,
            )
        }

        // ── Study Planner ─────────────────────────────────────────────────────

        composable(
            route = Routes.TOPPERS_BATCH,
            deepLinks = listOf(navDeepLink { uriPattern = "$DEEP_LINK_BASE/toppers_batch" }),
        ) {
            ToppersBatchScreen(
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onBack = {
                    if (!navController.popBackStack()) navigate(Routes.STUDY_PLANNER)
                },
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(
            route = Routes.GK5_BATCH,
            arguments = listOf(navArgument("batch") { type = NavType.StringType; defaultValue = "gk-5" }),
            deepLinks = listOf(navDeepLink { uriPattern = "https://safar.parmarssc.in/study/gk-5" }),
        ) {
            ToppersBatchScreen(
                isDarkTheme = isDarkTheme, onNavigate = ::navigate,
                onBack = { if (!navController.popBackStack()) navigate(Routes.STUDY_PLANNER) },
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(Routes.STUDY_PLANNER) {
            StudyPlannerScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                planId = null,
                showDailyTodoSetup = false,
                openTab = null,
                onNavigate = ::navigate,
                onBack = ::safeBack,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(
            route = Routes.STUDY_PLANNER_ROUTE,
            arguments = listOf(
                navArgument("planId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("showDailyTodoSetup") { type = NavType.BoolType; defaultValue = false },
                navArgument("openTab") { type = NavType.StringType; nullable = true; defaultValue = null },
            )
        ) { entry ->
            StudyPlannerScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                planId = entry.arguments?.getString("planId"),
                showDailyTodoSetup = entry.arguments?.getBoolean("showDailyTodoSetup") ?: false,
                openTab = entry.arguments?.getString("openTab"),
                onNavigate = ::navigate,
                onBack = ::safeBack,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(
            route = "${Routes.CREATE_PLAN}?startAtSaved={startAtSaved}",
            arguments = listOf(androidx.navigation.navArgument("startAtSaved") { type = androidx.navigation.NavType.BoolType; defaultValue = false })
        ) { backStackEntry ->
            val startAtSaved = backStackEntry.arguments?.getBoolean("startAtSaved") ?: false
            val premiumViewModel2: PremiumViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            val premiumStatus2 by premiumViewModel2.premiumStatus.collectAsStateWithLifecycle()
            val canUsePremiumPlannerFeatures = premiumStatus2.hasAnyPaidAccess || premiumStatus2.canUseStudyPlannerInsights
            com.safarparmar.app.ui.studyplanner.create.CreatePlanScreen(
                canUsePremiumPlannerFeatures = canUsePremiumPlannerFeatures,
                startAtSavedSyllabi = startAtSaved,
                onUpgrade = { navigate(Routes.PREMIUM) },
                onBack = ::safeBack,
                onPlanConfirmed = { confirmedPlanId ->
                    navController.navigate("${Routes.STUDY_PLANNER}?planId=$confirmedPlanId&showDailyTodoSetup=false") {
                        popUpTo(Routes.CREATE_PLAN) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = Routes.REVISION_PLANNER_ROUTE,
            arguments = listOf(
                navArgument("planId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("revisionOnly") { type = NavType.BoolType; defaultValue = true },
            ),
        ) { entry ->
            val revisionViewModel: com.safarparmar.app.ui.studyplanner.StudyPlannerViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            val refreshPlans by entry.savedStateHandle.getStateFlow("refreshRevisionPlans", false).collectAsStateWithLifecycle()
            LaunchedEffect(refreshPlans) {
                if (refreshPlans) {
                    entry.savedStateHandle["refreshRevisionPlans"] = false
                    revisionViewModel.refreshPlans()
                }
            }
            com.safarparmar.app.ui.studyplanner.revision.RevisionPlannerScreen(
                viewModel = revisionViewModel,
                planId = entry.arguments?.getString("planId"),
                dark = isDarkTheme,
                onBack = ::safeBack,
                onOpenPlan = { navController.navigate(Routes.revisionPlan(it)) },
                onChooseExam = { navigate("${Routes.CREATE_REVISION_PLAN}/${it.routeKey}") },
            )
        }

        composable("${Routes.CREATE_REVISION_PLAN}/{ntpcExam}") { entry ->
            val exam = com.safarparmar.app.ui.studyplanner.revision.NtpcRevisionExam.entries
                .firstOrNull { it.routeKey == entry.arguments?.getString("ntpcExam") }
            if (exam == null || !com.safarparmar.app.ui.studyplanner.revision.RrbRevisionWindow.isOpen(exam)) {
                LaunchedEffect(Unit) { safeBack() }
            } else {
                com.safarparmar.app.ui.studyplanner.revision.RevisionPlanScreen(
                    ntpcExam = exam,
                    onBack = ::safeBack,
                    onSaved = { planId ->
                        navController.previousBackStackEntry?.savedStateHandle?.set("refreshRevisionPlans", true)
                        navController.navigate(Routes.revisionPlan(planId)) {
                            popUpTo(entry.destination.id) { inclusive = true }
                        }
                    },
                )
            }
        }

        composable(
            route = Routes.ROUTE_SYLLABUS_SUBJECTS,
            enterTransition = { slideInHorizontally { it } + fadeIn(tween(220)) },
            exitTransition = { slideOutHorizontally { -it } + fadeOut(tween(220)) },
            popEnterTransition = { slideInHorizontally { -it } + fadeIn(tween(220)) },
            popExitTransition = { slideOutHorizontally { it } + fadeOut(tween(220)) },
        ) { entry ->
            if (!studyPlannerPremiumUnlocked) {
                LaunchedEffect(Unit) { navigate(Routes.PREMIUM) }
            } else {
                val parentEntry = remember(entry) {
                    navController.studyPlannerBackStackEntry()
                } ?: return@composable
                val viewModel = androidx.hilt.navigation.compose.hiltViewModel<com.safarparmar.app.ui.studyplanner.StudyPlannerViewModel>(parentEntry)
                val planId = entry.arguments?.getString("planId") ?: ""

                SyllabusSubjectsScreen(
                    viewModel = viewModel,
                    planId = planId,
                    isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate,
                    onBack = {
                        viewModel.setSection(com.safarparmar.app.domain.model.studyplanner.PlannerSection.PLAN)
                        safeBack()
                    },
                    onPlannerSectionSelect = { section ->
                        viewModel.setSection(section)
                        if (section != com.safarparmar.app.domain.model.studyplanner.PlannerSection.SYLLABUS) {
                            navController.popToStudyPlanner()
                        }
                    },
                )
            }
        }

        // ── Mehfil ───────────────────────────────────────────────────────────

        composable(Routes.MEHFIL) {
            val wordDraft = rememberSaveable {
                navController.previousBackStackEntry?.savedStateHandle?.remove<String>("shabdkoshMehfilDraft").orEmpty()
            }
            MehfilScreen(
                wordDraft = wordDraft.takeIf(String::isNotBlank),
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(Routes.LEADERBOARD) {
            LeaderboardScreen(
                currentRoute = Routes.LEADERBOARD,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(Routes.TIMETABLE) {
            HabitScreen(
                currentRoute = Routes.HABIT_TRACKER,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
                openTimetable = true,
            )
        }

        composable(Routes.HABIT_TRACKER) {
            HabitScreen(
                currentRoute = Routes.HABIT_TRACKER,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(Routes.HABIT_INSIGHTS) {
            HabitInsightsScreen(
                onBack = ::safeBack,
                isDarkTheme = isDarkTheme,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(Routes.STUDY_CIRCLES) {
            StudyCircleScreen(
                currentRoute = Routes.STUDY_CIRCLES,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(
            route = Routes.STUDY_CIRCLE_DETAIL,
            arguments = listOf(navArgument("circleId") { type = NavType.StringType }),
        ) { entry ->
            StudyCircleDetailScreen(
                circleId = entry.arguments?.getString("circleId").orEmpty(),
                onBack = ::safeBack,
                onNavigate = ::navigate,
            )
        }

        composable(
            route = Routes.DM_CHAT_ROUTE,
            arguments = listOf(
                navArgument("targetUserId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("targetUserName") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("contextPreview") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("autoRequest") {
                    type = NavType.BoolType
                    defaultValue = true
                },
            ),
        ) { entry ->
            val targetUserId = safeDecodeParam(entry.arguments?.getString("targetUserId"))
            val targetUserName = safeDecodeParam(entry.arguments?.getString("targetUserName"))
            val contextPreview = safeDecodeParam(entry.arguments?.getString("contextPreview"))
            val autoRequest = entry.arguments?.getBoolean("autoRequest") ?: true

            // Resolve the correct shared MehfilViewModel. Prefer the one already
            // alive in the MEHFIL backstack entry; if coming directly from Study
            // Circle (MEHFIL is not in the stack), fall back to STUDY_CIRCLE_DETAIL,
            // then to an own-scoped instance. All three share the same socket via DI.
            val parentEntry = remember(entry) {
                runCatching { navController.getBackStackEntry(Routes.MEHFIL) }.getOrNull()
                    ?: runCatching { navController.getBackStackEntry(Routes.STUDY_CIRCLE_DETAIL) }.getOrNull()
            }
            val mehfilVm = if (parentEntry != null) {
                androidx.hilt.navigation.compose.hiltViewModel<com.safarparmar.app.ui.mehfil.MehfilViewModel>(parentEntry)
            } else {
                androidx.hilt.navigation.compose.hiltViewModel<com.safarparmar.app.ui.mehfil.MehfilViewModel>()
            }

            // When the screen is opened directly to send a request (args present & autoRequest=true)
            // and no DM session is already active, automatically fire the connect request.
            if (!targetUserId.isNullOrBlank() && autoRequest) {
                val uiState by mehfilVm.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(targetUserId) {
                    val dm = uiState.dmState
                    if (dm is com.safarparmar.app.ui.mehfil.DmState.Idle) {
                        mehfilVm.sendDmRequest(
                            targetUserId = targetUserId,
                            targetUserName = targetUserName ?: targetUserId,
                            contextPreview = contextPreview ?: "",
                        )
                    }
                }
            }

            DmChatScreen(
                viewModel = mehfilVm,
                onBack = ::safeBack,
                targetUserId = targetUserId,
                targetUserName = targetUserName,
            )
        }


        // ── Dhyan / Courses / Live ────────────────────────────────────────────

        composable(
            route = Routes.DHYAN,
            deepLinks = listOf(navDeepLink { uriPattern = "$DEEP_LINK_BASE/dhyan" }),
        ) {
            CompositionLocalProvider(
                LocalLiveSessionMotion provides LiveSessionMotion(liveSharedScope, this, openFromCard = openLiveSessionFromCard),
            ) {
                DhyanScreen(
                    initialTab = DhyanTab.DHYAN,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
        }

        composable(
            route = Routes.CALM_CENTRE,
            deepLinks = listOf(navDeepLink { uriPattern = "$DEEP_LINK_BASE/calm_centre" }),
        ) {
            CompositionLocalProvider(
                LocalLiveSessionMotion provides LiveSessionMotion(liveSharedScope, this, openFromCard = openLiveSessionFromCard),
            ) {
                DhyanScreen(
                    initialTab = DhyanTab.CALM_CENTRE,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
        }

        composable(
            route = Routes.CALM_CENTRE_ROUTE,
            arguments = listOf(
                navArgument("practice") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val practice = backStackEntry.arguments?.getString("practice")
            CompositionLocalProvider(
                LocalLiveSessionMotion provides LiveSessionMotion(liveSharedScope, this, openFromCard = openLiveSessionFromCard),
            ) {
                DhyanScreen(
                    initialTab = DhyanTab.CALM_CENTRE,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    initialCalmPractice = practice,
                    onNavigate = ::navigate,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
        }

        composable(
            route = Routes.COURSES,
            deepLinks = listOf(navDeepLink { uriPattern = "$DEEP_LINK_BASE/courses" }),
        ) {
            DhyanCoursesScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
            )
        }

        composable(
            route = Routes.LIVE_SESSIONS_ROOT,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$DEEP_LINK_BASE/live" },
                navDeepLink { uriPattern = "$DEEP_LINK_BASE/live_sessions" },
            ),
        ) {
            CompositionLocalProvider(
                LocalLiveSessionMotion provides LiveSessionMotion(liveSharedScope, this, openFromCard = openLiveSessionFromCard),
            ) {
                DhyanScreen(
                    initialTab = DhyanTab.LIVE,
                    courseId = "",
                    initialLiveView = "live",
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
        }

        composable(
            route = Routes.LIVE_SESSIONS,
            arguments = listOf(
                navArgument("courseId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = ""
                },
                navArgument("view") {
                    type = NavType.StringType
                    defaultValue = "live"
                },
            )
        ) { entry ->
            val courseId = entry.arguments?.getString("courseId").orEmpty()
            val liveView = entry.arguments?.getString("view").orEmpty()
            CompositionLocalProvider(
                LocalLiveSessionMotion provides LiveSessionMotion(liveSharedScope, this, openFromCard = openLiveSessionFromCard),
            ) {
                DhyanScreen(
                    initialTab = DhyanTab.LIVE,
                    courseId = courseId,
                    initialLiveView = liveView,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
        }

        composable(
            route = Routes.LIVE_SESSION,
            arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
            enterTransition = { fadeIn(tween(liveMotionDuration)) },
            exitTransition = { fadeOut(tween(liveMotionDuration)) },
            popEnterTransition = { fadeIn(tween(liveMotionDuration)) },
            popExitTransition = { fadeOut(tween(liveMotionDuration)) },
        ) { entry ->
            val sessionId = entry.arguments?.getString("sessionId").orEmpty()
            val artwork = entry.savedStateHandle.get<Boolean>(LiveMotionReplayKey)?.let { replay ->
                LiveSessionArtwork(sessionId, entry.savedStateHandle.get<String>(LiveMotionThumbnailKey), replay)
            }
            CompositionLocalProvider(
                LocalLiveSessionMotion provides LiveSessionMotion(liveSharedScope, this, artwork = artwork),
            ) {
                LiveSessionScreen(
                    sessionId = sessionId,
                    onBack = ::safeBack,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
        }

        // ── Global / utility screens ─────────────────────────────────────────

        composable(Routes.PROFILE) {
            val timerService = LocalTimerService.current
            ProfileScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onLogout = {
                    timerService?.reset()
                    activity?.onLogout()
                    navigateAndClear(Routes.AUTH)
                },
                onHome = { navigate(Routes.HOME) },
                onToggleDarkTheme = onToggleDarkTheme,
                onLibrary = { navigate(Routes.DASHBOARD) },
                onProgress = { navigate(Routes.nishthaTab(4)) },
                onPremium = { navigate(Routes.PREMIUM) },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onHome = { navigate(Routes.HOME) },
                onToggleDarkTheme = onToggleDarkTheme,
                dataStore = dataStore,
                canAccessAdminComposer = canAccessAdminComposer,
                onOpenAdminNotificationComposer = {
                    if (canAccessAdminComposer) navigate(Routes.ADMIN_NOTIFICATIONS)
                },
                onPremium = { navigate(Routes.PREMIUM) },
            )
        }

        composable(Routes.ADMIN_NOTIFICATIONS) {
            if (!canAccessAdminComposer) {
                LaunchedEffect(Unit) { navigate(Routes.HOME) }
            } else {
                AdminNotificationComposerScreen(
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate,
                    onToggleDarkTheme = onToggleDarkTheme,
                )
            }
        }

        composable(Routes.TITLI_QUERIES, deepLinks = listOf(navDeepLink { uriPattern = "$DEEP_LINK_BASE/titli/queries" })) {
            if (com.safarparmar.app.BuildConfig.TITLI_TUTORIALS_ENABLED) {
                com.safarparmar.app.ui.tutorial.TitliQueriesScreen(onBack = ::safeBack)
            } else {
                LaunchedEffect(Unit) { navigate(Routes.HOME) }
            }
        }

        composable(
            route = Routes.CALM_PRACTICE_ROUTE,
            arguments = listOf("practice", "technique", "source", "start").map { name ->
                navArgument(name) { type = NavType.StringType; nullable = true; defaultValue = null }
            },
        ) { entry ->
            // Held for a later update: an old link lands on Dhyan instead of a hidden screen.
            if (!com.safarparmar.app.ui.calmcentre.CalmCentreFeature.ENABLED) {
                DhyanScreen(initialTab = DhyanTab.DHYAN, currentRoute = Routes.DHYAN, isDarkTheme = isDarkTheme,
                    onNavigate = ::navigate, onToggleDarkTheme = onToggleDarkTheme)
                return@composable
            }
            com.safarparmar.app.ui.calmcentre.CalmPracticeScreen(
                practice = entry.arguments?.getString("practice"),
                technique = entry.arguments?.getString("technique"),
                source = entry.arguments?.getString("source"),
                start = entry.arguments?.getString("start"),
                isDarkTheme = isDarkTheme,
                onBack = ::safeBack,
                onOpenSupport = { navigate(Routes.SUPPORT) },
            )
        }

        // Child screen (not top-level), so Back returns to whoever opened it. Reached from context only.
        composable(Routes.SUPPORT) {
            com.safarparmar.app.ui.support.SupportScreen(onBack = ::safeBack)
        }

        composable(Routes.PREMIUM) {
            PremiumPaywallScreen(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onNavigate = ::navigate,
                onToggleDarkTheme = onToggleDarkTheme,
                onBack = ::safeBack,
            )
        }
    }
    }
    }
}

private tailrec fun Context.findMainActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> if (baseContext !== this) baseContext.findMainActivity() else null
    else -> null
}

private fun safeDecodeParam(value: String?): String? {
    if (value == null) return null
    return runCatching {
        java.net.URLDecoder.decode(value.replace("+", " "), "UTF-8")
    }.getOrDefault(value.replace("+", " "))
}
