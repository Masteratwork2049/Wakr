package com.wakr.app.ui.screens

import com.wakr.app.ui.WakrAlert
import com.wakr.app.ui.WakrButton
import com.wakr.app.ui.WakrTonalButton
import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.WakrOutline

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.wakr.app.core.ClockTimer
import com.wakr.app.core.MAX_TIMERS
import com.wakr.app.core.TimerState
import com.wakr.app.ui.theme.ClockFace
import java.util.Locale

@Composable
internal fun CountdownTimers(
    timers: List<ClockTimer>,
    now: State<Long>,
    presets: com.wakr.app.data.TimerSettings,
    onPreset: (Int) -> Unit,
    onEditPreset: (Int, Int, String) -> Unit,
    onPauseResume: (Long) -> Unit,
    onExtend: (Long, Long) -> Unit,
    onCancel: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    modifier: Modifier,
    addTimerContent: @Composable (() -> Unit) -> Unit,
) {
    val ids = timers.map { it.id }
    var selectedId by rememberSaveable { mutableStateOf(timers.last().id) }
    var knownIds by remember { mutableStateOf(ids) }
    LaunchedEffect(ids) {
        val added = ids.lastOrNull { it !in knownIds }
        selectedId = added ?: selectedId.takeIf { it in ids } ?: ids.last()
        knownIds = ids
    }
    val selected = timers.firstOrNull { it.id == selectedId } ?: timers.last()
    val hasRoom = timers.size < MAX_TIMERS
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding && hasRoom) addTimerContent { adding = false }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    timers.firstOrNull { it.id == editingId }?.let { timer ->
        EditTimerNameDialog(timer, { editingId = null }) { name ->
            onRename(timer.id, name)
            editingId = null
        }
    }

    BoxWithConstraints(modifier) {
        val controlsMaxHeight = maxHeight * (if (timers.size > 2) .46f else .60f)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            CountdownDialLayout(timers, now, selected.id, { selectedId = it }, Modifier.weight(1f))
            Column(
                Modifier.widthIn(max = 510.dp).fillMaxWidth().heightIn(max = controlsMaxHeight)
                    .verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val finished by remember(selected, now) { derivedStateOf {
                    selected.state == TimerState.FINISHED ||
                        selected.state == TimerState.RUNNING && selected.remaining(now.value).isZero
                } }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(selected.label.ifBlank { "Timer" }, Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    WakrTextButton(onClick = { editingId = selected.id }) { Text("Rename") }
                }
                if (finished) {
                    WakrButton(onClick = { onCancel(selected.id) }, modifier = Modifier.fillMaxWidth()) { Text("Dismiss") }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WakrTonalButton(onClick = { onExtend(selected.id, 10L) }, modifier = Modifier.weight(1f)) { Text("+10 sec") }
                        WakrTonalButton(onClick = { onExtend(selected.id, 60L) }, modifier = Modifier.weight(1f)) { Text("+1 min") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WakrButton(onClick = { onPauseResume(selected.id) }, modifier = Modifier.weight(1f)) {
                            Text(if (selected.state == TimerState.RUNNING) "Pause" else "Resume")
                        }
                        WakrOutline(onClick = { onCancel(selected.id) }, modifier = Modifier.weight(1f)) { Text("Stop") }
                    }
                }
                if (hasRoom) {
                    WakrOutline(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("+ New timer") }
                    Presets(presets, onPreset, onEditPreset, compact = true)
                }
            }
        }
    }
}

@Composable
private fun EditTimerNameDialog(timer: ClockTimer, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable(timer.id) { mutableStateOf(if (timer.usesDefaultLabel) "" else timer.label) }
    WakrAlert(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 420.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text("Edit name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Timer name") },
                )
                Text("Leave blank to use the timer number.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { WakrTextButton(onClick = { onSave(name) }) { Text("Save") } },
        dismissButton = { WakrTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CountdownDialLayout(
    timers: List<ClockTimer>,
    now: State<Long>,
    selectedId: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(top = 8.dp).clipToBounds()) {
        val positions = remember(maxWidth, maxHeight, timers.size) {
            timerDialPositions(timers.size, maxWidth, maxHeight)
        }
        val duration = com.wakr.app.ui.theme.LocalWakrMotion.current
        val motion = tween<Dp>(duration.duration(205), easing = FastOutSlowInEasing)
        timers.forEachIndexed { index, timer ->
            key(timer.id) {
                val (targetX, targetY, diameter) = positions[index]
                if (diameter <= 0.dp) return@key
                val x by animateDpAsState(targetX, motion, label = "Timer horizontal position")
                val y by animateDpAsState(targetY, motion, label = "Timer vertical position")
                var entered by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { entered = true }
                val reveal by animateFloatAsState(if (entered) 1f else 0f,
                    tween(duration.duration(190), delayMillis = if (index == 0) 0 else duration.duration(75), easing = FastOutSlowInEasing),
                    label = "Timer dial entry")
                val picked = timer.id == selectedId
                StopwatchDial(
                    modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), y.roundToPx()) }
                        .size(diameter)
                        .graphicsLayer {
                            alpha = reveal
                            scaleX = .9f + .1f * reveal
                            scaleY = scaleX
                        }
                        .semantics { selected = picked },
                    turns = { timer.dialTurns(now.value) },
                    onClick = { onSelect(timer.id) },
                    selected = picked,
                ) {
                    val seconds by remember(timer, now) { derivedStateOf {
                        timer.dialSeconds(now.value)
                    } }
                    Column(Modifier.padding(horizontal = diameter * .12f), horizontalAlignment = Alignment.CenterHorizontally) {
                        TimerDialDigits(seconds, diameter)
                        Crossfade(
                            when {
                                seconds <= 0 -> "Time’s up"
                                timer.state == TimerState.PAUSED -> "Paused · " + timer.label
                                else -> timer.label
                            },
                            animationSpec = tween(duration.duration(220)),
                            label = "Timer name",
                        ) { name ->
                            Text(
                                name,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = with(LocalDensity.current) { (diameter * .09f).toSp().value.coerceAtMost(12f).sp },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimerDialDigits(seconds: Long, diameter: Dp) {
    val readout = remember(seconds) { countdownText(seconds) }
    val size = with(LocalDensity.current) {
        (diameter * when {
            seconds <= -3_600 -> .105f
            seconds >= 3_600 -> .115f
            else -> .135f
        }).toSp()
    }
    val colors = MaterialTheme.colorScheme
    val ink = when {
        seconds >= 0 -> colors.primary
        colors.surfaceContainerLow.luminance() < .5f -> Color(0xFFFF6B6B)
        else -> Color(0xFFB3261E)
    }
    Text(readout, color = ink, fontSize = size, lineHeight = size,
        fontFamily = ClockFace.family(opticalSize = 34f, width = 100f, weight = 500, roundness = ClockFace.ROUNDED),
        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        maxLines = 1)
}

internal fun countdownText(seconds: Long): String {
    val magnitude = kotlin.math.abs(seconds)
    val display = if (magnitude >= 3_600) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", magnitude / 3_600, magnitude / 60 % 60, magnitude % 60)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", magnitude / 60, magnitude % 60)
    }
    return if (seconds < 0) "−$display" else display
}
