package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.IconButton
import com.safarparmar.app.R
import com.safarparmar.app.performance.LocalMotionPolicy

/** First-visit screen: what Revision Buddy does, before the student sees the list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RevisionIntro(hasRevisions: Boolean, onBack: () -> Unit, onStart: () -> Unit, onAdd: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.revision_buddy_title)) }, navigationIcon = {
            IconButton(onClick = onBack, style = ButtonStyle.Ghost) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.revision_buddy_back))
            }
        })
    }, bottomBar = {
        Surface {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RevisionPrimary(stringResource(R.string.revision_buddy_add), modifier = Modifier.fillMaxWidth().revisionPop(),
                    icon = Icons.Default.Add, onClick = onAdd)
                // A first-time user has nothing to see yet, so this only appears once they do.
                if (hasRevisions) com.composables.ui.components.Button(onClick = onStart, style = ButtonStyle.Ghost,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    com.composables.ui.components.Text(stringResource(R.string.revision_buddy_intro_skip))
                }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(Modifier.revisionAppear(0)) { RevisionIntroArt() }
            Column(Modifier.revisionAppear(1), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.revision_buddy_intro_title), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.revision_buddy_intro_body), style = MaterialTheme.typography.bodyLarge,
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
                    Box(Modifier.revisionAppear(index + 2)) { IntroStep(icon, label, last = index == steps.lastIndex) }
                }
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

/** Two stacked revision tickets with a ringing bell and a tick: the whole feature in one picture. */
@Composable
private fun RevisionIntroArt() {
    val scheme = MaterialTheme.colorScheme
    val bell = revisionBellRing()
    Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.surface)))
        .clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        // Front ticket.
        Row(Modifier.width(236.dp).height(110.dp).offset(x = 28.dp, y = 16.dp).clip(RevisionTicketShape)
            .background(revisionPaper())) {
            Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                Text(stringResource(R.string.revision_buddy_intro_sample_topic), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.revision_buddy_intro_sample_subject), style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant)
            }
            Column(Modifier.width(84.dp).fillMaxHeight().background(revisionGradient()).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Default.CalendarToday, null, Modifier.size(14.dp), tint = scheme.onPrimary)
                Text(stringResource(R.string.revision_buddy_intro_sample_time), style = MaterialTheme.typography.labelLarge,
                    color = scheme.onPrimary, textAlign = TextAlign.Center)
            }
        }

        // Ringing bell with its "30 min before" label.
        Column(Modifier.align(Alignment.TopStart).padding(start = 22.dp, top = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(52.dp).background(scheme.surface, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.NotificationsActive, null, tint = scheme.primary,
                    modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = bell.value })
            }
            Surface(color = scheme.surface, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                Text(stringResource(R.string.revision_buddy_intro_sample_nudge), Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall, color = scheme.primary)
            }
        }

        // Done tick.
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 20.dp).size(46.dp)
            .background(scheme.tertiary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Check, null, tint = scheme.onTertiary, modifier = Modifier.size(26.dp))
        }
        // Book, bottom-left of the tickets.
        Box(Modifier.align(Alignment.BottomStart).padding(start = 26.dp, bottom = 22.dp).size(38.dp)
            .background(scheme.surface, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.AutoStories, null, tint = scheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}
