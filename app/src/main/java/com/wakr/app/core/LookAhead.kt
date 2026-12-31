package com.wakr.app.core

/** Offset a single instant, then convert it in each city's own time zone (including DST). */
internal fun previewInstant(anchor: Long, quarterHours: Int): Long =
    anchor + quarterHours.coerceIn(-96, 96) * 900_000L
