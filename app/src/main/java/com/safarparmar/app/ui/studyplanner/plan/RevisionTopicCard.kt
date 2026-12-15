package com.safarparmar.app.ui.studyplanner.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.safarparmar.app.R
import com.safarparmar.app.ui.studyplanner.components.PlannerOverflowMenu
import com.safarparmar.app.ui.studyplanner.components.PlannerOverflowMenuItem
import com.safarparmar.app.ui.studyplanner.logic.PlannerReview
import com.safarparmar.app.ui.studyplanner.logic.readableDate

@Composable
internal fun ReviewRow(
    review: PlannerReview,
    detail: String,
    enabled: Boolean,
    completed: Boolean = false,
    primaryAction: (() -> Unit)? = null,
    onMove: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(review.ref.topic.name, style = MaterialTheme.typography.titleSmall)
            Text(
                review.ref.subject.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (completed) Text(stringResource(R.string.planner_review_scheduled_on, readableDate(review.date)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (primaryAction != null) {
            if (completed) {
                TextButton(enabled = enabled, onClick = primaryAction) { Text(stringResource(R.string.planner_review_undo)) }
            } else {
                Button(enabled = enabled, onClick = primaryAction) { Text(stringResource(R.string.common_done)) }
            }
        }
        if (onMove != null && onRemove != null) {
            Box {
                IconButton(enabled = enabled, onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.planner_review_options, review.ref.topic.name))
                }
                PlannerOverflowMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                    PlannerOverflowMenuItem(stringResource(R.string.planner_move_review)) {
                        menuOpen = false
                        onMove()
                    }
                    PlannerOverflowMenuItem(stringResource(R.string.planner_remove_review), destructive = true) {
                        menuOpen = false
                        onRemove()
                    }
                }
            }
        }
    }
    PlanHairline(alpha = 0.6f)
}
