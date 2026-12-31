package com.wakr.app.core

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * One alarm.
 *
 * [days] empty means a one-shot: it fires at the next occurrence of [time] and disarms itself.
 * That is the same rule Android's own clock uses and it is why [nextFire] needs no separate flag.
 */
data class Alarm(
    val id: Long,
    val time: LocalTime,
    val label: String = "",
    val days: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
    val vibrate: Boolean = true,
    /** A `content://` ringtone URI, or null for the system default alarm sound. */
    val soundUri: String? = null,
    /**
     * Wall-clock millis a snooze is due, or null.
     *
     * Snooze lives on the alarm rather than in a side table because it has to survive a reboot and
     * because it *replaces* the next occurrence: an alarm snoozed at 06:45 must not also ring at
     * its usual 07:15 twenty seconds later. [nextFire] therefore returns the snooze when one is
     * pending, which keeps every caller (scheduler, list, boot receiver) automatically correct.
     */
    val snoozedUntilMillis: Long? = null,
    /** A dismissed/already-fired occurrence, without changing the repeat rule. */
    val skippedOccurrenceMillis: Long? = null,
    /** Retains the consumed calendar occurrence when the system zone changes. */
    val skippedOccurrenceDate: LocalDate? = null,
    val wake: WakeOptions = WakeOptions(),
    val missions: List<AlarmMission> = emptyList(),
    /** Vanilla alarms predate this field and have no known creation time. */
    val createdAt: Long? = null,
    val pausedByGroup: Boolean = false,
    val ringingAt: Long? = null,
    val missedRetries: Int = 0,
    val snoozeCount: Int = 0,
    val missionIndex: Int = 0,
    val rebootCount: Int = 0,
    val firstRingAt: Long? = null,
    val privateMissionCount: Int = 0,
    val isWakeCheckRetry: Boolean = false,
    val missionMuteCount: Int? = null,
    val hasPrivateUnlockMissions: Boolean = false,
    val ringSoundUri: String? = null,
    /** An override is keyed to one date in the schedule's zone. It never edits the repeat rule. */
    val onceDay: Long? = null,
    val onceMinute: Int? = null,
    /** Count distinct firings, excluding snoozes, retries and restarts. */
    val occurrenceCount: Long = 0,
    /** Original occurrence owning a pending backup, even across snoozes or direct boot. */
    val backupFor: Long? = null,
) {
    val isOneShot: Boolean get() = days.isEmpty()

    /** The next instant this alarm would sound, or null when it is off. */
    fun nextFire(now: ZonedDateTime): ZonedDateTime? {
        if (!enabled || pausedByGroup) return null
        val zone = scheduleZone(now.zone)
        val local = now.withZoneSameInstant(zone)
        val today = local.toLocalDate()
        val resume = wake.pausedUntilEpochDay?.let(LocalDate::ofEpochDay)
        snoozedUntilMillis?.let {
            val pending = java.time.Instant.ofEpochMilli(it).atZone(zone)
            if (pending.isAfter(now) && (resume == null || pending.toLocalDate() >= resume))
                return pending.withZoneSameInstant(now.zone)
        }
        if (isOneShot && wake.relativeTriggerMillis != null) {
            val at = java.time.Instant.ofEpochMilli(wake.relativeTriggerMillis).atZone(now.zone)
            return at.takeIf { it.isAfter(now) && skippedOccurrenceMillis != wake.relativeTriggerMillis }
        }
        val start = maxOf(today, resume ?: today)
        val fixed = wake.scheduledDateEpochDay?.takeIf { isOneShot }?.let(LocalDate::ofEpochDay)
        fun scheduledTime(date: LocalDate): ZonedDateTime {
            val minute = onceMinute?.takeIf { date.toEpochDay() == onceDay && it in 0..1439 }
            val wall = minute?.let { LocalTime.of(it / 60, it % 60) } ?: time
            return date.atTime(wall.withSecond(0).withNano(0)).atZone(zone)
        }
        val dates = when {
            fixed != null -> sequenceOf(fixed)
            isOneShot -> {
                val first = scheduledTime(start)
                sequenceOf(if (first.isAfter(now)) start else start.plusDays(1))
            }
            else -> (0L..14L).asSequence().map(start::plusDays).filter { it.dayOfWeek in days }
        }
        return dates.filter { it >= start && it != skippedOccurrenceDate }
            .map { scheduledTime(it) }
            .firstOrNull { it.isAfter(now) && it.toInstant().toEpochMilli() != skippedOccurrenceMillis }
            ?.withZoneSameInstant(now.zone)
    }

    fun scheduleZone(device: ZoneId): ZoneId =
        wake.timeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: device

    val temporary: Boolean get() = isOneShot && wake.deleteAfterDismiss

    /** The words the app prints: "Every day" / "Weekdays" / "Mon, Wed, Fri" / "Tomorrow". */
    fun repeatLabel(now: LocalDate = LocalDate.now()): String = when {
        isOneShot -> "Once"
        days.size == 7 -> "Every day"
        days == WEEKDAYS -> "Weekdays"
        days == WEEKENDS -> "Weekends"
        else -> DayOfWeek.entries.filter { it in days }.joinToString(", ") {
            it.name.lowercase().replaceFirstChar(Char::uppercase).take(3)
        }
    }

    companion object {
        val WEEKDAYS: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
        )
        val WEEKENDS: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    }
}

