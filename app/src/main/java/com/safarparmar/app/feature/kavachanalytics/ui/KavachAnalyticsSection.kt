package com.safarparmar.app.feature.kavachanalytics.ui

import com.safarparmar.app.ui.theme.SafarDarkInk
import com.safarparmar.app.ui.theme.SafarDarkMuted
import androidx.compose.ui.platform.LocalLocale

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.safarparmar.app.ui.ekagra.focusshield.KavachCommandSheet as ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import coil.compose.AsyncImage
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safarparmar.app.feature.kavachanalytics.domain.AppCategory
import com.safarparmar.app.feature.kavachanalytics.domain.AppUsageRow
import com.safarparmar.app.feature.kavachanalytics.domain.CategoryTotals
import com.safarparmar.app.feature.kavachanalytics.domain.DataCoverage
import com.safarparmar.app.feature.kavachanalytics.domain.KavachAnalyticsReport
import com.safarparmar.app.feature.kavachanalytics.domain.KavachCategoryFilter
import com.safarparmar.app.feature.kavachanalytics.domain.KavachGranularity
import com.safarparmar.app.feature.kavachanalytics.domain.secondsFor
import com.safarparmar.app.feature.kavachanalytics.domain.KavachSessionOutcome
import com.safarparmar.app.ui.glass.SafarGlassPalette
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.ui.theme.isLightBackground
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Category colours. Only ever used as meaning — a dot, a bar, a number — never as
 * a selection highlight, so a colour on this screen always says "distracting" or
 * "productive" rather than "you tapped this".
 */
internal object KavachCategoryColors {
    fun productive(isLight: Boolean) = if (isLight) Color(0xFF047857) else Color(0xFF4ADE80)
    fun distracting(isLight: Boolean) = if (isLight) Color(0xFFB91C1C) else Color(0xFFF87171)
    fun neutral(isLight: Boolean) = if (isLight) Color(0xFF64748B) else Color(0xFF94A3B8)
    fun unclassified(isLight: Boolean) = if (isLight) Color(0xFFB45309) else Color(0xFFFBBF24)

    fun of(category: AppCategory, isLight: Boolean) = when (category) {
        AppCategory.PRODUCTIVE -> productive(isLight)
        AppCategory.DISTRACTING -> distracting(isLight)
        AppCategory.NEUTRAL -> neutral(isLight)
        AppCategory.UNCLASSIFIED -> unclassified(isLight)
    }

    fun of(filter: KavachCategoryFilter, isLight: Boolean) = when (filter) {
        KavachCategoryFilter.ALL -> if (isLight) SafarGlassPalette.LightTextPrimary else Color.White
        KavachCategoryFilter.DISTRACTING -> distracting(isLight)
        KavachCategoryFilter.PRODUCTIVE -> productive(isLight)
        KavachCategoryFilter.OTHERS -> neutral(isLight)
    }
}

private enum class KavachActivityDetail {
    ATTEMPTS,
    UNLOCKS,
}

