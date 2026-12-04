package com.safarparmar.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import com.safarparmar.app.performance.rememberDecorationPhase
import kotlin.math.PI
import kotlin.math.sin

private const val CycleMillis = 18_000
private const val Tau = (2.0 * PI).toFloat()

private data class GrassTuft(val x: Float, val y: Float, val size: Float, val flowers: Boolean = false)

// Coordinates match the 390 × 560 landscape, from the distant fork to the foreground.
private val GrassTufts = listOf(
    GrassTuft(177f, 339f, .43f), GrassTuft(212f, 337f, .56f, true),
    GrassTuft(197f, 354f, .68f, true), GrassTuft(132f, 371f, .37f),
    GrassTuft(100f, 386f, .45f, true), GrassTuft(282f, 402f, .67f, true),
    GrassTuft(73f, 423f, .66f), GrassTuft(25f, 434f, 1.04f, true),
    GrassTuft(325f, 445f, .86f, true), GrassTuft(113f, 454f, .67f),
    GrassTuft(371f, 459f, 1.15f), GrassTuft(38f, 472f, 1.15f, true),
    GrassTuft(346f, 498f, 1.35f, true), GrassTuft(59f, 510f, 1.31f, true),
    GrassTuft(290f, 523f, .86f, true), GrassTuft(98f, 532f, 1.13f),
    GrassTuft(371f, 535f, 1.74f, true), GrassTuft(21f, 554f, 1.73f, true),
    GrassTuft(308f, 559f, 1.25f),
)

@Composable
internal fun PathChoiceAtmosphere(isDarkTheme: Boolean, modifier: Modifier = Modifier) {
    val phase = rememberDecorationPhase(CycleMillis)
    val leaf = if (isDarkTheme) Color(0xFF7F7B80) else Color(0xFFA0A885)
    val stem = if (isDarkTheme) Color(0xFFA196A1) else Color(0xFFB8C29C)
    val flower = if (isDarkTheme) Color(0xFFFFC19F) else Color(0xFFF7D8BD)
    val bird = if (isDarkTheme) Color(0xFFDFC3D6) else Color(0xFF725382)
    val wind = if (isDarkTheme) Color(0xFFFFD8E6) else Color(0xFFFFFCFF)

    Box(
        modifier.clipToBounds().graphicsLayer().drawWithCache {
            val path = Path()
            val wingStroke = Stroke(1.3f, cap = StrokeCap.Round)
            val windStroke = Stroke(1.2f, cap = StrokeCap.Round)
            val stemStroke = Stroke(1.35f, cap = StrokeCap.Round)
            onDrawBehind {
                // Read the shared animation clock during drawing, so the screen and signboards
                // can keep their own independent layout and interaction state.
                val progress = phase()
                scale(size.width / 390f, size.height / 560f, pivot = Offset.Zero) {
                    for (tuft in GrassTufts) {
                        val bend = if (progress == 0f) 0f else {
                            val gust = sin(Tau * 4f * progress - tuft.x * .019f + tuft.y * .013f)
                            val flutter = sin(Tau * 9f * progress - tuft.x * .031f)
                            4.6f * gust + 1.25f * flutter
                        }
                        withTransform({
                            translate(tuft.x, tuft.y)
                            scale(tuft.size, tuft.size, pivot = Offset.Zero)
                        }) {
                            drawGrass(path, bend, leaf, stem, flower, stemStroke, tuft.flowers)
                        }
                    }
                    if (progress > 0f) {
                        drawWind(path, wind, windStroke, progress, start = .04f, y = 151f, width = 39f)
                        drawWind(path, wind, windStroke, progress, start = .34f, y = 397f, width = 30f)
                        drawWind(path, wind, windStroke, progress, start = .62f, y = 173f, width = 52f)
                    }
                    drawBird(path, bird, wingStroke, progress, x = 85f, height = 117f, span = 13f, offset = .68f)
                    drawBird(path, bird, wingStroke, progress, x = 110f, height = 144f, span = 16f, offset = .12f)
                    drawBird(path, bird, wingStroke, progress, x = 135f, height = 126f, span = 14f, offset = .49f)
                    drawBird(path, bird, wingStroke, progress, x = 153f, height = 152f, span = 11f, offset = .82f)
                    drawBird(path, bird, wingStroke, progress, x = 177f, height = 135f, span = 12f, offset = .29f)
                }
            }
        },
    )
}

