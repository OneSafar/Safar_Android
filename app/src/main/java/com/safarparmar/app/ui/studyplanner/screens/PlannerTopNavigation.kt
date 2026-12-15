package com.safarparmar.app.ui.studyplanner.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.safarparmar.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.ui.components.Icon
import com.composables.ui.components.Tab
import com.composables.ui.components.TabList
import com.composables.ui.components.Tabs
import com.composables.ui.components.Text
import com.safarparmar.app.domain.model.studyplanner.PlannerSection
import com.safarparmar.app.ui.studyplanner.components.PlannerFlatColors
import com.safarparmar.app.ui.theme.LocalSafarComposablesAccent
import com.safarparmar.app.ui.theme.SafarComposablesTheme

internal data class PlannerDestination(
    val section: PlannerSection,
    val icon: ImageVector,
    val label: Int,
)

internal fun plannerDestinations(showRevisions: Boolean) = buildList {
    add(PlannerDestination(PlannerSection.YOUR_EXAMS, Icons.Default.School, R.string.planner_warm_exams))
    add(PlannerDestination(PlannerSection.PLAN, Icons.Default.Today, R.string.planner_warm_today))
    if (showRevisions) add(PlannerDestination(PlannerSection.REVISION, Icons.Default.Refresh, R.string.planner_revisions_tab))
    add(PlannerDestination(PlannerSection.SYLLABUS, Icons.AutoMirrored.Filled.FactCheck, R.string.planner_warm_syllabus))
    add(PlannerDestination(PlannerSection.CALENDAR, Icons.Default.CalendarMonth, R.string.planner_warm_calendar))
    add(PlannerDestination(PlannerSection.INSIGHTS, Icons.Default.Insights, R.string.planner_warm_progress))
}

@Composable
internal fun PlannerTopNavigation(
    selected: PlannerSection,
    showRevisions: Boolean = false,
    onSelect: (PlannerSection) -> Unit,
) {
    val destinations = plannerDestinations(showRevisions)
    Row(Modifier.fillMaxWidth().heightIn(min = 61.6.dp).padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(stringResource(R.string.nav_study_planner), modifier = Modifier.weight(1f), fontSize = 20.7.sp,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        CompositionLocalProvider(LocalSafarComposablesAccent provides PlannerFlatColors.PrimaryAccent) {
            SafarComposablesTheme {
                Tabs(selectedTab = selected, onSelectedTabChange = onSelect, orderedTabs = destinations.map { it.section },
                    modifier = Modifier.weight(3.5f)) {
                    TabList(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        dividerColor = androidx.compose.ui.graphics.Color.Transparent) {
                        destinations.forEach { (section, icon, label) ->
                            val color = if (selected == section) PlannerFlatColors.PrimaryAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            Tab(key = section, activateOnFocus = false,
                                modifier = Modifier.heightIn(min = 52.8.dp).padding(horizontal = 4.dp)
                                    .background(
                                        if (selected == section) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                        RoundedCornerShape(18.dp),
                                    ),
                                icon = { Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(23.dp)) },
                                text = { Text(stringResource(label), color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.95.sp) })
                        }
                    }
                }
            }
        }
    }
}
