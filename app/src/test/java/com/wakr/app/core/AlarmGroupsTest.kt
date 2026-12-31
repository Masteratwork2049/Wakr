package com.wakr.app.core

import com.wakr.app.data.encodeAlarms
import com.wakr.app.data.parseAlarms
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale

class AlarmGroupsTest {
    private val now = ZonedDateTime.parse("2027-01-04T06:00:00+05:30[Asia/Kolkata]")
    private val monday = now.toLocalDate()
    private val rule = GroupSchedule(monday, monday.plusDays(4), 60)
    private val college = AlarmGroup("College", schedule = rule)
    private val base = Alarm(1, LocalTime.of(7, 15), "Class", DayOfWeek.entries.take(5).toSet())
    private val shifted = base.copy(group = college)
    private val gym = base.copy(id = 2L, time = LocalTime.of(8, 10), label = "Gym", group = AlarmGroup("Gym"))
    private val first = now.withHour(8).withMinute(15)
    private val stamp = first.toInstant().toEpochMilli()
    private fun Alarm.reload() = parseAlarms(encodeAlarms(listOf(this))).single()

    @Test fun groupsRoundTripAndRegularTimeReturnsWithoutAnAppLaunch() {
        assertNull(base.reload().group)
        val restored = shifted.reload()
        assertEquals(shifted, restored)
        assertEquals(first, restored.nextFire(now))
        assertEquals(first.plusDays(4), restored.nextFire(now.plusDays(4)))
        assertEquals(first.plusDays(7).minusHours(1), restored.nextFire(first.plusDays(4)))
        assertEquals(base.time, restored.time)
        assertEquals(first.toLocalTime(), restored.present(now, DayOfWeek.entries.toList(), Locale.US).displayTime)
        assertEquals(first, morningSchedule(listOf(restored), now).next!!.at)
    }

    @Test fun longPauseIsInclusiveAndHonoursOtherPauses() {
        val end = monday.plusWeeks(20)
        val paused = shifted.copy(group = college.copy(schedule = GroupSchedule(monday, end, 0)))
        assertEquals(first.plusWeeks(20).plusDays(1).minusHours(1), paused.nextFire(now))
        assertNull(paused.copy(pausedByGroup = true).nextFire(now))
        assertNull(paused.copy(enabled = false).nextFire(now))
        assertEquals(first.plusWeeks(21).minusHours(1), paused.copy(wake =
            WakeOptions(pausedUntilEpochDay = monday.plusWeeks(21).toEpochDay())).nextFire(now))
    }

    @Test fun manualPausePreservesIndividualSwitchesAndWakeChecks() {
        val off = shifted.copy(id = 3L, enabled = false)
        val before = listOf(shifted, off, gym)
        val retry = base.copy(id = 4L, isWakeCheckRetry = true)
        val group = college.copy(paused = true)
        val result = GroupEdit(before, mapOf(1L to group, 3L to group)).applyTo(before + retry) { true }!!
        assertNull(result[0].nextFire(now))
        assertTrue(result[0].enabled)
        assertEquals(gym, result[2])
        assertEquals(retry, result[3])
        val resumed = GroupEdit(result.take(3), mapOf(1L to college, 3L to college)).applyTo(result) { true }!!
        assertEquals(before + retry, resumed)
    }

    @Test fun groupEditsAreAtomicAndRejectStaleOrBusyMembers() {
        val before = listOf(base, gym)
        val edit = GroupEdit(before, mapOf(1L to college, 2L to college))
        assertNull(edit.applyTo(before) { it.id != 2L })
        assertNull(edit.applyTo(listOf(base, gym.copy(enabled = false))) { true })
        for (busy in listOf(base.copy(ringingAt = stamp), base.copy(snoozedUntilMillis = stamp),
            base.copy(backupFor = stamp))) {
            val alarms = listOf(busy, gym)
            assertNull(edit.copy(before = alarms).applyTo(alarms) { true })
        }
        val after = edit.applyTo(before) { true }!!
        assertEquals(listOf(college, college), after.map { it.group })
        assertEquals(before.map { it.time }, after.map { it.time })
        assertEquals(before, GroupEdit(after, mapOf(1L to null, 2L to gym.group)).applyTo(after) { true })
    }

