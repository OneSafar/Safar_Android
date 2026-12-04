package com.safarparmar.app.feature.youtubestudyv2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safarparmar.app.R
import com.safarparmar.app.ui.ekagra.focusshield.FocusProtectionSwitchCard
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet
import com.safarparmar.app.ui.theme.RoyalPurple
import com.safarparmar.app.ui.theme.RoyalPurpleDark
import com.safarparmar.app.ui.theme.RoyalPurpleSoft

private val FocusPaper = Color(0xFFFFFDFC)
private val FocusInk = Color(0xFF241544)
private val FocusMint = Color(0xFFC9EFE0)
private val FocusMintInk = Color(0xFF174E40)
private fun focusPaper(light: Boolean) = if (light) FocusPaper else Color(0xFF1E1E24)
private fun focusInk(light: Boolean) = if (light) FocusInk else Color(0xFFFFF0F6)

@Composable
internal fun YoutubeFocusHero(active: Boolean, isLight: Boolean) {
    Box(Modifier.fillMaxWidth().heightIn(min = 204.dp).clip(RoundedCornerShape(28.dp)).background(RoyalPurple)) {
        YoutubeSoftGeometry(Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.72f).height(160.dp), archColor = Color(0xFFFFDFA0))
        Column(Modifier.fillMaxWidth(0.63f).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(stringResource(R.string.youtube_focus_study_hero), color = FocusPaper,
                fontSize = 28.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold)
            Surface(color = FocusPaper, shape = CircleShape) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (active) Icons.Default.CheckCircle else Icons.Default.PowerSettingsNew, null,
                        tint = if (active) FocusMintInk else Color(0xFFBA5148), modifier = Modifier.size(17.dp))
                    Text(stringResource(if (active) R.string.youtube_focus_active_short else R.string.youtube_focus_off_short),
                        color = FocusInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun YoutubeFocusDashboard(state: YoutubeStudyV2UiState, isLight: Boolean,
    onSetEnabled: (Boolean) -> Unit, onOpenAccessibility: () -> Unit,
    onReferenceChanged: (String) -> Unit, onNameChanged: (String) -> Unit, onAdd: () -> Unit,
    onClassify: (ResolvedYoutubeChannelDto, YoutubeChannelClassification) -> Unit, onDelete: (String) -> Unit) {
    var batteryExpanded by rememberSaveable { mutableStateOf(false) }
    val backgroundGranted = rememberYoutubeBackgroundAccess()
    val active = state.enabled && state.accessibilityEnabled
    Column(Modifier.fillMaxSize().widthIn(max = 640.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item { YoutubeFocusHero(active, isLight) }
            item { YoutubeStudyChannelShelf(state, isLight, onReferenceChanged, onNameChanged, onAdd, onClassify, onDelete) }
            item { FocusFeatureRow(Icons.Default.TvOff, stringResource(R.string.youtube_focus_shorts_rule),
                isLight, Color(0xFFF8D9D3)) }
            item { FocusFeatureRow(if (state.accessibilityEnabled) Icons.Default.Check else Icons.Default.Settings,
                stringResource(if (state.accessibilityEnabled) R.string.youtube_focus_access_granted else R.string.youtube_focus_allow_access),
                isLight, if (state.accessibilityEnabled) FocusMint else RoyalPurpleSoft,
                action = if (state.accessibilityEnabled) null else onOpenAccessibility) }
            item {
                if (backgroundGranted) FocusFeatureRow(Icons.Default.Check,
                    stringResource(R.string.youtube_focus_background_allowed), isLight, FocusMint)
                else TroubleshootingWarningCard(batteryExpanded, isLight) { batteryExpanded = !batteryExpanded }
            }
            if (state.message != null) item {
                Text(state.message, color = if (state.isError) MaterialTheme.colorScheme.error else focusInk(isLight),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
        Button(onClick = { if (!state.accessibilityEnabled) onOpenAccessibility() else onSetEnabled(!state.enabled) },
            modifier = Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp).fillMaxWidth().heightIn(min = 54.dp),
            shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = if (isLight) RoyalPurple else RoyalPurpleDark,
                contentColor = if (isLight) Color.White else FocusInk)) {
            Icon(if (active) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(21.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (active) R.string.youtube_focus_turn_off else R.string.youtube_focus_turn_on), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FocusFeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, light: Boolean,
    tile: Color, action: (() -> Unit)? = null) {
    Surface(onClick = { action?.invoke() }, enabled = action != null,
        color = focusPaper(light), contentColor = focusInk(light), shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(46.dp).background(tile, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = FocusInk, modifier = Modifier.size(23.dp))
            }
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (action != null) Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun YoutubeStudyChannelShelf(state: YoutubeStudyV2UiState, isLight: Boolean,
    onReferenceChanged: (String) -> Unit, onNameChanged: (String) -> Unit, onAdd: () -> Unit,
    onClassify: (ResolvedYoutubeChannelDto, YoutubeChannelClassification) -> Unit, onDelete: (String) -> Unit) {
    var addSheet by rememberSaveable { mutableStateOf(false) }
    var manageSheet by rememberSaveable { mutableStateOf(false) }
    val channels = youtubeFocusStudyChannels(state)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.youtube_focus_study_channels), color = focusInk(isLight),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(onClick = { manageSheet = true }) { Text(stringResource(R.string.youtube_focus_manage)) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(channels, key = { it.channelId }) { channel ->
                Card(onClick = { manageSheet = true }, modifier = Modifier.width(154.dp), shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = focusPaper(isLight))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(60.dp).background(RoyalPurpleSoft, RoundedCornerShape(19.dp)), contentAlignment = Alignment.Center) {
                            Text(channel.displayName.ifBlank { channel.handle }.take(1).uppercase(), color = FocusInk,
                                fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(channel.displayName.ifBlank { channel.handle }, color = focusInk(isLight),
                            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.heightIn(min = 40.dp))
                        Text(stringResource(R.string.youtube_focus_allowed_badge), color = FocusMintInk, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clip(CircleShape).background(FocusMint).padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
            item {
                Card(onClick = { addSheet = true }, modifier = Modifier.width(145.dp), shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = focusPaper(isLight))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 160.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.Add, null, tint = focusInk(isLight), modifier = Modifier.size(54.dp).background(RoyalPurpleSoft, RoundedCornerShape(18.dp)).padding(12.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.youtube_focus_add_channel), color = focusInk(isLight), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (channels.isEmpty()) Text(stringResource(R.string.youtube_focus_choose_channels_hint), color = focusInk(isLight), style = MaterialTheme.typography.bodySmall)
    }
    if (addSheet) SafarModalBottomSheet(onDismissRequest = { addSheet = false }, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            AddChannelCard(state.reference, state.channelName, state.resolving, state.message, state.isError, isLight,
                onReferenceChanged, onNameChanged, onAdd, showEmptyState = false)
            TextButton(onClick = { addSheet = false }, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.youtube_focus_done)) }
        }
    }
    if (manageSheet) SafarModalBottomSheet(onDismissRequest = { manageSheet = false }, sheetState = rememberModalBottomSheetState(true)) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text(stringResource(R.string.youtube_focus_manage_channels), style = MaterialTheme.typography.headlineSmall, color = focusInk(isLight)) }
            items(youtubeFocusAllChannels(state), key = { it.channelId }) { channel ->
                val allowed = channels.any { it.channelId == channel.channelId }
                Surface(color = focusPaper(isLight), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(channel.displayName.ifBlank { channel.handle }, color = focusInk(isLight), fontWeight = FontWeight.SemiBold)
                        Text(channel.handle, color = focusInk(isLight), style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onClassify(channel, if (allowed) YoutubeChannelClassification.OTHERS else YoutubeChannelClassification.PRODUCTIVE) }) {
                                Text(stringResource(if (allowed) R.string.youtube_focus_remove_study else R.string.youtube_focus_allow_channel))
                            }
                            TextButton(onClick = { onClassify(channel, YoutubeChannelClassification.DISTRACTING) }) { Text(stringResource(R.string.youtube_focus_block_channel)) }
                            if (state.setupCompleted) IconButton(onClick = { onDelete(channel.channelId) }) { Icon(Icons.Default.DeleteOutline, stringResource(R.string.youtube_focus_delete_channel)) }
                        }
                    }
                }
            }
            item { TextButton(onClick = { manageSheet = false; addSheet = true }) { Text(stringResource(R.string.youtube_focus_add_channel)) } }
        }
    }
}

internal fun youtubeFocusAllChannels(state: YoutubeStudyV2UiState): List<ResolvedYoutubeChannelDto> =
    (state.allowed.map { ResolvedYoutubeChannelDto(it.channelId, it.handle, it.displayName, it.thumbnailUrl) } + state.available).distinctBy { it.channelId }

internal fun youtubeFocusStudyChannels(state: YoutubeStudyV2UiState): List<ResolvedYoutubeChannelDto> =
    youtubeFocusAllChannels(state).filter { channel ->
        val classification = state.classifications[channel.channelId]
        classification == YoutubeChannelClassification.PRODUCTIVE ||
            (classification == null && state.allowed.any { it.channelId == channel.channelId })
    }
