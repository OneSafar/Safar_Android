package com.safarparmar.app.ui.calmcentre

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.ui.components.Button as UiButton
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.Text as UiText
import com.safarparmar.app.R

internal data class CalmCatalogueItem(val id: String, @StringRes val titleRes: Int, @StringRes val summaryRes: Int,
    val practice: CalmPractice, val technique: CalmBreathTechnique? = null)

internal val calmBreathingItems = CalmBreathTechnique.entries.map {
    CalmCatalogueItem("breath-${it.name}", it.titleRes, it.patternRes, CalmPractice.BREATHE, it)
}
internal val calmGuidedItems = CalmPractice.entries.filter { it != CalmPractice.BREATHE }.map {
    CalmCatalogueItem(it.name, it.titleRes, it.categoryRes, it)
}

/**
 * One screen, read top to bottom: the suggestion with its button above the fold, quick resets for
 * common moments, recent practices, then every practice in a 2-column grid. No filters: section
 * headings do that job until the catalogue is much larger.
 */
@Composable
internal fun CalmCatalogue(recommendation: CalmRecommendation, minutes: Int, colors: CalmColors,
    hasCheckIn: Boolean, recent: List<CalmRecent>, onMinutes: (Int) -> Unit,
    onStart: (CalmCatalogueItem, Int) -> Unit, onCheckIn: () -> Unit) {
    val suggested = CalmCatalogueItem("suggested", recommendation.practice.titleRes, recommendation.reasonRes,
        recommendation.practice,
        if (recommendation.practice == CalmPractice.BREATHE) recommendation.technique ?: CalmBreathTechnique.GENTLE else null)
    LazyColumn(Modifier.fillMaxSize().testTag("calm-catalogue"), verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)) {
        item { CalmHeroCard(suggested, minutes, colors, onMinutes, onBegin = { onStart(suggested, minutes) }) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CalmSectionTitle(R.string.calm_quick_reset, colors)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("calm-quick-resets")) {
                    items(CalmQuickReset.entries) { reset ->
                        val label = stringResource(reset.labelRes)
                        AssistChip(onClick = {
                            onStart(CalmCatalogueItem("quick-${reset.name}",
                                reset.technique?.titleRes ?: reset.practice.titleRes, reset.practice.categoryRes,
                                reset.practice, reset.technique), reset.minutes)
                        }, label = { Text("$label · ${stringResource(R.string.calm_minutes_short, reset.minutes)}") },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
        }
        if (recent.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CalmSectionTitle(R.string.calm_recent, colors)
                recent.forEach { r ->
                    val item = CalmCatalogueItem("recent-${r.practice}-${r.technique}", r.technique?.titleRes ?: r.practice.titleRes,
                        r.technique?.patternRes ?: r.practice.categoryRes, r.practice, r.technique)
                    CalmRecentRow(item, r.minutes, colors, onClick = { onStart(item, r.minutes) })
                }
            }
        }
        item { CalmSectionTitle(R.string.calm_shelf_breathing_title, colors) }
        calmBreathingItems.chunked(2).forEach { row ->
            item(key = row.first().id) { CalmGridRow(row, minutes, colors, onStart) }
        }
        item { CalmSectionTitle(R.string.calm_shelf_guided_title, colors) }
        calmGuidedItems.chunked(2).forEach { row ->
            item(key = row.first().id) { CalmGridRow(row, minutes, colors, onStart) }
        }
        item {
            Text(stringResource(R.string.calm_optional_note), color = colors.muted, style = MaterialTheme.typography.bodySmall)
            UiButton(onClick = onCheckIn, style = ButtonStyle.Ghost, modifier = Modifier.heightIn(min = 48.dp)) {
                UiText(stringResource(if (hasCheckIn) R.string.calm_change_checkin else R.string.calm_find_recommendation), color = colors.plum)
            }
        }
    }
}

@Composable
private fun CalmSectionTitle(@StringRes res: Int, colors: CalmColors) {
    Text(stringResource(res), color = colors.ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() })
}

