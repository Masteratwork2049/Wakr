package com.wakr.app.ui.screens

import com.wakr.app.ui.WakrIconButton

import androidx.compose.runtime.State
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.material.icons.outlined.Share
import com.wakr.app.core.stopwatchStamp
import com.wakr.app.ui.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.dp
import com.wakr.app.core.Lap
import com.wakr.app.ui.glass
import com.wakr.app.ui.elasticClickable
import com.wakr.app.ui.luminousElasticClickable
import com.wakr.app.ui.theme.ClockFace
import com.wakr.app.core.Stopwatch
import com.wakr.app.core.stopwatchParts
import com.wakr.app.ui.responsive.LocalAppWindowSizeInfo
import com.wakr.app.ui.responsive.TwoPaneLayout

/**
 * The stopwatch.
 *
 * Extrapolated: the concept set contains no stopwatch at all, so this reuses the timer's own
 * vocabulary (the stacked hollow digits, the wide pills) rather than importing a different look.
 * The bottom pair of digits is hundredths, which is why the whole screen is driven off a
 * frame-paced ticker instead of a one-second one.
 *
 * The fastest and slowest laps are marked in tertiary and error. That is not in the renders; it is
 * the one addition, on the grounds that a lap list nobody can compare is just a receipt.
 */
@Composable
fun StopwatchScreen(
    stopwatch: Stopwatch,
    nowElapsedMillis: State<Long>,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val fastest = remember(stopwatch.laps) { stopwatch.fastest }
    val slowest = remember(stopwatch.laps) { stopwatch.slowest }
    var confirmingReset by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (confirmingReset && !stopwatch.running && stopwatch.laps.isNotEmpty()) {
        com.wakr.app.ui.WakrAlert(onDismissRequest = { confirmingReset = false },
            title = { Text("Reset stopwatch?") },
            text = { Text("This will clear your recorded laps.") },
            confirmButton = { com.wakr.app.ui.WakrTextButton(onClick = {
                confirmingReset = false
                onReset()
            }) { Text("Reset") } },
            dismissButton = { com.wakr.app.ui.WakrTextButton(onClick = { confirmingReset = false }) { Text("Cancel") } })
    }
    val listState = rememberLazyListState()
    val view = LocalView.current
    var previousRunning by remember { mutableStateOf<Boolean?>(null) }

    val faceScale = remember { Animatable(1f) }
    var previousRunningForScale by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(stopwatch.running) {
        val prevScale = previousRunningForScale
        previousRunningForScale = stopwatch.running
        if (prevScale != null && prevScale != stopwatch.running) {
            faceScale.snapTo(0.95f)
            faceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.58f,
                    stiffness = 380f,
                ),
            )
        }
    }

    LaunchedEffect(stopwatch.running) {
        val prev = previousRunning
        previousRunning = stopwatch.running
        if (prev != null && prev != stopwatch.running) {
            if (stopwatch.running) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.performHapticFeedback(HapticFeedbackConstants.GESTURE_END)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            }
        }
    }

    val handleReset = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        if (stopwatch.laps.isEmpty()) onReset() else confirmingReset = true
    }

    if (LocalAppWindowSizeInfo.current.isExpanded) {
        ExpandedStopwatch(
            stopwatch = stopwatch,
            now = nowElapsedMillis,
            faceScale = faceScale.value,
            onToggle = onToggle,
            onLap = onLap,
            onReset = handleReset,
            contentPadding = contentPadding,
            modifier = modifier,
        )
        return
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var displayedLaps by remember { mutableStateOf(stopwatch.laps) }
    val lapsAlpha = remember { Animatable(1f) }

    LaunchedEffect(stopwatch.laps) {
        val currentLaps = stopwatch.laps
        if (currentLaps.size > displayedLaps.size) {
            // Restore the original spring glide and overshoot on lap insertion.
            lapsAlpha.snapTo(1f)
            displayedLaps = currentLaps
            if (listState.firstVisibleItemIndex > 2) listState.animateScrollToItem(2)
        } else if (currentLaps.isEmpty() && displayedLaps.isNotEmpty()) {
            // Reset: fade out lap bars while gliding scroll back up to top (item 0)
            val fadeJob = scope.launch {
                lapsAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 280,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
            listState.animateScrollToItem(index = 0, scrollOffset = 0)
            fadeJob.join()
            displayedLaps = emptyList()
            lapsAlpha.snapTo(1f)
        } else {
            lapsAlpha.snapTo(1f)
            displayedLaps = currentLaps
        }
    }

    val effectiveBottomPadding = if (displayedLaps.isNotEmpty()) {
        contentPadding.calculateBottomPadding() + 140.dp
    } else {
        contentPadding.calculateBottomPadding() + 24.dp
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
    val availableFace = (maxHeight - contentPadding.calculateTopPadding() -
        contentPadding.calculateBottomPadding() - 228.dp).coerceAtLeast(120.dp)
    FixedEdgeFadeContainer(
        topInset = contentPadding.calculateTopPadding(),
        bottomInset = contentPadding.calculateBottomPadding(),
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = true,
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = effectiveBottomPadding,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "face") {
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val target = if (displayedLaps.isEmpty()) availableFace + 100.dp else availableFace
                    val diameter = minOf(maxWidth, STOPWATCH_FACE_SIZE, target)
                    val fitScale = diameter / STOPWATCH_FACE_SIZE
                    Box(Modifier.fillMaxWidth().height(diameter + 32.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.requiredSize(STOPWATCH_FACE_SIZE).graphicsLayer {
                            scaleX = fitScale * faceScale.value
                            scaleY = fitScale * faceScale.value
                        }) {
                            StopwatchFace(stopwatch, nowElapsedMillis, onToggle)
                        }
                    }
                }
            }
            item(key = "controls") {
                StopwatchControls(
                    idle = !stopwatch.running && stopwatch.accumulated.isZero,
                    running = stopwatch.running,
                    onToggle = onToggle,
                    onLap = onLap,
                    onReset = handleReset,
                )
            }
            if (displayedLaps.isNotEmpty()) {
                item(key = "lap-headings") { LapHeadings(displayedLaps, Modifier.padding(horizontal = 20.dp)) }
                items(displayedLaps, key = { it.index }) { lap ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .graphicsLayer { alpha = lapsAlpha.value },
                    ) {
                        LapRow(lap, fastest == lap.index, slowest == lap.index)
                    }
                }
            }
        }
    }
}

}

