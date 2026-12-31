package com.wakr.app.ui.screens

import com.wakr.app.ui.liquid

import android.animation.ValueAnimator
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.wakr.app.core.WorldCity
import com.wakr.app.core.previewInstant
import com.wakr.app.ui.rememberSystem24HourFormat
import com.wakr.app.ui.MechanicalText
import com.wakr.app.ui.WorldClockDigitalReadout
import com.wakr.app.ui.theme.WorldClockType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

internal val ClockHandMotionSaver = androidx.compose.runtime.saveable.listSaver<ClockHandMotion, Any>(
    save = { listOf(it.zone.id, it.startedAt, it.durationMillis, it.hourCorrection, it.minuteCorrection) },
    restore = { ClockHandMotion(ZoneId.of(it[0] as String), it[1] as Long, it[2] as Long, it[3] as Float, it[4] as Float) },
)
internal val LocalClockHandMotion = staticCompositionLocalOf<MutableState<ClockHandMotion>> {
    error("Clock hand presentation must be provided by ClockApp")
}

/** Signed shortest path, including fractional-hour and DST offsets. */
internal fun shortestClockDelta(from: Float, to: Float): Float = ((from - to + 540f) % 360f + 360f) % 360f - 180f

internal fun clockAngles(millis: Long, zone: ZoneId): Pair<Float, Float> {
    val t = Instant.ofEpochMilli(millis).atZone(zone)
    val seconds = t.second + t.nano / 1_000_000_000f
    return ((t.hour % 12) * 30f + t.minute * .5f + seconds / 120f) to
        (t.minute * 6f + seconds / 10f)
}

@Composable
internal fun worldClockDescription(city: WorldCity, now: Long): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val format = remember(locale) { DateTimeFormatter.ofPattern("zzzz · EEE, d MMM", locale) }
    return remember(city.zone, now / 60_000L, format) { city.timeAt(now).format(format) }
}

/** Reserve real scaled line heights; keep the original 100dp at normal settings. */
@Composable
internal fun worldClockDetailsHeight(city: WorldCity, now: Long, width: Dp): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val description = worldClockDescription(city, now)
    val style = MaterialTheme.typography.bodySmall
    val subtitle = remember(description, style, width, density, measurer) {
        measurer.measure(description, style, maxLines = 2,
            constraints = Constraints(maxWidth = with(density) { width.roundToPx().coerceAtLeast(1) }))
    }
    return maxOf(100.dp, with(density) { WorldClockType.city(24.sp).lineHeight.toDp() + subtitle.size.height.toDp() } + 56.dp)
}

@Composable
internal fun WorldClockHeader(city: WorldCity, now: Long, dialSize: Dp, collapse: Float, detailsHeight: Dp = 100.dp, previewSteps: Int = 0) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val local = city.timeAt(now)
    val use24h = world24Hour()
    val showSeconds = LocalWorldOptions.current.showSeconds
    val primary = MaterialTheme.colorScheme.primary
    val foreground = MaterialTheme.colorScheme.onSurface
    val description = worldClockDescription(city, now)
    val preview = LocalWorldClockPresentation.current.expanded
    val visibility = worldClockHeaderVisibility(collapse)
    val digitalAlpha = visibility.digital
    Box(Modifier.fillMaxWidth().height(detailsHeight + dialSize * (1f - collapse))) {
        if (visibility.analogue > 0f) Column(Modifier.fillMaxWidth().graphicsLayer { alpha = visibility.analogue },
                horizontalAlignment = Alignment.CenterHorizontally) {
                AnalogueWorldClock(city.zone, now, Modifier.size(dialSize * (1f - collapse)), active = true, previewSteps = previewSteps)
                MechanicalText(city.city, style = WorldClockType.city(24.sp), color = foreground,
                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                    selectionKey = city.id, active = true, progressiveBlur = true)

        }
        if (digitalAlpha > 0f) Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = 8.dp + dialSize * .5f * (1f - collapse))
            .graphicsLayer { alpha = digitalAlpha }
            .then(if (digitalAlpha < .5f) Modifier.clearAndSetSemantics {} else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
            val format = remember(use24h, showSeconds, locale) {
                DateTimeFormatter.ofPattern((if (use24h) "HH:mm" else "hh:mm") +
                    if (showSeconds) ":ss" else "", locale)
            }
            val digits = local.format(format)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (preview) Text(digits, Modifier.weight(1f), color = foreground,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold, maxLines = 1)
                else WorldClockDigitalReadout(digits, city.zone.id, foreground, primary, modifier = Modifier.weight(1f))
                if (!use24h) Text(local.format(remember(locale) { DateTimeFormatter.ofPattern("a", locale) }),
                    style = WorldClockType.secondary(14.sp), color = foreground)
            }
        }
        if (preview) Text(description, Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 14.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, maxLines = 2)
        else WorldClockSubtitle(description, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
    }
}

