package com.wakr.app.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

private fun Alarm.onDay(day: LocalDate, zone: ZoneId): ZonedDateTime? {
    if (day.dayOfWeek !in days || skippedOccurrenceDate == day) return null
    // An explicit Change once is the final time for this date and must not be shifted twice.
    val minutes = onceMinute?.takeIf { onceDay == day.toEpochDay() }
        ?: (time.hour * 60 + time.minute)
    return day.atStartOfDay().plusMinutes(minutes.toLong()).atZone(zone)
}

/** Include yesterday for a single occurrence moved across midnight. */
internal fun Alarm.nextRepeat(local: ZonedDateTime, resume: LocalDate?): ZonedDateTime? {
    val today = local.toLocalDate()
    var day = if ((onceMinute ?: 0) >= 1440) today.minusDays(1) else today
    if (resume != null && day < resume) day = resume
    repeat(18) {
        val next = onDay(day, local.zone)
        if (next != null && next.isAfter(local) && next.toInstant().toEpochMilli() != skippedOccurrenceMillis) return next
        day = day.plusDays(1)
    }
    return null
}

/** Skip, change and dismiss refer to the original weekday even if the ring crossed midnight. */
internal fun Alarm.occurrenceDay(instant: ZonedDateTime): LocalDate {
    val local = instant.withZoneSameInstant(scheduleZone(instant.zone))
    val day = local.toLocalDate()
    if (!isOneShot && onceMinute?.let { it !in 0..1439 } == true) {
        for (other in listOf(day.minusDays(1), day.plusDays(1))) {
            if (onDay(other, local.zone)?.toInstant() == instant.toInstant()) return other
        }
    }
    return day
}
