package com.safarparmar.app.ui.nishtha.goals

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
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import com.safarparmar.app.ui.theme.isLightBackground

/** Shared plum/peach language; status colors remain semantic in both themes. */
object GoalsFlatColors {
    private val dark @Composable get() = !MaterialTheme.colorScheme.background.isLightBackground()
    val Bg @Composable get() = if (dark) BgDark else Color(0xFFFAF8FF)
    // Keep dialogs and sheets at their existing elevation color.
    val ComponentBackground @Composable get() = if (dark) SafarDarkCanvas else Color(0xFFFAF8FF)
    val Paper @Composable get() = if (dark) SafarDarkCard else Color(0xFFFFFDFC)
    val Text @Composable get() = if (dark) SafarDarkInk else Color(0xFF241544)
    val Muted @Composable get() = if (dark) SafarDarkMuted else Color(0xFF75616F)
    val Hairline @Composable get() = if (dark) SafarDarkOutline else Color(0xFFE8DEE5)
    val Primary @Composable get() = if (dark) RoyalPurpleDark else RoyalPurple
    val OnPrimary @Composable get() = if (dark) Color(0xFF241544) else Color.White
    val PrimarySoft @Composable get() = if (dark) RoyalPurpleSoftDark else RoyalPurpleSoft
    val Peach @Composable get() = if (dark) RoyalPurpleSoftDark else RoyalPurpleSoft
    val Done @Composable get() = if (dark) Color(0xFF9FD9C2) else Color(0xFF27634F)
    val Today @Composable get() = Primary
    val Repeat @Composable get() = Primary
    val Scheduled @Composable get() = if (dark) Color(0xFFD2BCE8) else Color(0xFF765185)
    val Progress @Composable get() = Primary
    val Ekagra @Composable get() = if (dark) Color(0xFFFFB89E) else Color(0xFF98523D)
    val Amber @Composable get() = if (dark) Color(0xFFF4CF98) else Color(0xFF94632A)
    val Danger @Composable get() = if (dark) Color(0xFFFFB4AB) else Color(0xFFB3261E)
}
