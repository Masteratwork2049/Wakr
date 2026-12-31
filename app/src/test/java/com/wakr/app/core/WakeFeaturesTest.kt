package com.wakr.app.core

import com.wakr.app.data.encodeAlarms
import com.wakr.app.data.parseAlarms
import com.wakr.app.data.toWakeOptions
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WakeFeaturesTest {
    private val now = ZonedDateTime.parse("2026-12-31T06:00:00+05:30[Asia/Kolkata]")
    private val daily = Alarm(41, LocalTime.of(7, 0), days = DayOfWeek.entries.toSet())
    private val due = now.plusHours(1).toInstant().toEpochMilli()
    private fun reload(a: Alarm) = parseAlarms(encodeAlarms(listOf(a))).single()

    @Test fun oneChangeSurvivesReloadAndLeavesTomorrowUntouched() {
        val later = reload(daily.changeOnce(due, LocalTime.of(8, 30), now)!!)
        assertEquals(now.plusMinutes(150), later.nextFire(now.plusMinutes(65)))
        assertEquals(now.plusDays(1).plusHours(1), later.nextFire(now.plusMinutes(151)))
        assertEquals(daily.time, later.time)
        assertEquals(later.onceDay, later.copy(label = "work").preservingDismissal(later).onceDay)
        assertNull(later.asDuplicate().onceDay)
        assertNull(later.copy(time = LocalTime.NOON).preservingDismissal(later).onceMinute)
        val earlier = daily.changeOnce(due, LocalTime.of(6, 30), now)!!
        assertEquals(now.plusDays(1).plusHours(1), earlier.nextFire(now.plusMinutes(31)))
    }

    @Test fun invalidAndStaleChangesAreRejected() {
        val t = LocalTime.of(8, 0)
        assertNull(daily.changeOnce(due + 1, t, now))
        assertNull(daily.changeOnce(due, LocalTime.of(5, 59), now))
        assertNull(daily.copy(days = emptySet()).changeOnce(due, t, now))
        assertNull(daily.copy(enabled = false).changeOnce(due, t, now))
        assertNull(daily.copy(ringingAt = due).changeOnce(due, t, now))
        assertNull(daily.copy(snoozedUntilMillis = due).changeOnce(due, t, now))
    }

    @Test fun scheduledZoneOwnsTheDateAndRejectsSpringGap() {
        val india = ZonedDateTime.parse("2026-03-08T10:35:00+05:30[Asia/Kolkata]")
        val ny = daily.copy(wake = WakeOptions(timeZoneId = "America/New_York"))
        val at = ny.nextFire(india)!!.toInstant().toEpochMilli()
        assertNull(ny.changeOnce(at, LocalTime.of(2, 30), india))
        assertEquals(LocalTime.of(13, 0), ny.changeOnce(at, LocalTime.of(3, 30), india)!!.nextFire(india)!!.toLocalTime())
    }

    @Test fun overviewChoosesActualNextAlarmAndHandlesEmptyAndSnooze() {
        val exclude = listOf(daily.copy(enabled = false), daily.copy(pausedGlobally = true),
            daily.copy(isWakeCheckRetry = true), daily.copy(ringingAt = due))
        assertNull(nextOverview(exclude, now))
        val plain = Alarm(9, LocalTime.of(6, 55))
        val snoozed = daily.copy(snoozedUntilMillis = due - 600_000)
        assertEquals(plain, nextOverview(exclude + plain + daily, now)?.alarm)
        assertEquals(snoozed, nextOverview(exclude + plain + snoozed, now)?.alarm)
        assertEquals(now.plusDays(1).plusHours(1),
            nextOverview(listOf(daily.copy(skippedOccurrenceDate = now.toLocalDate())), now)?.at)
    }

    @Test fun routineProtectsExistingSoundAndScheduleAndKeepsAnExit() {
        val original = WakeOptions(timeZoneId = "Asia/Kolkata", volumePercent = 67,
            scheduledDateEpochDay = now.toLocalDate().toEpochDay(), musicUris = listOf("content://audio/1"))
        WakeRoutine.entries.forEachIndexed { i, preset ->
            val p = preset.profile()
            val w = p.applyTo(original)
            assertEquals(3 - i, w.maxSnoozes!!)
            assertEquals(i, p.missions.size)
            assertEquals(listOf(0, 1, 1, 2)[i], w.stillAwakeChecksCount)
            assertEquals(listOf(0, 0, 30, 60)[i], w.lockBeforeRingMin)
            assertEquals(i >= 2, daily.copy(wake = w).isPreRingProtected(now.plusMinutes(31)))
            assertTrue(w.emergencyStopEnabled)
            assertEquals(original.timeZoneId, w.timeZoneId)
            assertEquals(original.scheduledDateEpochDay, w.scheduledDateEpochDay)
            assertEquals(original.musicUris, w.musicUris)
            assertEquals(67, w.volumePercent)
        }
    }

    @Test fun legacyDefaultsAndRotationSurviveReload() {
        assertEquals(MissionMode.CHAIN, JSONObject().toWakeOptions().missionMode)
        val tasks = listOf(MissionType.COLOUR, MissionType.WALK, MissionType.LIGHT).mapIndexed { i, t -> AlarmMission(i + 1L, t) }
        val original = daily.copy(missions = tasks)
        assertEquals(tasks, original.ringMissions)
        val first = original.copy(wake = WakeOptions(missionMode = MissionMode.ROTATION, harderAfterSnooze = true),
            occurrenceCount = 1, firstRingAt = due)
        assertEquals(tasks[0], reload(first).ringMissions.single())
        val snoozed = reload(first.copy(snoozeCount = 4, snoozedUntilMillis = due + 60_000))
        assertEquals(tasks[0].copy(difficulty = MissionDifficulty.HARD), snoozed.ringMissions.single())
        assertEquals(tasks[1], first.copy(firstRingAt = null).ringMissions.single())
        assertEquals(tasks[1], first.copy(occurrenceCount = 2).ringMissions.single())
        val shuffled = first.copy(wake = WakeOptions(missionMode = MissionMode.RANDOM))
        assertEquals(1, shuffled.ringMissions.size)
        assertEquals(shuffled.ringMissions, reload(shuffled.copy(snoozeCount = 2)).ringMissions)
    }
}