/**
 * The Kavach tab of Nishtha Analytics. Free for every signed-in student.
 *
 * Laid out flat rather than as a stack of cards: the numbers are the content, and
 * a border around each one only adds edges to count. One control row is a tab
 * strip, one is chips, and everything below is data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KavachAnalyticsSection(
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit = {},
    viewModel: KavachAnalyticsViewModel = hiltViewModel(),
) {
    com.safarparmar.app.ui.ekagra.focusshield.KavachCommandTheme {

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isLight = MaterialTheme.colorScheme.background.isLightBackground()
    var activityDetail by remember { mutableStateOf<KavachActivityDetail?>(null) }
    var progressPreview by remember { mutableStateOf<KavachStory?>(null) }
    val progress = if (com.safarparmar.app.BuildConfig.SHABDKOSH_ENABLED && !state.isLoading &&
        state.granularity == KavachGranularity.DAILY
    ) {
        val date = state.displayStartDate
        date?.let { day ->
            buildKavachStory(day, LocalDate.now(), state.report?.trend?.singleOrNull(), state.previousDailyUsage)
        }
    } else null
    progressPreview?.let { snapshot ->
        KavachStoryPreview(snapshot, onDismiss = { progressPreview = null })
    }

    DisposableEffect(Unit) {
        viewModel.refresh()
        onDispose { }
    }

    state.appDetail?.let { detail ->
        ModalBottomSheet(
            onDismissRequest = viewModel::closeAppDetail,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            AppDetailSheet(
                detail = detail,
                scopeLabel = state.scope.label,
                seconds = state.secondsOf(detail.row),
                isLight = isLight,
                onSetCategory = { viewModel.setCategory(detail.row.packageName, it, detail.row.appLabel) },
                onToggleBlocked = { viewModel.toggleBlocked(detail.row.packageName) },
            )
        }
    }

    activityDetail?.let { detail ->
        state.report?.let { report ->
            ModalBottomSheet(
                onDismissRequest = { activityDetail = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                KavachActivityDetailSheet(detail, report, isLight)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        GranularityTabs(state.granularity, isLight, viewModel::selectGranularity)
        if (com.safarparmar.app.BuildConfig.SHABDKOSH_ENABLED && !state.isLoading &&
            state.granularity == KavachGranularity.DAILY
        ) {
            if (progress != null) {
                androidx.compose.material3.TextButton(
                    onClick = { progressPreview = progress },
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) { Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.safar_share_progress)) }
            } else {
                Text(
                    androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.safar_story_no_progress),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = secondaryText(isLight),
                )
            }
        }

        val report = state.report
        when {
            state.isLoading && report == null -> LoadingRow(isLight)

            !state.hasUsageAccess && report == null -> EmptyMessage(
                title = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_usage_off),
                body = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_usage_access_body),
                isLight = isLight,
            )

            report == null -> EmptyMessage(
                title = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_no_data),
                body = state.error ?: androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_start_session_body),
                isLight = isLight,
            )

            else -> {
                Spacer(Modifier.height(20.dp))
                SectionHeading(
                    title = if (report.coverage == DataCoverage.COMPLETE) "App usage" else "Measured app usage",
                    subtitle = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_app_time_subtitle),
                    isLight = isLight,
                )
                Spacer(Modifier.height(14.dp))
                PeriodHeader(state, isLight, viewModel::page)
                Spacer(Modifier.height(14.dp))
                ScopeSwitch(state.scope, isLight, viewModel::selectScope)
                Spacer(Modifier.height(18.dp))
                CategoryChips(state.categoryFilter, isLight, viewModel::selectCategory)
                Spacer(Modifier.height(22.dp))
                if (state.granularity == KavachGranularity.DAILY) {
                    DailyBreakdown(state, isLight)
                } else {
                    TrendChart(state, isLight)
                    Spacer(Modifier.height(18.dp))
                    Legend(state, isLight)
                }

                CoverageLine(report, state.hasUsageAccess, isLight)

                if (state.unclassifiedPrompts.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    UncategorisedSection(state.unclassifiedPrompts, isLight) { pkg, category, label ->
                        viewModel.setCategory(pkg, category, label)
                    }
                }

                Spacer(Modifier.height(24.dp))
                AppList(state, isLight, viewModel::setSearchQuery, viewModel::openAppDetail)

                Spacer(Modifier.height(30.dp))
                SectionHeading(
                    title = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_activity),
                    subtitle = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_activity_subtitle),
                    isLight = isLight,
                )
                Spacer(Modifier.height(14.dp))
                HeadlineCounters(report, isLight) { activityDetail = it }

                Spacer(Modifier.height(24.dp))
                FooterLinks(isLight, onNavigate)
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    }
}

@Composable
fun YoutubeInsightsDetailSheet(
    state: KavachAnalyticsUiState,
    isLight: Boolean,
    onSetProductive: (String, Boolean) -> Unit,
) {
    com.safarparmar.app.ui.ekagra.focusshield.KavachCommandTheme {

    val totals = state.youtubeTotals
    val protected = state.scope == KavachScope.DURING_KAVACH
    Column(
        Modifier
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            if (protected) "Viewing while Kavach protected you" else "All measured YouTube viewing",
            color = if (isLight) Color(0xFF64748B) else Color(0xFF94A3B8),
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
        )

        val productiveColor = KavachCategoryColors.productive(isLight)
        val distractingColor = KavachCategoryColors.distracting(isLight)
        val shortsColor = Color(0xFFE11D48)
        val unidentifiedColor = KavachCategoryColors.neutral(isLight)

        val prodSecs = if (protected) totals.protectedProductiveSeconds else totals.productiveSeconds
        val distSecs = if (protected) totals.protectedDistractingSeconds else totals.distractingSeconds
        val shortsSecs = if (protected) totals.protectedShortsSeconds else totals.shortsSeconds
        val unidSecs = if (protected) totals.protectedUnidentifiedSeconds else totals.unidentifiedSeconds
        val totalSecs = prodSecs + distSecs + shortsSecs + unidSecs

        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(120.dp)) {
                if (totalSecs == 0) {
                    drawArc(
                        color = Color.Gray.copy(alpha = 0.2f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else {
                    var currentAngle = -90f
                    val gapAngle = 4f
                    val totalActiveGaps = listOf(prodSecs, distSecs, shortsSecs, unidSecs).count { it > 0 }
                    val totalSweepAngle = 360f - (totalActiveGaps * gapAngle)

                    val parts = listOf(
                        prodSecs to productiveColor,
                        distSecs to distractingColor,
                        shortsSecs to shortsColor,
                        unidSecs to unidentifiedColor
                    ).filter { it.first > 0 }

                    parts.forEach { (secs, color) ->
                        val sweep = (secs.toFloat() / totalSecs) * totalSweepAngle
                        drawArc(
                            color = color,
                            startAngle = currentAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                        )
                        currentAngle += sweep + gapAngle
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    KavachAnalyticsFormat.duration(totalSecs),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText(isLight)
                )
                Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_total), fontSize = 12.sp, color = secondaryText(isLight))
            }
        }

        Spacer(Modifier.height(24.dp))

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth()) {
                LegendStat("Productive", prodSecs, productiveColor, isLight, Modifier.weight(1f))
                LegendStat("Distracting", distSecs, distractingColor, isLight, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth()) {
                LegendStat("Shorts", shortsSecs, shortsColor, isLight, Modifier.weight(1f))
                LegendStat("Unidentified", unidSecs, unidentifiedColor, isLight, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(32.dp))
        Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_daily_trend), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (state.youtubeTrend.isEmpty()) {
            Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_no_youtube_activity), modifier = Modifier.padding(vertical = 12.dp))
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val maxDayTotal = state.youtubeTrend.maxOfOrNull { day ->
                    if (protected) {
                        day.protectedProductiveSeconds + day.protectedDistractingSeconds + day.protectedShortsSeconds + day.protectedUnidentifiedSeconds
                    } else {
                        day.productiveSeconds + day.distractingSeconds + day.shortsSeconds + day.unidentifiedSeconds
                    }
                }?.takeIf { it > 0 } ?: 1

                state.youtubeTrend.forEach { day ->
                    val parts = if (protected) listOf(
                        day.protectedProductiveSeconds to productiveColor,
                        day.protectedDistractingSeconds to distractingColor,
                        day.protectedShortsSeconds to shortsColor,
                        day.protectedUnidentifiedSeconds to unidentifiedColor,
                    ) else listOf(
                        day.productiveSeconds to productiveColor,
                        day.distractingSeconds to distractingColor,
                        day.shortsSeconds to shortsColor,
                        day.unidentifiedSeconds to unidentifiedColor,
                    )
                    val total = parts.sumOf { it.first }
                    Column(
                        modifier = Modifier.width(48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            KavachAnalyticsFormat.duration(total),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText(isLight)
                        )
                        Spacer(Modifier.height(4.dp))

                        val heightFraction = total.toFloat() / maxDayTotal
                        Column(
                            Modifier
                                .width(12.dp)
                                .height(50.dp)
                        ) {
                            Spacer(modifier = Modifier.weight((1f - heightFraction).coerceAtLeast(0.001f)))
                            Column(
                                Modifier
                                    .weight(heightFraction.coerceAtLeast(0.001f))
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isLight) Color(0xFFE2E8F0) else Color(0xFF334155))
                            ) {
                                if (total > 0) {
                                    parts.filter { it.first > 0 }.forEach { (seconds, color) ->
                                        Box(Modifier.weight(seconds.toFloat()).fillMaxWidth().background(color))
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            KavachAnalyticsFormat.axisLabel(day.localDate, state.granularity),
                            fontSize = 10.sp,
                            color = secondaryText(isLight)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))
        Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_productive_channels), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            "Verified channels are shared with SAFAR. Your Productive choices stay on this device.",
            fontSize = 13.sp,
            color = if (isLight) Color(0xFF64748B) else Color(0xFF94A3B8),
            modifier = Modifier.padding(top = 3.dp, bottom = 10.dp),
        )
        if (state.youtubeChannels.isEmpty()) {
            Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_discover_channel), modifier = Modifier.padding(vertical = 18.dp))
        } else {
            Column {
                state.youtubeChannels.forEachIndexed { index, channel ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (channel.isProductive) productiveColor else distractingColor)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(channel.displayName, modifier = Modifier.weight(1f), fontSize = 15.sp)

                        // Duration omitted because it is not available in YoutubeChannelEntity

                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = channel.isProductive,
                            onCheckedChange = { onSetProductive(channel.channelKey, it) },
                        )
                    }
                    if (index < state.youtubeChannels.size - 1) {
                        HorizontalDivider(color = secondaryText(isLight).copy(alpha = 0.1f))
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }

    }
}

// ── Controls ─────────────────────────────────────────────────────────────────

/** Text tabs with an underline. A filled pill per period read as three buttons competing. */
@Composable
private fun GranularityTabs(
    selected: KavachGranularity,
    isLight: Boolean,
    onSelect: (KavachGranularity) -> Unit,
) {
    Row(Modifier.fillMaxWidth()) {
        KavachGranularity.entries.forEach { granularity ->
            val active = granularity == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(granularity) }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    granularity.label,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) primaryText(isLight) else secondaryText(isLight),
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            if (active) primaryText(isLight)
                            else secondaryText(isLight).copy(alpha = 0.12f),
                        ),
                )
            }
        }
    }
}

