package com.safarparmar.app.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.safarparmar.app.R
import com.safarparmar.app.ui.navigation.Routes

internal enum class HomePath(@StringRes val label: Int, val featuredRoute: String) {
    PRODUCTIVE(R.string.path_choice_productive, Routes.STUDY_PLANNER),
    MENTAL_HEALTH(R.string.path_choice_mental_health, Routes.DHYAN),
}

internal val LocalHomePath = staticCompositionLocalOf<HomePath?> { null }

@Composable
internal fun HomePathLabel() {
    val path = LocalHomePath.current ?: return
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = stringResource(path.label),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
