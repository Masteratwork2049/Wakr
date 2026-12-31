package com.wakr.app.core

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** A group is saved with its members in the same DataStore transaction. Empty groups disappear. */
data class AlarmGroup(val name: String, val paused: Boolean = false, val schedule: GroupSchedule? = null)

/** Inclusive local dates. Zero means pause. The underlying repeat rule is never rewritten. */
data class GroupSchedule(val start: LocalDate, val end: LocalDate, val minutes: Int) {
    init {
        require(end.toEpochDay() - start.toEpochDay() in 0L..364L && minutes in -720..720)
    }
    operator fun contains(date: LocalDate) = date >= start && date <= end
}

internal fun Alarm.groupRule(): GroupSchedule? = if (isOneShot) null else group?.schedule

private fun Alarm.onDay(day: LocalDate, zone: ZoneId): ZonedDateTime? {
    if (day.dayOfWeek !in days || skippedOccurrenceDate == day) return null
    val rule = groupRule()?.takeIf { day in it }
    if (rule?.minutes == 0) return null
    // An explicit Change once is the final time for this date and must not be shifted twice.
    val minutes = onceMinute?.takeIf { onceDay == day.toEpochDay() }
        ?: (time.hour * 60 + time.minute + (rule?.minutes ?: 0))
    return day.atStartOfDay().plusMinutes(minutes.toLong()).atZone(zone)
}

/** Check yesterday too for a late shift across midnight. Jump over pauses of any length. */
internal fun Alarm.nextRepeat(local: ZonedDateTime, resume: LocalDate?): ZonedDateTime? {
    val rule = groupRule()
    val today = local.toLocalDate()
    var day = if ((rule?.minutes ?: 0) > 0 || (onceMinute ?: 0) >= 1440) today.minusDays(1) else today
    if (resume != null && day < resume) day = resume
    repeat(18) {
        if (rule != null && rule.minutes == 0 && day in rule) day = rule.end.plusDays(1)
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
    if (!isOneShot && (groupRule() != null || onceMinute?.let { it !in 0..1439 } == true)) {
        for (other in listOf(day.minusDays(1), day.plusDays(1))) {
            if (onDay(other, local.zone)?.toInstant() == instant.toInstant()) return other
        }
    }
    return day
}

/** The key set is exactly what the protection flow must authorize. */
internal data class GroupEdit(val before: List<Alarm>, val changes: Map<Long, AlarmGroup?>) {
    fun applyTo(current: List<Alarm>, allowed: (Alarm) -> Boolean): List<Alarm>? {
        if (changes.isEmpty() || current.filterNot { it.isWakeCheckRetry } != before) return null
        val affected = before.filter { it.id in changes }
        if (affected.size != changes.size || affected.any {
                it.ringingAt != null || it.snoozedUntilMillis != null || it.backupFor != null || !allowed(it)
            }) return null
        return current.map { if (it.id in changes) it.copy(group = changes[it.id]) else it }
    }
}

internal data class AlarmConflict(val first: ScheduledAlarm, val second: ScheduledAlarm) {
    val minutes get() = Duration.between(first.at, second.at).toMinutes()
}

/** Inspect actual instants across the whole range, including alarms just outside its edges.
 * Show the earliest warning for each pair. Never move the other alarm. */
internal fun groupConflicts(alarms: List<Alarm>, target: AlarmGroup, now: ZonedDateTime): List<AlarmConflict> {
    val rule = target.schedule ?: return emptyList()
    if (rule.minutes == 0 || target.paused) return emptyList()
    val from = maxOf(now, rule.start.minusDays(2).atStartOfDay(now.zone))
    val boundary = rule.end.plusDays(3).atStartOfDay(now.zone)
    val events = mutableListOf<ScheduledAlarm>()
    for (alarm in alarms) {
        if (alarm.isWakeCheckRetry || alarm.ringingAt != null) continue
        var cursor = if (alarm.isOneShot) now else from
        while (cursor.isBefore(boundary)) {
            val at = alarm.nextFire(cursor) ?: break
            if (!at.isAfter(cursor) || !at.isBefore(boundary)) break
            if (!at.isBefore(from)) events.add(ScheduledAlarm(alarm, at))
            if (alarm.isOneShot) break
            cursor = at
        }
    }
    events.sortBy { it.at.toInstant() }
    fun ScheduledAlarm.affected(): Boolean = alarm.group == target && !alarm.isOneShot &&
        alarm.occurrenceDay(at) in rule
    val warnings = linkedMapOf<Pair<Long, Long>, AlarmConflict>()
    for ((i, a) in events.withIndex()) {
        for (j in i + 1 until events.size) {
            val b = events[j]
            if (b.at.isAfter(a.at.plusMinutes(10))) break
            val x = a.alarm.id
            val y = b.alarm.id
            if (x != y && (a.affected() || b.affected())) {
                warnings.putIfAbsent(minOf(x,y) to maxOf(x,y), AlarmConflict(a,b))
            }
        }
    }
    return warnings.values.toList()
}
