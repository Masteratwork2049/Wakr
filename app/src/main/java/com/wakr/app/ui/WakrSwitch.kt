package com.wakr.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.wakr.app.data.GlassPart
import com.wakr.app.ui.theme.LocalWakrMotion
import kotlin.math.abs
import kotlin.math.roundToInt

/** The thumb follows displacement, so touching its edge never makes it jump. */
internal fun switchProgress(start: Float, dx: Float, travel: Float): Float =
    (start + dx / travel.coerceAtLeast(1f)).coerceIn(0f, 1f)

internal fun glassSwitchTrack(checked: Boolean, scheme: ColorScheme): Color = when {
    checked -> scheme.primary
    scheme.surface.luminance() < .5f -> Color(0xFF393939)
    else -> Color(0xFFD0D0D0)
}

// The moving thumb is the press indication. A default ripple paints the
// rectangular 48dp hit target, including the space outside the glass.
internal fun Modifier.switchAction(checked: Boolean, change: (Boolean) -> Unit): Modifier =
    toggleable(value = checked, interactionSource = null, indication = null,
        role = Role.Switch, onValueChange = change)

@Composable
internal fun WakrSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    rowHandlesTap: Boolean = false,
) {
    if (!enabled) {
        Switch(checked, null, modifier, enabled = false, colors = colors)
        return
    }
    val change by rememberUpdatedState(onCheckedChange)
    val value by rememberUpdatedState(checked)
    val motion = LocalWakrMotion.current
    val full = fullGlass(GlassPart.CONTROLS)
    val glass = LocalGlass.current.applies(GlassPart.CONTROLS)
    var held by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    val on by remember { derivedStateOf { if (dragging) position >= .5f else value } }
    LaunchedEffect(checked, dragging) {
        if (!dragging) {
            val target = if (checked) 1f else 0f
            if (target != position) animate(position, target, animationSpec = tween(motion.duration(145))) { x, _ ->
                if (!dragging) position = x
            }
        }
    }
    // A row with its own toggleable owns the single accessibility action and ordinary taps.
    // Claim only horizontal drags before the pager, leaving vertical list scroll untouched.
    val input = if (rowHandlesTap) modifier else modifier
        .switchAction(checked, onCheckedChange)
        .minimumInteractiveComponentSize()
    Box(input.pointerInput(Unit) {
        val travel = 20.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            val start = position
            held = true
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val p = event.changes.singleOrNull() ?: break
                    if (p.id != down.id || p.isConsumed) break
                    val delta = p.position - down.position
                    if (!dragging) {
                        if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) >= abs(delta.x)) break
                        if (abs(delta.x) > viewConfiguration.touchSlop) dragging = true
                    }
                    if (dragging) {
                        p.consume()
                        position = switchProgress(start, delta.x, travel)
                    }
                    if (!p.pressed) {
                        val next = position >= .5f
                        if (dragging && next != value) change(next)
                        break
                    }
                }
            } finally {
                dragging = false
                held = false
            }
        }
    }.size(52.dp, 32.dp), contentAlignment = Alignment.Center) {
        val c = MaterialTheme.colorScheme
        val trackColor = if (glass) animateColorAsState(glassSwitchTrack(on, c),
            tween(motion.duration(135)), label = "Switch tint") else null
        val thumbColor = if (on) c.onPrimary else c.onSurface
        val thumb = Modifier.absoluteOffset { IntOffset(((position - .5f) * 20.dp.toPx()).roundToInt(), 0) }
        if (full) {
            val track = rememberLayerBackdrop()
            val source = controlSource()
            val lens = rememberCombinedBackdrop(source, track)
            Box(Modifier.fillMaxSize().layerBackdrop(track)
                .controlLens(source, animatedColor = trackColor, solid = true, interactive = false))
            Box(thumb.size(24.dp).controlLens(lens, thumb = true, color = thumbColor, held = held))
        } else {
            val scale = androidx.compose.animation.core.animateFloatAsState(
                if (held && motion != com.wakr.app.data.WakrMotion.REDUCED) 1.15f else 1f, tween(motion.duration(120)), label = "Switch zoom")
            val zoom = thumb.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            if (trackColor != null) {
                Box(Modifier.fillMaxSize().liquid(GlassPart.CONTROLS, base = trackColor.value, bright = true))
                Box(zoom.size(22.dp).liquid(GlassPart.CONTROLS, base = thumbColor, bright = true))
            } else {
                Box(Modifier.fillMaxSize()
                    .background(if (on) colors.checkedTrackColor else colors.uncheckedTrackColor, CircleShape)
                    .border(2.dp, if (on) colors.checkedBorderColor else colors.uncheckedBorderColor, CircleShape))
                Box(zoom.size(if (on) 24.dp else 18.dp)
                    .background(if (on) colors.checkedThumbColor else colors.uncheckedThumbColor, CircleShape))
            }
        }
    }
}