/** The dial and controls stay fixed; only the right-hand lap viewport scrolls. */
@Composable
private fun ExpandedStopwatch(
    stopwatch: Stopwatch,
    now: State<Long>,
    faceScale: Float,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val idle = !stopwatch.running && stopwatch.accumulated.isZero && stopwatch.laps.isEmpty()
    val lapList = rememberLazyListState()
    // Arm only while empty; restored laps and later insertions keep their existing motion.
    val firstLapEntrance = remember { Animatable(if (stopwatch.laps.isEmpty()) 0f else 1f) }
    LaunchedEffect(stopwatch.laps.isEmpty()) {
        if (stopwatch.laps.isEmpty()) {
            firstLapEntrance.snapTo(0f)
        } else {
            firstLapEntrance.animateTo(1f, spring(dampingRatio = .68f, stiffness = 320f))
        }
    }
    val hasLapsBelow by remember(stopwatch.laps.size) {
        derivedStateOf {
            val layout = lapList.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()
            lastVisible != null && (
                lastVisible.index < stopwatch.laps.lastIndex ||
                    lastVisible.offset + lastVisible.size > layout.viewportEndOffset
            )
        }
    }
    val bottomFalloff by animateFloatAsState(
        targetValue = if (hasLapsBelow) 1f else 0f,
        label = "unfoldedLapBottomFalloff",
    )
    LaunchedEffect(stopwatch.laps.firstOrNull()?.index) {
        if (stopwatch.laps.isNotEmpty()) lapList.animateScrollToItem(0)
    }
    val controlsExpansion by animateFloatAsState(
        targetValue = if (idle) 0f else 1f,
        animationSpec = spring(dampingRatio = .62f, stiffness = 260f),
        label = "unfoldedStopwatchControls",
    )
    TwoPaneLayout(
        modifier = modifier.padding(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding(),
        ),
        // The clock's radial illumination must fade beyond the face's pane bounds.
        clipLeftPane = false,
        leftWeight = .58f,
        rightWeight = .42f,
        paneSpacing = 20.dp,
        contentPaddingDp = 16.dp,
        leftPane = {
            BoxWithConstraints(
                Modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val diameter = minOf(maxWidth, maxHeight).coerceAtLeast(1.dp)
                val scale = diameter / STOPWATCH_FACE_SIZE
                // Scale the original face as a unit, including its typography and hit target.
                Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.requiredSize(STOPWATCH_FACE_SIZE).graphicsLayer {
                            scaleX = scale * faceScale
                            scaleY = scale * faceScale
                        },
                    ) {
                        StopwatchFace(stopwatch, now, onToggle)
                    }
                }
            }
        },
        rightPane = {
            BoxWithConstraints(
                Modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Leave a lap viewport even in a short unfolded window; normal windows use 56dp.
                val buttonHeight = ((maxHeight - 48.dp) / 3 - 8.dp).coerceIn(28.dp, 56.dp)
                if (!idle || controlsExpansion > .001f) {
                    Column(
                        Modifier.fillMaxSize()
                            .padding(top = buttonHeight * 3 + 26.dp)
                            .graphicsLayer { alpha = controlsExpansion.coerceIn(0f, 1f) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (stopwatch.laps.isNotEmpty()) {
                            LapHeadings(stopwatch.laps)
                        }
                        LazyColumn(
                            state = lapList,
                            modifier = Modifier.fillMaxWidth().weight(1f)
                                .clipToBounds()
                                .progressiveListEdgeMask(topStrength = 0f, bottomStrength = bottomFalloff),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 48.dp),
                        ) {
                            items(stopwatch.laps, key = { it.index }) { lap ->
                                val placement = if (lap.index == 1) {
                                    Modifier.animateItem(
                                        fadeInSpec = null,
                                        placementSpec = spring(dampingRatio = .68f, stiffness = 320f),
                                    )
                                } else {
                                    Modifier.animateItem(
                                        placementSpec = spring(dampingRatio = .68f, stiffness = 320f),
                                    )
                                }
                                Box(placement) {
                                    Box(if (lap.index == 1) Modifier.graphicsLayer {
                                        translationY = -48.dp.toPx() * (1f - firstLapEntrance.value)
                                        alpha = firstLapEntrance.value.coerceIn(0f, 1f)
                                    } else Modifier) {
                                        LapRow(
                                            lap, stopwatch.fastest == lap.index, stopwatch.slowest == lap.index,
                                            compact = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                ExpandedStopwatchControls(
                    idle = idle,
                    running = stopwatch.running,
                    expansion = controlsExpansion,
                    buttonHeight = buttonHeight,
                    onToggle = onToggle,
                    onLap = onLap,
                    onReset = onReset,
                )
            }
        },
    )
}

/** A single reversible spatial spring connects the centred pill to the three-button stack. */
@Composable
private fun ExpandedStopwatchControls(
    idle: Boolean,
    running: Boolean,
    expansion: Float,
    buttonHeight: androidx.compose.ui.unit.Dp,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
) {
    val blend = expansion.coerceIn(0f, 1f)
    SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val restingHeight = minOf(64.dp.roundToPx(), height)
        val activeHeight = buttonHeight.roundToPx()
        val animatedHeight = lerp(restingHeight, activeHeight, blend).coerceAtLeast(1)
        val animatedWidth = (width * (.86f + .04f * blend)).roundToInt().coerceIn(0, width)
        val restingY = (height - restingHeight) / 2f
        val gap = 8.dp.toPx()
        val buttonConstraints = Constraints.fixed(animatedWidth, animatedHeight)
        val main = subcompose("startPause") {
            WidePill(
                text = if (idle) "Start" else if (running) "Pause" else "Resume",
                icon = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                onClick = onToggle,
                height = animatedHeight.toDp(),
                compact = true,
                glow = false,
            )
        }.first().measure(buttonConstraints)
        val satellites = if (!idle || expansion > .001f) {
            listOf("lap", "reset").map { slot ->
                subcompose(slot) {
                    Box(Modifier.graphicsLayer {
                        alpha = ((blend - .15f) / .85f).coerceIn(0f, 1f)
                    }) {
                        WidePill(
                            text = if (slot == "lap") "Lap" else "Reset",
                            icon = if (slot == "reset") Icons.Rounded.Replay else null,
                            onClick = { if (!idle) { if (slot == "lap") onLap() else onReset() } },
                            container = if (slot == "lap") MaterialTheme.colorScheme.surfaceContainerHighest
                                else MaterialTheme.colorScheme.tertiaryContainer,
                            content = if (slot == "lap") MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                            height = animatedHeight.toDp(), compact = true, glow = false,
                        )
                    }
                }.first().measure(buttonConstraints)
            }
        } else emptyList()
        layout(width, height) {
            val x = (width - animatedWidth) / 2
            satellites.forEachIndexed { index, button ->
                val targetY = (index + 1) * (activeHeight + gap)
                button.placeRelative(x, (restingY + (targetY - restingY) * expansion).roundToInt())
            }
            // Keep the primary pill above its merging siblings throughout Start and Reset.
            main.placeRelative(x, (restingY * (1f - expansion)).roundToInt())
        }
    }
}

@Composable
private fun StopwatchFace(stopwatch: Stopwatch, now: State<Long>, onToggle: () -> Unit) {
    val running = stopwatch.running
    val base = stopwatch.accumulated.toMillis()
    val resetHand = remember { Animatable((base % 60_000L) / 60_000f) }
    val motion = com.wakr.app.ui.theme.LocalWakrMotion.current
    // While running only the hand's draw scope and the small readout observe frame time.
    // A pause captures the last position for the one-shot return on reset.
    LaunchedEffect(running, base) {
        if (!running) {
            if (base > 0L) resetHand.snapTo((base % 60_000L) / 60_000f)
            else {
                val target = if (resetHand.value > .5f) 1f else 0f
                resetHand.animateTo(target, tween(motion.duration(330)))
                resetHand.snapTo(0f)
            }
        }
    }
    val millis = remember(stopwatch, now) {
        { if (running) base + (now.value - stopwatch.startedAtElapsed).coerceAtLeast(0L) else base }
    }
    StopwatchDial(Modifier.size(STOPWATCH_FACE_SIZE), {
        if (running) (millis() % 60_000L) / 60_000f else resetHand.value
    }, onToggle) {
        StopwatchReadout(millis)
    }
}

@Composable
private fun StopwatchReadout(millis: () -> Long) {
    val face = remember { ClockFace.family(opticalSize = 34f, width = 100f, weight = 500, roundness = ClockFace.ROUNDED) }
    val seconds by remember(millis) { derivedStateOf { millis().coerceAtLeast(0L) / 1_000L } }
    val stamp = remember(seconds) { stopwatchStamp(seconds * 1_000L).substringBefore('.') }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stamp, color = MaterialTheme.colorScheme.onSurface, fontFamily = face,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            fontSize = if (stamp.length > 5) 44.sp else 54.sp, maxLines = 1)
        StopwatchFraction(millis, face)
    }
}

private val hundredths = List(100) { "." + it.toString().padStart(2, '0') }

@Composable
private fun StopwatchFraction(millis: () -> Long, face: androidx.compose.ui.text.font.FontFamily) {
    val index by remember(millis) { derivedStateOf { (millis().coerceAtLeast(0L) / 10L % 100).toInt() } }
    val digits = remember { androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum") }
    Text(hundredths[index], Modifier.graphicsLayer { }, fontFamily = face,
        color = MaterialTheme.colorScheme.primary, style = digits, fontSize = 30.sp)
}

/** The dial frame and hand are shared by stopwatch and countdowns; only their direction differs. */
@Composable
internal fun StopwatchDial(
    modifier: Modifier,
    turns: () -> Float,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    countdown: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clockLighting(colors.primary, colors.surface.luminance() < .5f)
            .then(if (onClick == null) Modifier else Modifier.luminousElasticClickable(
                shape = CircleShape,
                maxStretchPercent = 0.04f,
                maxTranslateDp = 2.0.dp,
                luminousRadiusScale = 0.58f,
                onClick = onClick,
            ))
            .clip(CircleShape)
            .liquid(com.wakr.app.data.GlassPart.FACE, CircleShape, colors.surfaceContainerHigh,
                classic = colors.surfaceContainerLow.copy(alpha = .96f))
            .border(if (selected) 2.dp else 1.dp,
                if (selected) colors.primary else colors.outline.copy(alpha = .12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize().graphicsLayer { }) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val scale = size.minDimension / 410f
            val radius = size.minDimension / 2f - 22f * scale
            for (i in 0 until 60) {
                val angle = i / 60f * (2f * Math.PI.toFloat()) - Math.PI.toFloat() / 2f
                val major = i % 5 == 0
                val outer = radius - (if (major) 5 else 2) * scale
                val inner = radius - (if (major) 15 else 8) * scale
                val p1 = Offset(center.x + kotlin.math.cos(angle) * inner, center.y + kotlin.math.sin(angle) * inner)
                val p2 = Offset(center.x + kotlin.math.cos(angle) * outer, center.y + kotlin.math.sin(angle) * outer)
                drawLine(
                    color = if (major) colors.primary.copy(alpha = .65f) else colors.onSurface.copy(alpha = .16f),
                    start = p1,
                    end = p2,
                    strokeWidth = (if (major) 2f else 1.2f) * scale,
                    cap = StrokeCap.Round,
                )
            }
        }
        Spacer(Modifier.matchParentSize().graphicsLayer { }.drawWithCache {
            val center = Offset(size.width / 2f, size.height / 2f)
            val scale = size.minDimension / 410f
            val radius = size.minDimension / 2f - 22f * scale
            val handLength = (radius - 28f * scale).coerceAtLeast(1f)
            val brush = Brush.radialGradient(
                0f to Color.Transparent, .46f to Color.Transparent,
                .60f to colors.primary, 1f to colors.primary, center = center, radius = handLength)
            val ring = androidx.compose.ui.graphics.drawscope.Stroke(10f * scale, cap = StrokeCap.Round)
            onDrawBehind {
                val turn = turns()
                if (countdown) {
                    drawArc(colors.primary, -90f, (1f + turn).coerceIn(0f, 1f) * 360f, false,
                        topLeft = center - Offset(radius, radius),
                        size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2), style = ring)
                } else {
                    val angle = turn * (2f * Math.PI.toFloat()) - Math.PI.toFloat() / 2f
                    val tip = center + Offset(kotlin.math.cos(angle), kotlin.math.sin(angle)) * handLength
                    drawLine(brush, center, tip, 2.5f * scale, StrokeCap.Round)
                    drawCircle(colors.primary, 5f * scale, tip)
                }
            }
        })
        content()
    }
}


private val STOPWATCH_FACE_SIZE = 410.dp

/**
 * The controls: **one row, one height, two states, and a morph between them.**
 *
 * Untouched, the screen offers only Start. Lap and Reset have nothing to act on yet, and a live
 * control that does nothing is worse than an absent one. It is sized to its own label, because a
 * lone button that spans the screen claims an importance the row does not have once it splits.
 *
 * Pressing it runs two phases, in order, and the order is the effect:
 *
 *  1. **Expand.** The pill grows from its content width to the full row on the expressive spatial
 *     spring. Its shape is already fully round, so growing the width *is* the morph; a small pill
 *     becomes a wide one with no corner interpolation to get wrong.
 *  2. **Split.** Only once it has arrived does the three-button row cross-fade in, with its 6 dp
 *     gaps opening from nothing. So the wide pill is seen to divide rather than to be replaced.
 *
 * The delay on phase 2 is what sequences them; running both on one curve reads as a dissolve.
 *
 * Both states are exactly [ROW_HEIGHT], and that is the whole point. An earlier version graded the
 * button heights down as laps accumulated to buy list space, which worked and looked wrong: the
 * controls twitched under the thumb on every lap press, and the band left for laps changed four
 * times. Fixing the height instead means nothing below the readout ever moves, and it makes the lap
 * band a constant, the same on a fresh screen as on a full one.
 */
@Composable
private fun StopwatchControls(
    idle: Boolean,
    running: Boolean,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
) {
    val expanded = !idle
    // The *effects* spring, not the spatial one, and not by accident. Material's fast spatial
    // spring is under-damped (0.6/800), which means it takes about 240 ms and rings past its
    // target. Both properties are wrong here: the split is timed to land the moment the pill
    // arrives, so the pill has to actually arrive rather than wobble around full width.
    // `fastEffectsSpec` is critically damped and settles in well under half the time.
    val expand by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "expand",
    )
    // The label goes almost at once. A word sliding along inside a container that is still growing
    // reads as a glitch, so it is gone before the eye can follow it. The container it leaves
    // behind is what the three buttons then divide.
    val label by animateFloatAsState(
        targetValue = if (expanded) 0f else 1f,
        animationSpec = tween(durationMillis = LABEL_FADE_MS),
        label = "label",
    )
    // Deliberately not a spring: this one has to *wait*, and a delay is a tween's parameter. It
    // only waits on the way out, since collapsing back to Start should not stall on an empty row.
    val split by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(
            durationMillis = SPLIT_MS,
            delayMillis = if (expanded) EXPAND_LEAD_MS else 0,
        ),
        label = "split",
    )
    // The spring overshoots past 1 on the way in, which is wanted for the width but would push the
    // interpolation out of range.
    val e = expand.coerceIn(0f, 1f)

    val startStop: @Composable (Boolean) -> Unit = { compact ->
        WidePill(
            text = if (running) "Stop" else "Start",
            icon = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            onClick = onToggle,
            container = if (running) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.58f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)
            },
            content = if (running) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
            height = ROW_HEIGHT,
            compact = compact,
            glow = false,
        )
    }

    SubcomposeLayout(
        Modifier.fillMaxWidth().height(ROW_HEIGHT).padding(horizontal = 20.dp),
    ) { constraints ->
        val full = constraints.maxWidth
        val h = ROW_HEIGHT.roundToPx()

        // The resting width is **one readout row**: the `: ss` line directly above it, colon cell
        // and both digits. Measured off the real composable rather than added up from the cell
        // constant and a guess at the digit advance, so the two stay locked together if the cap
        // height or the width axis ever changes.
        val inset = ROW_INK_INSET.roundToPx()
        val rowWidth = subcompose("rowProbe") {
            DigitRow(
                part = "00",
                capHeight = READOUT_CAP,
                color = MaterialTheme.colorScheme.primary,
                separator = true,
            )
        }.first().measure(Constraints()).width

        // …but never narrower than the label needs. The two figures are within a few dp of each
        // other today; if a translation ever made "Start" the longer of the two, clipping the word
        // would be the worse failure.
        val natural = subcompose("probe") {
            WidePill(
                text = "Start",
                icon = Icons.Rounded.PlayArrow,
                onClick = {},
                height = ROW_HEIGHT,
                compact = true,
                fillWidth = false,
                contentPaddingH = IDLE_PADDING_H,
                glow = false,
            )
        }.first().measure(Constraints(minHeight = h, maxHeight = h)).width

        val collapsedW = maxOf(rowWidth - inset, natural).coerceAtMost(full)
        val collapsedX = ((full - collapsedW) / 2).coerceAtLeast(0)

        val w = lerp(collapsedW, full, e)
        val x = lerp(collapsedX, 0, e)

        val single = if (split < 1f) {
            subcompose("single") {
                Box(Modifier.graphicsLayer { alpha = 1f - split }) {
                    // Always the *idle* button, never "Stop". `running` has already flipped by the
                    // time this frame draws, and relabelling the pill at the instant of the tap
                    // makes the thing that grows a different button from the one that was pressed.
                    // The new labels belong to the split, which is what the split is for.
                    WidePill(
                        text = "Start",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onToggle,
                        container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f),
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                        height = ROW_HEIGHT,
                        compact = true,
                        contentPaddingH = IDLE_PADDING_H,
                        contentAlpha = label,
                        glow = false,
                    )
                }
            }.first().measure(Constraints.fixed(w, h))
        } else {
            null
        }

        val trio = if (split > 0f) {
            subcompose("trio") {
                Box(Modifier.graphicsLayer { alpha = split }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(GAP * split)) {
                        Box(Modifier.weight(1f)) {
                            WidePill(text = "Lap", onClick = onLap, height = ROW_HEIGHT, compact = true, glow = false)
                        }
                        Box(Modifier.weight(1f)) {
                            WidePill(
                                text = "Reset",
                                onClick = onReset,
                                outlined = true,
                                content = MaterialTheme.colorScheme.onSurface,
                                height = ROW_HEIGHT,
                                compact = true,
                                glow = false,
                            )
                        }
                        Box(Modifier.weight(1f)) { startStop(true) }
                    }
                }
            }.first().measure(Constraints.fixed(full, h))
        } else {
            null
        }

        layout(full, h) {
            single?.place(x, 0)
            trio?.place(0, 0)
        }
    }
}

