package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R
import com.safarparmar.app.performance.LocalMotionPolicy
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal val RevisionTicketShape = object : Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): Outline {
        val radius = with(density) { 24.dp.toPx() }.coerceAtMost(size.height / 4)
        val cut = with(density) { 9.dp.toPx() }
        return Outline.Generic(Path().apply {
            fillType = PathFillType.EvenOdd
            addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(radius)))
            addOval(Rect(-cut, size.height * .5f - cut, cut, size.height * .5f + cut))
            addOval(Rect(size.width - cut, size.height * .5f - cut, size.width + cut, size.height * .5f + cut))
        })
    }
}

@Composable
internal fun revisionPaper(): Brush {
    val scheme = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(scheme.surface, scheme.primaryContainer.copy(alpha = .5f)))
}

@Composable
internal fun revisionGradient() = Brush.linearGradient(listOf(
    MaterialTheme.colorScheme.primary.copy(alpha = .86f),
    MaterialTheme.colorScheme.primary,
))

@Composable
internal fun RevisionPrimary(label: String, enabled: Boolean = true, modifier: Modifier = Modifier,
    icon: ImageVector? = null, solid: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Button(onClick = onClick, enabled = enabled, style = ButtonStyle.Ghost,
        interactionSource = source, contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.revisionPress(source)
            .heightIn(min = 52.dp).then(if (solid) Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                else Modifier.background(revisionGradient(), RoundedCornerShape(16.dp)))) {
        icon?.let {
            com.composables.ui.components.Icon(it, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        UiText(label)
    }
}

internal fun revisionDate(at: Long): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault())

@Composable
internal fun RevisionTicket(
    row: Revision,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    expired: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val date = revisionDate(row.remindLaterAt ?: row.scheduledAt)
    val day = when (date.toLocalDate()) {
        LocalDate.now() -> stringResource(R.string.revision_buddy_today)
        LocalDate.now().plusDays(1) -> stringResource(R.string.revision_buddy_tomorrow)
        else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT))
    }
    // A missed ticket stays plain; one red word says what happened.
    val onStub = if (expired) scheme.onSurfaceVariant else scheme.onPrimary
    Row(modifier.fillMaxWidth().clip(RevisionTicketShape).background(revisionPaper())
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .height(IntrinsicSize.Min).heightIn(min = 128.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(22.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(row.subjectName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (row.topic.isNotBlank()) Text(row.topic, style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                if (row.voiceNote != null) Icon(Icons.Default.Mic, stringResource(R.string.revision_buddy_voice_play),
                    tint = scheme.primary, modifier = Modifier.size(16.dp))
            }
            if (expired) Text(stringResource(R.string.revision_buddy_expired), style = MaterialTheme.typography.labelLarge,
                color = scheme.error, modifier = Modifier.padding(top = 6.dp))
        }
        Column(Modifier.width(118.dp).fillMaxHeight()
            .then(if (expired) Modifier.background(scheme.surfaceVariant) else Modifier.background(revisionGradient()))
            .padding(horizontal = 12.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
            Text(day, style = MaterialTheme.typography.labelMedium, color = onStub)
            val twentyFourHour = android.text.format.DateFormat.is24HourFormat(context)
            Text(date.format(DateTimeFormatter.ofPattern(if (twentyFourHour) "HH:mm" else "h:mm")),
                fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = onStub, maxLines = 1)
            if (!twentyFourHour) Text(date.format(DateTimeFormatter.ofPattern("a")),
                style = MaterialTheme.typography.labelMedium, color = onStub)
        }
    }
}

@Composable
internal fun RevisionCompletion() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val duration = LocalMotionPolicy.current.navigationMillis
    val progress by animateFloatAsState(if (shown) 1f else 0f, tween(duration), label = "revisionCheck")
    val ink = MaterialTheme.colorScheme.onPrimary
    val fill = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(44.dp)) {
        drawCircle(fill)
        val path = Path().apply {
            moveTo(size.width * .28f, size.height * .5f)
            lineTo(size.width * .43f, size.height * .65f)
            lineTo(size.width * .73f, size.height * .34f)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val segment = Path()
        measure.getSegment(0f, measure.length * progress, segment, true)
        drawPath(segment, ink, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
internal fun RevisionReminderCue(value: String) {
    val accessibleLabel = stringResource(R.string.revision_buddy_reminder_accessibility, value)
    Row(Modifier.clearAndSetSemantics { contentDescription = accessibleLabel }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.NotificationsNone, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun RevisionEmptyState(title: String, finished: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(96.dp).background(revisionPaper(), RoundedCornerShape(24.dp)))
            Icon(if (finished) Icons.Default.CheckCircleOutline else Icons.Default.AutoStories,
                contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(54.dp))
            if (!finished) Surface(
                modifier = Modifier.align(Alignment.BottomEnd),
                color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Default.NotificationsNone, null, Modifier.padding(8.dp).size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Text(title, style = MaterialTheme.typography.titleLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}


/** The reminders this time will get, in one quiet line. */
@Composable
internal fun RevisionReminderTimeline(at: LocalDateTime, modifier: Modifier = Modifier, reminderLeadMillis: Long? = null) {
    val format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val heads = revisionDate(at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - (reminderLeadMillis ?: revisionHalfHour))
    val reminderFormat = if (heads.toLocalDate() == at.toLocalDate()) format
        else DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    val text = if (heads != at && heads.isAfter(LocalDateTime.now()))
        stringResource(R.string.revision_buddy_reminders_line, heads.format(reminderFormat), at.format(format))
    else stringResource(R.string.revision_buddy_reminder_line_single, at.format(format))
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Default.NotificationsNone, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
