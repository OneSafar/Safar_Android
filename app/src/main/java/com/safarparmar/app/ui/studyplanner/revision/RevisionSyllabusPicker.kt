package com.safarparmar.app.ui.studyplanner.revision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import com.safarparmar.app.ui.studyplanner.logic.readableDate
import java.time.LocalDate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

internal const val REVISION_PICKER_PAGE_SIZE = 9

@Composable
internal fun revisionSubjectLabel(subject: String, ntpc: Boolean): String {
    if (!ntpc) return subject
    return when (subject) {
        "General Intelligence and Reasoning", "General Intelligence & Reasoning" -> stringResource(R.string.revision_plan_reasoning)
        "General Awareness - Static GK" -> stringResource(R.string.revision_plan_static_gk)
        else -> subject
    }
}

internal fun revisionSubjectIcon(subject: String): ImageVector = when {
    subject.contains("math", ignoreCase = true) -> Icons.Outlined.Calculate
    subject.contains("reasoning", ignoreCase = true) -> Icons.Outlined.Psychology
    subject.contains("science", ignoreCase = true) -> Icons.Outlined.Science
    subject.contains("awareness", ignoreCase = true) || subject.contains("affairs", ignoreCase = true) -> Icons.Outlined.Public
    else -> Icons.AutoMirrored.Outlined.MenuBook
}

@Composable
internal fun revisionSubjectAccent(subject: String): Color = when {
    subject.contains("math", ignoreCase = true) -> MaterialTheme.colorScheme.primary
    subject.contains("reason", ignoreCase = true) || subject.contains("intelligence", ignoreCase = true) ->
        MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.secondary
}

@Composable
internal fun RevisionPickerCard(
    title: String,
    detail: String,
    icon: ImageVector,
    hasSelection: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(
            accent.copy(alpha = if (hasSelection) 0.85f else 0.6f),
            accent.copy(alpha = 0.2f),
        ))),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp).heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(42.dp).clip(MaterialTheme.shapes.medium)
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.08f)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(23.dp), tint = accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = accent,
            )
        }
    }
}

