package com.wakr.app.ui.sheets

import com.wakr.app.ui.WakrAlert
import com.wakr.app.ui.WakrTonalButton
import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.WakrIconButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wakr.app.core.*
import com.wakr.app.ui.ClockViewModel
import com.wakr.app.ui.missions.title

internal fun MissionMode.label() = when (this) {
    MissionMode.CHAIN -> "Chain"
    MissionMode.ROTATION -> "Rotation"
    MissionMode.RANDOM -> "Random"
}

private fun RoutineProfile.summary(): String = buildList {
    add(wake.maxSnoozes?.let { if (it == 1) "1 snooze" else "$it snoozes" } ?: "Unlimited snoozes")
    add(if (missions.isEmpty()) "No missions" else missions.joinToString { it.type.title })
    if (missions.size > 1) add(wake.missionMode.label())
    if (wake.stillAwakeChecksCount > 0) add("Wake checks × ${wake.stillAwakeChecksCount}")
    if (wake.unlockMissions.isNotEmpty()) add("${wake.lockBeforeRingMin.takeIf { it > 0 } ?: DEFAULT_PRE_RING_LOCK_MINUTES} min lock")
    if (wake.fadeInSeconds > 0) add("Gradual volume")
    if (wake.backupMinutes > 0) add("Independent backup after ${wake.backupMinutes} min")
    if (wake.repeatMissedCount != 0) add("Retry missed alarm after ${wake.reRingIntervalMin} min")
}.joinToString(" · ")

@Composable
internal fun WakeRoutineSection(
    wake: WakeOptions, missions: List<AlarmMission>, onWake: (WakeOptions) -> Unit,
    onMissions: (List<AlarmMission>) -> Unit,
) {
    val vm: ClockViewModel = viewModel()
    val profiles by vm.routines.collectAsState(initial = emptyList())
    val builtins = remember { WakeRoutine.entries.map { it.profile() } }
    val active = (builtins + profiles).firstOrNull { it.missions == missions && it.applyTo(wake) == wake }
    var pending by remember { mutableStateOf<RoutineProfile?>(null) }
    var removing by remember { mutableStateOf<RoutineProfile?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }

    AlarmEditorSection("Wake routine", active?.name ?: "Choose a preset or save your own", Icons.Outlined.WbSunny) {
        (builtins + profiles).forEach { p ->
            ListItem(
                modifier = Modifier.clickable { pending = p },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                headlineContent = { Text(p.name) },
                supportingContent = { Text(p.summary()) },
                trailingContent = {
                    Row {
                        if (p in profiles) WakrIconButton(onClick = { removing = p }) {
                            Icon(Icons.Outlined.DeleteOutline, "Remove ${p.name}")
                        }
                        WakrIconButton(onClick = { pending = p }) {
                            Icon(if (active == p) Icons.Outlined.Check else Icons.Outlined.ChevronRight, "Review ${p.name}")
                        }
                    }
                },
            )
        }
        WakrTonalButton(onClick = { name = ""; naming = true }, modifier = Modifier.padding(12.dp)) {
            Text("Save current routine")
        }
    }
    pending?.let { p ->
        WakrAlert(onDismissRequest = { pending = null }, title = { Text("Use ${p.name}?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(p.summary())
                if (p.wake.unlockMissions.isNotEmpty()) Text("Changes during the lock require " +
                    p.wake.unlockMissions.joinToString { it.type.title } + ".")
                Text("Replaces missions, snoozes, wake checks, fade, retries, backup and protection in this draft. Emergency stop is enabled. Save the alarm to apply.")
            } },
            confirmButton = { WakrTextButton(onClick = {
                onWake(p.applyTo(wake)); onMissions(p.missions); pending = null
            }) { Text("Use routine") } },
            dismissButton = { WakrTextButton(onClick = { pending = null }) { Text("Cancel") } })
    }
    if (naming) {
        val clean = name.trim()
        val taken = (profiles + builtins).any { it.name.equals(clean, true) }
        WakrAlert(onDismissRequest = { naming = false }, title = { Text("Save wake routine") },
            text = { OutlinedTextField(name, { name = it.take(32) }, singleLine = true,
                label = { Text("Routine name") }, isError = taken, supportingText = {
                    Text(if (taken) "Choose a different name." else "Saves missions and wake settings on this device.")
                }) },
            confirmButton = { WakrTextButton(enabled = clean.isNotEmpty() && !taken, onClick = {
                vm.storeRoutine(clean, RoutineProfile(clean, wake, missions)); naming = false
            }) { Text("Save") } },
            dismissButton = { WakrTextButton(onClick = { naming = false }) { Text("Cancel") } })
    }
    removing?.let { p ->
        WakrAlert(onDismissRequest = { removing = null }, title = { Text("Remove ${p.name}?") },
            text = { Text("Existing alarms keep their settings.") },
            confirmButton = { WakrTextButton(onClick = { vm.storeRoutine(p.name, null); removing = null }) { Text("Remove") } },
            dismissButton = { WakrTextButton(onClick = { removing = null }) { Text("Cancel") } })
    }
}
