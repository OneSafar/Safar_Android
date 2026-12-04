package com.safarparmar.app.ui.studyplanner.components

import com.safarparmar.app.ui.theme.SafarDarkCanvas
import com.safarparmar.app.ui.theme.SafarDarkCard
import com.safarparmar.app.ui.theme.SafarDarkInk
import com.safarparmar.app.ui.theme.SafarDarkMuted
import com.safarparmar.app.ui.theme.SafarDarkOutline
import com.safarparmar.app.ui.theme.RoyalPurple
import com.safarparmar.app.ui.theme.RoyalPurpleDark
import com.safarparmar.app.ui.theme.RoyalPurpleSoft
import com.safarparmar.app.ui.theme.RoyalPurpleSoftDark

import com.safarparmar.app.ui.theme.BgDark
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safarparmar.app.ui.theme.MulishFontFamily
import com.safarparmar.app.ui.theme.isLightBackground

/** Opt-in: planner primitives also serve other features, whose appearance must stay unchanged. */
val LocalPlannerWarmClarity = staticCompositionLocalOf { false }

/** Contrast-aware foreground for legacy button slots that accept arbitrary accents. */
internal fun plannerButtonForeground(background: Color): Color {
    fun contrast(foreground: Color): Float =
        (maxOf(foreground.luminance(), background.luminance()) + 0.05f) /
            (minOf(foreground.luminance(), background.luminance()) + 0.05f)
    val plum = Color(0xFF241544)
    return when {
        contrast(plum) >= 4.5f -> plum
        contrast(Color.White) >= 4.5f -> Color.White
        else -> Color.Black
    }
}

@Immutable
data class PlannerWarmColors(
    val canvas: Color, val card: Color, val ink: Color, val muted: Color,
    val action: Color, val onAction: Color, val peach: Color, val mint: Color,
    val border: Color, val success: Color, val attention: Color, val error: Color,
)

fun plannerWarmColors(dark: Boolean): PlannerWarmColors = if (dark) PlannerWarmColors(
    canvas = BgDark, card = SafarDarkCard, ink = SafarDarkInk,
    muted = SafarDarkMuted, action = RoyalPurpleDark, onAction = Color(0xFF241544),
    peach = RoyalPurpleSoftDark, mint = Color(0xFF28574D), border = SafarDarkOutline,
    success = Color(0xFF85DFC0), attention = Color(0xFFFFCF87), error = Color(0xFFFFAAA6),
) else PlannerWarmColors(
    canvas = Color(0xFFFAF8FF), card = Color(0xFFFFFDFC), ink = Color(0xFF241544),
    muted = Color(0xFF75616F), action = RoyalPurple, onAction = Color.White,
    peach = RoyalPurpleSoft, mint = Color(0xFFC9EFE0), border = Color(0xFFE8D6DE),
    success = Color(0xFF146A50), attention = Color(0xFF915400), error = Color(0xFFB52C43),
)

@Composable
fun PlannerWarmClarityTheme(
    dark: Boolean = !MaterialTheme.colorScheme.background.isLightBackground(),
    content: @Composable () -> Unit,
) {
    val c = plannerWarmColors(dark)
    val componentSurface = if (dark) SafarDarkCanvas else c.canvas
    val colors = MaterialTheme.colorScheme.copy(
        primary = c.action, onPrimary = c.onAction,
        primaryContainer = c.peach, onPrimaryContainer = c.ink,
        secondary = c.success, onSecondary = componentSurface,
        secondaryContainer = c.mint, onSecondaryContainer = c.ink,
        tertiary = c.attention, onTertiary = componentSurface,
        background = c.canvas, onBackground = c.ink,
        surface = c.card, onSurface = c.ink, surfaceTint = Color.Transparent,
        surfaceVariant = componentSurface, onSurfaceVariant = c.muted,
        surfaceDim = componentSurface, surfaceBright = c.card,
        inverseSurface = c.ink, inverseOnSurface = c.card,
        surfaceContainerLowest = componentSurface, surfaceContainerLow = componentSurface,
        surfaceContainer = c.card, surfaceContainerHigh = c.card, surfaceContainerHighest = c.peach,
        outline = c.muted, outlineVariant = c.border, error = c.error,
    )
    val type = MaterialTheme.typography
    val typography = type.copy(
        headlineLarge = type.headlineLarge.copy(fontFamily = MulishFontFamily, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
        headlineMedium = type.headlineMedium.copy(fontFamily = MulishFontFamily, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
        headlineSmall = type.headlineSmall.copy(fontFamily = MulishFontFamily, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
        titleLarge = type.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp),
        titleMedium = type.titleMedium.copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        bodySmall = type.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
        labelSmall = type.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
    )
    CompositionLocalProvider(LocalPlannerWarmClarity provides true, LocalPlannerIsDarkTheme provides dark) {
        MaterialTheme(colorScheme = colors, typography = typography,
            shapes = Shapes(RoundedCornerShape(12.dp), RoundedCornerShape(16.dp), RoundedCornerShape(20.dp), RoundedCornerShape(24.dp), RoundedCornerShape(28.dp)),
        ) {
            CompositionLocalProvider(com.safarparmar.app.ui.theme.LocalSafarComposablesAccent provides c.action) {
                com.safarparmar.app.ui.theme.SafarComposablesTheme { content() }
            }
        }
    }
}
