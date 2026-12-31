package com.wakr.app.ui

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.wakr.app.data.GlassPart
import com.wakr.app.data.WakrMotion
import com.wakr.app.ui.theme.LocalWakrMotion
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun dockTarget(fraction: Float, count: Int, rtl: Boolean): Int {
    val index = (fraction * count).toInt().coerceIn(0, count - 1)
    return if (rtl) count - index - 1 else index
}

/** Record the icons and their dock below a separate moving lens. Plain taps and
 * TalkBack use the original selectable items. A slide commits once, on release. */
@Composable
internal fun MagnifyingDock(
    modifier: Modifier, tabs: List<Tab>, edge: Dp, select: (Tab) -> Unit,
    content: @Composable BoxScope.(State<Float>) -> Unit,
) {
    val enabled = fullGlass(GlassPart.DOCK) && LocalWakrMotion.current != WakrMotion.REDUCED
    if (!enabled) {
        Box(modifier, contentAlignment = Alignment.Center) { content(remember { mutableFloatStateOf(0f) }) }
        return
    }
    val recorded = rememberLayerBackdrop()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val commit by rememberUpdatedState(select)
    var touching by remember { mutableStateOf(false) }
    var centerX by remember { mutableFloatStateOf(0f) }
    val progress = animateFloatAsState(if (touching) 1f else 0f,
        if (touching) tween(120) else tween(175),
        label = "Dock magnifier")
    Box(modifier.pointerInput(rtl, tabs, edge) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            val width = size.width.toFloat().coerceAtLeast(1f)
            val slop = viewConfiguration.touchSlop
            val pad = edge.toPx()
            val span = (width - pad * 2).coerceAtLeast(1f)
            val step = span / tabs.size
            val index = dockTarget((down.position.x - pad) / span, tabs.size, false)
            val start = pad + (index + .5f) * step
            val limit = (span - step) / 2f
            centerX = start - width / 2f
            touching = true
            var sliding = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val p = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.changes.size > 1 || p.isConsumed) break
                    if (abs(p.position.x - down.position.x) > slop) sliding = true
                    if (sliding) p.consume()
                    if (p.position.y !in -slop..(size.height + slop)) break
                    if (sliding) {
                        val dx = p.position.x - down.position.x
                        centerX = (start - width / 2f + dx).coerceIn(-limit, limit)
                    }
                    if (!p.pressed) {
                        if (sliding) {
                            val fraction = .5f + centerX / span
                            commit(tabs[dockTarget(fraction, tabs.size, rtl)])
                        }
                        break
                    }
                }
            } finally { touching = false }
        }
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().layerBackdrop(recorded).graphicsLayer { },
            contentAlignment = Alignment.Center) { content(progress) }
        // Keep the layer allocated across gestures. At zero alpha it has no visible draw.
        val rim = remember { Highlight(width = .8.dp, alpha = .85f) }
        Box(Modifier.size(64.dp).offset {
            IntOffset((if (rtl) -centerX else centerX).roundToInt(), 0)
        }.drawBackdrop(
            backdrop = recorded,
            shape = { CircleShape },
            // Backdrop needs the lift transform to undo the scaled top-left offset
            // before magnifying the icon around its visual centre.
            layerBlock = {
                val lift = progress.value.coerceIn(0f, 1f)
                alpha = lift
                scaleX = .8f + .32f * lift
                scaleY = scaleX
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                shape = CircleShape
                shadowElevation = 7.dp.toPx() * lift
            },
            effects = {
                if (Build.VERSION.SDK_INT >= 33) lens(10.dp.toPx(), 14.dp.toPx(),
                    depthEffect = true, chromaticAberration = true)
            },
            highlight = { rim }, shadow = null,
            onDrawBackdrop = { sample ->
                val zoom = 1f + .38f * progress.value.coerceIn(0f, 1f)
                withTransform({ scale(zoom, zoom) }, sample)
            },
        ))
    }
}
