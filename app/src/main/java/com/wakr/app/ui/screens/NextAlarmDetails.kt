package com.wakr.app.ui.screens

import com.wakr.app.ui.WakrTonalButton

import android.content.*
import android.os.BatteryManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.wakr.app.core.*
import java.time.*

@Composable
internal fun NextAlarmDetails(
    next: ScheduledAlarm?, now: ZonedDateTime, alarms: List<Alarm>, pause: () -> Unit,
) {
    val context = LocalContext.current
    var low by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 0)
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                low = level >= 0 && scale > 0 && level * 100 < scale * 20 && intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    if (next != null) {
        val day = if (next.at.toLocalDate() == now.toLocalDate().plusDays(1)) " · Tomorrow" else ""
        val missions = next.alarm.ringMissions.size
        val missionText = when (missions) {
            0 -> ""
            1 -> " · 1 mission"
            else -> " · $missions missions"
        }
        Text("In " + humanUntil(now, next.at) + day + missionText,
            color = ink, style = MaterialTheme.typography.labelLarge)
    }
    if (low) Text("Battery below 20% and unplugged", color = ink)
    val paused = alarms.any { it.pausedGlobally }
    if (paused || alarms.any { it.enabled }) WakrTonalButton(onClick = pause) {
        Text(if (paused) "Resume alarms" else "Pause all alarms")
    }
}
