package com.wakr.app.ui.screens

import com.wakr.app.ui.WakrAlert
import com.wakr.app.ui.WakrTonalButton
import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.WakrButton
import com.wakr.app.ui.sheets.AlarmFullscreenDialog
import com.wakr.app.ui.WakrIconButton

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakr.app.alarm.AlarmScheduler
import com.wakr.app.alarm.Notifications
import com.wakr.app.core.*
import com.wakr.app.data.SILENT
import com.wakr.app.ui.rememberWallTicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
internal fun HealthAction(open: () -> Unit) {
    WakrIconButton(onClick = open) { Icon(Icons.Outlined.HealthAndSafety, "Alarm health") }
}

private data class Check(val label: String, val detail: String, val action: String? = null)

private fun checks(c: Context, next: ScheduledAlarm?): List<Check> = buildList {
    val audio = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val volume = audio.getStreamVolume(AudioManager.STREAM_ALARM) * 100 /
        audio.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
    add(Check("Alarm volume", "$volume%" + if (volume < 25) " · Low" else "", Settings.ACTION_SOUND_SETTINGS))
    val notifications = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = notifications.getNotificationChannel(Notifications.CHANNEL_ALARM)
    val visible = notifications.areNotificationsEnabled() && channel != null &&
        channel.importance >= NotificationManager.IMPORTANCE_HIGH
    add(if (visible) Check("Alarm notifications", "High priority")
        else Check("Alarm notifications", "Check app and alarm channel", Settings.ACTION_APP_NOTIFICATION_SETTINGS))
    if (Build.VERSION.SDK_INT >= 34) {
        add(if (notifications.canUseFullScreenIntent()) Check("Full-screen alarms", "Allowed")
            else Check("Full-screen alarms", "Restricted", Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT))
    }
    add(if (AlarmScheduler.canScheduleExact(c)) Check("Exact alarms", "Allowed")
        else Check("Exact alarms", "Timing may vary", Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
    val power = c.getSystemService(Context.POWER_SERVICE) as PowerManager
    val free = power.isIgnoringBatteryOptimizations(c.packageName)
    add(if (free) Check("Battery optimisation", "Exempt")
        else Check("Battery optimisation", "System managed", Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    if (Build.VERSION.SDK_INT >= 28) {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        add(if (am.isBackgroundRestricted) Check("Background activity", "Restricted", Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            else Check("Background activity", "No system restriction detected"))
    }
    val alarm = next?.alarm ?: return@buildList
    val tone = alarm.soundUri
    val toneInfo = when {
        alarm.wake.volumePercent == 0 -> "Volume set to zero"
        alarm.wake.soundMode != AlarmSoundMode.ONE -> "Rotating audio · Try a preview in Edit"
        tone == SILENT -> "Silent"
        else -> runCatching {
            val uri = tone?.let(Uri::parse) ?: RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_ALARM)
            if (uri != null && c.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } == true)
                "Readable" else "Check the alarm sound"
        }.getOrDefault("Could not verify · Check in Edit")
    }
    add(Check("Next alarm sound", toneInfo))
    val types = (alarm.missions + alarm.wake.unlockMissions).map { it.type }.toSet()
    if (MissionType.QR in types) {
        val camera = c.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        val allowed = c.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        add(when {
            !camera -> Check("Camera", "Unavailable · Check scanner tasks")
            !allowed -> Check("Camera", "Permission needed", Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            else -> Check("Camera", "Available")
        })
    }
    val sensors = c.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    fun hardware(name: String, type: Int) {
        add(Check(name, if (sensors?.getDefaultSensor(type) == null) "Unavailable · Math fallback" else "Available"))
    }
    if (MissionType.LIGHT in types) hardware("Light sensor", Sensor.TYPE_LIGHT)
    if (MissionType.WALK in types) hardware("Motion sensor", Sensor.TYPE_ACCELEROMETER)
}

private fun showSettings(context: Context, action: String) {
    val uri = Uri.parse("package:" + context.packageName)
    val intent = Intent(action).apply {
        when (action) {
            Settings.ACTION_APP_NOTIFICATION_SETTINGS -> putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS -> Unit
            else -> data = uri
        }
    }
    runCatching { context.startActivity(intent) }.recoverCatching {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
    }.onFailure { Toast.makeText(context, "Open Wakr in system settings.", Toast.LENGTH_SHORT).show() }
}

@Composable
internal fun AlarmHealthSheet(alarms: List<Alarm>, onClose: () -> Unit, onTest: (Alarm) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var revision by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val tick by rememberWallTicker(60_000L)
    val now = remember(tick, revision) { ZonedDateTime.now() }
    val next = remember(alarms, now) { nextOverview(alarms, now) }
    val result by produceState<List<Check>?>(null, revision, next) {
        // The observer receives ON_RESUME when first attached. Avoid starting
        // the same system checks twice during the entrance animation.
        if (revision == 0) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching { checks(context, next) }.getOrElse { listOf(Check("Could not read system status", "Check app settings", Settings.ACTION_APPLICATION_DETAILS_SETTINGS)) }
        }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) revision++ }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    // Use the editor's full-screen window, safe drawing insets and close animation
    // from both entry points. Keep the last check scrollable above the fixed action.
    AlarmFullscreenDialog(onClose, slideVertically = true) { closeAfter ->
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                WakrIconButton(onClick = { closeAfter(onClose) }) {
                    Icon(Icons.Outlined.Close, "Close alarm health")
                }
                Text("Alarm health", Modifier.weight(1f), style = MaterialTheme.typography.titleLargeEmphasized)
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(next?.let { "Next in Wakr · " + humanUntil(now, it.at) } ?: "No upcoming alarms in Wakr")
                WakrTonalButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Test alarm in 30 seconds")
                }
                Text("Checks the device settings Wakr can read. A locked-screen test helps confirm actual delivery.",
                    style = MaterialTheme.typography.bodySmall)
                if (result == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                result.orEmpty().forEach { row ->
                    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(row.label, style = MaterialTheme.typography.titleMedium)
                                Text(row.detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            row.action?.let { action ->
                                WakrTextButton(onClick = { showSettings(context, action) }) { Text("Settings") }
                            }
                        }
                    }
                }
            }
            WakrButton(onClick = { closeAfter(onClose) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).heightIn(min = 56.dp)) {
                Text("Done", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (confirm) WakrAlert(onDismissRequest = { confirm = false }, title = { Text("Ring a real test alarm?") },
            text = { Text("Wakr will schedule a one-time alarm in 30 seconds using the default sound. Lock your phone to try it. It stops after one minute and has no missions. Restricted timing may delay it.") },
            confirmButton = { WakrTextButton(onClick = {
                confirm = false
                closeAfter {
                    val at = System.currentTimeMillis() + 30_000L
                    onTest(Alarm(0L, Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalTime(),
                        label = "Wakr test alarm", wake = WakeOptions(relativeTriggerMillis = at,
                            silenceAfterMin = 1, deleteAfterDismiss = true, emergencyStopEnabled = true)))
                }
            }) { Text("Schedule test") } },
            dismissButton = { WakrTextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
}
