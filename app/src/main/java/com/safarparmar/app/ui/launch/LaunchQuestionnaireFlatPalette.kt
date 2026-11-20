package com.safarparmar.app.ui.launch

import com.safarparmar.app.ui.theme.SafarDarkCanvas
import com.safarparmar.app.ui.theme.SafarDarkInk
import com.safarparmar.app.ui.theme.SafarDarkMuted
import com.safarparmar.app.ui.theme.SafarDarkOutline
import com.safarparmar.app.ui.theme.RoyalPurple
import com.safarparmar.app.ui.theme.RoyalPurpleDark

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.safarparmar.app.ui.theme.isLightBackground

/**
 * Launch questionnaire palette.
 *
 * Ink and surfaces key off [MaterialTheme] background luminance — the same
 * signal used for macOS glass tiles — so dark mode never paints light-on-white
 * (or dark-on-charcoal) text. Do **not** route through PlannerFlatColors here;
 * that local can disagree with Material on this pre-home flow.
 */
object LaunchFlatColors {
    private val isLight: Boolean
        @Composable get() = MaterialTheme.colorScheme.background.isLightBackground()

    private val isDark: Boolean
        @Composable get() = !isLight

    val Bg @Composable get() = if (isDark) SafarDarkCanvas else Color(0xFFFAF8FF)
    val Text @Composable get() = if (isDark) SafarDarkInk else Color(0xFF241544)
    /** Stronger than typical muted — must stay readable on cream and on glass. */
    val Muted @Composable get() = if (isDark) SafarDarkMuted else Color(0xFF75616F)
    val Hairline @Composable get() = if (isDark) SafarDarkOutline else Color(0xFFE8DEE5)

    /**
     * Ink for text drawn **on** opaque Control Center glass.
     * Glass body is always #F9F9FB (light) or #2C2C2E (dark) per [isLight].
     */
    val OnGlassText @Composable get() = if (isDark) Color(0xFFF5F5F7) else Color(0xFF1C1C1E)
    val OnGlassMuted @Composable get() = if (isDark) Color(0xFFD1D1D6) else Color(0xFF3A3A3C)

    /** Primary Kavach / setup accent — violet */
    val Primary @Composable get() = if (isDark) RoyalPurpleDark else RoyalPurple

    val Beast @Composable get() = Primary
    val AlwaysOn @Composable get() = Primary
    val Normal @Composable get() = Primary

    val Habit @Composable get() = Primary
    val Journal @Composable get() = Primary
    val Calm @Composable get() = Primary
}
