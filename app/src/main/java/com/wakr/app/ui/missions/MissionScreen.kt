package com.wakr.app.ui.missions

import com.wakr.app.ui.WakrIconButton

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wakr.app.ui.AlarmNamePill
import com.wakr.app.ui.rememberSystem24HourFormat
import com.wakr.app.ui.rememberWallTicker
import com.wakr.app.ui.theme.LocalWakrMotion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal val LocalMissionChallengeHeight = staticCompositionLocalOf { 0.dp }

/** Live, preview, protected edits and practice share the same controls and challenge sizing. */
@Composable
internal fun MissionScreen(
    title: String,
    subtitle: String,
    step: Int = 1,
    count: Int = 1,
    onBack: (() -> Unit)? = null,
    actions: @Composable ColumnScope.() -> Unit = {},
    challenge: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalWakrMotion.current
    val minute by rememberWallTicker(60_000L)
    val use24h = rememberSystem24HourFormat()
    val time = remember(minute, use24h) {
        Instant.ofEpochMilli(minute).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm a"))
    }
    val entry = remember(step, subtitle, motion) { Animatable(if (motion == com.wakr.app.data.WakrMotion.REDUCED) 1f else 0f) }
    LaunchedEffect(entry) { entry.animateTo(1f, tween(motion.duration(205))) }
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        // Keep actions pinned unless a small screen or enlarged text needs one scrollable column.
        val compact = maxHeight < 590.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f
        Column(Modifier.fillMaxSize().then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) WakrIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                }
                Box(Modifier.weight(1f)) { AlarmNamePill(title) }
                Spacer(Modifier.width(8.dp))
                Text(time, style = MaterialTheme.typography.titleMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (count <= 6) {
                    repeat(count) { i ->
                        Box(Modifier.size(width = if (count > 3) 16.dp else 28.dp, height = 8.dp)
                            .background(if (i < step) colors.primary else colors.surfaceContainerHighest, CircleShape))
                    }
                } else LinearProgressIndicator(progress = { step.toFloat() / count }, modifier = Modifier.width(80.dp))
                Text("Mission $step of $count", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            }
            Text(when (subtitle) {
                "Math" -> "Solve the sum"
                else -> subtitle
            }, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
            BoxWithConstraints(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.weight(1f))
                .graphicsLayer {
                    alpha = entry.value
                    translationY = 12.dp.toPx() * (1f - entry.value)
                }) {
                val available = if (constraints.hasBoundedHeight) maxHeight else 0.dp
                CompositionLocalProvider(LocalMissionChallengeHeight provides available) {
                    val scroll = key(step, subtitle) { rememberScrollState() }
                    Column(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.verticalScroll(scroll))
                        .padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp), content = challenge)
                }
            }
            actions()
        }
    }
}
