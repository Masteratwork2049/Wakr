package com.wakr.app.ui

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.wakr.app.data.GlassPart
import com.wakr.app.data.GlassSettings

internal enum class GlassRenderer { MATTE, BLUR, LENS }

internal fun glassRenderer(api: Int, accelerated: Boolean): GlassRenderer = when {
    !accelerated || api < 31 -> GlassRenderer.MATTE
    api < 33 -> GlassRenderer.BLUR
    else -> GlassRenderer.LENS
}

internal val LocalGlassSource = compositionLocalOf<Backdrop?> { null }

/**
 * Cards sample a stationary light field. Only the floating controls sample the
 * scrolling page. Never record the dock into its own source or blur text in place.
 */
@Composable
internal fun GlassStage(
    modifier: Modifier,
    content: @Composable () -> Unit,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
) {
    val settings = LocalGlass.current
    val live = settings.enabled &&
        glassRenderer(Build.VERSION.SDK_INT, LocalView.current.isHardwareAccelerated) != GlassRenderer.MATTE
    val dock = live && (settings.applies(GlassPart.DOCK) || settings.applies(GlassPart.ADD))
    val capture = if (dock && overlay != null) rememberLayerBackdrop() else null
    val field = live && (dock || settings.applies(GlassPart.NEXT) ||
        settings.applies(GlassPart.ACTIVE) || settings.applies(GlassPart.INACTIVE) ||
        settings.applies(GlassPart.WORLD) || settings.applies(GlassPart.FACE))
    val background by rememberUpdatedState(MaterialTheme.colorScheme.background)
    val primary by rememberUpdatedState(MaterialTheme.colorScheme.primary)
    val tint by rememberUpdatedState(settings.tint / 100f)
    // These reflections exist inside the material only. Keep the AMOLED canvas black.
    val plate = if (field) rememberLayerBackdrop {
        val dark = background.luminance() < .5f
        val light = lerp(if (dark) Color.White else Color.Black, primary, tint)
        drawRect(background)
        val w = size.width
        val h = size.height
        drawRect(Brush.radialGradient(
            listOf(primary.copy(alpha = tint * .50f), Color.Transparent),
            Offset(.93f * w, .19f * h), radius = w.coerceAtLeast(1f) * .68f))
        // A second pool of light gives the dock an edge even on an empty page.
        drawRect(Brush.radialGradient(
            listOf(light.copy(alpha = if (dark) .24f else .15f), Color.Transparent),
            Offset(.18f * w, .97f * h), radius = w.coerceAtLeast(1f) * .46f))
        drawRect(Brush.linearGradient(
            0f to Color.Transparent,
            .38f to light.copy(alpha = .045f),
            .50f to light.copy(alpha = if (dark) .22f else .14f),
            .54f to light.copy(alpha = .05f),
            .73f to Color.Transparent,
            1f to light.copy(alpha = .12f),
            start = Offset(0f, .25f * h), end = Offset(.6f * w, .81f * h)))
    } else null
    // Keep the transparent page above the same stationary source as its cards.
    val dockSource = if (plate != null && capture != null)
        rememberCombinedBackdrop(plate, capture) else capture
    Box(modifier) {
        // A retained page layer lets Backdrop replay the display list without
        // traversing the pager or its animated hands a second time.
        Box(if (capture != null) Modifier.layerBackdrop(capture).graphicsLayer { } else Modifier) {
            val backing = if (plate != null) Modifier.layerBackdrop(plate) else Modifier
            Spacer(Modifier.matchParentSize().then(backing))
            CompositionLocalProvider(LocalGlassSource provides plate, LocalGlassWindow provides LocalView.current) { content() }
        }
        if (overlay != null) {
            CompositionLocalProvider(LocalGlassSource provides dockSource, LocalGlassWindow provides LocalView.current) { overlay() }
        }
    }
}

@Composable
internal fun Modifier.nativePane(
    source: Backdrop,
    part: GlassPart,
    settings: GlassSettings,
    shape: Shape,
    base: Color,
    edgeOnly: Boolean,
): Modifier {
    val frost = settings.frost / 100f
    val tint = settings.tint / 100f
    val dock = part == GlassPart.DOCK
    val add = part == GlassPart.ADD
    val floating = dock || add
    val light = MaterialTheme.colorScheme.primary
    val fill by rememberUpdatedState(when {
        edgeOnly -> Color.Transparent // Alarm reveal owns the fill, above the lens.
        add -> base.copy(alpha = .82f + .15f * frost)
        dock -> lerp(base, light, .055f * tint).copy(alpha = .53f + .29f * frost)
        else -> lerp(base, light, .09f * tint).copy(alpha = .31f + .46f * frost)
    })
    val rim = remember(floating) { Highlight(width = .65.dp, alpha = if (floating) .76f else .50f) }
    return drawBackdrop(
        backdrop = source,
        shape = { shape },
        effects = {
            // The card source is already diffuse. Reserve stronger blur for scrolling ink.
            val radius = if (floating) 3f + 12f * frost else 3f * frost
            if (radius >= .5f) blur(radius.dp.toPx())
            if (Build.VERSION.SDK_INT >= 33) {
                lens((if (floating) 15.dp else 10.dp).toPx(), (if (floating) 18.dp else 11.dp).toPx())
            }
        },
        highlight = { rim },
        shadow = null,
        onDrawSurface = { if (fill.alpha > 0f) drawRect(fill) },
    )
}