private fun DrawScope.drawGrass(
    path: Path,
    bend: Float,
    leaf: Color,
    stem: Color,
    flower: Color,
    stemStroke: Stroke,
    flowers: Boolean,
) {
    // Displacement increases higher on the blade. The base stays planted during a gust.
    fun x(at: Float, y: Float) = at - bend * y / 25f
    path.rewind()
    path.moveTo(0f, 0f)
    path.quadraticTo(x(-7f, -13f), -13f, x(-13f, -16f), -16f)
    path.quadraticTo(x(-15f, -9f), -9f, 0f, 0f)
    path.moveTo(0f, 0f)
    path.quadraticTo(x(-4f, -16f), -16f, x(1f, -24f), -24f)
    path.quadraticTo(x(5f, -19f), -19f, 0f, 0f)
    path.moveTo(0f, 0f)
    path.quadraticTo(x(8f, -15f), -15f, x(16f, -13f), -13f)
    path.quadraticTo(x(15f, -6f), -6f, 0f, 0f)
    drawPath(path, leaf)

    if (flowers) {
        path.rewind()
        path.moveTo(1f, 0f)
        path.quadraticTo(x(6f, -14f), -14f, x(10f, -27f), -27f)
        path.moveTo(x(4f, -6f), -6f)
        path.quadraticTo(x(12f, -14f), -14f, x(18f, -14f), -14f)
        path.moveTo(x(-2f, -2f), -2f)
        path.quadraticTo(x(-7f, -10f), -10f, x(-12f, -9f), -9f)
        drawPath(path, stem, style = stemStroke)
        drawOval(flower, topLeft = Offset(x(10f, -28f) - 3f, -30.4f), size = Size(6f, 4.8f))
        drawOval(flower, topLeft = Offset(x(18f, -14f) - 2.7f, -16.2f), size = Size(5.4f, 4.4f))
        drawOval(flower, topLeft = Offset(x(-12f, -10f) - 2.6f, -12.2f), size = Size(5.2f, 4.4f))
    }
}

private fun DrawScope.drawBird(
    path: Path,
    color: Color,
    stroke: Stroke,
    phase: Float,
    x: Float,
    height: Float,
    span: Float,
    offset: Float,
) {
    // Each bird holds its place on the horizon. A small change in altitude and
    // apparent wingspan suggests distance while keeping the formation in view.
    val glide = sin(Tau * (phase * 2f + offset))
    val flap = sin(Tau * (phase * 14f + offset)) * 1.15f
    val wing = span * (.5f + .034f * glide)
    val y = height + 3.5f * glide
    val arc = span * .26f + flap
    path.rewind()
    path.moveTo(x - wing, y - .5f - flap)
    path.quadraticTo(x - wing * .52f, y - arc, x + .55f, y + .75f)
    path.moveTo(x + wing, y - .65f - flap)
    path.quadraticTo(x + wing * .50f, y - arc - .3f, x - .55f, y + .75f)
    drawPath(path, color, alpha = .82f, style = stroke)
}

private fun DrawScope.drawWind(
    path: Path,
    color: Color,
    stroke: Stroke,
    phase: Float,
    start: Float,
    y: Float,
    width: Float,
) {
    val flow = (phase - start) / .24f
    if (flow <= 0f || flow >= 1f) return
    val x = 34f + 248f * flow
    val rise = 8f * flow
    val alpha = .34f * sin(3.14f * flow)
    path.rewind()
    path.moveTo(x, y - rise)
    path.cubicTo(x + width * .38f, y + 4f - rise, x + width * .73f, y - 10f - rise, x + width, y - 7f - rise)
    path.moveTo(x + 8f, y + 6f - rise)
    path.quadraticTo(x + 17f, y + 8f - rise, x + 26f, y + 3f - rise)
    drawPath(path, color, alpha = alpha, style = stroke)
}
