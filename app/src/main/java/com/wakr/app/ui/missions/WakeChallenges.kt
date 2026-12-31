package com.wakr.app.ui.missions

import com.wakr.app.ui.WakrTonalButton
import com.wakr.app.ui.WakrTextButton

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakr.app.core.AlarmMission
import com.wakr.app.core.MissionType
import kotlin.math.sqrt
import kotlin.random.Random

@Composable
internal fun ColourMatch(mission: AlarmMission, seed: Long, pass: () -> Unit, fallback: @Composable () -> Unit) {
    var maths by rememberSaveable { mutableStateOf(false) }
    if (maths) { fallback(); return }
    val palette = remember { listOf("Blue" to Color(0xFF65AAFF), "Pink" to Color(0xFFFF77AB),
        "Green" to Color(0xFF6ADA9B), "Yellow" to Color(0xFFFFD35E)) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var wrong by remember { mutableStateOf(false) }
    val total = 3 + mission.difficulty.ordinal
    val order = remember(seed, round) { palette.indices.shuffled(Random(seed + round)) }
    val target = remember(seed, round) { Random(seed xor (round + 97L)).nextInt(palette.size) }
    Text("Choose the ink colour, ignoring the word.", style = MaterialTheme.typography.bodyLarge)
    Surface(Modifier.fillMaxWidth(), color = Color(0xFF202020), shape = MaterialTheme.shapes.extraLarge) {
        Text(palette[(target + 1 + round % 3) % 4].first, color = palette[target].second,
            style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(22.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
    Text(if (wrong) "Try another colour" else "Round ${round + 1} of $total")
    order.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { k ->
                WakrTonalButton(modifier = Modifier.weight(1f).heightIn(min = 68.dp),
                    shape = MaterialTheme.shapes.large, onClick = {
                    wrong = k != target
                    if (!wrong) { if (round + 1 >= total) pass() else round++ }
                }) { Text(palette[k].first) }
            }
        }
    }
    WakrTextButton(onClick = { maths = true }) { Text("Use a math challenge instead") }
}

/** A phone motion goal, not a pedometer. No background sensor collection or activity permission. */
@Composable
internal fun SensorChallenge(mission: AlarmMission, pass: () -> Unit, fallback: @Composable () -> Unit) {
    val light = mission.type == MissionType.LIGHT
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val manager = remember(context) { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val sensor = remember(manager, light) {
        manager?.getDefaultSensor(if (light) Sensor.TYPE_LIGHT else Sensor.TYPE_ACCELEROMETER)
    }
    var maths by rememberSaveable { mutableStateOf(false) }
    if (maths) { fallback(); return }
    val complete by rememberUpdatedState(pass)
    var unavailable by remember { mutableStateOf(sensor == null) }
    var reading by remember { mutableIntStateOf(0) }
    val goal = if (light) 100 + 50 * mission.difficulty.ordinal else 12 + mission.difficulty.ordinal * 4
    DisposableEffect(manager, sensor, owner, goal) {
        var armed = true
        var last = 0L
        var finished = false
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(e: SensorEvent) {
                if (finished || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
                if (light) reading = e.values[0].toInt().coerceAtLeast(0) else {
                    val (x, y, z) = e.values
                    val gravity = sqrt(x * x + y * y + z * z)
                    if (gravity < 10f) armed = true
                    if (armed && gravity > 12f && e.timestamp - last > 300_000_000L) {
                        last = e.timestamp
                        armed = false
                        reading++
                    }
                }
                if (reading >= goal) { finished = true; complete() }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && sensor != null && manager != null) {
                unavailable = !runCatching {
                    manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                }.getOrDefault(false)
            } else if (event == Lifecycle.Event.ON_PAUSE) manager?.unregisterListener(listener)
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            finished = true
            owner.lifecycle.removeObserver(observer)
            manager?.unregisterListener(listener)
        }
    }
    Text(when {
        unavailable -> "Sensor unavailable. Use the math challenge."
        light -> "Move into a brighter room."
        else -> "Carry the phone as you walk. Only walk if it is safe."
    })
    if (!unavailable) {
        val p by animateFloatAsState((reading.toFloat() / goal).coerceIn(0f, 1f), label = "Wake progress")
        Box(Modifier.fillMaxWidth().missionSpace(174.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CircularProgressIndicator(progress = { p }, modifier = Modifier.size(170.dp), strokeWidth = 8.dp)
            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Text("$reading / $goal", style = MaterialTheme.typography.titleLarge)
                Text(if (light) "lux" else "movements", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    WakrTextButton(onClick = { maths = true }) { Text("Use a math challenge instead") }
}
