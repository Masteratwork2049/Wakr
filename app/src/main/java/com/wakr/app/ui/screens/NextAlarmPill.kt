package com.wakr.app.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wakr.app.core.*
import com.wakr.app.ui.LocalAlarmCards24Hour
import com.wakr.app.ui.rememberWallTicker
import java.time.*
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NextAlarmPill(
    alarms: List<Alarm>, edit: (Alarm) -> Unit, skip: (Long, Long) -> Unit,
    change: (Long, Long, LocalTime) -> Unit, add: (() -> Unit)?,
) {
    val ms by rememberWallTicker(60_000L)
    val now = remember(ms) { Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()) }
    val due = remember(alarms, now) { nextOverview(alarms, now) }
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val use24 = LocalAlarmCards24Hour.current
    val clock = remember(locale, use24) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (use24) "Hm" else "hm"), locale)
    }
    val day = due?.let {
        when (it.at.toLocalDate()) {
            now.toLocalDate() -> "Today"
            now.toLocalDate().plusDays(1) -> "Tomorrow"
            else -> it.at.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
        }
    }
    val instant = due?.at?.toInstant()?.toEpochMilli()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var confirm by remember(due?.alarm?.id, instant) { mutableStateOf("") }
    val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "Next alarm chevron")
    Surface(shape = RoundedCornerShape(32.dp), color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column {
            Surface(onClick = { if (due == null) add?.invoke() else expanded = !expanded },
                color = colors.surfaceContainerHigh, shape = RoundedCornerShape(32.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(color = colors.primary, shape = androidx.compose.foundation.shape.CircleShape) {
                        Icon(Icons.Outlined.Alarm, null, Modifier.padding(10.dp).size(24.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (due != null) "Next alarm · $day" else "No upcoming alarms",
                            style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                        Text(if (due == null) "Add alarm" else clock.format(due.at) + " · in " + humanUntil(now, due.at),
                            style = MaterialTheme.typography.titleMedium)
                    }
                    if (due != null) Icon(Icons.Outlined.KeyboardArrowDown, if (expanded) "Collapse" else "Show alarm actions",
                        Modifier.graphicsLayer { rotationZ = angle })
                }
            }
            AnimatedVisibility(visible = expanded && due != null,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()) {
                if (due != null && instant != null) {
                    val a = due.alarm
                    val local = due.at.withZoneSameInstant(a.scheduleZone(now.zone))
                    val missions = a.ringMissions.size
                    val lock = when {
                        a.isPreRingProtected(now) -> "Protected now"
                        a.wake.unlockMissions.isNotEmpty() -> "Pre-ring protection"
                        else -> "No lock"
                    }
                    val snoozing = a.snoozedUntilMillis != null
                    val changed = a.onceDay == local.toLocalDate().toEpochDay()
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalDivider()
                        Text(a.label.ifBlank { "Alarm" }, style = MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(if (snoozing) "Snoozed" else if (changed) "Changed once" else null,
                            if (missions == 1) "1 mission" else "$missions missions", lock).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { edit(a) }) { Text("Edit") }
                            if (!a.isOneShot && !snoozing) TextButton(onClick = { confirm = "change" }) {
                                Text("Change once")
                            }
                            if (!snoozing) TextButton(onClick = { confirm = "skip" }) { Text("Skip once") }
                        }
                    }
                    if (confirm == "skip") AlertDialog(onDismissRequest = { confirm = "" },
                        title = { Text("Skip " + clock.format(due.at) + "?") },
                        text = { Text(if (a.isOneShot) "This turns off the one-time alarm." else
                            "Only this occurrence will be skipped. Your repeating schedule will stay the same.") },
                        confirmButton = { TextButton(onClick = { confirm = ""; skip(a.id, instant) }) { Text("Skip once") } },
                        dismissButton = { TextButton(onClick = { confirm = "" }) { Text("Cancel") } })
                    if (confirm == "change") ChangeOnceDialog(local, use24, { confirm = "" }) {
                        confirm = ""; change(a.id, instant, it)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangeOnceDialog(local: ZonedDateTime, use24: Boolean, close: () -> Unit, apply: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(local.hour, local.minute, use24)
    val clock = LocalTime.of(state.hour, state.minute)
    val selected = local.toLocalDate().atTime(clock).atZone(local.zone)
    val valid = selected.isAfter(ZonedDateTime.now(local.zone)) && selected.toLocalTime() == clock
    AlertDialog(onDismissRequest = close, title = { Text("Change once") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(local.format(DateTimeFormatter.ofPattern("EEE, d MMM · z")) + " only. Repeat days stay the same.")
            TimeInput(state = state)
            if (!valid) Text("Choose a later valid time on this date.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton(enabled = valid, onClick = { apply(clock) }) { Text("Set once") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}
