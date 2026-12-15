package com.safarparmar.app.ui.ekagra

import com.composables.ui.components.Text

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.safarparmar.app.ui.components.popups.SafarModalBottomSheet as ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safarparmar.app.R

internal sealed interface TopicStudySheetState {
    data object ReadyToSave : TopicStudySheetState
    data object Saving : TopicStudySheetState
    data object Saved : TopicStudySheetState
    data object SavedOnPhone : TopicStudySheetState
    data object MarkingDone : TopicStudySheetState
    data class TopicError(val message: String) : TopicStudySheetState
}

internal fun topicStudyActualSeconds(pending: PendingEndedEkagraSession): Int =
    if (pending.mode.equals("stopwatch", ignoreCase = true)) {
        pending.secondsLeft
    } else {
        pending.totalSeconds - pending.secondsLeft
    }.coerceAtLeast(0)

internal fun formatTopicStudyTime(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val seconds = safeSeconds % 60
    return when {
        minutes > 0 && seconds > 0 -> "$minutes min $seconds sec"
        minutes > 0 -> "$minutes min"
        else -> "$seconds sec"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TopicStudySaveSheet(
    sheetState: com.composables.ui.components.BottomSheetState,
    pending: PendingEndedEkagraSession,
    state: TopicStudySheetState,
    selectedTheme: VisualTheme,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onNotYet: () -> Unit,
    onFinished: () -> Unit,
    onDiscard: () -> Unit,
) {
    val timeText = formatTopicStudyTime(topicStudyActualSeconds(pending))
    val ink = rememberEkagraInk(
        onCanvas = false,
        theme = selectedTheme,
        isDarkTheme = isDarkTheme,
    )
    // Match the "Study finished" card (EkagraPaper uses colorScheme.surface) so the
    // sheet reads as one Ekagra-themed surface instead of a white frame around a
    // dark card.
    val container = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    val canDismiss = state == TopicStudySheetState.Saved ||
        state == TopicStudySheetState.SavedOnPhone

    com.safarparmar.app.ui.components.popups.SafarComposablesBottomSheet(
        onDismissRequest = { if (canDismiss) onDismiss() },
        state = sheetState,
        backgroundColor = container,
        contentColor = ink.primaryText,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(
            topStart = 22.dp,
            topEnd = 22.dp,
        ),

    ) {
        EkagraPaper(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            EkagraEyebrow(stringResource(R.string.ekagra_study_finished), ink.mutedText)
            EkagraDisplayTitle(
                pending.topicTitle ?: stringResource(R.string.ekagra_exam_planner_topic),
                ink.primaryText,
            )
            Text(
                timeText,
                fontFamily = EkagraSerif,
                fontSize = 36.sp,
                color = accent,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.goals_study_time_today),
                fontSize = 12.sp,
                color = ink.mutedText,
            )
            EkagraHairline(ink.hairline)

            when (state) {
                TopicStudySheetState.ReadyToSave -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        EkagraGhostAction(
                            label = stringResource(R.string.common_discard),
                            ink = ink,
                            onClick = onDiscard,
                            modifier = Modifier.weight(1f),
                        )
                        EkagraPrimaryAction(
                            label = stringResource(R.string.common_save),
                            accent = accent,
                            onClick = onSave,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                TopicStudySheetState.Saving -> {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.ekagra_saving_study_time), color = ink.secondaryText)
                }

                TopicStudySheetState.Saved,
                TopicStudySheetState.SavedOnPhone,
                is TopicStudySheetState.TopicError -> {
                    Text(
                        if (state == TopicStudySheetState.SavedOnPhone) {
                            stringResource(R.string.ekagra_study_saved_offline)
                        } else {
                            stringResource(R.string.ekagra_study_saved)
                        },
                        color = accent,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(if (pending.reviewDate == null) R.string.ekagra_finish_topic_question else R.string.planner_finish_review_question),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ink.primaryText,
                    )
                    if (state is TopicStudySheetState.TopicError) {
                        Text(
                            stringResource(R.string.ekagra_study_saved_error, state.message),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        EkagraGhostAction(
                            label = stringResource(R.string.ekagra_not_yet),
                            ink = ink,
                            onClick = onNotYet,
                            modifier = Modifier.weight(1f),
                        )
                        EkagraPrimaryAction(
                            label = if (state is TopicStudySheetState.TopicError) stringResource(R.string.common_try_again) else stringResource(R.string.common_yes),
                            accent = accent,
                            onClick = onFinished,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                TopicStudySheetState.MarkingDone -> {
                    Text(
                        stringResource(R.string.ekagra_study_saved),
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    CircularProgressIndicator(color = accent)
                    Text(stringResource(if (pending.reviewDate == null) R.string.ekagra_marking_topic_done else R.string.planner_review_saving), color = ink.secondaryText)
                }
            }
        }
    }
}
