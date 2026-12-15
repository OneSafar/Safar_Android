package com.safarparmar.app.ui.ekagra.focusshield

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.safarparmar.app.ui.ekagra.focusshield.KavachCommandButton as Button
import com.safarparmar.app.ui.ekagra.focusshield.KavachCommandOutlineButton as OutlinedButton
import com.safarparmar.app.ui.ekagra.focusshield.KavachCommandTextButton as TextButton
import com.safarparmar.app.ui.ekagra.focusshield.KavachCommandField as OutlinedTextField


import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.rememberUpdatedState

import androidx.compose.ui.platform.LocalResources

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.safarparmar.app.ui.ekagra.focusshield.KavachCommandSheet as ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.composables.ui.components.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.safarparmar.app.R
import com.safarparmar.app.notifications.rememberNotificationPermissionRequester
import com.safarparmar.app.ui.ekagra.EkagraDisplayTitle
import com.safarparmar.app.ui.ekagra.EkagraHairline
import com.safarparmar.app.ui.ekagra.EkagraInk
import com.safarparmar.app.ui.ekagra.rememberEkagraInk
import com.safarparmar.app.ui.launch.AppUsageMode
import kotlinx.coroutines.delay

/**
 * Focus Shield (Kavach) Settings Screen — Modern Flat Design:
 * - Clean spacious layout with refined, breathable whitespace
 * - Segmented controls for "WHEN IT WORKS" and "PROTECTION LEVEL" with contextual 11sp subtexts
 * - Rich informational cards for Apps to block, App categories, and Permissions & access
 * - Deep Royal Purple (#581C87) brand styling throughout
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusShieldSettingsContent(
    state: FocusShieldUiState,
    accent: Color,
    onToggleEnabled: (Boolean) -> Unit,
    youtubeEnabled: Boolean = false,
    onToggleYoutubeStudyMode: (Boolean) -> Unit = {},
    onOpenYoutubeSetup: () -> Unit = {},
    onOpenAppPicker: () -> Unit,
    onGoToEkagra: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    /** Opens the app-category editor that feeds Kavach analytics. */
    onOpenAppCategories: (() -> Unit)? = null,
    /** Opens Kavach Analytics screen. */
    onOpenAnalytics: (() -> Unit)? = null,
    onToggleProfile: (String) -> Unit = {},
    onToggleStrictMode: (Boolean) -> Unit = {},
    onToggleSchedule: (Boolean) -> Unit = {},
    onSetScheduleRange: (Int, Int) -> Unit = { _, _ -> },
    onRefreshPermissions: () -> Unit = {},
    onSetPendingEnableAfterAppSelection: (Boolean) -> Unit = {},
    onMaybeLater: () -> Unit = {},
    onSave: () -> Unit = onMaybeLater,
    modifier: Modifier = Modifier,
    onSkipSetup: (() -> Unit)? = null,
    contentBlocking: @Composable () -> Unit = {},
    onOpenStudySchedules: (() -> Unit)? = null,
) {
    com.safarparmar.app.ui.ekagra.focusshield.KavachCommandTheme {

    val context = LocalContext.current
    val localizedResources by rememberUpdatedState(LocalResources.current)
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasOverlay by remember { mutableStateOf(state.hasOverlayPermission) }
    var hasNotifications by remember { mutableStateOf(state.hasNotifications) }
    var hasNotificationSuppressionAccess by remember { mutableStateOf(state.hasNotificationSuppressionAccess) }
    var hasUsageStats by remember { mutableStateOf(state.hasUsageStats) }
    var hasBatterySaver by remember {
        mutableStateOf(FocusShieldPermissionHelper.isIgnoringBatteryOptimizations(context))
    }
    val scheme = MaterialTheme.colorScheme
    val ink = rememberEkagraInk(onCanvas = false)
    var pendingEnableFlow by remember { mutableStateOf(false) }
    var pendingEnableAfterAppSelection by remember { mutableStateOf(false) }
    var isAutoPermissionFlowActive by remember { mutableStateOf(false) }
    var nextPermissionToAutoLaunch by remember { mutableStateOf<PermissionTarget?>(null) }
    var hasPromptedNotification by remember { mutableStateOf(false) }
    var hasPromptedNotificationAccess by remember { mutableStateOf(false) }
    var showLearnMore by remember { mutableStateOf(false) }
    var showPermissionCardSheet by remember { mutableStateOf(false) }
    var awaitingPermission by remember { mutableStateOf<PermissionTarget?>(null) }
    var grantedBannerText by remember { mutableStateOf<String?>(null) }

    fun finishPermissionFlowAndCheckApps() {
        isAutoPermissionFlowActive = false
        showPermissionCardSheet = false
        if (pendingEnableFlow) {
            pendingEnableFlow = false
            if (state.blockedPackages.isEmpty()) {
                android.widget.Toast.makeText(context, localizedResources.getString(R.string.kavach_select_app_first), android.widget.Toast.LENGTH_SHORT).show()
                pendingEnableAfterAppSelection = true
                onSetPendingEnableAfterAppSelection(true)
                onOpenAppPicker()
            } else {
                if (!state.isEnabled) {
                    onToggleEnabled(true)
                }
                grantedBannerText = localizedResources.getString(R.string.kavach_active_ready)
            }
        }
    }

    val requestNotificationPermission = rememberNotificationPermissionRequester {
        hasNotifications = FocusShieldPermissionHelper.hasNotificationPermission(context)
        onRefreshPermissions()
    }

    AwaitPermissionThenReturnToApp(
        awaiting = awaitingPermission,
        onReturned = { awaitingPermission = null },
    )

    val requiredPermissionsGranted = KavachActivationReadiness.hasRequiredPermissions(hasUsageStats, hasOverlay)
    val readyCount = listOf(hasUsageStats, hasOverlay, hasBatterySaver, hasNotifications, hasNotificationSuppressionAccess).count { it }

    LaunchedEffect(grantedBannerText) {
        if (grantedBannerText != null) {
            delay(3_000)
            grantedBannerText = null
        }
    }

    LaunchedEffect(nextPermissionToAutoLaunch) {
        val target = nextPermissionToAutoLaunch ?: return@LaunchedEffect
        nextPermissionToAutoLaunch = null
        delay(350)
        val alreadyGranted = FocusShieldPermissionHelper.isPermissionGranted(context, target)
        if (!alreadyGranted) {
            awaitingPermission = if (target != PermissionTarget.NOTIFICATIONS) target else null
            when (target) {
                PermissionTarget.USAGE_STATS -> FocusShieldPermissionHelper.openUsageAccessSettings(context)
                PermissionTarget.OVERLAY -> onOpenOverlaySettings()
                PermissionTarget.BATTERY_SAVER -> FocusShieldPermissionHelper.openBatterySaverSettings(context)
                PermissionTarget.NOTIFICATIONS -> requestNotificationPermission()
                PermissionTarget.NOTIFICATION_ACCESS -> FocusShieldPermissionHelper.openNotificationListenerSettings(context)
            }
        } else {
            // Already granted, advance through the required permissions
            when (target) {
                PermissionTarget.USAGE_STATS -> {
                    if (!hasOverlay) nextPermissionToAutoLaunch = PermissionTarget.OVERLAY
                    else finishPermissionFlowAndCheckApps()
                }
                PermissionTarget.OVERLAY -> {
                    finishPermissionFlowAndCheckApps()
                }
                PermissionTarget.BATTERY_SAVER -> {
                    finishPermissionFlowAndCheckApps()
                }
                PermissionTarget.NOTIFICATIONS,
                PermissionTarget.NOTIFICATION_ACCESS -> {
                    // Optional - do not chain redirects
                }
            }
        }
    }

    LaunchedEffect(state.blockedPackages) {
        if ((pendingEnableAfterAppSelection || pendingEnableFlow) && state.blockedPackages.isNotEmpty()) {
            val requiredGranted = KavachActivationReadiness.hasRequiredPermissions(
                FocusShieldPermissionHelper.hasUsageStatsPermission(context),
                FocusShieldPermissionHelper.hasOverlayPermission(context),
            )
            if (requiredGranted) {
                pendingEnableAfterAppSelection = false
                pendingEnableFlow = false
                onSetPendingEnableAfterAppSelection(false)
                if (!state.isEnabled) {
                    onToggleEnabled(true)
                }
                grantedBannerText = localizedResources.getString(R.string.kavach_active_ready)
            }
        }
    }

    DisposableEffect(
        lifecycleOwner,
        state.hasOverlayPermission,
        state.hasNotifications,
        state.hasNotificationSuppressionAccess,
        state.hasUsageStats,
    ) {
        hasOverlay = state.hasOverlayPermission
        hasNotifications = state.hasNotifications
        hasNotificationSuppressionAccess = state.hasNotificationSuppressionAccess
        hasUsageStats = state.hasUsageStats
        hasBatterySaver = FocusShieldPermissionHelper.isIgnoringBatteryOptimizations(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val newUsage = FocusShieldPermissionHelper.hasUsageStatsPermission(context)
                val newOverlay = FocusShieldPermissionHelper.hasOverlayPermission(context)
                val newNotif = FocusShieldPermissionHelper.hasNotificationPermission(context)
                val newNotificationAccess = FocusShieldPermissionHelper.hasNotificationListenerAccess(context)
                val newBatterySaver = FocusShieldPermissionHelper.isIgnoringBatteryOptimizations(context)

                val prevTarget = awaitingPermission
                awaitingPermission = null

                hasUsageStats = newUsage
                hasOverlay = newOverlay
                hasNotifications = newNotif
                hasNotificationSuppressionAccess = newNotificationAccess
                hasBatterySaver = newBatterySaver
                onRefreshPermissions()

                val requiredNow = KavachActivationReadiness.hasRequiredPermissions(newUsage, newOverlay)
                if (requiredNow && (pendingEnableAfterAppSelection || pendingEnableFlow)) {
                    if (state.blockedPackages.isNotEmpty()) {
                        pendingEnableAfterAppSelection = false
                        pendingEnableFlow = false
                        onSetPendingEnableAfterAppSelection(false)
                        if (!state.isEnabled) {
                            onToggleEnabled(true)
                        }
                        grantedBannerText = localizedResources.getString(R.string.kavach_active_ready)
                    }
                }

                if (isAutoPermissionFlowActive && pendingEnableFlow) {
                    // If user was prompted for a mandatory permission but backed out without granting
                    if (prevTarget == PermissionTarget.USAGE_STATS && !newUsage) {
                        isAutoPermissionFlowActive = false
                        showPermissionCardSheet = true
                        return@LifecycleEventObserver
                    }
                    if (prevTarget == PermissionTarget.OVERLAY && !newOverlay) {
                        isAutoPermissionFlowActive = false
                        showPermissionCardSheet = true
                        return@LifecycleEventObserver
                    }

                    // Progress automatically through the sequence once 1st permission is given
                    when {
                        !newUsage -> {
                            isAutoPermissionFlowActive = false
                            showPermissionCardSheet = true
                        }
                        !newOverlay -> {
                            nextPermissionToAutoLaunch = PermissionTarget.OVERLAY
                        }
                        else -> {
                            // Required permissions granted; optional access stays user initiated.
                            finishPermissionFlowAndCheckApps()
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun handleProfileSelect(mode: String) {
        onToggleProfile(mode)
        if (state.isEnabled && !requiredPermissionsGranted) {
            pendingEnableFlow = true
            showPermissionCardSheet = true
        }
    }

    var controlsHeight by remember { mutableIntStateOf(0) }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showFooter = state.isEnabled
    val contentBottomPadding = (if (showFooter) 100.dp else 24.dp) + navBarBottom

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .kavachQuietArtwork(controlsHeight, !state.isEnabled, scheme.background.luminance() < .5f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .onSizeChanged { controlsHeight = it.height }
                .padding(horizontal = 20.dp)
                .padding(
                    top = 16.dp,
                    bottom = contentBottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FocusProtectionSwitchCard(
                title = stringResource(if (onOpenStudySchedules == null) R.string.nav_focus_shield else R.string.kavach_schedule_manual_protection),
                checked = state.isEnabled,
                icon = Icons.Default.Shield,
                onToggle = { enabled ->
                    if (enabled) {
                        // 1. Only Usage Access and overlay permission are required to activate.
                        val requiredGranted = KavachActivationReadiness.hasRequiredPermissions(hasUsageStats, hasOverlay)
                        if (!requiredGranted) {
                            // Complete required permissions before choosing apps.
                            pendingEnableFlow = true
                            isAutoPermissionFlowActive = false
                            hasPromptedNotification = false
                            hasPromptedNotificationAccess = false
                            showPermissionCardSheet = true
                            return@FocusProtectionSwitchCard
                        }

                        // 2. Mandatory permissions granted. Now check apps to block
                        if (state.blockedPackages.isEmpty()) {
                            android.widget.Toast.makeText(context, localizedResources.getString(R.string.kavach_select_app_first), android.widget.Toast.LENGTH_SHORT).show()
                            pendingEnableAfterAppSelection = true
                            onSetPendingEnableAfterAppSelection(true)
                            onOpenAppPicker()
                            return@FocusProtectionSwitchCard
                        }

                        // 3. Both permissions and apps are selected -> turn on Kavach!
                        onToggleEnabled(true)
                        grantedBannerText = localizedResources.getString(R.string.kavach_active_ready)
                    } else {
                        pendingEnableFlow = false
                        pendingEnableAfterAppSelection = false
                        onSetPendingEnableAfterAppSelection(false)
                        isAutoPermissionFlowActive = false
                        onToggleEnabled(false)
                    }
                },
            )

            if (onOpenStudySchedules != null) {
                KavachActionRow(
                    icon = Icons.Default.CalendarToday,
                    title = stringResource(R.string.kavach_study_schedules),
                    subtitle = rememberKavachScheduleStatus(),
                    onClick = onOpenStudySchedules,
                )
            }

            FocusProtectionSwitchCard(
                title = stringResource(R.string.youtube_study_mode_control),
                checked = youtubeEnabled,
                icon = Icons.Default.SmartDisplay,
                onToggle = onToggleYoutubeStudyMode,
                onOpenSetup = onOpenYoutubeSetup.takeIf { youtubeEnabled },
            )

            contentBlocking()

            if (onSkipSetup != null) {
                OutlinedButton(
                    onClick = onSkipSetup,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.kavach_onboarding_do_it_later))
                }
            }

            if (state.isEnabled) {
                Spacer(Modifier.height(4.dp))

                // WHEN IT WORKS Section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.kavach_when_it_works),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = ink.secondaryText,
                    )
                    KavachProfileChoices(state.isAlwaysOnMode) { handleProfileSelect(it) }
                    Text(
                        text = if (state.isAlwaysOnMode) {
                            stringResource(R.string.kavach_always_on_help)
                        } else {
                            stringResource(R.string.kavach_with_ekagra_help)
                        },
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = ink.secondaryText,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }

                Spacer(Modifier.height(4.dp))

                // PROTECTION LEVEL Section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.kavach_protection_level),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = ink.secondaryText,
                    )
                    KavachSegmentedSelector(
                        options = listOf(
                            SegmentOption(
                                key = "normal",
                                label = stringResource(R.string.kavach_normal),
                                icon = Icons.Default.Shield,
                            ),
                            SegmentOption(
                                key = "beast",
                                label = stringResource(R.string.kavach_beast),
                                icon = Icons.Default.Security,
                            ),
                        ),
                        selectedKey = if (state.isStrictMode) "beast" else "normal",
                        onSelect = { key ->
                            onToggleStrictMode(key == "beast")
                        },
                    )
                    Text(
                        text = if (state.isStrictMode) {
                            stringResource(R.string.kavach_beast_help)
                        } else {
                            stringResource(R.string.kavach_normal_help)
                        },
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = ink.secondaryText,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }

                Spacer(Modifier.height(8.dp))
                EkagraHairline(ink.hairline)
                Spacer(Modifier.height(4.dp))

                // Apps to Block Row
                KavachActionRow(
                    icon = Icons.Default.Apps,
                    title = stringResource(R.string.kavach_apps_to_block),
                    subtitle = if (state.blockedPackages.isEmpty()) {
                        stringResource(R.string.kavach_no_apps_chosen)
                    } else {
                        stringResource(R.string.kavach_apps_selected, state.blockedPackages.size)
                    },
                    onClick = {
                        if (!state.isEnabled && state.blockedPackages.isEmpty()) {
                            pendingEnableAfterAppSelection = true
                            onSetPendingEnableAfterAppSelection(true)
                        }
                        onOpenAppPicker()
                    },
                    trailingContent = {
                        if (state.blockedPackages.isNotEmpty()) {
                            AppIconsPreviewRow(
                                packages = state.blockedPackages,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        }
                    },
                )

                // App Categories Row
                if (onOpenAppCategories != null) {
                    EkagraHairline(ink.hairline)
                    KavachActionRow(
                        icon = Icons.Default.Category,
                        title = stringResource(R.string.kavach_app_categories),
                        subtitle = stringResource(R.string.kavach_app_categories_help),
                        onClick = onOpenAppCategories,
                    )
                }

                // Permissions & Access Row
                EkagraHairline(ink.hairline)
                KavachActionRow(
                    icon = Icons.Default.Lock,
                    title = stringResource(R.string.kavach_permissions_access),
                    subtitle = stringResource(R.string.kavach_ready_count, readyCount, 5),
                    subtitleColor = if (readyCount == 5) Color(0xFF10B981) else Color(0xFFD97706),
                    onClick = {
                        showPermissionCardSheet = true
                    },
                    trailingContent = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            val perms = listOf(hasUsageStats, hasOverlay, hasBatterySaver, hasNotifications, hasNotificationSuppressionAccess)
                            perms.forEach { granted ->
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (granted) Color(0xFF10B981) else ink.hairline),
                                )
                            }
                        }
                    },
                )

                // Kavach Analytics Row
                if (onOpenAnalytics != null) {
                    EkagraHairline(ink.hairline)
                    KavachActionRow(
                        icon = Icons.Default.Analytics,
                        title = stringResource(R.string.kavach_analytics),
                        subtitle = stringResource(R.string.kavach_analytics_help),
                        onClick = onOpenAnalytics,
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }

        // Top notification banner for success/ready states
        AnimatedVisibility(
            visible = state.isEnabled && grantedBannerText != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp, start = 20.dp, end = 20.dp),
        ) {
            grantedBannerText?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF064E3B),
                    border = BorderStroke(1.dp, Color(0xFF059669)),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = msg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFECFDF5),
                        )
                    }
                }
            }
        }

        if (showFooter) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(scheme.background)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onMaybeLater,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, KavachDesign.Primary),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = KavachDesign.Primary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.kavach_not_now),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KavachDesign.Primary,
                    )
                }
                if (state.isEnabled) {
                    Button(
                        onClick = onSave,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KavachDesign.Primary,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.common_save),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }

    if (showPermissionCardSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showPermissionCardSheet = false
                isAutoPermissionFlowActive = false
                if (!requiredPermissionsGranted) {
                    pendingEnableFlow = false
                }
            },
            containerColor = scheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                KavachPermissionDisclosureCard(
                    hasUsageStats = hasUsageStats,
                    hasOverlay = hasOverlay,
                    hasNotifications = hasNotifications,
                    hasNotificationSuppressionAccess = hasNotificationSuppressionAccess,
                    hasBatterySaver = hasBatterySaver,
                    onOpenUsageAccess = {
                        isAutoPermissionFlowActive = true
                        awaitingPermission = PermissionTarget.USAGE_STATS
                        FocusShieldPermissionHelper.openUsageAccessSettings(context)
                    },
                    onOpenOverlay = {
                        isAutoPermissionFlowActive = true
                        awaitingPermission = PermissionTarget.OVERLAY
                        onOpenOverlaySettings()
                    },
                    onOpenNotifications = {
                        requestNotificationPermission()
                    },
                    onOpenNotificationAccess = {
                        awaitingPermission = PermissionTarget.NOTIFICATION_ACCESS
                        FocusShieldPermissionHelper.openNotificationListenerSettings(context)
                    },
                    onOpenBatterySaver = {
                        isAutoPermissionFlowActive = true
                        awaitingPermission = PermissionTarget.BATTERY_SAVER
                        FocusShieldPermissionHelper.openBatterySaverSettings(context)
                    },
                )

                Spacer(Modifier.height(4.dp))

                val allRequiredGranted = KavachActivationReadiness.hasRequiredPermissions(hasUsageStats, hasOverlay)
                Button(
                    onClick = {
                        if (allRequiredGranted && pendingEnableFlow) {
                            finishPermissionFlowAndCheckApps()
                        } else {
                            showPermissionCardSheet = false
                            isAutoPermissionFlowActive = false
                            pendingEnableFlow = false
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (allRequiredGranted) KavachDesign.Primary else scheme.surfaceContainerHighest,
                        contentColor = if (allRequiredGranted) Color.White else scheme.onSurface,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp),
                ) {
                    Text(
                        text = if (allRequiredGranted) stringResource(R.string.common_done) else stringResource(R.string.common_close),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Components for Modern Flat Kavach Design
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun FocusProtectionSwitchCard(
    title: String,
    checked: Boolean,
    icon: ImageVector,
    onToggle: (Boolean) -> Unit,
    onOpenSetup: (() -> Unit)? = null,
) {
    val hero = icon == Icons.Default.Shield
    val surface = if (hero) com.safarparmar.app.ui.theme.RoyalPurple else com.safarparmar.app.ui.theme.RoyalPurpleSoft
    val ink = if (hero) Color.White else com.safarparmar.app.ui.theme.RoyalPurpleInk
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = surface),
        border = BorderStroke(1.dp, com.safarparmar.app.ui.theme.RoyalPurple.copy(alpha = .18f))) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(46.dp).background(if (hero) com.safarparmar.app.ui.theme.RoyalPurpleSoft else Color.White,
                RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = com.safarparmar.app.ui.theme.RoyalPurple, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f).then(if (onOpenSetup != null) Modifier.clickable(onClick = onOpenSetup) else Modifier)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ink)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(6.dp).background(if (checked) com.safarparmar.app.ui.theme.RoyalPurpleDark else ink.copy(alpha = .45f), CircleShape))
                    Text(stringResource(if (checked) R.string.common_on else R.string.common_off),
                        fontSize = 12.sp, color = ink.copy(alpha = .8f))
                }
                if (onOpenSetup != null) Text(stringResource(R.string.youtube_study_mode_configure),
                    fontSize = 12.sp, color = com.safarparmar.app.ui.theme.RoyalPurple)
            }
            Switch(
                checked = checked, onCheckedChange = onToggle,
                modifier = Modifier.semantics { contentDescription = title },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = if (hero) com.safarparmar.app.ui.theme.RoyalPurpleDark else com.safarparmar.app.ui.theme.RoyalPurple,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = com.safarparmar.app.ui.theme.RoyalPurple,
                    uncheckedTrackColor = com.safarparmar.app.ui.theme.RoyalPurpleSoft,
                    uncheckedBorderColor = com.safarparmar.app.ui.theme.RoyalPurple.copy(alpha = .35f),
                ),
            )
        }
    }
}

