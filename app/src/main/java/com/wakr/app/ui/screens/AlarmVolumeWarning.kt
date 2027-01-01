package com.wakr.app.ui.screens

import android.media.AudioManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.wakr.app.alarm.alertVolumeFloor
import com.wakr.app.data.GlassPart
import com.wakr.app.ui.WakrButton
import com.wakr.app.ui.liquid
import com.wakr.app.ui.theme.LocalOriginalGlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val ALARM_STREAM = AudioManager.STREAM_ALARM

internal data class AlarmVolume(val level: Int, val maximum: Int, val muted: Boolean) {
    // Use the same first step at or above 80% as the ringing service.
    val target get() = alertVolumeFloor(maximum)
    val silent get() = muted || level <= 0
    val isLow get() = maximum > 0 && (silent || level < target)
    private fun percent(step: Int) = (100.0 * step / maximum.coerceAtLeast(1)).roundToInt().coerceIn(0, 100)
    val percent get() = if (silent) 0 else percent(level)
    val targetPercent get() = percent(target)
    val healthLabel get() = when {
        maximum <= 0 -> "Unavailable"
        silent -> "Muted"
        isLow -> "$percent% · Low"
        else -> "$percent%"
    }
}

internal fun AudioManager.alarmVolume() = AlarmVolume(
    getStreamVolume(ALARM_STREAM), getStreamMaxVolume(ALARM_STREAM), isStreamMute(ALARM_STREAM),
)

internal fun restoreAlarmVolume(
    read: () -> AlarmVolume, unmute: () -> Unit, setLevel: (Int) -> Unit,
): AlarmVolume {
    var current = read()
    if (!current.isLow) return current
    try {
        if (current.muted) {
            unmute()
            // Android may restore a louder saved level when unmuting. Never turn it down.
            current = read()
        }
        if (current.level < current.target) setLevel(current.target)
    } catch (_: SecurityException) {
        // Sound policy can reject a change. Report the actual level below.
    }
    return read()
}

internal class AlarmVolumeWarningState(private val audio: AudioManager) {
    var displayed by mutableStateOf<AlarmVolume?>(null)
        private set
    var visible by mutableStateOf(false)
        private set
    var fixFailed by mutableStateOf(false)
        private set
    private var fixing = false
    private var revision = 0

    suspend fun refresh() {
        if (fixing) return
        val requested = revision
        val current = withContext(Dispatchers.IO) { audio.alarmVolume() }
        if (requested != revision) return
        if (current.isLow) {
            if (current != displayed) fixFailed = false
            displayed = current
            visible = true
        } else if (displayed?.isLow == true) {
            // Keep the last text stable while the panel collapses after a manual change.
            visible = false
            fixFailed = false
        }
    }

    suspend fun fix() {
        if (fixing || !visible || displayed?.isLow != true) return
        val request = ++revision
        fixing = true
        try {
            val result = withContext(Dispatchers.IO) {
                restoreAlarmVolume(
                    read = { audio.alarmVolume() },
                    unmute = { audio.adjustStreamVolume(ALARM_STREAM, AudioManager.ADJUST_UNMUTE, 0) },
                    setLevel = { audio.setStreamVolume(ALARM_STREAM, it, 0) },
                )
            }
            if (result.maximum <= 0) {
                visible = false
                return
            }
            displayed = result
            fixFailed = result.isLow
        } finally {
            fixing = false
        }
        if (!fixFailed) {
            try {
                delay(1000)
            } finally {
                // A second manual change or another fix supersedes this confirmation.
                if (request == revision && displayed?.isLow == false) visible = false
            }
        }
    }
}

@Composable
internal fun rememberAlarmVolumeWarning(active: Boolean): AlarmVolumeWarningState? {
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(AudioManager::class.java) } ?: return null
    val state = remember(audio) { AlarmVolumeWarningState(audio) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // The system sliders can change without Wakr losing focus. Read the actual stream while
    // Alarms is visible so the banner also follows manual changes on those devices.
    LaunchedEffect(state, lifecycle, active) {
        if (!active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                state.refresh()
                delay(750)
            }
        }
    }
    return state
}

@Composable
internal fun AlarmVolumeWarning(state: AlarmVolumeWarningState, modifier: Modifier = Modifier) {
    val volume = state.displayed ?: return
    val restored = !volume.isLow
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    val mono = LocalOriginalGlow.current
    val warning = if (dark) Color(0xFF512322) else Color(0xFFFFDFDC)
    val base = if (restored) colors.primaryContainer else
        lerp(warning, colors.surfaceContainer, if (mono) .52f else .08f)
    val ink = if (restored) colors.onPrimaryContainer else
        if (dark) Color(0xFFFFDBD6) else Color(0xFF681717)
    val accent = if (restored) colors.primary else
        if (!dark) Color(0xFF9C2526) else if (mono) Color(0xFFEDB9B6) else Color(0xFFFFB4AD)
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(32.dp)
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp)
            .liquid(GlassPart.NEXT, shape, base, classic = base)
            .padding(start = 18.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(if (restored) Icons.Outlined.CheckCircle else Icons.AutoMirrored.Outlined.VolumeOff,
            contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(when {
                restored -> "Alarm volume restored"
                volume.silent -> "Alarm volume is muted"
                else -> "Alarm volume is low"
            }, style = MaterialTheme.typography.titleMedium, color = ink)
            Text(when {
                restored -> "Volume set to ${volume.percent}%"
                state.fixFailed -> "${volume.percent}% · Check sound settings"
                else -> "${volume.percent}% · Raise to ${volume.targetPercent}%"
            }, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = .87f))
        }
        if (!restored) {
            WakrButton(onClick = { scope.launch { state.fix() } }, shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = accent,
                    contentColor = if (dark) Color(0xFF541D1B) else Color.White),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
                Text("Fix")
            }
        }
    }
}