/** The hero number, on the background rather than boxed in a card. */
@Composable
private fun PeriodHeader(
    state: KavachAnalyticsUiState,
    isLight: Boolean,
    onPage: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onPage(-1) }, enabled = state.canPageBack) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_previous_period),
                tint = if (state.canPageBack) secondaryText(isLight) else secondaryText(isLight).copy(alpha = 0.3f),
            )
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                KavachAnalyticsFormat.duration(state.filteredSeconds),
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText(isLight),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                KavachAnalyticsFormat.periodLabel(
                    state.granularity,
                    state.displayStartDate?.toString() ?: state.startDate,
                    state.displayEndDate?.toString() ?: state.endDate,
                ),
                fontSize = 13.sp,
                color = secondaryText(isLight),
            )
            if (state.hasFuturePlaceholders && state.granularity != KavachGranularity.DAILY) {
                Spacer(Modifier.height(4.dp))
                val measuredThrough = runCatching { LocalDate.parse(state.endDate) }.getOrNull()
                Text(
                    measuredThrough?.let {
                        "Data through ${it.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))}"
                    } ?: "Data through today",
                    fontSize = 11.sp,
                    color = secondaryText(isLight),
                )
            }
            state.deltaPercent?.let { delta ->
                Spacer(Modifier.height(6.dp))
                val down = delta < 0
                val comparisonLabel = when (state.categoryFilter) {
                    KavachCategoryFilter.DISTRACTING -> if (down) "less distraction than previous" else "more distraction than previous"
                    KavachCategoryFilter.PRODUCTIVE -> if (down) "less study time than previous" else "more study time than previous"
                    else -> "vs previous period"
                }
                Text(
                    "${if (down) "↓" else "↑"} ${kotlin.math.abs(delta)}% $comparisonLabel",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    // Less distracting time is good news; less productive time is not.
                    color = when (state.categoryFilter) {
                        KavachCategoryFilter.DISTRACTING ->
                            if (down) KavachCategoryColors.productive(isLight)
                            else KavachCategoryColors.distracting(isLight)
                        KavachCategoryFilter.PRODUCTIVE ->
                            if (down) KavachCategoryColors.distracting(isLight)
                            else KavachCategoryColors.productive(isLight)
                        else -> secondaryText(isLight)
                    },
                )
            }
        }
        IconButton(onClick = { onPage(1) }, enabled = state.canPageForward) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_next_period),
                tint = if (state.canPageForward) secondaryText(isLight) else secondaryText(isLight).copy(alpha = 0.3f),
            )
        }
    }
}

