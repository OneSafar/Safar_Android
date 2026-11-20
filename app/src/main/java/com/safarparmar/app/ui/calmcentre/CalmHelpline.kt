package com.safarparmar.app.ui.calmcentre

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safarparmar.app.R

object Helplines {
    /** India's national tele-mental-health helpline (free, 24/7). */
    const val TELE_MANAS = "14416"
    const val EMERGENCY = "112"

    fun dialIntent(number: String): Intent =
        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/** Opens the dialer prefilled. Never places the call (ACTION_DIAL, no CALL_PHONE permission). False if no dialer. */
fun Context.dialHelpline(number: String): Boolean = try {
    startActivity(Helplines.dialIntent(number))
    true
} catch (_: ActivityNotFoundException) {
    false
}

/**
 * A quiet, offline-safe helpline line. [withEmergency] adds a secondary 112 action (used on the
 * "Worse" reflection). Never shown as an alarm: neutral colours, factual copy, number in digits.
 */
@Composable
internal fun CalmHelplineLine(ink: Color, muted: Color, accent: Color, surface: Color,
    modifier: Modifier = Modifier, withEmergency: Boolean = false) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var noDialerNumber by remember { mutableStateOf<String?>(null) }
    val callCd = stringResource(R.string.calm_helpline_call_cd)
    val emergencyCd = stringResource(R.string.calm_helpline_emergency_cd)
    Column(modifier.fillMaxWidth().background(surface, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.calm_helpline_strip), color = ink, fontSize = 13.sp, lineHeight = 18.sp)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) {
            if (!context.dialHelpline(Helplines.TELE_MANAS)) noDialerNumber = Helplines.TELE_MANAS
        }.clearAndSetSemantics {
            contentDescription = callCd; role = Role.Button
            onClick { if (!context.dialHelpline(Helplines.TELE_MANAS)) noDialerNumber = Helplines.TELE_MANAS; true }
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Phone, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.calm_helpline_call), color = accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        if (withEmergency) {
            TextButton(onClick = { if (!context.dialHelpline(Helplines.EMERGENCY)) noDialerNumber = Helplines.EMERGENCY },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = emergencyCd }) {
                Text(stringResource(R.string.calm_helpline_emergency), color = muted, fontSize = 13.sp)
            }
        }
        noDialerNumber?.let { number ->
            SelectionContainer {
                Text(stringResource(R.string.calm_helpline_no_dialer, number), color = ink, fontSize = 13.sp)
            }
            TextButton(onClick = { clipboard.setText(AnnotatedString(number)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.calm_helpline_copy), color = accent)
            }
        }
    }
}
