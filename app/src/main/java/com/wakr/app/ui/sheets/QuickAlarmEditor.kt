package com.wakr.app.ui.sheets

import com.wakr.app.ui.WakrAlert
import com.wakr.app.ui.WakrButton
import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.WakrChip
import com.wakr.app.ui.WakrIconButton

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakr.app.core.*
import com.wakr.app.data.WakrMotion
import com.wakr.app.ui.AlarmNamePill
import com.wakr.app.ui.Horizon
import com.wakr.app.ui.theme.LocalWakrMotion
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

internal enum class EditStep { QUICK, ADVANCED, BACKUP }

private fun Alarm.rules(): String = buildList {
    val count = if (wake.missionMode == MissionMode.CHAIN) missions.size else missions.size.coerceAtMost(1)
    add(when (count) { 0 -> "No missions"; 1 -> "1 mission"; else -> "$count missions" })
    add(when (wake.maxSnoozes) { null -> "Unlimited snoozes"; 0 -> "No snooze"; 1 -> "1 snooze"; else -> "${wake.maxSnoozes} snoozes" })
    if (wake.unlockMissions.isNotEmpty()) add("${wake.lockBeforeRingMin.takeIf { it > 0 } ?: DEFAULT_PRE_RING_LOCK_MINUTES} min lock")
    if (wake.backupMinutes > 0) add("Backup +${wake.backupMinutes} min")
}.joinToString(" · ")

