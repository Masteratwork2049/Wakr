package com.wakr.app.ui

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale

import com.wakr.app.data.GlassPart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Clean white canvas for the glass treatment. Colour comes from subtle blue light, not a gradient page. */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier = modifier.background(androidx.compose.material3.MaterialTheme.colorScheme.background)) { content() }
}

/**
 * A restrained glass surface for a white canvas: translucent white, a cool blue inner sheen and a
 * bright edge. The shadow is intentionally soft enough to read as light passing through glass.
 */
@Composable
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White.copy(alpha = .88f),
    borderAlpha: Float = .82f,
    accent: Color? = null,
    shadowElevation: Dp = 14.dp,
    part: GlassPart = GlassPart.CONTROLS,
): Modifier {
    if (LocalGlass.current.applies(part)) return liquid(part, shape, tint.copy(alpha = 1f), bright = part == GlassPart.ADD)
    val isDark = tint.luminance() < .5f
    val resolvedAccent = accent ?: MaterialTheme.colorScheme.primary
    val shadow = if (shadowElevation > 0.dp) {
        Modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = if (isDark) Color.Black.copy(alpha = .50f) else resolvedAccent.copy(alpha = .12f),
            spotColor = if (isDark) Color.Black.copy(alpha = .70f) else resolvedAccent.copy(alpha = .22f),
        )
    } else {
        Modifier
    }
    return this
    .then(shadow)
    .background(
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    tint.copy(alpha = .94f),
                    tint.copy(alpha = .88f),
                    tint.copy(alpha = .84f),
                )
            } else {
                listOf(
                    tint.copy(alpha = .96f),
                    tint.copy(alpha = .88f),
                    tint.copy(alpha = .82f),
                )
            },
            start = Offset(0f, 0f),
            end = Offset(600f, 600f),
        ),
        shape,
    )
    .border(1.25.dp, if (isDark) Color.White.copy(alpha = .14f) else Color.White.copy(alpha = borderAlpha), shape)
}

/**
 * A controllable blue drop shadow for large circular surfaces. This deliberately avoids
 * RenderNode elevation because very large colored shadows can be rasterized with a faceted
 * outline on some Android devices. A radial field lives in a larger parent box, so the shadow
 * cannot be clipped by the circle itself.
 */
@Composable
fun FloatingCircle(
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    fill: Color,
    border: Color = Color.White.copy(alpha = .82f),
    shadowColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.size(size + 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f + 12.dp.toPx()
            val r = this.size.width * .48f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        shadowColor.copy(alpha = .30f),
                        shadowColor.copy(alpha = .14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = r + 28.dp.toPx(),
                ),
                radius = r + 28.dp.toPx(),
                center = Offset(cx, cy),
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .background(fill, androidx.compose.foundation.shape.CircleShape)
                .border(1.25.dp, border, androidx.compose.foundation.shape.CircleShape),
            content = content,
        )
    }
}

/** A small theme-coloured drop shadow beneath floating controls. */
@Composable
fun Modifier.blueGlow(
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(32.dp),
    color: Color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
): Modifier = this.shadow(
    elevation = 34.dp,
    shape = shape,
    clip = false,
    ambientColor = color.copy(alpha = .24f),
    spotColor = color.copy(alpha = .40f),
)

/** A subtle elastic press response for interactive UI. */
@Composable
fun Modifier.elasticClickable(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    return this.luminousElasticClickable(
        enabled = enabled,
        lensPart = GlassPart.CONTROLS,
        shape = CircleShape,
        onClick = onClick,
    )
}

/**
 * An expressive, touch-reactive interaction modifier providing:
 * - Touch-originated radial ripple
 * - Finger-following luminous highlight
 * - One-sided directional elastic deformation
 * - Whole-component physical translation with spring release overshoot
 * - A single shaped graphics layer clips the touch highlights
 */
