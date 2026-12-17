package com.safarparmar.app.feature.revisionbuddy

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.safarparmar.app.performance.LocalMotionPolicy
import com.safarparmar.app.ui.components.SafarMenuAction
import com.safarparmar.app.ui.components.SafarOverflowMenu
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.safarparmar.app.ui.theme.isLightBackground
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.IconButton
import com.composables.ui.components.Text as UiText
import com.composables.ui.components.TextField
import com.safarparmar.app.R
import com.safarparmar.app.notifications.rememberNotificationPermissionRequester
import com.safarparmar.app.ui.ekagra.focusshield.FocusShieldPermissionHelper
import com.safarparmar.app.ui.theme.SafarComposablesTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@HiltViewModel
internal class RevisionBuddyViewModel @Inject constructor(val reminders: RevisionBuddyReminders) : ViewModel() {
    val entries = reminders.revisions
    fun enableNotifications() { viewModelScope.launch { reminders.enableNotifications() } }
    var busy by mutableStateOf(false)
        private set
    var message by mutableIntStateOf(0)
    fun change(success: Int, action: suspend () -> Unit, finished: () -> Unit = {}) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                action()
                message = success
                finished()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                message = R.string.revision_buddy_error
            } finally { busy = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RevisionBuddyScreen(
    onBack: () -> Unit,
    initialId: String? = null,
    initialEdit: Boolean = false,
    model: RevisionBuddyViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val rows by model.entries.collectAsStateWithLifecycle(initialValue = null)
    val appNotifications by model.reminders.notificationsEnabled.collectAsStateWithLifecycle(initialValue = true)
    var channelAllowed by remember { mutableStateOf(true) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var rescheduling by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSubject by rememberSaveable { mutableStateOf<String?>(null) }
    var completed by rememberSaveable { mutableStateOf(false) }
    var openedLink by rememberSaveable(initialId, initialEdit) { mutableStateOf(false) }
    // First visit explains the feature; links from notifications go straight to the revision.
    var showIntro by rememberSaveable { mutableStateOf(initialId.isNullOrBlank() && !model.reminders.introSeen()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var notificationsAllowed by remember { mutableStateOf(true) }
    var exactAllowed by remember { mutableStateOf(true) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val requester = rememberNotificationPermissionRequester { notificationsAllowed = it }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(model.message) {
        val message = model.message
        if (message != 0) {
            snack.showSnackbar(context.getString(message))
            model.message = 0
        }
    }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            model.reminders.reconcile()
            while (true) {
                notificationsAllowed = FocusShieldPermissionHelper.hasNotificationPermission(context)
                exactAllowed = model.reminders.exactAlarmsAllowed()
                channelAllowed = model.reminders.channelAllowed()
                now = System.currentTimeMillis()
                kotlinx.coroutines.delay(1000)
            }
        }
    }
    LaunchedEffect(rows, initialId, initialEdit) {
        val all = rows ?: return@LaunchedEffect
        if (!openedLink) {
            val entry = all.firstOrNull { it.id == initialId }
            completed = entry?.completedAt != null
            if (entry?.completedAt != null) selectedSubject = revisionSubjectKey(entry.subject)
            if (!initialEdit) selectedId = entry?.id
            if (initialEdit && entry != null && entry.completedAt == null) rescheduling = entry.id
            openedLink = true
        }
    }
    BackHandler(editing != null || selectedId != null || selectedSubject != null) {
        if (!model.busy) {
            when {
                editing != null -> editing = null
                selectedId != null -> selectedId = null
                else -> selectedSubject = null
            }
        }
    }
    com.safarparmar.app.ui.ekagra.focusshield.KavachCommandTheme {
        val startGuide = RevisionBuddyTutorialEntry(
            eligible = editing == null && selectedId == null && selectedSubject == null && rescheduling == null,
            onPrepare = { showIntro = false },
        )
        val guideDescription = stringResource(R.string.buddy_guide_open)
        val motion = LocalMotionPolicy.current
        val destination = editing?.let { "edit:$it" } ?: selectedId?.let { "detail:$it" }
            ?: selectedSubject?.let { "subject:$it" } ?: "list"
        AnimatedContent(targetState = destination, transitionSpec = {
            (fadeIn(tween(motion.navigationMillis)) + scaleIn(tween(motion.navigationMillis), initialScale = .97f))
                .togetherWith(fadeOut(tween(motion.navigationMillis)))
        }, label = "revisionNavigation") { screen ->
        if (screen.startsWith("edit:")) {
            val editorId = screen.removePrefix("edit:")
            val original = rows?.firstOrNull { it.id == editorId }
            key(editorId) {
                val remindersOff = !notificationsAllowed || !appNotifications || !channelAllowed
                RevisionEditor(original, model.busy, snack, remindersOff = remindersOff, exactOff = !exactAllowed,
                    onTurnOnReminders = {
                        when {
                            !notificationsAllowed -> requester()
                            !appNotifications -> model.enableNotifications()
                            else -> context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }
                    },
                    onAllowExact = {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.fromParts("package", context.packageName, null)))
                    },
                    onBack = { editing = null }) { subject, topic, at, voice, voiceChanged, reminderLead ->
                    model.change(if (remindersOff) R.string.revision_buddy_saved_no_reminders else 0,
                        action = { model.reminders.save(original?.id, subject, topic, at, voice, replaceVoice = voiceChanged,
                            reminderLeadMillis = reminderLead, replaceReminder = true) },
                        finished = { editing = null; completed = false })
                }
            }
        } else if (screen.startsWith("detail:")) {
            val row = rows?.firstOrNull { it.id == screen.removePrefix("detail:") }
            if (row != null) RevisionDetail(row, rows.orEmpty(), model, snack,
                onBack = { selectedId = null }, onNewTime = { rescheduling = row.id },
                onEdit = { editing = row.id },
                onDelete = { model.change(0, { model.reminders.delete(row.id) }, { selectedId = null }) },
                onNext = { selectedId = it })
        } else if (screen.startsWith("subject:")) {
            RevisionSubjectScreen(
                subjectKey = screen.removePrefix("subject:"),
                rows = rows.orEmpty(),
                onBack = { selectedSubject = null },
                onOpenRevision = { selectedId = it },
            )
        } else {
            Scaffold(
                topBar = { TopAppBar(title = { Text(stringResource(R.string.revision_buddy_title)) }, navigationIcon = {
                    IconButton(onClick = onBack, style = ButtonStyle.Ghost) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.revision_buddy_back))
                    }
                }, actions = {
                    IconButton(onClick = startGuide, style = ButtonStyle.Ghost,
                        modifier = Modifier.semantics { contentDescription = guideDescription }) {
                        RevisionBuddyMascot(size = 44.dp)
                    }
                    IconButton(onClick = { showIntro = true }, style = ButtonStyle.Ghost) {
                        Icon(Icons.Outlined.Info, stringResource(R.string.revision_buddy_how_it_works))
                    }
                }) },
                snackbarHost = { SnackbarHost(snack) },
                floatingActionButton = {
                    RevisionPrimary(stringResource(R.string.revision_buddy_add), icon = Icons.Default.Add,
                        modifier = Modifier.revisionPop(), onClick = { editing = "" })
                },
            ) { padding ->
                val pending = rows.orEmpty().filter { it.completedAt == null }
                    .sortedBy { it.remindLaterAt ?: it.scheduledAt }
                val upcoming = nextUpcomingRevision(pending, now)
                val displayed = if (completed) rows.orEmpty().filter { it.completedAt != null }.sortedByDescending { it.completedAt }
                    else pending
                val gridColumns = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 360 &&
                    androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.3f) 2 else 1
                LazyColumn(Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val blocker = when {
                        !notificationsAllowed || !appNotifications || !channelAllowed -> ReminderBlocker.NOTIFICATIONS
                        !exactAllowed -> ReminderBlocker.EXACT
                        else -> null
                    }
                    if (blocker != null) item(key = "setup") {
                        RevisionReminderSetupCard(blocker, modifier = Modifier.animateItem().revisionAppear(), onFix = {
                            when {
                                blocker == ReminderBlocker.EXACT -> context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.fromParts("package", context.packageName, null)))
                                !notificationsAllowed -> requester()
                                !appNotifications -> model.enableNotifications()
                                else -> context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                            }
                        })
                    }
                    item {
                        TabRow(selectedTabIndex = if (completed) 1 else 0,
                            containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.primary) {
                            Tab(selected = !completed, onClick = { completed = false },
                                text = { Text(stringResource(R.string.revision_buddy_pending)) })
                            Tab(selected = completed, onClick = { completed = true },
                                text = { Text(stringResource(R.string.revision_buddy_completed)) })
                        }
                    }
                    if (rows == null) item { CircularProgressIndicator() }
                    else if (displayed.isEmpty()) item {
                        RevisionEmptyState(
                            title = stringResource(if (completed) R.string.revision_buddy_no_completed else if (rows.orEmpty().isNotEmpty())
                                R.string.revision_buddy_all_done else R.string.revision_buddy_empty),
                            finished = completed || rows.orEmpty().isNotEmpty(),
                        )
                    }
                    if (completed) {
                        val subjects = displayed.groupBy { revisionSubjectKey(it.subject) }
                        items(subjects.entries.toList().chunked(gridColumns), key = { "subjects:" + it.first().key }) { group ->
                            Row(Modifier.fillMaxWidth().animateItem().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                group.forEach { (subject, revisions) ->
                                    RevisionSubjectCard(
                                        revisions = revisions,
                                        allRevisions = rows.orEmpty().filter { revisionSubjectKey(it.subject) == subject },
                                        onClick = { selectedSubject = subject },
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                    )
                                }
                                if (group.size < gridColumns) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else {
                        items(displayed, key = { it.id }) { row ->
                            val expired = revisionTiming(row, now) == RevisionTiming.EXPIRED
                            val featured = row.id == upcoming?.id
                            if (expired) Column(Modifier.animateItem().revisionAppear(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RevisionTicket(row, onClick = { selectedId = row.id }, expired = true)
                                // Missed revisions need a new time or a tick, so offer both right here.
                                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    RevisionPrimary(stringResource(R.string.revision_buddy_new_time), enabled = !model.busy,
                                        modifier = Modifier.weight(1f), icon = Icons.Default.Schedule) { rescheduling = row.id }
                                    RevisionSecondary(stringResource(R.string.revision_buddy_done), Icons.Default.Check,
                                        enabled = !model.busy, modifier = Modifier.weight(1f)) {
                                        model.change(0, { model.reminders.respond(row.id, RevisionBuddyReminders.COMPLETE) })
                                    }
                                }
                            }
                            else if (featured) RevisionTicket(row, onClick = { selectedId = row.id },
                                modifier = Modifier.animateItem().revisionAppear())
                            else {
                                Column(Modifier.animateItem().fillMaxWidth().clickable { selectedId = row.id }
                                    .padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(if (row.completedAt != null) Icons.Default.CheckCircleOutline else Icons.Default.AutoStories,
                                            null, Modifier.padding(end = 10.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(row.subjectName, style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f))
                                        if (row.voiceNote != null) Icon(Icons.Default.Mic, stringResource(R.string.revision_buddy_voice_play),
                                            Modifier.padding(horizontal = 6.dp).size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    if (row.topic.isNotBlank()) Text(row.topic, style = MaterialTheme.typography.bodyMedium)
                                    Text(revisionDate(row.remindLaterAt ?: row.scheduledAt)
                                        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall)
                                    HorizontalDivider(Modifier.padding(top = 10.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showIntro) RevisionIntro(
        onDismiss = { model.reminders.markIntroSeen(); showIntro = false },
        onAdd = { model.reminders.markIntroSeen(); showIntro = false; editing = "" },
    )
    rescheduling?.let { id -> rows?.firstOrNull { it.id == id && it.completedAt == null } }?.let { row ->
        RevisionReschedule(row, onDismiss = { rescheduling = null },
            onPast = { rescheduling = null; model.message = R.string.revision_buddy_time_past },
            onPick = { at ->
                rescheduling = null
                model.change(0,
                    action = { model.reminders.save(row.id, row.subject, row.topic, at) },
                    finished = { completed = false })
            })
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RevisionEditor(
    original: Revision?,
    busy: Boolean,
    snack: SnackbarHostState,
    remindersOff: Boolean,
    exactOff: Boolean,
    onTurnOnReminders: () -> Unit,
    onAllowExact: () -> Unit,
    onBack: () -> Unit,
    onSave: (String, String, Long, String?, Boolean, Long?) -> Unit,
) {
    val context = LocalContext.current
    val pickerDark = !MaterialTheme.colorScheme.background.isLightBackground()
    val subject = rememberTextFieldState(original?.subject.orEmpty())
    val topic = rememberTextFieldState(original?.topic.orEmpty())
    // After a snooze the revision is really at remindLaterAt; a time already past is useless.
    val initial = original?.let { LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it.remindLaterAt ?: it.scheduledAt), ZoneId.systemDefault()) }
        ?.takeIf { it.isAfter(LocalDateTime.now()) }
        ?: LocalDateTime.now().plusHours(1)
    var date by rememberSaveable { mutableStateOf(initial.toLocalDate().toString()) }
    var time by rememberSaveable { mutableStateOf(initial.toLocalTime().withSecond(0).withNano(0).toString()) }
    var reminderLead by rememberSaveable { mutableStateOf(original?.reminderLeadMillis) }
    var reminderError by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var voice by rememberSaveable { mutableStateOf(original?.voiceNote?.takeIf { RevisionVoiceFiles.exists(context, it) }) }
    var voiceChanged by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(if (original == null) R.string.revision_buddy_add else R.string.revision_buddy_edit_details)) },
            navigationIcon = { IconButton(onClick = onBack, enabled = !busy, style = ButtonStyle.Ghost) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.revision_buddy_back))
            } })
    }, snackbarHost = { SnackbarHost(snack) }, bottomBar = {
        Surface { Box(Modifier.navigationBarsPadding().imePadding().padding(20.dp)) {
            RevisionPrimary(stringResource(R.string.revision_buddy_save),
                enabled = !busy, modifier = Modifier.fillMaxWidth(), solid = true, onClick = {
                val at = LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(ZoneId.systemDefault())
                    .toInstant().toEpochMilli()
                error = subject.text.isBlank() || !revisionTimesAllowed(at, reminderLead, original, System.currentTimeMillis())
                if (!error) onSave(subject.text.toString().trim(), topic.text.toString().trim(), at, voice, voiceChanged, reminderLead)
            })
        } }
    }) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding).imePadding()) {
        val availableHeight = maxHeight
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .heightIn(min = availableHeight).padding(20.dp),
            verticalArrangement = Arrangement.Top) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Without reminders the whole feature fails, so this comes before the form.
            if (remindersOff) RevisionReminderSetupCard(ReminderBlocker.NOTIFICATIONS, onTurnOnReminders)
            else if (exactOff) RevisionReminderSetupCard(ReminderBlocker.EXACT, onAllowExact)
            RevisionEditorField(subject, stringResource(R.string.revision_buddy_subject),
                stringResource(R.string.revision_buddy_subject_hint), !busy, required = true)
            RevisionEditorField(topic, stringResource(R.string.revision_buddy_topic_optional),
                stringResource(R.string.revision_buddy_topic_hint), !busy)
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                HorizontalDivider(Modifier.weight(1f))
                Text(stringResource(R.string.revision_buddy_or), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                HorizontalDivider(Modifier.weight(1f))
            }
            RevisionVoiceEditor(voice, enabled = !busy, onChange = { next ->
                if (voice != null && voice != original?.voiceNote) RevisionVoiceFiles.delete(context, voice)
                voice = next
                voiceChanged = true
            }, onMessage = { message -> scope.launch { snack.showSnackbar(context.getString(message)) } })
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f),
                RoundedCornerShape(20.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    val selectedDay = LocalDate.parse(date)
                    val monday = selectedDay.minusDays((selectedDay.dayOfWeek.value - 1).toLong())
                    repeat(7) { offset ->
                        val day = monday.plusDays(offset.toLong())
                        val selected = day == selectedDay
                        Surface(onClick = { date = day.toString() }, enabled = !busy && !day.isBefore(LocalDate.now()),
                            color = Color.Transparent, shape = androidx.compose.foundation.shape.CircleShape,
                            border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(day.format(DateTimeFormatter.ofPattern("EEEEE")),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // Stack on narrow screens / large fonts rather than truncate either control.
                BoxWithConstraints {
                    val stack = maxWidth < 340.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
                    val dateControl: @Composable (Modifier) -> Unit = { modifier ->
                        RevisionScheduleControl(stringResource(R.string.revision_buddy_date),
                            LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                            Icons.Default.CalendarToday, !busy, modifier) {
                            showRevisionDatePicker(context, LocalDate.parse(date), isDark = pickerDark) { date = it.toString() }
                        }
                    }
                    val timeControl: @Composable (Modifier) -> Unit = { modifier ->
                        RevisionScheduleControl(stringResource(R.string.revision_buddy_time),
                            LocalTime.parse(time).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
                            Icons.Default.Schedule, !busy, modifier) {
                            showRevisionWheelTimePicker(context, LocalTime.parse(time), isDark = pickerDark) { time = it.toString() }
                        }
                    }
                    if (stack) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        dateControl(Modifier.fillMaxWidth()); timeControl(Modifier.fillMaxWidth())
                    } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        dateControl(Modifier.weight(1f)); timeControl(Modifier.weight(1f))
                    }
                }
            }
            val revisionTime = LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time))
            val selectedReminder = reminderLead?.let { revisionDate(revisionTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - it) }
            RevisionScheduleControl(stringResource(R.string.revision_buddy_reminder_optional),
                selectedReminder?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
                    ?: stringResource(R.string.revision_buddy_reminder_hint),
                Icons.Default.NotificationsNone, !busy, Modifier.fillMaxWidth()) {
                val start = (selectedReminder ?: revisionTime.minusMinutes(30)).coerceAtLeast(LocalDateTime.now())
                showRevisionDatePicker(context, start.toLocalDate(), isDark = pickerDark) { pickedDate ->
                    showRevisionWheelTimePicker(context, start.toLocalTime(), isDark = pickerDark) { pickedTime ->
                        val picked = LocalDateTime.of(pickedDate, pickedTime)
                        val pickedAt = picked.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        val dueAt = revisionTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        if (pickedAt <= System.currentTimeMillis() || pickedAt > dueAt) reminderError = true
                        else { reminderLead = dueAt - pickedAt; reminderError = false }
                    }
                }
            }
            if (reminderLead != null) TextButton(onClick = { reminderLead = null; reminderError = false }, enabled = !busy) {
                Text(stringResource(R.string.revision_buddy_reminder_reset))
            }
            if (reminderError) Text(stringResource(R.string.revision_buddy_reminder_validation), color = MaterialTheme.colorScheme.error)
            RevisionReminderTimeline(revisionTime, Modifier.padding(horizontal = 4.dp), reminderLead)
            if (error) Text(stringResource(R.string.revision_buddy_validation), color = MaterialTheme.colorScheme.error)
            }
        }
        }
    }
}

