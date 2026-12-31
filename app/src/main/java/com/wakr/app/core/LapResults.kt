package com.wakr.app.core

private val twoDigits = Array(100) { it.toString().padStart(2, '0') }

internal fun stopwatchStamp(millis: Long): String {
    val ms = millis.coerceAtLeast(0L)
    val minutes = ms / 60_000
    val m = if (minutes < 100) twoDigits[minutes.toInt()] else minutes.toString()
    return m + ":" + twoDigits[(ms / 1_000 % 60).toInt()] + "." + twoDigits[(ms / 10 % 100).toInt()]
}

internal fun lapReport(laps: List<Lap>): String = buildString {
    append("Wakr · Stopwatch\nLap\tSplit\tTotal")
    for (lap in laps.asReversed()) {
        append('\n').append(lap.index).append('\t').append(stopwatchStamp(lap.split.toMillis()))
            .append('\t').append(stopwatchStamp(lap.total.toMillis()))
    }
}
