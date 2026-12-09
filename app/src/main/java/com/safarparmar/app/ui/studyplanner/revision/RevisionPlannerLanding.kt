package com.safarparmar.app.ui.studyplanner.revision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Icon
import com.composables.ui.components.IconButton
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.studyplanner.StudyPlan
import com.safarparmar.app.ui.studyplanner.logic.flattenTopics
import com.safarparmar.app.ui.studyplanner.logic.parsePlannerDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevisionPlannerToolbar(title: Int, onBack: () -> Unit, transparent: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    CenterAlignedTopAppBar(
        title = { Text(stringResource(title), fontWeight = if (transparent) FontWeight.Bold else null) },
        navigationIcon = {
            IconButton(onClick = onBack, style = ButtonStyle.Ghost, shape = CircleShape) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = colors.onSurface,
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (transparent) Color.Transparent else colors.surface,
        ),
    )
}

@Composable
internal fun RevisionPlannerLanding(
    savedPlans: List<StudyPlan>,
    loading: Boolean,
    error: String?,
    dark: Boolean,
    onBack: () -> Unit,
    onChooseExam: (NtpcRevisionExam) -> Unit,
    onOpenPlan: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val exams = NtpcRevisionExam.entries.filter { RrbRevisionWindow.isOpen(it) }
    Box(Modifier.fillMaxSize().background(colors.background)) {
        Image(
            painter = painterResource(R.drawable.revision_planner_background),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            colorFilter = if (dark) ColorFilter.tint(colors.background, BlendMode.Multiply) else null,
        )
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = colors.onBackground,
            topBar = { RevisionPlannerToolbar(R.string.revision_planner_nav, onBack, transparent = true) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (exams.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                RevisionLandingHeading(R.string.revision_planner_pick_exam)
                                Text(
                                    stringResource(R.string.revision_planner_ntpc_exam_group),
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        items(exams, key = { it.routeKey }) { exam ->
                            RevisionExamTemplateCard(exam, onClick = { onChooseExam(exam) })
                        }
                    }
                    if (exams.isNotEmpty() || savedPlans.isNotEmpty()) {
                        item {
                            RevisionLandingHeading(
                                R.string.revision_planner_saved,
                                modifier = Modifier.padding(top = if (exams.isEmpty()) 0.dp else 12.dp),
                            )
                        }
                        items(savedPlans, key = { it.id }) { plan ->
                            SavedRevisionPlanCard(plan, onClick = { onOpenPlan(plan.id) })
                        }
                        if (savedPlans.isEmpty() && !loading && error == null) item {
                            Text(
                                stringResource(R.string.revision_plan_no_sources),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    when {
                        loading -> item { CircularProgressIndicator(Modifier.size(26.dp)) }
                        error != null -> item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(error, color = colors.error)
                                Button(onClick = onRetry, style = ButtonStyle.Outlined) {
                                    UiText(stringResource(R.string.revision_plan_retry))
                                }
                            }
                        }
                        exams.isEmpty() && savedPlans.isEmpty() -> item {
                            Text(stringResource(R.string.revision_planner_window_closed))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevisionLandingHeading(title: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(title),
        modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun RevisionExamTemplateCard(exam: NtpcRevisionExam, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val graduate = exam == NtpcRevisionExam.GRADUATE
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.primaryContainer,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.16f)),
    ) {
        Row(
            Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RevisionLandingIcon(
                if (graduate) Icons.Outlined.School else Icons.AutoMirrored.Outlined.MenuBook,
                colors.primary, colors.surface.copy(alpha = .76f),
            )
            Text(
                stringResource(if (graduate) R.string.revision_planner_graduate else R.string.revision_planner_undergraduate),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.primary)
        }
    }
}

@Composable
private fun SavedRevisionPlanCard(plan: StudyPlan, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val progress = remember(plan.subjects) { revisionSubjectProgress(plan.flattenTopics()) }
    val examDate = parsePlannerDate(plan.examDate)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = lerp(colors.surface, colors.secondaryContainer, .32f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.secondary.copy(alpha = .28f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RevisionLandingIcon(Icons.AutoMirrored.Outlined.EventNote, colors.secondary, colors.secondaryContainer)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (examDate != null) Text(
                        stringResource(R.string.revision_plan_exam_on, revisionShortDate(examDate)),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.secondary)
            }
            if (progress.total > 0) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = colors.secondary,
                    trackColor = colors.secondaryContainer,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(
                    stringResource(R.string.planner_ready_topics_done, progress.done, progress.total),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun RevisionLandingIcon(icon: ImageVector, tint: Color, background: Color) {
    Box(
        Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(23.dp), tint = tint)
    }
}