/**
 * A visibly switchable segmented control for the two app-usage scopes.
 */
@Composable
private fun ScopeSwitch(selected: KavachScope, isLight: Boolean, onSelect: (KavachScope) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_screen_time_filter), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = secondaryText(isLight))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(secondaryText(isLight).copy(alpha = 0.10f))
                .padding(3.dp),
        ) {
            KavachScope.entries.forEach { scope ->
                val active = scope == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .then(
                            if (active) Modifier.background(
                                if (isLight) Color.White else MaterialTheme.colorScheme.surfaceVariant,
                            ) else Modifier,
                        )
                        .clickable { onSelect(scope) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        scope.label,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) primaryText(isLight) else secondaryText(isLight),
                    )
                }
            }
        }
    }
}

/** Outline chips. The selected one fills with its own category colour, so the chip says what it means. */
@Composable
private fun CategoryChips(
    selected: KavachCategoryFilter,
    isLight: Boolean,
    onSelect: (KavachCategoryFilter) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        KavachCategoryFilter.entries.forEach { filter ->
            val active = filter == selected
            val accent = KavachCategoryColors.of(filter, isLight)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .then(
                        if (active) Modifier.background(accent.copy(alpha = if (isLight) 0.14f else 0.20f))
                        else Modifier,
                    )
                    .border(
                        width = 1.dp,
                        color = if (active) accent.copy(alpha = 0.7f)
                        else secondaryText(isLight).copy(alpha = 0.25f),
                        shape = RoundedCornerShape(20.dp),
                    )
                    .clickable { onSelect(filter) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    filter.label,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) accent else secondaryText(isLight),
                )
            }
        }
    }
}

// ── Chart ────────────────────────────────────────────────────────────────────

/**
 * A day is a single period, not a seven-day trend. Show its composition directly;
 * Week and Month remain the places where users compare dates.
 */
@Composable
private fun DailyBreakdown(state: KavachAnalyticsUiState, isLight: Boolean) {
    val locale = LocalLocale.current.platformLocale
    val totals = (if (state.scope == KavachScope.ALL_DAY) state.report?.allDay else state.report?.duringKavach)
        ?: CategoryTotals()
    val totalSeconds = totals.totalSeconds
    val dayName = runCatching {
        LocalDate.parse(state.endDate).dayOfWeek.getDisplayName(
            java.time.format.TextStyle.FULL,
            locale,
        )
    }.getOrDefault("Day")

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (isLight) Color(0xFFF8FAFC) else Color(0xFF151A20))
            .border(
                1.dp,
                secondaryText(isLight).copy(alpha = if (isLight) 0.14f else 0.20f),
                RoundedCornerShape(20.dp),
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "$dayName breakdown",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText(isLight),
            )
            Text(
                "How your measured app time was spent",
                fontSize = 11.sp,
                color = secondaryText(isLight),
            )
        }

        DailyCategoryRow(
            label = "Productive",
            seconds = totals.productiveSeconds,
            totalSeconds = totalSeconds,
            color = KavachCategoryColors.productive(isLight),
            isLight = isLight,
        )
        DailyCategoryRow(
            label = "Distracting",
            seconds = totals.distractingSeconds,
            totalSeconds = totalSeconds,
            color = KavachCategoryColors.distracting(isLight),
            isLight = isLight,
        )
        DailyCategoryRow(
            label = "Others",
            seconds = totals.neutralSeconds + totals.unclassifiedSeconds,
            totalSeconds = totalSeconds,
            color = KavachCategoryColors.neutral(isLight),
            isLight = isLight,
        )
    }
}

