package com.wakr.app.core

import java.time.LocalTime
import java.time.ZonedDateTime

internal enum class WakeRoutine(val title: String, val snoozes: Int, val checks: Int, val lock: Int, val tasks: List<MissionType>) {
    GENTLE("Gentle", 3, 0, 0, emptyList()),
    FOCUSED("Focused", 2, 1, 0, listOf(MissionType.MATH)),
    STRICT("Strict", 1, 1, 30, listOf(MissionType.MATH, MissionType.MEMORY)),
    CRITICAL("Critical", 0, 2, 60, listOf(MissionType.MATH, MissionType.MEMORY, MissionType.FOCUS_TAP));

    fun profile(): RoutineProfile = RoutineProfile(
        title, WakeOptions(maxSnoozes = snoozes, stillAwakeChecksCount = checks, lockBeforeRingMin = lock,
            emergencyStopEnabled = true, fadeInSeconds = if (lock == 0) 30 else 0,
            backupMinutes = if (this == CRITICAL) 10 else 0,
            repeatMissedCount = if (this == CRITICAL) 1 else 0, reRingIntervalMin = 5,
            unlockMissions = if (lock == 0) emptyList() else listOf(AlarmMission(1, MissionType.MATH))),
        tasks.mapIndexed { index, type -> AlarmMission(index + 1L, type,
            if (this == CRITICAL) MissionDifficulty.MEDIUM else MissionDifficulty.EASY) }
    )
}

/** Save only routine fields. A preset must never import another alarm's date, ringtone or zone. */
internal data class RoutineProfile(val name: String, val wake: WakeOptions, val missions: List<AlarmMission>) {
    fun applyTo(current: WakeOptions) = current.copy(
        maxSnoozes = wake.maxSnoozes, stillAwakeChecksCount = wake.stillAwakeChecksCount,
        stillAwakeDelayMin = wake.stillAwakeDelayMin, lockBeforeRingMin = wake.lockBeforeRingMin,
        unlockMissions = wake.unlockMissions, fadeInSeconds = wake.fadeInSeconds,
        emergencyStopEnabled = true, backupMinutes = wake.backupMinutes, repeatMissedCount = wake.repeatMissedCount,
        reRingIntervalMin = wake.reRingIntervalMin, missionMode = wake.missionMode,
        harderAfterSnooze = wake.harderAfterSnooze,
    )
}

internal fun nextOverview(alarms: List<Alarm>, now: ZonedDateTime): ScheduledAlarm? =
    alarms.asSequence().filter { !it.isWakeCheckRetry && it.ringingAt == null }
        .mapNotNull { alarm -> alarm.nextFire(now)?.let { ScheduledAlarm(alarm, it) } }
        .minWithOrNull(compareBy({ it.at.toInstant() }, { it.alarm.id }))

/** Limit to the original calendar day. Recheck the instant after any protection challenge. */
internal fun Alarm.changeOnce(expected: Long, wall: LocalTime, now: ZonedDateTime): Alarm? {
    if (isOneShot || ringingAt != null || snoozedUntilMillis != null) return null
    val current = nextFire(now) ?: return null
    if (current.toInstant().toEpochMilli() != expected) return null
    val zone = scheduleZone(now.zone)
    val day = current.withZoneSameInstant(zone).toLocalDate()
    val replacement = day.atTime(wall.withSecond(0).withNano(0)).atZone(zone)
    if (!replacement.isAfter(now) || replacement.toLocalTime() != wall || replacement.toLocalDate() != day) return null
    val original = occurrenceDay(current).toEpochDay()
    val changed = copy(onceDay = original,
        onceMinute = (day.toEpochDay() - original).toInt() * 1440 + wall.hour * 60 + wall.minute)
    return changed.takeIf { it.nextFire(now)?.toInstant() == replacement.toInstant() }
}
