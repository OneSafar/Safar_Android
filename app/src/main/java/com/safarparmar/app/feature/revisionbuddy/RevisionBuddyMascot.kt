package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.safarparmar.app.R
import com.safarparmar.app.performance.rememberDecorationPhase
import com.safarparmar.app.ui.tutorial.TitliIcon
import kotlin.math.sin

/** Titli's little reminder companion. All motion is visual; no audio is played. */
@Composable
internal fun RevisionBuddyMascot(size: Dp = 52.dp, modifier: Modifier = Modifier) {
    val phase = rememberDecorationPhase(4800)
    val description = stringResource(R.string.revision_mascot_description)
    Box(modifier.size(size).clearAndSetSemantics { contentDescription = description }) {
        TitliIcon(modifier = Modifier.size(size * .81f).graphicsLayer {
            translationY = (sin(phase() * Math.PI * 2) * 2.dp.toPx()).toFloat()
        })
        Icon(Icons.Default.NotificationsActive, null, tint = Color(0xFFB47C20),
            modifier = Modifier.align(Alignment.BottomEnd).size(size * .42f).graphicsLayer {
                val p = phase()
                rotationZ = if (p < .35f) (sin(p / .35f * Math.PI * 8) * 18 * sin(p / .35f * Math.PI)).toFloat() else 0f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, .1f)
            })
    }
}