@Composable
private fun DailyCategoryRow(
    label: String,
    seconds: Int,
    totalSeconds: Int,
    color: Color,
    isLight: Boolean,
) {
    val fraction = if (totalSeconds <= 0) 0f else (seconds.toFloat() / totalSeconds).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 12.sp, color = secondaryText(isLight), modifier = Modifier.weight(1f))
            Text(
                KavachAnalyticsFormat.duration(seconds),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText(isLight),
            )
            Text(
                "  ${KavachAnalyticsFormat.percent(seconds, totalSeconds)}%",
                fontSize = 11.sp,
                color = secondaryText(isLight),
            )
        }
        Box(
            Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                .background(secondaryText(isLight).copy(alpha = 0.12f)),
        ) {
            if (fraction > 0f) {
                Box(
                    Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(color),
                )
            }
        }
    }
}

/**
 * Flat bars against a rounded value axis.
 *
 * When "All apps" is selected each bar is stacked by category rather than drawn in
 * one colour — there is no honest single colour for "all", and the split is the
 * interesting part anyway. A specific chip draws that category alone.
 */
@Composable
private fun TrendChart(state: KavachAnalyticsUiState, isLight: Boolean) {
    val bars = state.chartBars.takeLast(31)
    if (bars.isEmpty()) return

    val filter = state.categoryFilter
    val dataMax = bars.maxOf { it.totals.secondsFor(filter) }
    // Snap the top of the axis to a familiar duration near the visible maximum.
    // A fixed 10-hour scale made a genuine 56-minute day look empty.
    val axisMax = KavachAnalyticsFormat.niceAxisMax(dataMax, state.granularity)
    val gridColor = secondaryText(isLight).copy(alpha = 0.15f)

    val segments = if (filter == KavachCategoryFilter.ALL) {
        listOf(
            KavachCategoryColors.distracting(isLight) to { t: CategoryTotals -> t.distractingSeconds },
            KavachCategoryColors.productive(isLight) to { t: CategoryTotals -> t.productiveSeconds },
            KavachCategoryColors.neutral(isLight) to { t: CategoryTotals -> t.neutralSeconds + t.unclassifiedSeconds },
        )
    } else {
        listOf(KavachCategoryColors.of(filter, isLight) to { t: CategoryTotals -> t.secondsFor(filter) })
    }

    val chartScroll = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(state.granularity, state.startDate, bars.size) {
        if (state.granularity == KavachGranularity.MONTHLY) {
            val measuredDay = runCatching { LocalDate.parse(state.endDate).dayOfMonth }.getOrDefault(1)
            val targetPx = with(density) {
                (30.dp * (measuredDay - 5).coerceAtLeast(0).toFloat()).roundToPx()
            }
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            chartScroll.scrollTo(targetPx.coerceAtMost(chartScroll.maxValue))
        }
    }

    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(
            Modifier.height(136.dp).width(34.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            listOf(axisMax, axisMax / 2, 0).forEach { seconds ->
                Text(
                    KavachAnalyticsFormat.axisValue(seconds),
                    fontSize = 9.sp,
                    color = secondaryText(isLight),
                )
            }
        }
        Spacer(Modifier.width(6.dp))

        BoxWithConstraints(Modifier.weight(1f)) {
            val plotWidth = if (state.granularity == KavachGranularity.MONTHLY) {
                maxOf(maxWidth, 30.dp * bars.size.toFloat())
            } else {
                maxWidth
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(chartScroll),
            ) {
                Box(Modifier.width(plotWidth).height(136.dp)) {
                    Column(
                        Modifier.fillMaxWidth().height(136.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        repeat(3) { Box(Modifier.fillMaxWidth().height(1.dp).background(gridColor)) }
                    }

                    Row(
                        Modifier.fillMaxWidth().height(136.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (bars.size > 12) 3.dp else 6.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        bars.forEach { bar ->
                            // Coverage describes how complete the measurement is. It must
                            // not hide real totals that were successfully collected.
                            val unmeasured = bar.coverage == DataCoverage.UNAVAILABLE &&
                                bar.totals.totalSeconds <= 0
                            Column(
                                Modifier.weight(1f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                when {
                                    bar.isFuture -> Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(gridColor.copy(alpha = 0.45f)),
                                    )
                                    unmeasured -> Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                            .background(gridColor),
                                    )
                                    else -> {
                                        val alpha = if (bar.isFocused) 1f else 0.35f
                                        segments.forEach { (color, extract) ->
                                            val seconds = extract(bar.totals)
                                            if (seconds <= 0) return@forEach
                                            val fraction = (seconds.toFloat() / axisMax).coerceIn(0f, 1f)
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height((120 * fraction).dp.coerceAtLeast(2.dp))
                                                    .background(color.copy(alpha = alpha)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.width(plotWidth),
                    horizontalArrangement = Arrangement.spacedBy(if (bars.size > 12) 3.dp else 6.dp),
                ) {
                    bars.forEach { bar ->
                        Text(
                            KavachAnalyticsFormat.axisLabel(bar.localDate, state.granularity),
                            fontSize = 9.sp,
                            fontWeight = if (bar.isFocused && bars.size <= 12) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                bar.isFuture -> secondaryText(isLight).copy(alpha = 0.35f)
                                bar.isFocused -> primaryText(isLight)
                                else -> secondaryText(isLight)
                            },
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(state: KavachAnalyticsUiState, isLight: Boolean) {
    val totals = (if (state.scope == KavachScope.ALL_DAY) state.report?.allDay else state.report?.duringKavach)
        ?: CategoryTotals()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LegendStat("Distracting", totals.distractingSeconds, KavachCategoryColors.distracting(isLight), isLight, Modifier.weight(1f))
        LegendStat("Productive", totals.productiveSeconds, KavachCategoryColors.productive(isLight), isLight, Modifier.weight(1f))
        LegendStat("Others", totals.neutralSeconds + totals.unclassifiedSeconds, KavachCategoryColors.neutral(isLight), isLight, Modifier.weight(1f))
    }
}

@Composable
private fun LegendStat(
    label: String,
    seconds: Int,
    color: Color,
    isLight: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(label, fontSize = 11.sp, color = secondaryText(isLight))
        }
        Text(
            KavachAnalyticsFormat.duration(seconds),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = primaryText(isLight),
        )
    }
}

/**
 * Missing days are stated in one line. It still has to be said — a blank day is
 * not a day of no phone use — but it is a footnote, not an alarm.
 */
@Composable
private fun CoverageLine(
    report: KavachAnalyticsReport,
    hasUsageAccess: Boolean,
    isLight: Boolean,
) {
    if (report.coverage == DataCoverage.COMPLETE) return
    Spacer(Modifier.height(12.dp))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Info,
            contentDescription = null,
            tint = secondaryText(isLight),
            modifier = Modifier.size(13.dp),
        )
        Text(
            // Worded from what actually happened. A partly-measured day used to read
            // "no days could be measured" while real usage was listed right below it,
            // which makes every other number on the screen look untrustworthy.
            when {
                !hasUsageAccess && report.allDay.totalSeconds <= 0 ->
                    "No usage could be measured here — check that Usage access is on."
                report.allDay.totalSeconds > 0 ->
                    "Some usage may be missing, so this total could be higher."
                report.coverage == DataCoverage.UNAVAILABLE ->
                    "No usage data is available for this day yet."
                report.daysMissingCoverage.size == 1 ->
                    "Some usage may be missing, so this total could be higher."
                else ->
                    "${report.daysMissingCoverage.size} days were only partly measured, " +
                        "so totals may be a little low."
            },
            fontSize = 11.sp,
            color = secondaryText(isLight),
        )
    }
}

/** One mental model: how Kavach helped across every session in the selected period. */
@Composable
private fun HeadlineCounters(
    report: KavachAnalyticsReport,
    isLight: Boolean,
    onOpen: (KavachActivityDetail) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CounterStat("With Ekagra", report.ekagraBlockedAttempts.toString(), isLight, Modifier.weight(1f))
            CounterStat("Always On", report.alwaysOnBlockedAttempts.toString(), isLight, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActivityMetric(
            value = report.blockedAttempts.toString(),
            label = "Blocked app opens",
            helper = "See which apps",
            isLight = isLight,
            modifier = Modifier.weight(1f),
        ) { onOpen(KavachActivityDetail.ATTEMPTS) }
        ActivityMetric(
            value = KavachAnalyticsFormat.duration(report.quickUnlockSeconds),
            label = androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_quick_unlock_time),
            helper = "${report.quickUnlockCount} unlock${if (report.quickUnlockCount == 1) "" else "s"}",
            isLight = isLight,
            modifier = Modifier.weight(1f),
        ) { onOpen(KavachActivityDetail.UNLOCKS) }
        }
    }
}

@Composable
private fun ActivityMetric(
    value: String,
    label: String,
    helper: String,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(secondaryText(isLight).copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = primaryText(isLight))
        Text(helper, fontSize = 9.sp, color = secondaryText(isLight), maxLines = 2)
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String, isLight: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
        Text(subtitle, fontSize = 11.sp, color = secondaryText(isLight))
    }
}

@Composable
private fun CounterStat(label: String, value: String, isLight: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
        Text(label, fontSize = 11.sp, color = secondaryText(isLight))
    }
}

@Composable
private fun KavachActivityDetailSheet(
    detail: KavachActivityDetail,
    report: KavachAnalyticsReport,
    isLight: Boolean,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = 600.dp)
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (detail) {
            KavachActivityDetail.ATTEMPTS -> {
                Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_apps_blocked), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
                Text(
                    "Kavach blocked ${report.blockedAttempts} app open${if (report.blockedAttempts == 1) "" else "s"}: " +
                        "${report.ekagraBlockedAttempts} with Ekagra and ${report.alwaysOnBlockedAttempts} with Always On.",
                    fontSize = 12.sp,
                    color = secondaryText(isLight),
                )
                val rows = report.apps.filter { it.blockedAttempts > 0 }.sortedByDescending { it.blockedAttempts }
                if (rows.isEmpty()) DetailEmpty("No app opens were blocked in this period.", isLight)
                rows.forEach { row ->
                    ActivityAppRow(
                        row,
                        "${row.blockedAttempts} blocked open${if (row.blockedAttempts == 1) "" else "s"}",
                        isLight,
                    )
                }
            }

            KavachActivityDetail.UNLOCKS -> {
                Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_quick_unlock_time), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
                Text(
                    "You spent ${KavachAnalyticsFormat.duration(report.quickUnlockSeconds)} in " +
                        "${report.quickUnlockCount} Quick Unlock${if (report.quickUnlockCount == 1) "" else "s"}.",
                    fontSize = 12.sp,
                    color = secondaryText(isLight),
                )
                val rows = report.apps.filter { it.quickUnlockCount > 0 }.sortedByDescending { it.quickUnlockCount }
                if (rows.isEmpty()) DetailEmpty("No Quick Unlocks in this period.", isLight)
                rows.forEach { row -> ActivityAppRow(row, "${row.quickUnlockCount} used", isLight) }
            }
        }
    }
}

@Composable
private fun ActivityAppRow(row: AppUsageRow, trailing: String, isLight: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(row.packageName, row.appLabel, row.category, isLight, size = 34.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            row.appLabel,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = primaryText(isLight),
            modifier = Modifier.weight(1f),
        )
        Text(trailing, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = primaryText(isLight))
    }
}

