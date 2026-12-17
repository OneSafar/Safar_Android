package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.window.DialogProperties
import com.safarparmar.app.R
import com.safarparmar.app.ui.components.popups.SafarDialog

/** Compact introduction over the real revision list, with an overlapping Titli companion. */
@Composable
internal fun RevisionIntro(onDismiss: () -> Unit, onAdd: () -> Unit) {
    SafarDialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false), fullScreen = true) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val originalDim = window?.attributes?.dimAmount
            if (originalDim != null) window?.setDimAmount((originalDim + .10f).coerceAtMost(1f))
            onDispose { if (originalDim != null) window?.setDimAmount(originalDim) }
        }
        val mascotSize = 128.dp * 1.20f
        val overlap = mascotSize / 2
        BoxWithConstraints(Modifier.widthIn(max = 480.dp).fillMaxWidth(.92f).padding(vertical = 16.dp)) {
            val cardLimit = (maxHeight - overlap).coerceAtLeast(1.dp)
            // Space is reserved outside the rounded Surface rather than clipping the mascot.
            Box(Modifier.fillMaxWidth()) {
                Surface(modifier = Modifier.padding(top = overlap).fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 12.dp) {
                    Column(Modifier.heightIn(max = cardLimit).layout { measurable, constraints ->
                        // Reserve equal breathing room above and below without stretching text.
                        val child = measurable.measure(constraints.copy(minHeight = 0,
                            maxHeight = (constraints.maxHeight / 1.10f).toInt()))
                        val height = constraints.constrainHeight((child.height * 1.10f).roundToInt())
                        layout(child.width, height) { child.placeRelative(0, (height - child.height) / 2) }
                    }.padding(horizontal = 24.dp).padding(top = overlap + 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text(stringResource(R.string.revision_buddy_title), Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.revision_buddy_intro_title),
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.revision_buddy_intro_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val steps = listOf(
                                Icons.Default.Add to R.string.revision_buddy_intro_step1,
                                Icons.Default.NotificationsActive to R.string.revision_buddy_intro_step2,
                                Icons.Default.CheckCircle to R.string.revision_buddy_intro_step3,
                                Icons.Default.Update to R.string.revision_buddy_intro_step4,
                            )
                            Column {
                                steps.forEachIndexed { index, (icon, label) ->
                                    IntroStep(icon, label, last = index == steps.lastIndex)
                                }
                            }
                        }
                        RevisionPrimary(stringResource(R.string.revision_buddy_add),
                            modifier = Modifier.fillMaxWidth(), icon = Icons.Default.Add, onClick = onAdd)
                    }
                }
                RevisionBuddyMascot(size = mascotSize, modifier = Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

/** One setup step: icon on a connected line, and a few words. */
@Composable
private fun IntroStep(icon: ImageVector, label: Int, last: Boolean) {
    val line = MaterialTheme.colorScheme.primary.copy(alpha = .25f)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            if (!last) Box(Modifier.width(2.dp).weight(1f).heightIn(min = 14.dp).background(line))
        }
        Text(stringResource(label), Modifier.padding(top = 12.dp, bottom = if (last) 0.dp else 18.dp),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}
