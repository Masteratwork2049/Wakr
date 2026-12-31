package com.wakr.app.ui.screens

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spend spare height on the keypad; preserve comfortable targets and scroll on short screens. */
internal fun timerKeyHeight(viewport: Dp, readout: Dp, presets: Dp, spacing: Dp): Dp =
    ((viewport - readout - presets - spacing) / 4).coerceIn(60.dp, 76.dp)

internal data class TimerDialPosition(val x: Dp, val y: Dp, val diameter: Dp)

/** One dial, a pair, a centred third, or a two-by-two grid. */
internal fun timerDialPositions(count: Int, width: Dp, height: Dp): List<TimerDialPosition> {
    require(count in 1..com.wakr.app.core.MAX_TIMERS)
    val rows = if (count <= 2) 1 else 2
    val columns = minOf(count, 2)
    val gap = minOf(12.dp, width / 8, height / 8)
    val diameter = minOf(410.dp, (width - gap * (columns - 1)) / columns,
        (height - gap * (rows - 1)) / rows).coerceAtLeast(0.dp)
    val centre = (width - diameter) / 2
    val top = (height - diameter * rows - gap * (rows - 1)) / 2
    return List(count) { index ->
        val x = when {
            columns == 1 || count == 3 && index == 2 -> centre
            index % 2 == 0 -> centre - (diameter + gap) / 2
            else -> centre + (diameter + gap) / 2
        }
        TimerDialPosition(x, top + if (index < 2) 0.dp else diameter + gap, diameter)
    }
}
