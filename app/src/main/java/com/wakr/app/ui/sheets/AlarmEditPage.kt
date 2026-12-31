package com.wakr.app.ui.sheets

import com.wakr.app.core.asDuplicate
import com.wakr.app.alarm.AlarmPreview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.wakr.app.core.Alarm
import com.wakr.app.data.WeekStart
import com.wakr.app.data.order
import java.time.LocalTime

@Composable
fun AlarmEditPage(
    initial: Alarm,
    weekStart: WeekStart,
    onDismiss: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: ((Long) -> Unit)?,
    onSkip: ((Long) -> Unit)? = null,
    creating: Boolean = false,
    relative: Boolean = false,
) {
    val context = LocalContext.current
    val is24Hour = com.wakr.app.ui.rememberSystem24HourFormat()

    var hour by rememberSaveable(initial.id) { mutableStateOf(initial.time.hour) }
    var minute by rememberSaveable(initial.id) { mutableStateOf(initial.time.minute) }
    var page by rememberSaveable(initial.id) { mutableStateOf(EditStep.QUICK) }
    var label by rememberSaveable(initial.id) { mutableStateOf(if (creating) initial.label.ifBlank { "Alarm" } else initial.label) }
    var days by rememberSaveable(initial.id, stateSaver = androidx.compose.runtime.saveable.Saver<Set<java.time.DayOfWeek>, IntArray>(
        save = { days -> days.map { it.value }.toIntArray() },
        restore = { numbers -> numbers.map { java.time.DayOfWeek.of(it) }.toSet() }
    )) { mutableStateOf(initial.days) }
    var vibrate by rememberSaveable(initial.id) { mutableStateOf(initial.vibrate) }
    var soundUri by rememberSaveable(initial.id) { mutableStateOf(initial.soundUri) }

    var wake by androidx.compose.runtime.saveable.rememberSaveable(initial.id, stateSaver = com.wakr.app.ui.sheets.WakeDraftSaver) { mutableStateOf(initial.wake) }
    var missions by androidx.compose.runtime.saveable.rememberSaveable(initial.id,
        stateSaver = com.wakr.app.ui.sheets.MissionDraftSaver) { mutableStateOf(initial.missions) }
    val openSoundSelector = rememberAlarmSoundSelector(soundUri) { soundUri = it }

    val soundLabel by androidx.compose.runtime.produceState(initialValue = "Default", key1 = soundUri, key2 = context) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.wakr.app.ui.sheets.alarmSoundTitle(context, soundUri)
        }
    }

    var preview by remember { mutableStateOf<Alarm?>(null) }
    fun draft(): Alarm {
        val time = LocalTime.of(hour, minute)
        return initial.copy(missions = missions, wake = wake.forAlarmSave(days, time), time = time,
            label = label.trim(), days = days, vibrate = vibrate, soundUri = soundUri)
    }

    fun up() { page = if (page == EditStep.BACKUP) EditStep.ADVANCED else EditStep.QUICK }
    AlarmFullscreenDialog(onDismiss, slideVertically = true,
        onNavigateUp = if (page != EditStep.QUICK) ({ up() }) else null) { closeAfter ->
        QuickAlarmEditor(
            alarm = draft(), creating = creating, page = page, navigate = { page = it }, onUp = ::up,
            setWake = { wake = it }, setDays = { days = it }, setMissions = { missions = it },
            relative = relative, use24 = is24Hour, weekOrder = weekStart.order(systemFirstDay()),
            soundLabel = soundLabel, showDelete = onDelete != null,
            setTime = { hour = it.hour; minute = it.minute },
            setName = { label = it }, vibrate = { vibrate = it }, sound = openSoundSelector,
            onCancel = { closeAfter(onDismiss) },
            onPreview = { preview = draft() },
            onSave = { duplicate ->
                val updated = draft().let { if (duplicate) it.asDuplicate() else it.copy(enabled = true, pausedGlobally = false) }
                closeAfter { onSave(updated) }
            },
            onSkip = onSkip?.takeIf { initial.nextFire(java.time.ZonedDateTime.now()) != null }
                ?.let { skip -> { closeAfter { skip(initial.id) } } },
            onDelete = {
                closeAfter {
                    onDelete?.invoke(initial.id)
                    onDismiss()
                }
            },
        )
    }
    preview?.let { alarm -> AlarmPreview(alarm) { preview = null } }
}