private data class SegmentOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
private fun KavachSegmentedSelector(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = rememberEkagraInk(onCanvas = false)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                val isSelected = option.key == selectedKey
                val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                val contentColor = KavachDesign.TextMain

                Surface(
                    onClick = { onSelect(option.key) },
                    shape = RoundedCornerShape(10.dp),
                    color = containerColor,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = option.label,
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KavachActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleColor: Color? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = rememberEkagraInk(onCanvas = false)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(KavachDesign.Primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = KavachDesign.Primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink.primaryText,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = subtitleColor ?: ink.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            trailingContent?.invoke()
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = ink.secondaryText.copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AppIconsPreviewRow(
    packages: Set<String>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val previewPackages = remember(packages) { packages.take(4).toList() }
    val remaining = packages.size - previewPackages.size

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        previewPackages.forEach { pkg ->
            val iconDrawable = remember(pkg) {
                runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
            }
            if (iconDrawable != null) {
                Image(
                    bitmap = iconDrawable.toBitmap(width = 48, height = 48).asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(5.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(KavachDesign.Primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Android,
                        contentDescription = null,
                        tint = KavachDesign.Primary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        if (remaining > 0) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(5.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            ) {
                Text(
                    text = "+$remaining",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** Pure profile controls shared with the safe timer guide. */
@Composable
internal fun KavachProfileChoices(alwaysOn: Boolean, onSelect: (String) -> Unit) {
    KavachSegmentedSelector(
        options = listOf(
            SegmentOption(AppUsageMode.FOCUSED, stringResource(R.string.kavach_with_ekagra), Icons.Default.Timer),
            SegmentOption(AppUsageMode.ALWAYS_ON, stringResource(R.string.kavach_always_on), Icons.Default.Timer),
        ),
        selectedKey = if (alwaysOn) AppUsageMode.ALWAYS_ON else AppUsageMode.FOCUSED,
        onSelect = onSelect,
    )
}
