package com.wakr.app.core

import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

internal data class AlarmPresentation(val repeat: String, val status: String?, val missions: Int, val locked: Boolean,
    val displayTime: java.time.LocalTime)

internal fun Alarm.present(now: ZonedDateTime, order: List<DayOfWeek>, locale: Locale): AlarmPresentation {
    val local = now.withZoneSameInstant(scheduleZone(now.zone))
    val today = local.toLocalDate()
    val fire = nextFire(local)
    val date = fire?.toLocalDate()
    val groupName = group?.name
    val rule = groupRule()
    val nominal = fire?.let { occurrenceDay(it) }
    val status = when {
        group?.paused == true -> "Paused · $groupName"
        pausedByGroup -> "Paused"
        wake.pausedUntilEpochDay?.let { it > today.toEpochDay() } == true ->
            "Paused until " + java.time.LocalDate.ofEpochDay(wake.pausedUntilEpochDay)
                .format(DateTimeFormatter.ofPattern("d MMM", locale))
        enabled && snoozedUntilMillis != null && snoozedUntilMillis > now.toInstant().toEpochMilli() -> "Snoozed"
        onceDay != null && nominal?.toEpochDay() == onceDay && onceMinute != null -> "Changed once"
        rule != null && rule.minutes == 0 && today in rule ->
            "Paused through " + rule.end.format(DateTimeFormatter.ofPattern("d MMM", locale))
        rule != null && nominal != null && nominal in rule && rule.minutes != 0 ->
            (if (rule.minutes > 0) "+" else "") + "${rule.minutes} min · $groupName"
        temporary -> "Temporary"
        else -> groupName
    }
    val repeat = when {
        isOneShot -> when (date) {
            null -> "Once"
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            else -> date.format(DateTimeFormatter.ofPattern("d MMM", locale))
        }
        days.size == 7 -> "Every day"
        days.size == 5 && days.all { it.value <= 5 } -> "Weekdays"
        days.size == 2 && days.all { it.value > 5 } -> "Weekends"
        else -> order.filter { it in days }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
    val count = if (wake.missionMode == MissionMode.CHAIN) missions.size else minOf(1, missions.size)
    val shifted = fire != null && nominal != null && snoozedUntilMillis == null &&
        ((rule != null && nominal in rule && rule.minutes != 0) || onceDay == nominal.toEpochDay())
    return AlarmPresentation(repeat, status, count, isPreRingProtected(now),
        if (shifted) fire!!.toLocalTime() else time)
}
