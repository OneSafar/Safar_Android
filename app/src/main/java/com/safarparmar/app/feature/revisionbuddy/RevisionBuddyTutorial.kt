package com.safarparmar.app.feature.revisionbuddy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safarparmar.app.R
import com.safarparmar.app.ui.theme.isLightBackground
import com.safarparmar.app.ui.tutorial.*
import java.time.LocalDateTime
import java.time.LocalTime

/** Shares the same versioned lesson progress and modal host as the other Titli guides. */
@Composable
internal fun RevisionBuddyTutorialEntry(eligible: Boolean, onPrepare: () -> Unit): () -> Unit {
    val model: ScreenPracticeViewModel = viewModel(key = "practice.REVISION_BUDDY")
    ScreenPracticeEntry(TitliFeature.REVISION_BUDDY,
        isDarkTheme = !MaterialTheme.colorScheme.background.isLightBackground(),
        eligible = eligible, onPrepare = onPrepare)
    return {
        if (eligible && com.safarparmar.app.BuildConfig.TITLI_TUTORIALS_ENABLED) {
            onPrepare()
            model.start(PracticeLesson.BUDDY_CORE)
        }
    }
}

/** Pure presentation boundary: no repository, alarms, microphone, or notification sender. */
@Composable
internal fun RevisionBuddyPracticeStage(scene: PracticeScene) {
    val pickerDark = !MaterialTheme.colorScheme.background.isLightBackground()
    val now = System.currentTimeMillis()
    val sample = Revision(id = "buddy-practice", owner = "practice", subject = stringResource(R.string.revision_buddy_intro_sample_subject),
        topic = stringResource(R.string.revision_buddy_intro_sample_topic), scheduledAt = now + 86_400_000L, cycleStartedAt = now)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.revision_buddy_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            RevisionBuddyMascot()
        }
        when (scene) {
            PracticeScene.BUDDY_ADD -> {
                Text(stringResource(R.string.revision_buddy_pending), style = MaterialTheme.typography.titleMedium)
                RevisionTicket(sample)
                RevisionPrimary(stringResource(R.string.revision_buddy_add), icon = Icons.Default.Add,
                    modifier = Modifier.fillMaxWidth().tutorialTarget(scene.target), onClick = {})
            }
            PracticeScene.BUDDY_TOPIC -> Column(Modifier.tutorialTarget(scene.target),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(value = sample.subject, onValueChange = {}, readOnly = true,
                    label = { Text(stringResource(R.string.revision_buddy_subject)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sample.topic, onValueChange = {}, readOnly = true,
                    label = { Text(stringResource(R.string.revision_buddy_topic)) }, modifier = Modifier.fillMaxWidth())
            }
            PracticeScene.BUDDY_TIME -> {
                Text(stringResource(R.string.buddy_guide_sample_date), style = MaterialTheme.typography.titleMedium)
                AndroidView(factory = { revisionTimeWheels(it, LocalTime.of(17, 0), isDark = pickerDark).first },
                    modifier = Modifier.fillMaxWidth().height(184.dp).tutorialTarget(scene.target))
            }
            PracticeScene.BUDDY_VOICE -> {
                RevisionTicket(sample)
                Surface(Modifier.fillMaxWidth().tutorialTarget(scene.target),
                    shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Mic, null)
                        Text(stringResource(R.string.buddy_guide_voice_title))
                    }
                }
            }
            PracticeScene.BUDDY_REMINDER -> {
                Box(Modifier.tutorialTarget(scene.target)) {
                    RevisionReminderTimeline(LocalDateTime.now().plusDays(1))
                }
                RevisionReminderSetupCard(ReminderBlocker.NOTIFICATIONS, onFix = {})
            }
            PracticeScene.BUDDY_DONE -> {
                RevisionTicket(sample)
                RevisionPrimary(stringResource(R.string.revision_buddy_done), icon = Icons.Default.Check,
                    modifier = Modifier.fillMaxWidth().tutorialTarget(scene.target), onClick = {})
            }
            PracticeScene.BUDDY_RESCHEDULE -> {
                RevisionTicket(sample, expired = true)
                RevisionPrimary(stringResource(R.string.revision_buddy_new_time), icon = Icons.Default.Schedule,
                    modifier = Modifier.fillMaxWidth().tutorialTarget(scene.target), onClick = {})
                Text(stringResource(R.string.revision_buddy_quick_pick), style = MaterialTheme.typography.bodyLarge)
            }
            PracticeScene.BUDDY_PROGRESS -> {
                Text(stringResource(R.string.revision_buddy_completed), style = MaterialTheme.typography.titleMedium)
                val done = sample.copy(completedAt = now)
                Box(Modifier.tutorialTarget(scene.target)) {
                    RevisionSubjectCard(listOf(done), onClick = {}, allRevisions = listOf(done, sample.copy(id = "pending-sample")))
                }
            }
            else -> error("Unsupported Revision Buddy practice scene: $scene")
        }
    }
}
