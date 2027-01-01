package com.wakr.app.ui.screens

import androidx.compose.animation.core.CubicBezierEasing
import com.wakr.app.core.previewInstant
import java.time.ZoneId

/** One immutable motion snapshot: target zone and both hand corrections change atomically. */
internal data class ClockHandMotion(
    val zone: ZoneId,
    val startedAt: Long = 0L,
    val durationMillis: Long = 0L,
    val hourCorrection: Float = 0f,
    val minuteCorrection: Float = 0f,
    val previewSteps: Int = 0,
) {
    fun anglesAt(millis: Long): Pair<Float, Float> {
        val target = clockAngles(previewInstant(millis, previewSteps), zone)
        if (durationMillis <= 0L || millis - startedAt >= durationMillis) return target
        val progress = ((millis - startedAt).toFloat() / durationMillis).coerceIn(0f, 1f)
        val remaining = 1f - settling.transform(progress)
        return target.first + hourCorrection * remaining to target.second + minuteCorrection * remaining
    }

    fun retarget(
        next: ZoneId, millis: Long, duration: Long = 680L, steps: Int = 0,
    ): ClockHandMotion {
        // A new slider tick can arrive mid-flight. Start exactly at the rendered
        // angles, while keeping the target tied to live time (including DST).
        val displayed = anglesAt(millis)
        val target = clockAngles(previewInstant(millis, steps), next)
        val minute = shortestClockDelta(displayed.second, target.second)
        // Small consecutive steps should sweep with the finger even across 12.
        // Large jumps and resets use the bounded arc instead of spinning for hours.
        val correction = when (if (zone == next) steps - previewSteps else 0) {
            1, 2, 3 -> if (minute > 0f) minute - 360f else minute
            -1, -2, -3 -> if (minute < 0f) minute + 360f else minute
            else -> minute
        }
        return ClockHandMotion(next, millis, duration,
            shortestClockDelta(displayed.first, target.first), correction, steps)
    }

    private companion object {
        val settling = CubicBezierEasing(.2f, .85f, .25f, 1.04f)
    }
}
