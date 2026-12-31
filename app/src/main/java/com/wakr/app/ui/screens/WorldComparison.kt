package com.wakr.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.wakr.app.data.GlassPart
import com.wakr.app.data.HourFormat
import com.wakr.app.data.WorldClockSettings
import com.wakr.app.ui.*
import kotlin.math.abs
import kotlin.math.roundToInt

internal val LocalWorldOptions = compositionLocalOf { WorldClockSettings() }

@Composable
internal fun world24Hour(): Boolean = when (LocalWorldOptions.current.hourFormat) {
    HourFormat.SYSTEM -> rememberSystem24HourFormat()
    HourFormat.H24 -> true
    HourFormat.H12 -> false
}

internal fun lookAheadLabel(steps: Int): String {
    if (steps == 0) return "Now"
    val minutes = abs(steps) * 15
    val hours = minutes / 60
    val remainder = minutes % 60
    return (if (steps > 0) "+" else "-") + when {
        hours == 0 -> "${remainder}m"
        remainder == 0 -> "${hours}h"
        else -> "${hours}h ${remainder}m"
    }
}

@Composable
internal fun lookAheadDuration() = com.wakr.app.ui.theme.LocalWakrMotion.current.duration(285)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LookAheadCard(modifier: Modifier = Modifier) {
    val comparison = LocalWorldClockPresentation.current
    val expanded = comparison.expanded
    val duration = lookAheadDuration()
    val arrow = animateFloatAsState(if (expanded) 180f else 0f, tween(duration), label = "Look ahead arrow")
    val steps = comparison.steps
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Column(modifier.fillMaxWidth().clip(shape)
        .liquid(GlassPart.WORLD, shape, colors.surfaceContainer, colors.surfaceContainer)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .clickable(role = Role.Button) {
                if (expanded) comparison.closePreview() else comparison.expanded = true
            }.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Schedule, null, tint = colors.primary, modifier = Modifier.size(22.dp))
            Text("Look ahead", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface)
            if (expanded) Text(lookAheadLabel(steps), style = MaterialTheme.typography.labelLarge,
                color = colors.primary)
            Icon(Icons.Outlined.ExpandMore, null, Modifier.graphicsLayer { rotationZ = arrow.value },
                tint = colors.onSurfaceVariant)
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(duration), expandFrom = Alignment.Top) + fadeIn(tween(duration)),
            exit = shrinkVertically(tween(duration), shrinkTowards = Alignment.Top) + fadeOut(tween(duration / 2)),
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
                WakrSlider(steps.toFloat(), { comparison.move(it.roundToInt()) }, {},
                    -96f..96f, "Time offset in 15 minute steps", steps = 191)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    WakrTonalButton({ comparison.move(steps - 1) }, enabled = steps > -96,
                        contentPadding = PaddingValues(horizontal = 10.dp)) { Text("-15 min") }
                    WakrTextButton({ comparison.move(0) }, enabled = steps != 0,
                        colors = ButtonDefaults.textButtonColors(disabledContentColor = colors.onSurfaceVariant)) {
                        Text("Now")
                    }
                    WakrTonalButton({ comparison.move(steps + 1) }, enabled = steps < 96,
                        contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+15 min") }
                }
            }
        }
    }
}
