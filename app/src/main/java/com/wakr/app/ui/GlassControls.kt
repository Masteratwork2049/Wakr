package com.wakr.app.ui

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.wakr.app.data.GlassPart
import com.wakr.app.data.WakrMotion
import com.wakr.app.ui.theme.LocalOriginalGlow
import com.wakr.app.ui.theme.LocalWakrMotion

internal val LocalGlassWindow = compositionLocalOf<android.view.View?> { null }

@Composable
internal fun fullGlass(part: GlassPart): Boolean =
    LocalGlass.current.full(part) && Build.VERSION.SDK_INT >= 31 && LocalView.current.isHardwareAccelerated

/** A popup/dialog has its own Android window. Never replay an Activity layer into
 * that window. Use Kyant's window-local CanvasBackdrop for its optical material. */
@Composable
internal fun controlSource(separateWindow: Boolean = false): Backdrop {
    val source = LocalGlassSource.current
    if (source != null && !separateWindow && LocalGlassWindow.current === LocalView.current) return source
    val scheme = MaterialTheme.colorScheme
    val base = scheme.surfaceContainer
    val accent = scheme.primary
    val edge = scheme.onSurface
    val strength = LocalGlass.current.tint * .0025f
    return rememberCanvasBackdrop {
        drawRect(base)
        drawRect(Brush.linearGradient(
            0f to edge.copy(alpha = .11f), .32f to Color.Transparent,
            .68f to accent.copy(alpha = strength), 1f to Color.Transparent,
            end = Offset(size.width, size.height)))
    }
}

// Touch coordinates are read only during drawing. Native clickable, long-press and
// slider handlers retain ownership of the gesture, haptics and accessibility.
@Composable
internal fun Modifier.controlLens(
    source: Backdrop,
    shape: Shape = CircleShape,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    solid: Boolean = false,
    panel: Boolean = false,
    thumb: Boolean = false,
    held: Boolean = false,
    interactive: Boolean = true,
): Modifier {
    val settings = LocalGlass.current
    val reduced = LocalWakrMotion.current == WakrMotion.REDUCED
    val frost = settings.frost * .01f
    val tint = settings.tint * .01f
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val glint = if (LocalOriginalGlow.current) Color.White else lerp(accent, Color.White, .40f)
    val surface = if (solid || thumb) color else lerp(color, accent, .11f * tint)
    val opacity = when {
        panel -> .68f + .22f * frost
        thumb -> .30f + .20f * frost
        solid -> .69f + .24f * frost
        else -> .24f + .44f * frost
    }
    val position = remember { mutableStateOf(Offset.Unspecified) }
    var touching by remember { mutableStateOf(false) }
    val sensor = if (!interactive || reduced || panel || thumb) this else pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            position.value = down.position
            touching = true
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!pointer.pressed || pointer.position.x !in 0f..size.width.toFloat() ||
                        pointer.position.y !in 0f..size.height.toFloat()) break
                    position.value = pointer.position
                    if (awaitPointerEvent(PointerEventPass.Final).changes.any {
                            it.id == down.id && it.isConsumed && it.position != it.previousPosition }) break
                }
            } finally {
                touching = false
            }
        }
    }
    val down = !reduced && (held || touching)
    val lift = if (interactive && !reduced && !panel) animateFloatAsState(
        if (down) 1f else 0f, if (down) tween(120) else spring(dampingRatio = .83f, stiffness = 540f),
        label = "Glass contact") else null
    val highlight = remember(thumb, panel) {
        Highlight(width = if (thumb) .95.dp else .65.dp, alpha = if (panel) .52f else .74f)
    }
    val raised = if (lift == null) sensor else sensor.graphicsLayer {
        val t = lift.value.coerceIn(0f, 1f)
        scaleX = 1f + (if (thumb) .21f else .065f) * t
        scaleY = 1f + (if (thumb) .26f else .11f) * t
        translationY = -2.dp.toPx() * t
        shadowElevation = 6.dp.toPx() * t
        this.shape = shape
    }
    return raised.drawBackdrop(
        backdrop = source, shape = { shape },
        effects = {
            // Keep the shader graph stable during a gesture. Move and magnify
            // the sampled pixels in onDrawBackdrop without rebuilding the lens.
            val radius = if (panel) 3f + 9f * frost else if (thumb) .5f * frost else 1.8f * frost
            if (radius >= .45f) blur(radius.dp.toPx())
            if (Build.VERSION.SDK_INT >= 33) {
                val rim = when { panel -> 16.dp; thumb -> 6.dp; else -> 9.dp }
                lens(rim.toPx(), rim.toPx() * 1.55f, depthEffect = true)
            }
        },
        highlight = { highlight }, shadow = null,
        onDrawBackdrop = { sample ->
            val t = lift?.value?.coerceIn(0f, 1f) ?: 0f
            val zoom = 1f + (if (thumb) .60f else .36f) * t
            val point = position.value
            val pivot = if (point.isSpecified) point else center
            withTransform({ scale(zoom, zoom, pivot) }, sample)
        },
        onDrawSurface = {
            val t = lift?.value?.coerceIn(0f, 1f) ?: 0f
            drawRect(surface.copy(alpha = opacity * (1f - t * if (solid) .12f else .38f)))
            if (t > 0f) {
                val at = position.value
                drawCircle(glint.copy(alpha = .13f * t), radius = size.minDimension * .69f,
                    center = if (at.isSpecified) at else center)
            }
        },
    )
}