@Composable
internal fun RevisionSyllabusPicker(
    subjectLabel: String,
    accent: Color,
    chapters: Map<String, List<RevisionTopic>>,
    chapter: String?,
    selected: Set<RevisionTopic>,
    studyDay: LocalDate?,
    studyDates: Map<RevisionTopic, LocalDate>,
    page: Int,
    editing: Boolean,
    onRenameChapter: () -> Unit,
    onRemoveChapter: () -> Unit,
    onRenameTopic: (RevisionTopic) -> Unit,
    onRemoveTopic: (RevisionTopic) -> Unit,
    onOpenChapter: (String) -> Unit,
    onToggleTopic: (RevisionTopic) -> Unit,
    onSetChapterSelected: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val chapterTopics = chapters[chapter].orEmpty()
    val selectedCount = chapterTopics.count(selected::contains)
    val first = page * REVISION_PICKER_PAGE_SIZE
    val visibleChapters = remember(chapters, page) { chapters.entries.drop(first).take(REVISION_PICKER_PAGE_SIZE) }
    key(subjectLabel, chapter, page) {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(start = 20.dp, top = 2.dp, end = 20.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        chapter ?: subjectLabel,
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    studyDay?.let {
                        Text(readableDate(it.toString()), style = MaterialTheme.typography.labelLarge, color = accent)
                    }
                    Text(
                        if (chapter != null) subjectLabel else stringResource(R.string.revision_plan_choose_chapter),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            if (chapter == null) {
                items(visibleChapters, key = { it.key }) { (name, topics) ->
                    val count = topics.count(selected::contains)
                    RevisionPickerCard(
                        title = name,
                        detail = if (count > 0) {
                            stringResource(R.string.revision_plan_picked_from_chapter, count, topics.size)
                        } else pluralStringResource(R.plurals.revision_plan_day_topics, topics.size, topics.size),
                        icon = when {
                            name.startsWith("Non-Verbal", ignoreCase = true) -> Icons.Outlined.ViewInAr
                            name.startsWith("Logical", ignoreCase = true) -> Icons.Outlined.Psychology
                            else -> Icons.AutoMirrored.Outlined.MenuBook
                        },
                        hasSelection = count > 0,
                        accent = accent,
                        onClick = { onOpenChapter(name) },
                    )
                }
            } else {
                item {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (editing) {
                            Button(onClick = onRenameChapter, style = ButtonStyle.Ghost, contentColor = colors.primary) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                UiText(stringResource(R.string.revision_plan_rename_chapter))
                            }
                            IconButton(onClick = onRemoveChapter, style = ButtonStyle.Ghost, contentColor = colors.error) {
                                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.revision_plan_remove_chapter))
                            }
                        } else {
                            Text(
                                stringResource(R.string.revision_plan_picked_from_chapter, selectedCount, chapterTopics.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val allSelected = selectedCount == chapterTopics.size
                            Button(
                                onClick = { onSetChapterSelected(!allSelected) },
                                style = ButtonStyle.Ghost,
                                contentColor = colors.primary,
                            ) {
                                UiText(stringResource(if (allSelected) R.string.revision_plan_clear_all else R.string.revision_plan_add_chapter_to_day))
                            }
                        }
                    }
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colors.surface,
                        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(accent.copy(alpha = 0.6f), accent.copy(alpha = 0.2f)))),
                    ) {
                        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
                            chapterTopics.drop(first).take(REVISION_PICKER_PAGE_SIZE).forEachIndexed { index, topic ->
                                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = colors.outlineVariant)
                                RevisionPickerTopicRow(
                                    topic = topic,
                                    checked = topic in selected,
                                    accent = accent,
                                    assignedElsewhere = studyDates[topic]?.takeIf { it != studyDay },
                                    editing = editing,
                                    onToggle = { onToggleTopic(topic) },
                                    onRename = { onRenameTopic(topic) },
                                    onRemove = { onRemoveTopic(topic) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevisionPickerTopicRow(
    topic: RevisionTopic,
    checked: Boolean,
    accent: Color,
    assignedElsewhere: LocalDate?,
    editing: Boolean,
    onToggle: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val action = if (editing) Modifier.clickable(role = Role.Button, onClick = onRename)
        else Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).then(action).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (editing) Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.primary)
        Column(Modifier.weight(1f).padding(vertical = 7.dp)) {
            Text(topic.name, style = MaterialTheme.typography.bodyMedium)
            assignedElsewhere?.let {
                Text(
                    stringResource(R.string.revision_plan_assigned_elsewhere, readableDate(it.toString())),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (editing) {
            IconButton(onClick = onRemove, style = ButtonStyle.Ghost, contentColor = colors.error) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.revision_plan_remove_topic, topic.name))
            }
        } else {
            Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.size(22.dp), colors = CheckboxDefaults.colors(checkedColor = accent))
        }
    }
}

@Composable
internal fun RevisionPickerPagination(page: Int, total: Int, onPageChange: (Int) -> Unit) {
    if (total <= REVISION_PICKER_PAGE_SIZE) return
    val first = page * REVISION_PICKER_PAGE_SIZE + 1
    val last = minOf(first + REVISION_PICKER_PAGE_SIZE - 1, total)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        IconButton(onClick = { onPageChange(page - 1) }, enabled = page > 0, style = ButtonStyle.Outlined, shape = CircleShape) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.revision_plan_previous_page))
        }
        Text(stringResource(R.string.revision_plan_picker_page, first, last, total), style = MaterialTheme.typography.labelMedium)
        IconButton(onClick = { onPageChange(page + 1) }, enabled = last < total, style = ButtonStyle.Outlined, shape = CircleShape) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.revision_plan_next_page))
        }
    }
}