@Composable
private fun DetailEmpty(message: String, isLight: Boolean) {
    Text(
        message,
        fontSize = 13.sp,
        color = secondaryText(isLight),
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

// ── Lists ────────────────────────────────────────────────────────────────────

@Composable
private fun AppIcon(
    packageName: String,
    appLabel: String,
    category: AppCategory,
    isLight: Boolean,
    size: Dp = 38.dp,
    showCategoryDot: Boolean = true,
) {
    val context = LocalContext.current
    val iconDrawable = remember(packageName) {
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        if (iconDrawable != null) {
            AsyncImage(
                model = iconDrawable,
                contentDescription = appLabel,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(secondaryText(isLight).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Apps,
                    contentDescription = null,
                    tint = secondaryText(isLight),
                    modifier = Modifier.size(size * 0.55f),
                )
            }
        }

        if (showCategoryDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.28f)
                    .clip(CircleShape)
                    .background(KavachCategoryColors.of(category, isLight))
                    .border(1.5.dp, if (isLight) Color.White else Color.Black, CircleShape),
            )
        }
    }
}

@Composable
private fun AppList(
    state: KavachAnalyticsUiState,
    isLight: Boolean,
    onSearch: (String) -> Unit,
    onOpen: (AppUsageRow) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearch,
            singleLine = true,
            placeholder = { Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_search_apps), fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))

        val rows = state.filteredApps.take(40)
        if (rows.isEmpty()) {
            Text(
                "No apps in this category for this period.",
                fontSize = 13.sp,
                color = secondaryText(isLight),
                modifier = Modifier.padding(vertical = 20.dp),
            )
            return@Column
        }

        rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpen(row) }
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    packageName = row.packageName,
                    appLabel = row.appLabel,
                    category = row.category,
                    isLight = isLight,
                    size = 38.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(row.appLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = primaryText(isLight))
                    Text(
                        row.usageLabel(state.categoryFilter, state.scope == KavachScope.DURING_KAVACH),
                        fontSize = 11.sp,
                        color = KavachCategoryColors.of(row.category, isLight),
                    )
                }
                Text(
                    KavachAnalyticsFormat.duration(state.secondsOf(row)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryText(isLight),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = secondaryText(isLight).copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(secondaryText(isLight).copy(alpha = 0.10f)))
        }
    }
}