/** One surface per field; no second input container inside the card. */
@Composable
private fun RevisionEditorField(
    state: androidx.compose.foundation.text.input.TextFieldState,
    label: String, hint: String, enabled: Boolean, required: Boolean = false,
) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                if (required) Text(stringResource(R.string.revision_buddy_required),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextField(state = state, accessibilityLabel = label, modifier = Modifier.fillMaxWidth(),
                placeholder = { UiText(hint) }, enabled = enabled, backgroundColor = Color.Transparent,
                borderColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface,
                fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp))
        }
    }
}

/** Label and value have independent lines and can grow with font size. */
@Composable
private fun RevisionScheduleControl(label: String, value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    Surface(onClick = onClick, enabled = enabled, color = Color.Transparent,
        shape = RoundedCornerShape(12.dp), modifier = modifier.heightIn(min = 64.dp)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RevisionDetail(
    row: Revision,
    rows: List<Revision>,
    model: RevisionBuddyViewModel,
    snack: SnackbarHostState,
    onBack: () -> Unit,
    onNewTime: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onNext: (String) -> Unit,
) {
    var laterOpen by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(row.id) { mutableStateOf(false) }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.revision_buddy_delete_title)) },
        text = { Text(stringResource(if (row.voiceNote != null) R.string.revision_buddy_delete_body_voice
            else R.string.revision_buddy_delete_body, row.displayTopic)) },
        confirmButton = {
            TextButton(onClick = { confirmDelete = false; onDelete() }, enabled = !model.busy) {
                Text(stringResource(R.string.revision_buddy_delete_action), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
    var detailNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                detailNow = System.currentTimeMillis()
                kotlinx.coroutines.delay(1000)
            }
        }
    }
    val expired = revisionTiming(row, detailNow) == RevisionTiming.EXPIRED
    val next = rows.filter { it.completedAt == null && it.id != row.id }.minByOrNull { it.remindLaterAt ?: it.scheduledAt }
    val duration = LocalMotionPolicy.current.navigationMillis
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.revision_buddy_detail)) }, navigationIcon = {
            IconButton(onClick = onBack, style = ButtonStyle.Ghost) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.revision_buddy_back))
            }
        }, actions = {
            if (row.completedAt == null) IconButton(onClick = onEdit, enabled = !model.busy, style = ButtonStyle.Ghost) {
                Icon(Icons.Default.Edit, stringResource(R.string.revision_buddy_edit_details))
            }
            IconButton(onClick = { confirmDelete = true }, enabled = !model.busy, style = ButtonStyle.Ghost) {
                Icon(Icons.Default.DeleteOutline, stringResource(R.string.revision_buddy_delete))
            }
        })
    }, snackbarHost = { SnackbarHost(snack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            RevisionTicket(row, expired = expired)
            if (RevisionVoiceFiles.exists(LocalContext.current, row.voiceNote)) RevisionVoicePlayback(requireNotNull(row.voiceNote))
            RevisionReminderTimeline(revisionDate(row.scheduledAt), reminderLeadMillis = row.reminderLeadMillis)
            AnimatedContent(targetState = row.completedAt != null,
                transitionSpec = { fadeIn(tween(duration)).togetherWith(fadeOut(tween(duration))) },
                label = "revisionCompleted") { finished ->
                if (finished) {
                    Column(Modifier.fillMaxWidth().clip(RevisionTicketShape).background(revisionPaper()).padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        RevisionCompletion()
                        Text(stringResource(R.string.revision_buddy_completion_title), style = MaterialTheme.typography.headlineSmall)
                        HorizontalDivider()
                        if (next != null) {
                            Text(stringResource(R.string.revision_buddy_next, next.displayTopic,
                                revisionDate(next.remindLaterAt ?: next.scheduledAt).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))))
                            Button(onClick = { onNext(next.id) }, style = ButtonStyle.Ghost) {
                                UiText(stringResource(R.string.revision_buddy_continue))
                            }
                        } else Text(stringResource(R.string.revision_buddy_all_done))
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RevisionPrimary(stringResource(R.string.revision_buddy_complete), enabled = !model.busy,
                            modifier = Modifier.fillMaxWidth(), icon = Icons.Default.Check) {
                            model.change(0, { model.reminders.respond(row.id, RevisionBuddyReminders.COMPLETE) })
                        }
                        // Before the revision is due, "remind later" would move it earlier, so only
                        // a new time is offered.
                        if (detailNow < (row.remindLaterAt ?: row.scheduledAt)) Button(onClick = onNewTime,
                            style = ButtonStyle.Ghost, enabled = !model.busy) {
                            com.composables.ui.components.Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            UiText(stringResource(R.string.revision_buddy_edit))
                        } else SafarOverflowMenu(
                            expanded = laterOpen,
                            onExpandedChange = { laterOpen = it },
                            actions = listOf(
                                SafarMenuAction(stringResource(R.string.revision_buddy_later), onClick = {
                                    model.change(R.string.revision_buddy_postponed, {
                                        model.reminders.respond(row.id, RevisionBuddyReminders.LATER)
                                    })
                                }, enabled = !model.busy),
                                SafarMenuAction(stringResource(R.string.revision_buddy_edit), onClick = onNewTime, enabled = !model.busy),
                            ),
                            anchor = {
                                Button(onClick = { laterOpen = !laterOpen }, style = ButtonStyle.Ghost, enabled = !model.busy) {
                                    UiText(stringResource(R.string.revision_buddy_later_options))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
