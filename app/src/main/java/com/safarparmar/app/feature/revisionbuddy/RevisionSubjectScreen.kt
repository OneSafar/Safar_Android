package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.IconButton
import com.safarparmar.app.R
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Different capitalization or accidental spacing should not create duplicate subjects. */
internal fun revisionSubjectKey(subject: String): String =
    subject.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

@Composable
internal fun RevisionSubjectCard(
    revisions: List<Revision>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    allRevisions: List<Revision> = revisions,
) {
    val latest = revisions.maxBy { requireNotNull(it.completedAt) }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoStories, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(latest.subjectName, style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            val completed = allRevisions.count { it.completedAt != null }
            val total = allRevisions.size
            LinearProgressIndicator(progress = { revisionSubjectProgress(allRevisions) }, modifier = Modifier.fillMaxWidth().height(6.dp))
            Text(stringResource(R.string.revision_subject_progress, completed, total),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevisionSubjectScreen(
    subjectKey: String,
    rows: List<Revision>,
    onBack: () -> Unit,
    onOpenRevision: (String) -> Unit,
) {
    val revisions = rows.filter { it.completedAt != null && revisionSubjectKey(it.subject) == subjectKey }
        .sortedByDescending { it.completedAt }
    val subject = revisions.firstOrNull()?.subject?.trim()
        ?: stringResource(R.string.revision_buddy_completed)
    Scaffold(topBar = {
        TopAppBar(title = { Text(subject) }, navigationIcon = {
            IconButton(onClick = onBack, style = ButtonStyle.Ghost) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.revision_buddy_back))
            }
        })
    }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (revisions.isEmpty()) item {
                RevisionEmptyState(stringResource(R.string.revision_buddy_no_completed), finished = true)
            }
            items(revisions, key = { it.id }) { revision ->
                Surface(onClick = { onOpenRevision(revision.id) }, color = MaterialTheme.colorScheme.background) {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.CheckCircleOutline, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(revision.displayTopic, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    revisionDate(requireNotNull(revision.completedAt))
                                        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

internal fun revisionSubjectProgress(rows: List<Revision>): Float =
    if (rows.isEmpty()) 0f else rows.count { it.completedAt != null }.toFloat() / rows.size