    @Test fun conflictReviewListsFirstClosePairOnceAndIgnoresDisabledAlarms() {
        val warnings = groupConflicts(listOf(shifted, gym, gym.copy(id = 3L, enabled = false)), college, now)
        assertEquals(1, warnings.size)
        assertEquals(5L, warnings.single().minutes)
        assertEquals(first, warnings.single().second.at)
        assertEquals(first.minusMinutes(5), gym.nextFire(now))
        assertTrue(groupConflicts(listOf(shifted, gym.copy(time = LocalTime.of(8, 4))), college, now).isEmpty())
        assertEquals(0L, groupConflicts(listOf(shifted, gym.copy(time = first.toLocalTime())), college, now).single().minutes)
    }

    @Test fun conflictChecksWholeDateRangeAcrossZones() {
        val later = gym.copy(days = setOf(DayOfWeek.FRIDAY), time = LocalTime.of(2, 45),
            wake = WakeOptions(timeZoneId = "UTC"))
        val warning = groupConflicts(listOf(shifted, later), college, now).single()
        assertEquals(first.plusDays(4), warning.first.at)
        assertEquals(0L, warning.minutes)
    }

    @Test fun changeOnceAndSkipKeepTheOtherShifts() {
        val changed = shifted.changeOnce(stamp, LocalTime.of(9, 10), now)!!.reload()
        assertEquals(first.withHour(9).withMinute(10), changed.nextFire(now))
        assertEquals(first.plusDays(1), changed.nextFire(now.plusHours(4)))
        assertEquals(first.plusDays(1), shifted.copy(skippedOccurrenceDate = monday).nextFire(now))
        assertEquals(first.minusHours(1), shifted.copy(days = emptySet()).nextFire(now))
    }

    @Test fun shiftedAlarmUsesCorrectProtectionAndBackupDeadline() {
        val protected = shifted.copy(wake = WakeRoutine.CRITICAL.profile().wake)
        assertFalse(protected.isPreRingProtected(now.plusMinutes(30)))
        assertTrue(protected.isPreRingProtected(first.minusMinutes(30)))
        assertEquals(stamp + 600_000L, protected.planBackup(stamp, null, stamp - 1000, now.zone)?.due)
        assertFalse(protected.scheduledAt(stamp - 3600_000L, now.zone))
        assertTrue(protected.scheduledAt(stamp, now.zone))
        assertNull(protected.copy(group = college.copy(paused = true)).planBackup(null, stamp, stamp, now.zone))
    }

    @Test fun lateShiftAcrossMidnightKeepsTuesdayIntact() {
        val late = shifted.copy(time = LocalTime.of(23, 45), group = college.copy(schedule = rule.copy(end = monday)))
        val midnight = now.plusDays(1).withHour(0)
        val at = midnight.plusMinutes(45)
        assertEquals(at, late.nextFire(midnight))
        val once = late.changeOnce(at.toInstant().toEpochMilli(), LocalTime.of(1, 5), midnight)!!.reload()
        assertEquals(midnight.plusMinutes(65), once.nextFire(midnight))
        val fired = late.beginRing(at.toInstant().toEpochMilli(), now.zone)
        assertEquals(monday, fired.skippedOccurrenceDate)
        assertEquals(midnight.withHour(23).withMinute(45), fired.nextFire(at))
    }

    @Test fun earlyShiftToPreviousEveningDoesNotRingTwice() {
        val early = shifted.copy(time = LocalTime.of(0, 30), group = college.copy(schedule = rule.copy(minutes = -60)))
        val at = now.minusDays(1).withHour(23).withMinute(30)
        assertEquals(at, early.nextFire(at.minusMinutes(1)))
        assertEquals(monday, early.occurrenceDay(at))
        assertEquals(at.plusDays(1), early.nextFire(at))
    }
}