/** Simultaneous opacity transitions keep a timezone line visible throughout selection changes. */
@Composable
internal fun WorldClockSubtitle(description: String, modifier: Modifier = Modifier) {
    Crossfade(
        targetState = description,
        modifier = modifier.fillMaxWidth(),
        animationSpec = if (ValueAnimator.areAnimatorsEnabled()) tween(240, easing = LinearEasing) else snap(),
        label = "worldTimezoneDissolve",
    ) { line ->
        Text(line, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            maxLines = 2, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun AnalogueWorldClock(zone: ZoneId, now: Long, modifier: Modifier, active: Boolean, previewSteps: Int = 0) {
    var motion by LocalClockHandMotion.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val owner = LocalLifecycleOwner.current
    // Only the draw phase observes this frame state. City rows and text remain on a 1Hz ticker.
    val frameTime = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val visible = com.wakr.app.ui.theme.LocalClockActive.current
    val motionMode = com.wakr.app.ui.theme.LocalWakrMotion.current
    LaunchedEffect(owner, active, visible, motionMode) {
        if (active && visible) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                if (motionMode != com.wakr.app.data.WakrMotion.REDUCED && ValueAnimator.areAnimatorsEnabled()) withFrameNanos { frameTime.longValue = System.currentTimeMillis() }
                else { frameTime.longValue = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) }
            }
        }
    }
    // The wide alarm page can be composed next to World Clock. Only the visible page
    // may retarget shared hand motion. Scrubbing takes precedence over a settling spring.
    LaunchedEffect(zone, visible) {
        if (visible && motion.zone != zone) {
            val scale = android.provider.Settings.Global.getFloat(
                context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            // Sample the exact last displayed positions and publish the new target/corrections
            // together. Canvas never sees a new zone with the previous zone's corrections.
            motion = motion.retarget(zone, frameTime.longValue,
                if (ValueAnimator.areAnimatorsEnabled()) (680 * scale).toLong() else 0L)
        }
    }
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val face = if (dark) MaterialTheme.colorScheme.surfaceContainerLow
        else lerp(MaterialTheme.colorScheme.surface, Color.White, .72f)
    val measurer = rememberTextMeasurer()
    val numeralStyle = MaterialTheme.typography.titleMedium.copy(color = ink, fontWeight = FontWeight.Medium)
    val labels = remember(measurer, numeralStyle) { (1..12).map { measurer.measure(it.toString(), numeralStyle) } }
    val semanticTime = remember(now, zone) {
        Instant.ofEpochMilli(now).atZone(zone).format(DateTimeFormatter.ofPattern("h:mm a"))
    }
    val glassFace = com.wakr.app.ui.LocalGlass.current.applies(com.wakr.app.data.GlassPart.FACE)
    Box(modifier.clockLighting(accent, dark).liquid(com.wakr.app.data.GlassPart.FACE, base = face).semantics { contentDescription = "Analogue clock, $semanticTime" }) {
        // Keep the dial in its own display list. Only the hands observe the frame clock.
        Canvas(Modifier.matchParentSize().graphicsLayer {}) {
            val r = size.minDimension / 2f - 4.dp.toPx()
            if (r <= 0f) return@Canvas
            fun point(degrees: Float, radius: Float): Offset {
                val a = (degrees - 90f) * PI.toFloat() / 180f
                return center + Offset(cos(a), sin(a)) * radius
            }
            if (!glassFace) drawCircle(face, r)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = if (dark) .015f else .22f), Color.Transparent),
                center - Offset(r * .30f, r * .45f), r * 1.5f), r)
            drawCircle(Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) .12f else .95f),
                accent.copy(alpha = if (dark) .08f else .09f), Color.White.copy(alpha = if (dark) .04f else .65f))),
                r, style = Stroke(1.dp.toPx()))
            repeat(60) { i ->
                drawLine(if (i % 5 == 0) ink else muted.copy(alpha = .3f),
                    point(i * 6f, r * .94f), point(i * 6f, r * if (i % 5 == 0) .88f else .91f),
                    strokeWidth = (if (i % 5 == 0) 2f else 1f).dp.toPx(), cap = StrokeCap.Round)
            }
            labels.forEachIndexed { i, label ->
                val p = point((i + 1) * 30f, r * .76f)
                // Dial numerals are part of the face artwork: constrain their ink to the
                // dial radius when display/font enlargement leaves a smaller clock.
                val labelScale = minOf(1f, r * .18f / label.size.height.coerceAtLeast(1))
                scale(labelScale, pivot = p) {
                    drawText(label, topLeft = p - Offset(label.size.width / 2f, label.size.height / 2f))
                }
            }
        }
        Canvas(Modifier.matchParentSize().graphicsLayer {}) {
            val r = size.minDimension / 2f - 4.dp.toPx()
            if (r <= 0f) return@Canvas
            fun point(degrees: Float, radius: Float): Offset {
                val a = (degrees - 90f) * PI.toFloat() / 180f
                return center + Offset(cos(a), sin(a)) * radius
            }
            val instant = previewInstant(frameTime.longValue, previewSteps)
            val angles = if (previewSteps == 0 && motion.zone == zone) motion.anglesAt(instant)
                else clockAngles(instant, zone)
            drawLine(ink, point(angles.first + 180f, r * .08f),
                point(angles.first, r * .47f), 6.dp.toPx(), StrokeCap.Round)
            drawLine(ink, point(angles.second + 180f, r * .09f),
                point(angles.second, r * .68f), 4.dp.toPx(), StrokeCap.Round)
            val secondAngle = (instant % 60_000L) * .006f
            val end = point(secondAngle, r * .84f)
            val start = point(secondAngle + 180f, r * .14f)
            drawLine(accent.copy(alpha = .045f), start, end, 9.dp.toPx(), StrokeCap.Round)
            drawLine(accent.copy(alpha = .045f), start, end, 5.dp.toPx(), StrokeCap.Round)
            drawLine(accent, start, end, 1.5.dp.toPx(), StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .35f), Color.Transparent), center, 15.dp.toPx()), 15.dp.toPx())
            drawCircle(accent, 5.dp.toPx())
            drawCircle(ink, 2.dp.toPx())
        }
    }
}