@Composable
private fun CalmHeroCard(item: CalmCatalogueItem, minutes: Int, colors: CalmColors, onMinutes: (Int) -> Unit, onBegin: () -> Unit) {
    val title = if (item.technique != null && item.technique != CalmBreathTechnique.GENTLE) item.technique.titleRes else item.titleRes
    Card(colors = CardDefaults.cardColors(containerColor = colors.stage(item.practice)), shape = RoundedCornerShape(26.dp),
        modifier = Modifier.testTag("calm-suggested")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CalmArtwork(item.practice, Modifier.size(96.dp), technique = item.technique ?: CalmBreathTechnique.GENTLE)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.calm_for_right_now).uppercase(), color = colors.muted, style = MaterialTheme.typography.labelSmall)
                    Text(stringResource(title), color = colors.ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(item.technique?.patternRes ?: item.practice.categoryRes), color = colors.muted,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(stringResource(item.summaryRes), color = colors.ink, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 5).forEach { value ->
                    FilterChip(selected = minutes == value, onClick = { onMinutes(value) },
                        label = { Text(stringResource(R.string.calm_minutes_short, value)) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton; selected = minutes == value })
                }
            }
            UiButton(onClick = onBegin, style = ButtonStyle.Primary,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(18.dp)) {
                UiText(stringResource(R.string.calm_begin_minutes, pluralStringResource(R.plurals.calm_minutes, minutes, minutes)),
                    color = colors.onPlum)
            }
        }
    }
}

@Composable
private fun CalmRecentRow(item: CalmCatalogueItem, minutes: Int, colors: CalmColors, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(colors.surface)
        .border(1.dp, colors.line, RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.stage(item.practice)), contentAlignment = Alignment.Center) {
            if (item.technique != null) CalmRhythmGlyph(item.technique, colors.plum, Modifier.size(28.dp))
            else CalmArtwork(item.practice, Modifier.size(36.dp), motionEnabled = false)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(item.titleRes), color = colors.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(item.summaryRes), color = colors.muted, style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.calm_minutes_short, minutes), color = colors.plum, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun CalmGridRow(row: List<CalmCatalogueItem>, minutes: Int, colors: CalmColors, onStart: (CalmCatalogueItem, Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { entry -> CalmGridCard(entry, minutes, colors, Modifier.weight(1f)) { onStart(entry, minutes) } }
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun CalmGridCard(entry: CalmCatalogueItem, minutes: Int, colors: CalmColors, modifier: Modifier, onClick: () -> Unit) {
    val tag = entry.technique?.let { stringResource(if (it.hasHolds) R.string.calm_tag_holds else R.string.calm_tag_no_holds) }
    Card(onClick = onClick, modifier = modifier.testTag("calm-card-${entry.id}").semantics(mergeDescendants = true) { },
        shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Box(Modifier.fillMaxWidth().height(92.dp).background(colors.stage(entry.practice)), contentAlignment = Alignment.Center) {
            if (entry.technique != null) CalmRhythmGlyph(entry.technique, colors.plum, Modifier.fillMaxWidth(0.72f).height(52.dp))
            else CalmArtwork(entry.practice, Modifier.fillMaxSize(), motionEnabled = false)
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(entry.titleRes), color = colors.ink, style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(entry.summaryRes), color = colors.muted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Text(listOfNotNull(stringResource(R.string.calm_minutes_short, minutes), tag).joinToString(" · "),
                color = if (entry.technique?.hasHolds == true) colors.muted else colors.plum, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * A static, honest picture of a technique: its own expansion curve over one breath cycle. Box shows
 * plateaus, 4-7-8 a long hold, the sigh a two-step rise. Cheap to draw: no animation in the list.
 */
@Composable
internal fun CalmRhythmGlyph(technique: CalmBreathTechnique, color: Color, modifier: Modifier = Modifier) {
    val points = remember(technique) { calmRhythmCurve(technique) }
    Canvas(modifier) {
        val path = Path()
        points.forEachIndexed { i, (x, y) ->
            val px = x * size.width
            val py = size.height - y * size.height * 0.9f - size.height * 0.05f
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawLine(color.copy(alpha = 0.18f), Offset(0f, size.height * 0.95f), Offset(size.width, size.height * 0.95f), 2f)
        drawPath(path, color, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (technique.hum) for (i in 0..5) {
            val x = size.width * (0.55f + i * 0.07f)
            drawLine(color.copy(alpha = 0.5f), Offset(x, size.height * 0.15f), Offset(x, size.height * 0.30f), 3f, StrokeCap.Round)
        }
    }
}

/** Every glyph shares one time scale, so a 5-5 rhythm is visibly longer than a 4-4 one. */
private val calmGlyphWindowMillis: Long = CalmBreathTechnique.entries.maxOf { it.cycleMillis }

/** (x 0..1 on the shared time scale, y 0..1 expansion), sampled from the same frames the session uses. */
internal fun calmRhythmCurve(technique: CalmBreathTechnique, samples: Int = 64): List<Pair<Float, Float>> =
    (0..samples).map { i ->
        val t = (technique.cycleMillis * i / samples).coerceAtMost(technique.cycleMillis - 1)
        t / calmGlyphWindowMillis.toFloat() to calmBreathFrame(t, technique).expansion
    }
