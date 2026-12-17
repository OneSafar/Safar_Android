package com.safarparmar.app.feature.revisionbuddy

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.safarparmar.app.R
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.IconButton
import kotlinx.coroutines.delay

/** Add, replay or remove the optional voice note while editing a revision. */
@Composable
internal fun RevisionVoiceEditor(
    voice: String?,
    enabled: Boolean,
    onChange: (String?) -> Unit,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val recorder = remember { RevisionVoiceRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val stop: () -> Unit = stop@{
        if (!recording) return@stop // a second tap, or the time limit landing as Stop is tapped
        recording = false
        val name = recorder.stop()
        if (name != null) onChange(name) else onMessage(R.string.revision_buddy_voice_failed)
    }
    val start = {
        recording = recorder.start(onLimit = { stop() })
        if (!recording) onMessage(R.string.revision_buddy_voice_failed)
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else onMessage(R.string.revision_buddy_voice_mic_denied)
    }
    // Leaving mid-recording throws the half note away.
    DisposableEffect(Unit) { onDispose { recorder.stop(discard = true) } }
    LaunchedEffect(recording) {
        elapsed = 0L
        while (recording) { delay(250); elapsed += 250 }
    }

    when {
        recording -> Row(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Mic, null, tint = MaterialTheme.colorScheme.error)
            Text(stringResource(R.string.revision_buddy_voice_recording, formatVoiceLength(elapsed.coerceAtLeast(1000))),
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            RevisionSecondary(stringResource(R.string.revision_buddy_voice_stop), Icons.Default.Stop, onClick = { stop() })
        }
        voice != null -> RevisionVoicePlayback(voice, modifier, onDelete = if (enabled) ({ onChange(null) }) else null)
        else -> RevisionSecondary(stringResource(R.string.revision_buddy_voice_add), Icons.Default.Mic, enabled = enabled,
            modifier = modifier.fillMaxWidth(), soft = true) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
            else askMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

/** A play/stop row for a saved note; [onDelete] adds a remove button. */
@Composable
internal fun RevisionVoicePlayback(voice: String, modifier: Modifier = Modifier, onDelete: (() -> Unit)? = null) {
    val context = LocalContext.current
    val player = remember { RevisionVoicePlayer(context) }
    var playing by remember { mutableStateOf(false) }
    val length = remember(voice) { RevisionVoiceFiles.durationMillis(context, voice) }
    DisposableEffect(voice) { onDispose { player.stop() } }
    Row(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .6f), RoundedCornerShape(16.dp))
        .padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconButton(onClick = {
            if (playing) { player.stop(); playing = false }
            else playing = player.play(voice) { playing = false }
        }, style = ButtonStyle.Ghost, modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, CircleShape)) {
            Icon(if (playing) Icons.Default.Stop else Icons.Default.PlayArrow,
                stringResource(if (playing) R.string.revision_buddy_voice_stop else R.string.revision_buddy_voice_play),
                tint = MaterialTheme.colorScheme.onPrimary)
        }
        Text(stringResource(R.string.revision_buddy_voice_note, length?.let(::formatVoiceLength) ?: "0:01"),
            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (onDelete != null) IconButton(onClick = { player.stop(); playing = false; onDelete() }, style = ButtonStyle.Ghost) {
            Icon(Icons.Default.DeleteOutline, stringResource(R.string.revision_buddy_voice_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