@Composable
internal fun QuickAlarmEditor(
    alarm: Alarm, creating: Boolean, page: EditStep, navigate: (EditStep) -> Unit, onUp: () -> Unit,
    setWake: (WakeOptions) -> Unit, setDays: (Set<DayOfWeek>) -> Unit, setMissions: (List<AlarmMission>) -> Unit,
    relative: Boolean, use24: Boolean, weekOrder: List<DayOfWeek>, soundLabel: String, showDelete: Boolean,
    setTime: (LocalTime) -> Unit, setName: (String) -> Unit, vibrate: (Boolean) -> Unit,
    sound: () -> Unit, onCancel: () -> Unit, onPreview: () -> Unit, onSave: (Boolean) -> Unit,
    onSkip: (() -> Unit)?, onDelete: () -> Unit,
) {
    val w = alarm.wake
    val locale = LocalConfiguration.current.locales[0]
    val clock = remember(use24, locale) { DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a", locale) }
    val colors = MaterialTheme.colorScheme
    val motion = LocalWakrMotion.current
    val quick = page == EditStep.QUICK
    var dialogue by rememberSaveable { mutableStateOf("") }
    var openRelative by rememberSaveable { mutableStateOf(relative) }
    val scrolls = EditStep.entries.map { rememberScrollState() }
    val zone = alarm.scheduleZone(ZoneId.systemDefault())
    val minute by com.wakr.app.ui.rememberWallTicker(60_000L)
    val due = remember(alarm.time, alarm.days, w, minute, zone) {
        alarm.copy(enabled = true, pausedByGroup = false, snoozedUntilMillis = null)
            .nextFire(Instant.ofEpochMilli(minute).atZone(zone))
    }
    val backup = due?.plusMinutes(w.backupMinutes.toLong())
    val backupLabel = when {
        w.backupMinutes == 0 -> "Off"
        backup == null || due == null -> "+${w.backupMinutes} min"
        else -> clock.format(backup) + if (backup.toLocalDate() != due.toLocalDate()) " · Next day" else ""
    }
    val title = when (page) {
        EditStep.QUICK -> if (creating) "New alarm" else "Edit alarm"
        EditStep.ADVANCED -> "Advanced"
        EditStep.BACKUP -> "Backup alarm"
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            WakrIconButton(onClick = if (quick) onCancel else onUp) {
                Icon(if (quick) Icons.Outlined.Close else Icons.AutoMirrored.Outlined.ArrowBack, if (quick) "Cancel" else "Back")
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLargeEmphasized)
            if (quick) {
                WakrIconButton(onClick = onPreview) { Icon(Icons.Outlined.PlayCircleOutline, "Preview alarm") }
                if (showDelete) WakrIconButton(onClick = { dialogue = "delete" }) { Icon(Icons.Outlined.Delete, "Delete alarm") }
            }
        }
        // Only the current page is measured. Slide its contents on a layer without moving Save.
        val reveal = remember(page) { Animatable(if (motion == WakrMotion.REDUCED || quick) 1f else 0f) }
        LaunchedEffect(reveal) { if (reveal.value < 1f) reveal.animateTo(1f, tween(motion.duration(195))) }
        Column(Modifier.weight(1f).fillMaxWidth().graphicsLayer {
            alpha = reveal.value
            translationX = (1f - reveal.value) * 22.dp.toPx()
        }.verticalScroll(scrolls[page.ordinal]).padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (page) {
                EditStep.QUICK -> {
                    Row(Modifier.clickable(onClickLabel = "Edit time") { dialogue = "time" }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(clock.format(alarm.time), Modifier.weight(1f, fill = false), maxLines = 1,
                            style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center,
                            autoSize = TextAutoSize.StepBased(26.sp, 80.sp, 3.sp))
                        Icon(Icons.Outlined.Edit, "Edit time", tint = colors.primary)
                    }
                    Box(Modifier.clickable(onClickLabel = "Edit alarm name") { dialogue = "name" }.padding(vertical = 5.dp)) {
                        AlarmNamePill(alarm.label.ifBlank { "Add name" })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        weekOrder.forEach { day ->
                            DayChip(day.getDisplayName(TextStyle.NARROW, locale), day in alarm.days,
                                Modifier.weight(1f).semantics { contentDescription = day.getDisplayName(TextStyle.FULL, locale) }) {
                                setDays(if (day in alarm.days) alarm.days - day else alarm.days + day)
                            }
                        }
                    }
                    val schedule = if (alarm.days.isEmpty()) w.scheduledDateEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: "Once"
                        else alarm.repeatLabel()
                    Text(listOfNotNull(schedule, w.timeZoneId, w.pausedUntilEpochDay?.let { "Paused until ${LocalDate.ofEpochDay(it)}" })
                        .joinToString(" · "), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    alarm.group?.let { group ->
                        val rule = alarm.groupRule()
                        val state = when {
                            group.paused -> "Paused"
                            rule != null && rule.end >= LocalDate.now(zone) -> "Temporary schedule · editing regular time"
                            else -> null
                        }
                        Text(listOfNotNull(group.name, state).joinToString(" · "), color = colors.primary)
                    }
                    WakeRoutineSection(w, alarm.missions, setWake, setMissions)
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHigh) {
                        Column {
                            val label = when (w.soundMode) {
                                AlarmSoundMode.ONE -> soundLabel
                                AlarmSoundMode.SURPRISE -> "Surprise me"
                                AlarmSoundMode.LOCAL_MUSIC -> "My music"
                            }
                            AlarmOptionRow("Sound", Icons.Outlined.MusicNote, label) {
                                if (w.soundMode == AlarmSoundMode.ONE) sound() else navigate(EditStep.ADVANCED)
                            }
                            AlarmOptionDivider()
                            AlarmOptionSwitchRow("Vibration", Icons.Outlined.Vibration, alarm.vibrate, vibrate)
                        }
                    }
                    Surface(onClick = { navigate(EditStep.ADVANCED) }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp), color = colors.primaryContainer) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Outlined.Tune, null)
                            Column(Modifier.weight(1f)) {
                                Text("Advanced", style = MaterialTheme.typography.titleMedium)
                                Text(alarm.rules(), style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(Icons.Outlined.ChevronRight, null)
                        }
                    }
                    if (creating) {
                        AlarmSchedulingOptions(w, alarm.isOneShot, false, alarm.time.hour, alarm.time.minute, openRelative,
                            setTime, setWake, setDays, AlarmSchedulePart.RELATIVE)
                        LaunchedEffect(Unit) { openRelative = false }
                    }
                }
                EditStep.ADVANCED -> {
                    AlarmNamePill(alarm.label.ifBlank { "Alarm" } + " · " + clock.format(alarm.time))
                    val profile = remember(w, alarm.missions) { WakeRoutine.entries.firstOrNull {
                        val p = it.profile()
                        p.missions == alarm.missions && p.applyTo(w).copy(backupMinutes = w.backupMinutes) == w
                    } }
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.primaryContainer) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(profile?.title ?: "Custom", style = MaterialTheme.typography.headlineSmall)
                                val lock = w.lockBeforeRingMin.takeIf { it > 0 } ?: DEFAULT_PRE_RING_LOCK_MINUTES
                                Text(if (w.unlockMissions.isEmpty() || due == null) alarm.rules()
                                    else "Locks at " + clock.format(due.minusMinutes(lock.toLong())), style = MaterialTheme.typography.bodyMedium)
                            }
                            Horizon(Modifier.size(82.dp, 50.dp))
                        }
                    }
                    MissionOptions(w, alarm.missions, setWake, setMissions)
                    SnoozeOptions(w, setWake)
                    WakeCheckOptions(w, setWake)
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = colors.surfaceContainerHigh) {
                        AlarmOptionRow("Backup alarm", Icons.Outlined.NotificationsNone, backupLabel) { navigate(EditStep.BACKUP) }
                    }
                    ProtectionOptions(w, setWake)
                    AdvancedSoundOptions(w, setWake)
                    AlarmEditorSection("More options", "Schedule, time zone and missed alarms", Icons.Outlined.Schedule) {
                        AlarmSchedulingOptions(w, alarm.isOneShot, true, alarm.time.hour, alarm.time.minute, false,
                            setTime, setWake, setDays)
                        if (onSkip != null) AlarmOptionRow("Skip next occurrence", Icons.Outlined.SkipNext, onClick = onSkip)
                        if (showDelete) AlarmOptionRow("Duplicate alarm", Icons.Outlined.ContentCopy) { onSave(true) }
                    }
                }
                EditStep.BACKUP -> BackupPanel(w.backupMinutes, backupLabel, alarm.label) {
                    setWake(w.copy(backupMinutes = it))
                }
            }
        }
        WakrButton(onClick = { if (quick) onSave(false) else onUp() },
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).heightIn(min = 56.dp)) {
            Text(if (quick) "Save alarm" else "Done", style = MaterialTheme.typography.titleMedium)
        }
    }

    val close = { dialogue = "" }
    when (dialogue) {
        "delete" -> WakrAlert(onDismissRequest = close, title = { Text("Delete alarm?") },
            confirmButton = { WakrTextButton(onClick = { close(); onDelete() }) { Text("Delete") } },
            dismissButton = { WakrTextButton(onClick = close) { Text("Cancel") } })
        "name" -> {
            var name by rememberSaveable { mutableStateOf(if (creating && alarm.label == "Alarm") "" else alarm.label) }
            WakrAlert(onDismissRequest = close, title = { Text("Alarm name") },
                text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }) },
                confirmButton = { WakrTextButton(onClick = { setName(name.trim()); close() }) { Text("Done") } },
                dismissButton = { WakrTextButton(onClick = close) { Text("Cancel") } })
        }
        "time" -> EditTime(alarm.time, use24, close) { setTime(it); close() }
    }
}