/** How long the pill has to finish growing before the row is allowed to divide. */
private const val EXPAND_LEAD_MS = 95
private const val SPLIT_MS = 150
private const val LABEL_FADE_MS = 70

/** Roomier than the three-abreast pills: this one is not fighting two neighbours for width. */
private val IDLE_PADDING_H = 28.dp

/** `StackedDigits` sets its rows 35 dp apart; the button sits on the same rhythm. */
private val STACK_GAP = 35.dp

/** Shared so the Start button can be measured against a row drawn at the same size. */
private val READOUT_CAP = 66.dp

private val GAP = 6.dp
private val ROW_HEIGHT = 56.dp

@Composable
private fun LapHeadings(laps: List<Lap>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Lap", Modifier.weight(.85f), style = MaterialTheme.typography.labelLarge)
        Text("Split", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text("Total", Modifier.weight(.75f), style = MaterialTheme.typography.labelLarge)
        WakrIconButton(onClick = {
            val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, com.wakr.app.core.lapReport(laps))
            }
            context.startActivity(android.content.Intent.createChooser(share, "Share laps"))
        }) { androidx.compose.material3.Icon(Icons.Outlined.Share, "Share laps") }
    }
}

@Composable
private fun LapRow(lap: Lap, isFastest: Boolean, isSlowest: Boolean, compact: Boolean = false) {
    val badge = when {
        isFastest -> MaterialTheme.colorScheme.tertiaryContainer
        isSlowest -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val onBadge = when {
        isFastest -> MaterialTheme.colorScheme.onTertiaryContainer
        isSlowest -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val tag = when {
        isFastest && isSlowest -> "Tied"
        isFastest -> "Fastest"
        isSlowest -> "Slowest"
        else -> null
    }
    val size = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(20.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(.85f)) {
            Text(lap.index.toString(), style = MaterialTheme.typography.labelLargeEmphasized)
            if (tag != null) Text(tag, color = onBadge, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.background(badge, CircleShape).padding(horizontal = 5.dp, vertical = 2.dp))
        }
        Text(stopwatchStamp(lap.split.toMillis()), Modifier.weight(1f), style = size.copy(fontFeatureSettings = "tnum"))
        Text(stopwatchStamp(lap.total.toMillis()), Modifier.weight(1f), style = size.copy(fontFeatureSettings = "tnum"))
    }
}