@Composable
private fun UncategorisedSection(
    rows: List<AppUsageRow>,
    isLight: Boolean,
    onClassify: (String, AppCategory, String?) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_uncategorised_time), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
        Text(
            "SAFAR doesn't guess. Tell it what these are and this time joins your split — " +
                "including the days already shown above.",
            fontSize = 12.sp,
            color = secondaryText(isLight),
        )
        rows.forEach { row ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        packageName = row.packageName,
                        appLabel = row.appLabel,
                        category = row.category,
                        isLight = isLight,
                        size = 30.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(row.appLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = primaryText(isLight), modifier = Modifier.weight(1f))
                    Text(
                        KavachAnalyticsFormat.duration(row.allDaySeconds),
                        fontSize = 12.sp,
                        color = secondaryText(isLight),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AppCategory.PRODUCTIVE to "Productive",
                        AppCategory.DISTRACTING to "Distracting",
                        AppCategory.NEUTRAL to "Neutral",
                    ).forEach { (category, label) ->
                        OutlineChip(label, KavachCategoryColors.of(category, isLight), isLight) {
                            onClassify(row.packageName, category, row.appLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionHistory(report: KavachAnalyticsReport, isLight: Boolean) {
    val sessions = report.sessions.take(10)
    if (sessions.isEmpty()) return

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_recent_sessions), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
        sessions.forEach { session ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        KavachAnalyticsFormat.sessionLabel(session.startedAtMs),
                        fontSize = 13.sp,
                        color = primaryText(isLight),
                    )
                    Text(
                        "${KavachAnalyticsFormat.duration(session.actualSeconds)} · " +
                            "${session.blockedAttempts} attempts stopped · ${session.quickUnlockCount} temporary unlocks",
                        fontSize = 11.sp,
                        color = secondaryText(isLight),
                    )
                }
                Text(
                    KavachAnalyticsFormat.outcomeLabel(session.outcome),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (session.outcome == KavachSessionOutcome.COMPLETED) {
                        KavachCategoryColors.productive(isLight)
                    } else {
                        secondaryText(isLight)
                    },
                )
            }
        }
    }
}