@Composable
private fun EditTime(time: LocalTime, use24: Boolean, close: () -> Unit, set: (LocalTime) -> Unit) {
    var hour by rememberSaveable { mutableIntStateOf(if (use24) time.hour else (time.hour + 11) % 12 + 1) }
    var minute by rememberSaveable { mutableIntStateOf(time.minute) }
    var pm by rememberSaveable { mutableStateOf(time.hour >= 12) }
    val hours = remember(use24) { if (use24) (0..23).toList() else (1..12).toList() }
    val minutes = remember { (0..59).toList() }
    WakrAlert(onDismissRequest = close, title = { Text("Set time") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlarmWheel(Modifier.weight(1f), hours, hour, { "%02d".format(it) }, "Hour") { hour = it }
                AlarmWheel(Modifier.weight(1f), minutes, minute, { "%02d".format(it) }, "Minute") { minute = it }
            }
            if (!use24) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WakrChip(selected = !pm, onClick = { pm = false }, label = { Text("AM") })
                WakrChip(selected = pm, onClick = { pm = true }, label = { Text("PM") })
            }
            Text("Tap a number to type it.", style = MaterialTheme.typography.bodyMedium)
        }
    }, confirmButton = { WakrTextButton(onClick = {
        set(LocalTime.of(if (use24) hour else hour % 12 + (if (pm) 12 else 0), minute))
    }) { Text("Set") } }, dismissButton = { WakrTextButton(onClick = close) { Text("Cancel") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackupPanel(delay: Int, backupLabel: String, label: String, change: (Int) -> Unit) {
    val enabled = delay > 0
    var previous by rememberSaveable { mutableIntStateOf(delay.takeIf { enabled } ?: 10) }
    fun select(value: Int) { previous = value; change(value) }
    var custom by rememberSaveable { mutableStateOf(false) }
    val motion = LocalWakrMotion.current
    val rise = remember { Animatable(if (motion == WakrMotion.REDUCED) 1f else 0f) }
    LaunchedEffect(enabled) {
        rise.animateTo(if (enabled) 1f else .4f, tween(motion.duration(250)))
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        AlarmOptionSwitchRow("Backup alarm", Icons.Outlined.NotificationsNone, enabled) { change(if (it) previous else 0) }
    }
    Horizon(Modifier.padding(top = 28.dp).size(208.dp, 112.dp).graphicsLayer {
        alpha = rise.value
        translationY = (1f - rise.value) * 22.dp.toPx()
    })
    Text(backupLabel, modifier = Modifier.fillMaxWidth(), maxLines = 1, textAlign = TextAlign.Center,
        style = MaterialTheme.typography.displayLarge, autoSize = TextAutoSize.StepBased(22.sp, 76.sp, 3.sp))
    if (enabled) {
        Text("$delay min after " + label.ifBlank { "the main alarm" }, textAlign = TextAlign.Center)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            listOf(5, 10, 15).forEach { n ->
                WakrChip(selected = delay == n, onClick = { select(n) }, label = { Text("$n min") })
            }
            WakrChip(selected = delay !in listOf(5, 10, 15), onClick = { custom = true }, label = { Text("Custom") })
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text("Scheduled separately when you save. Dismissing or skipping the main alarm cancels this backup. " +
            "Snooze ends by the backup time. An active mission continues without a second ringer.",
            Modifier.padding(18.dp), style = MaterialTheme.typography.bodyLarge)
    }
    if (custom) {
        var input by rememberSaveable { mutableStateOf(previous.toString()) }
        val minutes = input.toIntOrNull() ?: 0
        WakrAlert(onDismissRequest = { custom = false }, title = { Text("Backup interval") },
            text = { OutlinedTextField(input, { input = it.filter(Char::isDigit).take(3) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true, label = { Text("Minutes (1–120)") }, isError = minutes !in 1..120) },
            confirmButton = { WakrTextButton(enabled = minutes in 1..120, onClick = { select(minutes); custom = false }) { Text("Set") } },
            dismissButton = { WakrTextButton(onClick = { custom = false }) { Text("Cancel") } })
    }
}