/** "in 17 h 54 min", deliberately coarse because a countdown to tomorrow does not need seconds. */
fun humanUntil(from: ZonedDateTime, to: ZonedDateTime): String {
    val d = Duration.between(from, to)
    val days = d.toDays()
    val hours = d.toHours() % 24
    val mins = d.toMinutes() % 60
    return when {
        days > 0 -> "${days} d ${hours} h"
        hours > 0 -> "${hours} h ${mins} min"
        mins > 0 -> "${mins} min"
        else -> "less than a minute"
    }
}

/** A city on the world clock. [zone] is a real IANA id, so DST is the platform's problem. */
data class WorldCity(
    val zone: ZoneId,
    val city: String,
    val region: String,
    val id: String = zone.id,
    val latitude: Double? = null,
    val longitude: Double? = null,
) {
    fun timeAt(nowUtcMillis: Long): ZonedDateTime =
        java.time.Instant.ofEpochMilli(nowUtcMillis).atZone(zone)

    /** Whole hours from [home], signed. Half-hour zones round toward zero; the label prints exact. */
    fun offsetHours(home: ZoneId, nowUtcMillis: Long): Double {
        val inst = java.time.Instant.ofEpochMilli(nowUtcMillis)
        val a = zone.rules.getOffset(inst).totalSeconds
        val b = home.rules.getOffset(inst).totalSeconds
        return (a - b) / 3600.0
    }

    fun offsetLabel(home: ZoneId, nowUtcMillis: Long): String {
        val h = offsetHours(home, nowUtcMillis)
        val sign = if (h >= 0) "+" else "−"
        val abs = kotlin.math.abs(h)
        val whole = abs.toInt()
        val half = abs - whole
        val frac = when {
            half > 0.7 -> "¾"
            half > 0.4 -> "½"
            half > 0.2 -> "¼"
            else -> ""
        }
        return "$sign$whole$frac h"
    }

    /** Whether it is currently night there. Used to invert the row, as the concept does. */
    fun isNight(nowUtcMillis: Long): Boolean =
        timeAt(nowUtcMillis).hour.let { it < 6 || it >= 20 }

    /** 0..1 through the local day, which is what the concept's split discs encode. */
    fun dayFraction(nowUtcMillis: Long): Float {
        val t = timeAt(nowUtcMillis).toLocalTime()
        return (t.toSecondOfDay() / 86400f)
    }
}

enum class TimerState { IDLE, RUNNING, PAUSED, FINISHED }

internal const val MAX_TIMERS = 4

/**
 * A countdown.
 *
 * Stored as a *deadline* rather than a remaining count, so it stays correct while the process is
 * dead and needs no tick to make progress. [remaining] is derived. Paused timers keep their
 * remaining time and have no deadline.
 */
