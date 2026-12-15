package com.safarparmar.app.ui.ekagra.focusshield

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.composables.ui.components.Button
import com.composables.ui.components.ButtonStyle
import com.composables.ui.components.IconButton
import com.composables.ui.components.Text as ButtonText
import com.composables.ui.components.TextField
import com.safarparmar.app.R
import com.safarparmar.app.notifications.rememberNotificationPermissionRequester
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
internal class StudyScheduleViewModel @Inject constructor(
    private val apps: InstalledAppsLoader,
    private val shield: FocusShieldRepository,
) : ViewModel() {
    suspend fun loadApps(context: Context) = apps.loadLaunchableApps().filterNot {
        KavachYoutubePolicy.isManagedByYoutubeFocus(context, it.packageName)
    }
    fun defaultApps() = shield.selectedPackages()
}

private fun Context.studyTime(minute: Int): String =
    LocalTime.of(minute / 60, minute % 60).format(
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"),
    )

private fun Context.studyTime(time: ZonedDateTime) = studyTime(time.hour * 60 + time.minute)

@Composable
internal fun rememberKavachScheduleStatus(): String {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var status by remember(context) { mutableStateOf(scheduleStatus(context)) }
    LaunchedEffect(context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                status = scheduleStatus(context)
                delay(1_000)
            }
        }
    }
    return status
}