@Composable
private fun FooterLinks(isLight: Boolean, onNavigate: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onNavigate(Routes.KAVACH_APP_CATEGORIES) }
                .padding(vertical = 8.dp, horizontal = 6.dp),
        ) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = secondaryText(isLight), modifier = Modifier.size(18.dp))
            Text(
                "Edit app categories",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText(isLight),
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = secondaryText(isLight),
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            "The record of which app you opened and when stays on this phone. Only daily totals " +
                "and session summaries sync to your account.",
            fontSize = 11.sp,
            color = secondaryText(isLight).copy(alpha = 0.8f),
        )
    }
}

// ── App detail ───────────────────────────────────────────────────────────────

@Composable
private fun AppDetailSheet(
    detail: KavachAppDetail,
    scopeLabel: String,
    seconds: Int,
    isLight: Boolean,
    onSetCategory: (AppCategory) -> Unit,
    onToggleBlocked: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = 600.dp)
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            AppIcon(
                packageName = detail.row.packageName,
                appLabel = detail.row.appLabel,
                category = detail.row.category,
                isLight = isLight,
                size = 52.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(detail.row.appLabel, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
            Spacer(Modifier.height(6.dp))
            Text(
                KavachAnalyticsFormat.duration(seconds),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText(isLight),
            )
            Text(scopeLabel, fontSize = 11.sp, color = secondaryText(isLight))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CounterStat("Blocked opens", detail.row.blockedAttempts.toString(), isLight, Modifier.weight(1f))
            CounterStat("Quick Unlocks", detail.row.quickUnlockCount.toString(), isLight, Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (detail.row.packageName == "com.google.android.youtube") "Category when YouTube Focus is off" else "Usage category",
                fontSize = 13.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    AppCategory.PRODUCTIVE to "Productive",
                    AppCategory.DISTRACTING to "Distracting",
                    AppCategory.NEUTRAL to "Neutral",
                ).forEach { (category, label) ->
                    OutlineChip(
                        label = label,
                        accent = KavachCategoryColors.of(category, isLight),
                        isLight = isLight,
                        selected = detail.row.category == category,
                    ) { onSetCategory(category) }
                }
            }
        }

        // The reference app can only offer "add a limit" here. Kavach already blocks
        // apps, so the analytics row and the block list are one decision.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_block_during), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = primaryText(isLight))
                Text(
                    "Hides this app while a Kavach session is running.",
                    fontSize = 11.sp,
                    color = secondaryText(isLight),
                )
            }
            Switch(checked = detail.isBlockedInKavach, onCheckedChange = { onToggleBlocked() })
        }
    }
}

// ── Shared bits ──────────────────────────────────────────────────────────────

@Composable
internal fun OutlineChip(
    label: String,
    accent: Color,
    isLight: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .then(if (selected) Modifier.background(accent.copy(alpha = if (isLight) 0.14f else 0.20f)) else Modifier)
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.7f) else secondaryText(isLight).copy(alpha = 0.25f),
                RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accent else secondaryText(isLight),
        )
    }
}

@Composable
private fun LoadingRow(isLight: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(androidx.compose.ui.res.stringResource(com.safarparmar.app.R.string.kavach_reading_app_time), fontSize = 13.sp, color = secondaryText(isLight))
    }
}

@Composable
private fun EmptyMessage(title: String, body: String, isLight: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = primaryText(isLight))
        Text(body, fontSize = 13.sp, color = secondaryText(isLight), textAlign = TextAlign.Center)
    }
}

internal fun primaryText(isLight: Boolean) =
    if (isLight) Color(0xFF241544) else SafarDarkInk

internal fun secondaryText(isLight: Boolean) =
    if (isLight) Color(0xFF75616F) else SafarDarkMuted