@Composable
fun Modifier.luminousElasticClickable(
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    maxStretchPercent: Float = 0.092f,
    maxTranslateDp: Dp = 2.6.dp,
    luminousRadiusScale: Float = 1.0f,
    showGlow: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    lensPart: GlassPart? = null,
): Modifier {
    // Native controls already lift on contact. Avoid an opposing shrink and
    // three independent position springs on every keypad press.
    if (lensPart != null && fullGlass(lensPart)) {
        return if (onClick == null) this else combinedClickable(
            enabled = enabled, interactionSource = remember { MutableInteractionSource() },
            indication = null, onClick = onClick, onLongClick = onLongClick)
    }
    val reduced = com.wakr.app.ui.theme.LocalWakrMotion.current == com.wakr.app.data.WakrMotion.REDUCED
    if (reduced) return if (onClick == null) this else combinedClickable(
        enabled = enabled, onClick = onClick, onLongClick = onLongClick)
    val interactionSource = remember { MutableInteractionSource() }
    val isInteractionPressed by interactionSource.collectIsPressedAsState()
    val scope = rememberCoroutineScope()

    var rawTouchPosition by remember { mutableStateOf<Offset?>(null) }
    var lastTouchPosition by remember { mutableStateOf<Offset?>(null) }
    var lastRippleOrigin by remember { mutableStateOf<Offset?>(null) }
    val rippleProgress = remember { Animatable(1f) }

    var targetDx by remember { mutableFloatStateOf(0f) }
    var targetDy by remember { mutableFloatStateOf(0f) }

    // Active press state derived from either pointer touch or interaction source
    val touching by remember { androidx.compose.runtime.derivedStateOf { rawTouchPosition != null } }
    val isPressed = touching || isInteractionPressed

    val animatedDx by animateFloatAsState(
        targetValue = targetDx,
        animationSpec = if (isPressed) {
            spring(
                stiffness = 550f,
                dampingRatio = 0.82f,
            )
        } else {
            spring(
                stiffness = 350f,
                dampingRatio = 0.52f,
            )
        },
        label = "elasticDx",
    )

    val animatedDy by animateFloatAsState(
        targetValue = targetDy,
        animationSpec = if (isPressed) {
            spring(
                stiffness = 550f,
                dampingRatio = 0.82f,
            )
        } else {
            spring(
                stiffness = 350f,
                dampingRatio = 0.52f,
            )
        },
        label = "elasticDy",
    )

    val animatedScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1.0f,
        animationSpec = if (isPressed) {
            tween(durationMillis = 90, easing = FastOutSlowInEasing)
        } else {
            spring(
                stiffness = 420f,
                dampingRatio = 0.62f,
            )
        },
        label = "luminousElasticScale",
    )

    val luminousAlpha by animateFloatAsState(
        targetValue = if (isPressed && showGlow) 1.0f else 0.0f,
        animationSpec = if (isPressed) {
            tween(durationMillis = 120, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 260, easing = FastOutSlowInEasing)
        },
        label = "luminousAlpha",
    )

    val surfaceLuminance = MaterialTheme.colorScheme.surface.luminance()
    val isDarkTheme = surfaceLuminance < 0.5f
    val primaryColor = MaterialTheme.colorScheme.primary

    val original = com.wakr.app.ui.theme.LocalOriginalGlow.current
    val glowCore = when {
        !isDarkTheme -> primaryColor
        original -> Color.White
        else -> androidx.compose.ui.graphics.lerp(primaryColor, Color.White, .25f)
    }
    val glowEdge = if (original && isDarkTheme) Color(0xFF80D8FF) else primaryColor

    var mod = this.pointerInput(enabled, showGlow) {
        if (!enabled) return@pointerInput
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull()
                if (change != null) {
                    if (change.pressed) {
                        val pos = change.position
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        if (showGlow && rawTouchPosition == null) {
                            lastRippleOrigin = pos
                            scope.launch {
                                rippleProgress.snapTo(0f)
                                rippleProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                                )
                            }
                        }
                        rawTouchPosition = pos
                        lastTouchPosition = pos
                        if (cx > 0f && cy > 0f) {
                            targetDx = ((pos.x - cx) / cx).coerceIn(-1f, 1f)
                            targetDy = ((pos.y - cy) / cy).coerceIn(-1f, 1f)
                        }
                    } else {
                        rawTouchPosition = null
                        targetDx = 0f
                        targetDy = 0f
                    }
                }
            }
        }
    }

    mod = mod
        .graphicsLayer {
            val maxTranslatePx = maxTranslateDp.toPx()
            val stretchX = 1f + maxStretchPercent * abs(animatedDx) - 0.03f * abs(animatedDy)
            val stretchY = 1f + (maxStretchPercent * 1.06f) * abs(animatedDy) - 0.03f * abs(animatedDx)
            val netScaleX = animatedScale * stretchX
            val netScaleY = animatedScale * stretchY

            val pivotX = (0.5f - 0.30f * animatedDx).coerceIn(0.15f, 0.85f)
            val pivotY = (0.5f - 0.30f * animatedDy).coerceIn(0.15f, 0.85f)
            transformOrigin = TransformOrigin(pivotX, pivotY)

            scaleX = netScaleX
            scaleY = netScaleY
            translationX = animatedDx * maxTranslatePx
            translationY = animatedDy * maxTranslatePx
            clip = true
            this.shape = shape
            compositingStrategy = CompositingStrategy.Auto
        }
        .drawWithCache {
            val radius = if (isDarkTheme) size.maxDimension * .75f else size.minDimension * 1.15f + size.maxDimension * .22f
            val bloom = Brush.radialGradient(
                colors = listOf(glowCore.copy(alpha = if (isDarkTheme) .48f else .28f),
                    glowEdge.copy(alpha = if (isDarkTheme) .22f else .11f), Color.Transparent),
                center = Offset.Zero, radius = (radius * luminousRadiusScale).coerceAtLeast(1f))
            val ripple = Brush.radialGradient(
                colors = listOf(glowCore.copy(alpha = .36f), glowEdge.copy(alpha = .10f), Color.Transparent),
                center = Offset.Zero, radius = 1f)
            val minR = 12.dp.toPx()
            val maxR = size.maxDimension * .9f
            onDrawWithContent {
                drawContent()
                if (!showGlow) return@onDrawWithContent
                val intensity = luminousAlpha
                if (intensity <= .001f) return@onDrawWithContent
                // The existing graphics layer clips both translated brushes. Only their origin,
                // scale and opacity change during drag. No new shader or outline per frame.
                val pos = rawTouchPosition ?: lastTouchPosition ?: center
                translate(pos.x, pos.y) {
                    drawCircle(bloom, radius * luminousRadiusScale, Offset.Zero, alpha = intensity)
                }
                val p = rippleProgress.value
                val origin = lastRippleOrigin
                if (p < 1f && origin != null) {
                    translate(origin.x, origin.y) {
                        scale(minR + (maxR - minR) * p, pivot = Offset.Zero) {
                            drawCircle(ripple, 1f, Offset.Zero, alpha = (1f - p) * intensity)
                        }
                    }
                }
            }
        }

    return if (onClick != null) {
        mod.combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        mod
    }
}