@Composable
internal fun ActiveScheduleAfterFocus() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val active by produceState<StudyWindow?>(null, context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = if (KavachAlwaysOnPrefs.isActive(context) && KavachStudySchedules.canBlock(context) &&
                    KavachStudySchedules.canSchedule(context)) {
                    val blocked = KavachAlwaysOnPrefs.packages(context)
                    KavachStudySchedules.active(context).filter {
                        it.schedule.packages?.any { pkg -> pkg in blocked } ?: blocked.isNotEmpty()
                    }.maxByOrNull { it.ends }
                } else null
                delay(1_000)
            }
        }
    }
    active?.let {
        Text(
            stringResource(R.string.kavach_schedule_after_focus, it.schedule.name, context.studyTime(it.ends)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun scheduleStatus(context: Context): String {
    val now = ZonedDateTime.now()
    val windows = KavachStudySchedules.read(context).flatMap { it.windows(now) }
    if (windows.isNotEmpty() && (!KavachStudySchedules.canBlock(context) || !KavachStudySchedules.canSchedule(context))) {
        return context.getString(R.string.kavach_schedule_setup_needed)
    }
    val active = windows.filter { it.contains(now) }.minByOrNull { it.ends }
    if (active != null && KavachAlwaysOnPrefs.isActive(context)) {
        return context.getString(R.string.kavach_schedule_status_active, active.schedule.name, context.studyTime(active.ends))
    }
    val next = windows.filter { it.starts.isAfter(now) }.minByOrNull { it.starts }
    return next?.let {
        context.getString(R.string.kavach_schedule_status_next, it.schedule.name,
            it.starts.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), context.studyTime(it.starts))
    } ?: context.getString(R.string.kavach_schedule_status_idle)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KavachStudyScheduleScreen(onBack: () -> Unit, model: StudyScheduleViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var schedules by remember { mutableStateOf(KavachStudySchedules.read(context)) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var access by remember { mutableStateOf(scheduleAccess(context)) }

    fun update(list: List<KavachStudySchedule>) {
        KavachStudySchedules.write(context, list)
        KavachStudySchedules.refresh(context)
        schedules = list
    }

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            KavachStudySchedules.refresh(context)
            while (true) {
                now = ZonedDateTime.now()
                access = scheduleAccess(context)
                delay(1_000)
            }
        }
    }

    KavachCommandTheme {
        val editing = editId
        BackHandler(editing != null) { editId = null }
        if (editing != null) {
            key(editing) {
                val original = schedules.find { it.id == editing }
                StudyScheduleEditor(
                    original = original,
                    model = model,
                    onBack = { editId = null },
                    onSave = { saved ->
                        update(if (original == null) schedules + saved else schedules.map { if (it.id == saved.id) saved else it })
                        editId = null
                    },
                    onDelete = {
                        update(schedules.filterNot { it.id == editing })
                        editId = null
                    },
                )
            }
        } else {
            StudyScheduleScaffold(
                title = stringResource(R.string.kavach_study_schedules),
                onBack = onBack,
                action = stringResource(R.string.kavach_schedule_new),
                onAction = { editId = "" },
            ) { padding ->
                LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (access.missing && schedules.any { it.enabled }) item { ScheduleAccess(access) }
                    if (schedules.isEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 20.dp)) {
                                Icon(Icons.Default.CalendarToday, null, tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(R.string.kavach_schedule_empty_title), style = MaterialTheme.typography.headlineSmall)
                                Text(stringResource(R.string.kavach_schedule_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        item { Text(stringResource(R.string.kavach_schedule_notice), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(schedules, key = { it.id }) { schedule ->
                            val active = schedule.windows(now).firstOrNull { it.contains(now) }
                            val status = when {
                                !schedule.enabled -> stringResource(R.string.kavach_schedule_paused)
                                (schedule.packages ?: model.defaultApps()).isEmpty() -> stringResource(R.string.kavach_schedule_apps_error)
                                access.missing -> stringResource(R.string.kavach_schedule_setup_needed)
                                active != null && KavachAlwaysOnPrefs.isActive(context) ->
                                    stringResource(R.string.kavach_schedule_active_until, context.studyTime(active.ends))
                                else -> null
                            }
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                                Row(Modifier.fillMaxWidth().padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable { editId = schedule.id }.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(schedule.name, style = MaterialTheme.typography.titleMedium)
                                        Text(stringResource(R.string.kavach_schedule_range, context.studyTime(schedule.start), context.studyTime(schedule.end)))
                                        val daysLabel = repeatLabel(schedule.days)
                                        Text(if (status == null) daysLabel else stringResource(R.string.kavach_schedule_row_detail, daysLabel, status),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (schedule.end < schedule.start) Text(stringResource(R.string.kavach_schedule_next_day),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    val label = stringResource(R.string.kavach_schedule_enable, schedule.name)
                                    Switch(schedule.enabled, onCheckedChange = { enabled ->
                                        update(schedules.map { if (it.id == schedule.id) it.copy(enabled = enabled) else it })
                                    }, modifier = Modifier.semantics { contentDescription = label })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun repeatLabel(days: Set<Int>): String = when (days) {
    (1..7).toSet() -> stringResource(R.string.kavach_schedule_every_day)
    (1..5).toSet() -> stringResource(R.string.kavach_schedule_weekdays)
    else -> days.sorted().joinToString(", ") { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
}

private data class ScheduleAccessState(val usage: Boolean, val overlay: Boolean, val alarms: Boolean) {
    val missing get() = !usage || !overlay || !alarms
}

private fun scheduleAccess(context: Context) = ScheduleAccessState(
    usage = FocusShieldPermissionHelper.hasUsageStatsPermission(context),
    overlay = FocusShieldPermissionHelper.hasOverlayPermission(context),
    alarms = KavachStudySchedules.canSchedule(context),
)

@Composable
private fun ScheduleAccess(access: ScheduleAccessState) {
    val context = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.kavach_schedule_access_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.kavach_schedule_access_body), style = MaterialTheme.typography.bodySmall)
            if (!access.usage) {
                Button(style = ButtonStyle.Outlined, onClick = { FocusShieldPermissionHelper.openUsageAccessSettings(context) }) {
                    ButtonText(stringResource(R.string.kavach_schedule_usage_access))
                }
            }
            if (!access.overlay) {
                Button(style = ButtonStyle.Outlined, onClick = { FocusShieldPermissionHelper.openOverlaySettings(context) }) {
                    ButtonText(stringResource(R.string.kavach_schedule_overlay_access))
                }
            }
            if (!access.alarms) {
                Button(style = ButtonStyle.Outlined, onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.fromParts("package", context.packageName, null))) }
                }) { ButtonText(stringResource(R.string.kavach_schedule_alarm_access)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyScheduleScaffold(
    title: String,
    onBack: () -> Unit,
    action: String,
    onAction: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(title = { Text(title) }, navigationIcon = {
                IconButton(onClick = onBack, style = ButtonStyle.Ghost) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.kavach_schedule_close))
                }
            })
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Button(onClick = onAction, style = ButtonStyle.Primary, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        ButtonText(action)
                    }
                }
            }
        },
        content = content,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyScheduleEditor(
    original: KavachStudySchedule?,
    model: StudyScheduleViewModel,
    onBack: () -> Unit,
    onSave: (KavachStudySchedule) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val name = rememberTextFieldState(original?.name.orEmpty())
    var days by rememberSaveable { mutableStateOf(ArrayList(original?.days ?: (1..5).toSet())) }
    var start by rememberSaveable { mutableIntStateOf(original?.start ?: 8 * 60) }
    var end by rememberSaveable { mutableIntStateOf(original?.end ?: 9 * 60) }
    var reminder by rememberSaveable { mutableStateOf(original?.reminder ?: false) }
    var customApps by rememberSaveable { mutableStateOf(original?.packages?.let { ArrayList(it) }) }
    var choosingApps by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableIntStateOf(0) }
    val defaultApps = model.defaultApps()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var hasNotifications by remember { mutableStateOf(FocusShieldPermissionHelper.hasNotificationPermission(context)) }
    val requestNotifications = rememberNotificationPermissionRequester { hasNotifications = it }
    LaunchedEffect(context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            hasNotifications = FocusShieldPermissionHelper.hasNotificationPermission(context)
        }
    }

    if (choosingApps) {
        BackHandler { choosingApps = false }
        StudyScheduleApps(model, defaultApps, customApps, onBack = { choosingApps = false }) {
            customApps = it
            choosingApps = false
            error = 0
        }
        return
    }

    fun save() {
        val title = name.text.toString().trim()
        error = when {
            title.isEmpty() -> R.string.kavach_schedule_name_error
            days.isEmpty() -> R.string.kavach_schedule_days_error
            start == end -> R.string.kavach_schedule_time_error
            (customApps ?: defaultApps).isEmpty() -> R.string.kavach_schedule_apps_error
            else -> 0
        }
        if (error != 0) return
        onSave(KavachStudySchedule(
            id = original?.id ?: UUID.randomUUID().toString(), name = title.take(60),
            days = days.toSet(), start = start, end = end, packages = customApps?.toSet(),
            reminder = reminder, enabled = original?.enabled ?: true,
        ))
    }

    StudyScheduleScaffold(
        title = stringResource(if (original == null) R.string.kavach_schedule_new else R.string.kavach_schedule_edit),
        onBack = onBack,
        action = stringResource(R.string.kavach_schedule_save),
        onAction = ::save,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val fieldLabel = stringResource(R.string.kavach_schedule_name)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(fieldLabel, style = MaterialTheme.typography.titleSmall)
                TextField(
                    state = name, accessibilityLabel = fieldLabel, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    backgroundColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface,
                    borderColor = MaterialTheme.colorScheme.outline, shape = RoundedCornerShape(14.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.kavach_schedule_timing), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val full = day.getDisplayName(TextStyle.FULL, Locale.getDefault())
                        FilterChip(
                            selected = day.value in days,
                            onClick = { days = ArrayList(if (day.value in days) days - day.value else days + day.value) },
                            modifier = Modifier.semantics { contentDescription = full },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudyTimeButton(R.string.kavach_schedule_starts, start, Modifier.weight(1f)) { start = it }
                    StudyTimeButton(R.string.kavach_schedule_ends, end, Modifier.weight(1f)) { end = it }
                }
                if (end < start) Text(stringResource(R.string.kavach_schedule_next_day),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            val count = customApps?.size ?: defaultApps.size
            val countLabel = pluralStringResource(R.plurals.kavach_schedule_app_count, count, count)
            val appsLabel = if (customApps != null) countLabel else
                stringResource(R.string.kavach_schedule_row_detail, stringResource(R.string.kavach_schedule_default_apps), countLabel)
            Row(Modifier.fillMaxWidth().clickable { choosingApps = true }.heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(R.string.kavach_schedule_apps), style = MaterialTheme.typography.titleSmall)
                    Text(appsLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
            Column {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(reminder, role = Role.Switch) { reminder = it },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.kavach_schedule_reminder), Modifier.weight(1f))
                    Switch(reminder, onCheckedChange = null)
                }
                if (reminder && !hasNotifications) {
                    Button(onClick = requestNotifications, style = ButtonStyle.Ghost) {
                        ButtonText(stringResource(R.string.kavach_schedule_notifications_off))
                    }
                }
            }
            if (error != 0) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
            if (original != null) {
                Button(onClick = { confirmDelete = true }, style = ButtonStyle.Ghost) {
                    Text(stringResource(R.string.kavach_schedule_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (confirmDelete && original != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.kavach_schedule_delete_question, original.name)) },
            confirmButton = {
                Button(onClick = onDelete, style = ButtonStyle.Destructive) {
                    ButtonText(stringResource(R.string.kavach_schedule_delete))
                }
            },
            dismissButton = {
                Button(onClick = { confirmDelete = false }, style = ButtonStyle.Ghost) {
                    ButtonText(stringResource(R.string.kavach_schedule_cancel))
                }
            },
        )
    }
}

@Composable
private fun StudyTimeButton(label: Int, minute: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    Button(modifier = modifier.heightIn(min = 54.dp), style = ButtonStyle.Outlined, onClick = {
        TimePickerDialog(context, { _, hour, min -> onChange(hour * 60 + min) },
            minute / 60, minute % 60, DateFormat.is24HourFormat(context)).apply {
            setTitle(label)
        }.show()
    }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
            Text(context.studyTime(minute), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StudyScheduleApps(
    model: StudyScheduleViewModel,
    defaultApps: Set<String>,
    customApps: ArrayList<String>?,
    onBack: () -> Unit,
    onDone: (ArrayList<String>?) -> Unit,
) {
    val context = LocalContext.current
    val apps by produceState<List<BlockedAppInfo>?>(null, model, context) { value = model.loadApps(context) }
    var useDefault by rememberSaveable { mutableStateOf(customApps == null && defaultApps.isNotEmpty()) }
    var selected by rememberSaveable { mutableStateOf(ArrayList(customApps ?: defaultApps)) }
    var showError by rememberSaveable { mutableStateOf(false) }
    StudyScheduleScaffold(
        title = stringResource(R.string.kavach_schedule_apps),
        onBack = onBack,
        action = stringResource(R.string.kavach_schedule_done),
        onAction = {
            val validCustom = selected.filter { id -> apps.orEmpty().any { it.packageName == id } }
            if (useDefault && defaultApps.isNotEmpty()) onDone(null)
            else if (validCustom.isNotEmpty()) onDone(ArrayList(validCustom))
            else showError = true
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp)) {
            if (defaultApps.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(useDefault, role = Role.Switch) {
                    useDefault = it
                    showError = false
                }, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.kavach_schedule_default_apps), modifier = Modifier.weight(1f))
                    Switch(useDefault, onCheckedChange = null)
                }
                HorizontalDivider()
            }
            if (!useDefault) {
                if (apps == null) item { CircularProgressIndicator(Modifier.padding(12.dp)) }
                if (apps?.isEmpty() == true) item { Text(stringResource(R.string.kavach_schedule_apps_empty)) }
                items(apps.orEmpty(), key = { it.packageName }) { app ->
                    val checked = app.packageName in selected
                    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).toggleable(checked, role = Role.Checkbox) {
                        selected = ArrayList(if (checked) selected - app.packageName else selected + app.packageName)
                        showError = false
                    }, verticalAlignment = Alignment.CenterVertically) {
                        app.icon?.let { drawable ->
                            val bitmap = remember(drawable) { drawable.toBitmap(width = 96, height = 96).asImageBitmap() }
                            Image(bitmap, contentDescription = null, modifier = Modifier.padding(end = 12.dp).size(30.dp))
                        }
                        Text(app.appName, Modifier.weight(1f))
                        Checkbox(checked, onCheckedChange = null)
                    }
                    HorizontalDivider()
                }
            }
            if (showError) item { Text(stringResource(R.string.kavach_schedule_apps_error), color = MaterialTheme.colorScheme.error) }
        }
    }
}