// The separate track recording contains no thumb. It is safe to magnify while
// a switch animates or the user drags the slider in either layout direction.
@Composable
internal fun LiquidSwitch(
    checked: Boolean, change: ((Boolean) -> Unit)?, modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val track = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    val source = controlSource()
    val lens = com.kyant.backdrop.backdrops.rememberCombinedBackdrop(source, track)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dragged by interaction.collectIsDraggedAsState()
    var contact by remember { mutableStateOf(false) }
    Box(modifier.pointerInput(Unit) {
        // Also works for passive switches inside a parent toggleable row.
        awaitEachGesture {
            awaitFirstDown(false, PointerEventPass.Initial)
            contact = true
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally { contact = false }
        }
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(52.dp, 32.dp).layerBackdrop(track)
            .controlLens(source, color = if (checked) c.primary else c.surfaceContainerHighest,
                solid = checked, interactive = false))
        Switch(checked, change, interactionSource = interaction,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Color.Transparent, uncheckedTrackColor = Color.Transparent,
                checkedBorderColor = Color.Transparent, uncheckedBorderColor = Color.Transparent,
                checkedThumbColor = Color.Transparent, uncheckedThumbColor = Color.Transparent),
            thumbContent = {
                Box(Modifier.requiredSize(24.dp).controlLens(lens, thumb = true,
                    color = if (checked) c.onPrimary else c.onSurface,
                    held = contact || pressed || dragged))
            })
    }
}

@Composable
internal fun LiquidSlider(
    value: Float, change: (Float) -> Unit, finish: () -> Unit,
    range: ClosedFloatingPointRange<Float>, steps: Int, modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val source = controlSource()
    val rail = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    val lens = com.kyant.backdrop.backdrops.rememberCombinedBackdrop(source, rail)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dragged by interaction.collectIsDraggedAsState()
    Slider(value, change, modifier = modifier, valueRange = range, steps = steps,
        interactionSource = interaction, onValueChangeFinished = finish,
        track = { state ->
            Box(Modifier.fillMaxWidth().height(12.dp).layerBackdrop(rail)
                .controlLens(source, color = c.surfaceContainerHighest, interactive = false)
                .drawBehind {
                    val fraction = ((state.value - range.start) /
                        (range.endInclusive - range.start).coerceAtLeast(.0001f)).coerceIn(0f, 1f)
                    val width = size.width * fraction
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                    drawRect(c.primary.copy(alpha = .88f), Offset(x, 0f), Size(width, size.height))
                })
        },
        thumb = {
            Box(Modifier.size(36.dp, 28.dp).controlLens(lens, color = c.primary,
                thumb = true, held = pressed || dragged))
        })
}
