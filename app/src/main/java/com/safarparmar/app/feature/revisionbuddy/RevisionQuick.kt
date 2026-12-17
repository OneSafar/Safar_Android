package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import com.safarparmar.app.ui.theme.isLightBackground
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.performance.LocalMotionPolicy
import java.time.LocalDateTime
import java.time.ZoneId

// ---------- motion ----------

/** Fades and lifts content in when it first appears; `index` staggers siblings. Off when motion is reduced. */
internal fun Modifier.revisionAppear(index: Int = 0): Modifier = composed {
    val reduced = LocalMotionPolicy.current.navigationMillis == 0
    var shown by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        if (shown) 1f else 0f,
        if (reduced) snap() else tween(340, delayMillis = index * 70, easing = FastOutSlowInEasing),
        label = "revisionAppear",
    )
    graphicsLayer { alpha = progress; translationY = (1f - progress) * 20.dp.toPx() }
}

/** Springy shrink while pressed. */
internal fun Modifier.revisionPress(source: MutableInteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalMotionPolicy.current.navigationMillis == 0
    val scale by animateFloatAsState(
        if (pressed) .95f else 1f,
        if (reduced) snap() else tween(110, easing = FastOutSlowInEasing),
        label = "revisionPress",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Pops in from slightly small, for the floating Add button. */
internal fun Modifier.revisionPop(): Modifier = composed {
    val reduced = LocalMotionPolicy.current.navigationMillis == 0
    var shown by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        if (shown) 1f else .85f,
        if (reduced) snap() else tween(260, easing = FastOutSlowInEasing),
        label = "revisionPop",
    )
    graphicsLayer { scaleX = scale; scaleY = scale; alpha = ((scale - .85f) / .15f).coerceIn(0f, 1f) }
}

/** The outlined partner of [RevisionPrimary], with the same press feel. */
@Composable
internal fun RevisionSecondary(label: String, icon: ImageVector? = null, enabled: Boolean = true,
    modifier: Modifier = Modifier, soft: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Button(onClick = onClick, enabled = enabled, style = if (soft) ButtonStyle.Ghost else ButtonStyle.Outlined, interactionSource = source,
        shape = RoundedCornerShape(16.dp), modifier = modifier.revisionPress(source).heightIn(min = 52.dp)
            .then(if (soft) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .45f), RoundedCornerShape(16.dp)) else Modifier)) {
        icon?.let { Icon(it, null, Modifier.size(20.dp)) }
        UiText(label)
    }
}

/** A bell that rings twice when it appears, then rests. Still when motion is reduced. */
@Composable
internal fun revisionBellRing(): androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val angle = remember { androidx.compose.animation.core.Animatable(0f) }
    val reduced = LocalMotionPolicy.current.navigationMillis == 0
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        repeat(2) {
            angle.animateTo(14f, tween(90)); angle.animateTo(-14f, tween(180)); angle.animateTo(0f, tween(90))
        }
    }
    return angle
}

// ---------- reminder setup ----------

internal enum class ReminderBlocker { NOTIFICATIONS, EXACT }

/**
 * The one thing that stops Buddy from working: notifications off, or on-time alarms not allowed.
 * Shown at the top of the list, big enough not to miss.
 */
@Composable
internal fun RevisionReminderSetupCard(blocker: ReminderBlocker, onFix: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val wiggle = revisionBellRing()
    val title = if (blocker == ReminderBlocker.NOTIFICATIONS) R.string.revision_buddy_setup_notifications_title
        else R.string.revision_buddy_setup_exact_title
    val body = if (blocker == ReminderBlocker.NOTIFICATIONS) R.string.revision_buddy_setup_notifications_body
        else R.string.revision_buddy_setup_exact_body
    val action = if (blocker == ReminderBlocker.NOTIFICATIONS) R.string.revision_buddy_setup_notifications_action
        else R.string.revision_buddy_setup_exact_action
    Column(modifier.fillMaxWidth()
        .background(revisionPaper(), RoundedCornerShape(24.dp))
        .border(1.5.dp, scheme.primary.copy(alpha = .35f), RoundedCornerShape(24.dp))
        .padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(52.dp).background(scheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(if (blocker == ReminderBlocker.NOTIFICATIONS) Icons.Default.NotificationsActive else Icons.Default.Alarm,
                    null, tint = scheme.primary,
                    modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = wiggle.value })
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        RevisionPrimary(stringResource(action), modifier = Modifier.fillMaxWidth(), onClick = onFix)
    }
}

// ---------- edit date and time ----------

/** Opens the date picker, then the time picker. There is nothing else to choose. */
@Composable
internal fun RevisionReschedule(row: Revision, onDismiss: () -> Unit, onPick: (Long) -> Unit, onPast: () -> Unit) {
    val context = LocalContext.current
    val dark = !MaterialTheme.colorScheme.background.isLightBackground()
    LaunchedEffect(row.id) {
        // A missed revision starts an hour from now: its old time can no longer be saved.
        val start = revisionDate(row.remindLaterAt ?: row.scheduledAt).takeIf { it.isAfter(LocalDateTime.now()) }
            ?: LocalDateTime.now().plusHours(1)
        showRevisionDatePicker(context, start.toLocalDate(), isDark = dark, onCancel = onDismiss) { date ->
            showRevisionWheelTimePicker(context, start.toLocalTime(), isDark = dark, onCancel = onDismiss) { time ->
                val at = LocalDateTime.of(date, time)
                if (at.isAfter(LocalDateTime.now())) onPick(at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                else onPast()
            }
        }
    }
}