data class ClockTimer(
    val id: Long,
    val label: String,
    val total: Duration,
    val state: TimerState = TimerState.IDLE,
    val deadlineElapsedMillis: Long = 0L,
    val pausedRemaining: Duration = total,
    val sweepAnchor: Double = 0.0,
    val sweepRemainingMillis: Long = total.toMillis(),
    val wallDeadlineMillis: Long = 0L,
    val bootCount: Int = -1,
    val chimePending: Boolean = false,
    val usesDefaultLabel: Boolean = false,
) {
    fun remaining(nowElapsedMillis: Long): Duration = when (state) {
        TimerState.RUNNING ->
            Duration.ofMillis((deadlineElapsedMillis - nowElapsedMillis).coerceAtLeast(0L))
        TimerState.IDLE -> total
        TimerState.FINISHED -> Duration.ZERO
        TimerState.PAUSED -> pausedRemaining
    }

    internal fun counterclockwiseProgress(nowElapsedMillis: Long): Double {
        val remainingMillis = remaining(nowElapsedMillis).toMillis()
        val fraction = (remainingMillis.toDouble() / sweepRemainingMillis.coerceAtLeast(1L)).coerceIn(0.0, 1.0)
        return sweepAnchor + (1.0 - sweepAnchor) * (1.0 - fraction)
    }

    private fun overdueMillis(nowElapsedMillis: Long): Long =
        if (state == TimerState.RUNNING || state == TimerState.FINISHED) {
            (nowElapsedMillis - deadlineElapsedMillis).coerceAtLeast(0L)
        } else 0L

    internal fun dialSeconds(nowElapsedMillis: Long): Long {
        val overdue = overdueMillis(nowElapsedMillis)
        return if (overdue > 0) -(overdue / 1_000L)
        else (remaining(nowElapsedMillis).toMillis() + 999L) / 1_000L
    }

    internal fun dialTurns(nowElapsedMillis: Long): Float {
        val overdue = overdueMillis(nowElapsedMillis)
        return if (overdue > 0) timerOverdueTurns(overdue) else -counterclockwiseProgress(nowElapsedMillis).toFloat()
    }

    fun fractionLeft(nowElapsedMillis: Long): Float {
        val t = total.toMillis().coerceAtLeast(1L)
        return (remaining(nowElapsedMillis).toMillis().toFloat() / t).coerceIn(0f, 1f)
    }
}

internal fun timerOverdueTurns(overdueMillis: Long): Float =
    -(overdueMillis.coerceAtLeast(0L) % 60_000L) / 60_000f

internal fun List<ClockTimer>.numberByPosition(): List<ClockTimer> =
    mapIndexed { index, timer ->
        if (timer.usesDefaultLabel) timer.copy(label = "Timer ${index + 1}") else timer
    }

/** One completed lap: its own split, and the total elapsed at the moment it was taken. */
data class Lap(val index: Int, val split: Duration, val total: Duration)

/**
 * The stopwatch.
 *
 * Also deadline-style: [startedAtElapsed] plus [accumulated] survives a process death, where a
 * ticking counter would not. `elapsedRealtime` and not wall time, so changing the clock or
 * crossing a DST boundary mid-run cannot move it.
 */
data class Stopwatch(
    val running: Boolean = false,
    val startedAtElapsed: Long = 0L,
    val accumulated: Duration = Duration.ZERO,
    val laps: List<Lap> = emptyList(),
) {
    fun elapsed(nowElapsedMillis: Long): Duration =
        if (running) {
            val diff = (nowElapsedMillis - startedAtElapsed).coerceAtLeast(0L)
            accumulated.plusMillis(diff)
        } else {
            accumulated
        }

    val fastest: Int? get() = laps.minByOrNull { it.split }?.index?.takeIf { laps.size > 1 }
    val slowest: Int? get() = laps.maxByOrNull { it.split }?.index?.takeIf { laps.size > 1 }
}

/** `PT1H2M3S` → `1:02:03`, and under an hour → `12:34`. What every screen prints. */
fun Duration.clockFormat(withHours: Boolean = false): String {
    val total = seconds.coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0 || withHours) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** The stopwatch prints hundredths; anything slower would look frozen. */
fun Duration.stopwatchParts(): Triple<String, String, String> {
    val ms = toMillis().coerceAtLeast(0)
    val h = ms / 3_600_000
    val m = (ms % 3_600_000) / 60_000
    val s = (ms % 60_000) / 1000
    val cs = (ms % 1000) / 10
    return if (h > 0) {
        Triple("%02d".format(h), "%02d".format(m), "%02d".format(s))
    } else {
        Triple("%02d".format(m), "%02d".format(s), "%02d".format(cs))
    }
}

/** Splits a wall time into the concept's three parts: hour, minute, and the meridiem. */
fun LocalDateTime.parts(use24h: Boolean): Triple<String, String, String?> {
    val h = if (use24h) hour else ((hour % 12).takeIf { it != 0 } ?: 12)
    val ap = if (use24h) null else if (hour < 12) "AM" else "PM"
    return Triple("%02d".format(h), "%02d".format(minute), ap)
}

internal fun appendTimerDigits(current: String, digits: String): String =
    if (digits.isEmpty() || digits.any { it !in '0'..'9' } || current.length + digits.length > 6) current
    else if (current.isEmpty()) digits.trimStart('0') else current + digits
