package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
) {
    val latest = revisions.maxBy { requireNotNull(it.completedAt) }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Default.AutoStories, null, Modifier.padding(12.dp).size(26.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(latest.subject.trim(), style = MaterialTheme.typography.titleMedium)
                Text(
                    pluralStringResource(R.plurals.revision_buddy_completed_count, revisions.size, revisions.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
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
                                Text(revision.topic, style = MaterialTheme.typography.titleMedium)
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
