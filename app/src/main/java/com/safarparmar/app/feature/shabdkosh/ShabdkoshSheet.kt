package com.safarparmar.app.feature.shabdkosh

import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safarparmar.app.R
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet
import com.safarparmar.app.ui.components.sharing.SafarStory
import com.safarparmar.app.ui.components.sharing.SafarStoryPreview
import com.safarparmar.app.ui.theme.PoppinsFontFamily
import com.safarparmar.app.ui.theme.RoyalPurple
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShabdkoshSheet(
    onDismiss: () -> Unit,
    onPostInMehfil: (ShabdkoshWord) -> Unit,
    viewModel: ShabdkoshViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val day = state.day
    var selection by rememberSaveable(day?.date) { mutableStateOf<String?>(null) }
    var shareStep by rememberSaveable { mutableStateOf<String?>(null) }
    var shareWord by rememberSaveable { mutableStateOf<ShabdkoshWord?>(null) }
    var speechError by rememberSaveable { mutableStateOf(false) }
    val selected = day?.words?.firstOrNull { it.id == selection }
    val wordToShare = shareWord
    val speech = rememberShabdkoshSpeech { speechError = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    LaunchedEffect(state.deadlineElapsed, state.closed, state.voting) {
        if (state.closed || state.voting) return@LaunchedEffect
        val deadline = state.deadlineElapsed ?: return@LaunchedEffect
        delay((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        viewModel.closeDay()
    }

    if (wordToShare != null && shareStep == "story") {
        SafarStoryPreview(
            story = SafarStory(
                heading = stringResource(R.string.shabdkosh_title),
                title = wordToShare.word,
                subtitle = wordToShare.meaning,
                detail = wordToShare.example,
                artwork = R.drawable.home_royal_shabdkosh,
            ),
            onDismiss = { shareStep = "choices" },
        )
        return
    }

    SafarModalBottomSheet(
        onDismissRequest = { if (shareStep != null) shareStep = null else onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (wordToShare != null && shareStep == "choices") {
                SheetHeading(stringResource(R.string.shabdkosh_share_friend))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.shabdkosh_mehfil)) },
                    supportingContent = { Text(stringResource(R.string.shabdkosh_mehfil_hint)) },
                    modifier = Modifier.clickable(role = Role.Button, onClick = { onPostInMehfil(wordToShare) }),
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.shabdkosh_share_story)) },
                    supportingContent = { Text(stringResource(R.string.shabdkosh_share_story_hint)) },
                    modifier = Modifier.clickable(role = Role.Button, onClick = { shareStep = "story" }),
                )
            } else {
                SheetHeading(stringResource(R.string.shabdkosh_title))
                if (day == null && state.loading) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                if (day != null) {
                    if (!state.closed) day.yesterday?.let { result -> YesterdayResult(result) }
                    Text(
                        stringResource(if (state.closed) R.string.shabdkosh_previous_words else R.string.shabdkosh_words),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    day.words.forEach { word ->
                        val isSelected = selected == word || (selected == null && day.votedWordId == word.id)
                        WordRow(word, isSelected, { selection = word.id }) {
                            speechError = speech?.speak(word.word, TextToSpeech.QUEUE_FLUSH, null, word.id) != TextToSpeech.SUCCESS
                        }
                    }
                    val voted = day.words.firstOrNull { it.id == day.votedWordId }
                    if (voted != null && !state.closed) {
                        Text(
                            stringResource(R.string.shabdkosh_vote_recorded, voted.word),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.titleSmall,
                        )
                    } else if (!state.closed) {
                        Button(
                            onClick = { selected?.let(viewModel::vote) },
                            enabled = selected != null && !state.voting && !state.loading,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple, contentColor = Color.White),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            if (state.voting) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text(selected?.let { stringResource(R.string.shabdkosh_vote_for, it.word) }
                                ?: stringResource(R.string.shabdkosh_choose_word))
                        }
                    }
                    TextButton(
                        onClick = { shareWord = selected ?: voted; shareStep = "choices" },
                        enabled = selected != null || voted != null,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) { Text(stringResource(R.string.shabdkosh_share_friend)) }
                }
                if (speechError) Text(stringResource(R.string.shabdkosh_speech_unavailable))
                state.message?.let { message ->
                    Text(stringResource(message), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    if (message == R.string.shabdkosh_load_failed) {
                        TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.shabdkosh_retry)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHeading(label: String) {
    Text(label, style = MaterialTheme.typography.headlineSmall, fontFamily = PoppinsFontFamily)
}

@Composable
private fun YesterdayResult(result: ShabdkoshResult) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                stringResource(if (result.words.size == 1) R.string.shabdkosh_yesterday else R.string.shabdkosh_yesterday_tied),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(result.words.joinToString { it.word }, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.shabdkosh_tally, result.winningVotes, result.totalVotes))
            if (result.yourPickWon) Text(stringResource(R.string.shabdkosh_pick_won))
        }
    }
}

@Composable
private fun WordRow(word: ShabdkoshWord, selected: Boolean, onSelect: () -> Unit, onListen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.35f
    val selectionAccent = if (dark) Color(0xFF89E3CB) else Color(0xFF27665A)
    val selectionSurface = if (dark) Color(0xFF23443E) else Color(0xFFE0F4EC)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selected) selectionAccent else colors.outlineVariant),
        color = if (selected) selectionSurface else colors.surface,
        contentColor = colors.onSurface,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
            Column(
                Modifier.weight(1f).selectable(selected, role = Role.RadioButton, onClick = onSelect).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(word.word, style = MaterialTheme.typography.titleMedium)
                Text(word.meaning, style = MaterialTheme.typography.bodyMedium)
                if (selected) Text(word.example, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onListen) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.shabdkosh_listen, word.word))
            }
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = selectionAccent),
            )
        }
    }
}

@Composable
private fun rememberShabdkoshSpeech(onError: () -> Unit): TextToSpeech? {
    val context = LocalContext.current.applicationContext
    val reportError by rememberUpdatedState(onError)
    var ready by remember { mutableStateOf(false) }
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var active = true
        ready = false
        val handler = android.os.Handler(context.mainLooper)
        val instance = TextToSpeech(context) { status ->
            handler.post {
                if (active && status == TextToSpeech.SUCCESS) {
                    val language = engine?.setLanguage(Locale.ENGLISH)
                    ready = language != null && language >= TextToSpeech.LANG_AVAILABLE
                }
            }
        }
        engine = instance
        instance.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = Unit
            @Deprecated("Platform fallback")
            override fun onError(utteranceId: String?) {
                handler.post { if (active) reportError() }
            }
        })
        onDispose {
            active = false
            instance.stop()
            instance.shutdown()
            engine = null
        }
    }
    return engine.takeIf { ready }
}
