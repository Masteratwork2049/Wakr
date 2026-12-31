package com.wakr.app.core

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.wakr.app.data.*
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PhaseTwoATest {
    private val local = ZonedDateTime.parse("2027-01-04T07:15:00+05:30[Asia/Kolkata]")
    private val at = local.toInstant().toEpochMilli()
    private val zone = local.zone
    private val ticket = BackupTicket(at, at + 600_000L)
    private val one = Alarm(7L, LocalTime.of(7, 15), wake = WakeOptions(
        backupMinutes = 10, emergencyStopEnabled = true, maxSnoozes = 2))
    private val daily = one.copy(days = DayOfWeek.entries.toSet())
    private val ringing = one.beginRing(at, zone)
    private fun Alarm.accept() = acceptBackup(ticket, ticket.due, zone)
    private fun reload(alarm: Alarm) = parseAlarms(encodeAlarms(listOf(alarm))).single()

    @Test fun gridStaysDefaultAndLegacyListAndAllThreeLayoutsRoundTrip() {
        val prefs = mutablePreferencesOf()
        assertEquals(AlarmLayout.GRID, prefs.toSettings().alarms.layout)
        prefs[booleanPreferencesKey("alarmListLayout")] = true
        assertEquals(AlarmLayout.LIST, prefs.toSettings().alarms.layout)
        AlarmLayout.entries.forEach { layout ->
            prefs.writeSettings(ClockSettings(alarms = AlarmSettings(layout = layout)))
            assertEquals(layout, prefs.toSettings().alarms.layout)
        }
    }

    @Test fun oldAlarmsKeepBackupsOffAndOnlyCriticalOptsIn() {
        assertEquals(0, JSONObject().toWakeOptions().backupMinutes)
        assertEquals(0, JSONObject().put("backupMinutes", -1).toWakeOptions().backupMinutes)
        for (routine in WakeRoutine.entries) {
            val w = routine.profile().applyTo(one.wake)
            assertEquals(if (routine == WakeRoutine.CRITICAL) 10 else 0, w.backupMinutes)
        }
    }

    @Test fun backupIsArmedEvenBeforeTheFirstRingAndCanRecoverMissedDelivery() {
        assertEquals(ticket, one.planBackup(at, null, at - 10_000, zone))
        assertEquals(ticket, one.planBackup(at + 86_400_000, at, at + 50_000, zone))
        val recovered = one.accept()!!
        assertEquals(ticket.due, recovered.ringingAt)
        assertEquals(at, recovered.firstRingAt)
        assertEquals(1L, recovered.occurrenceCount)
        assertNull(recovered.accept())
        val repeating = reload(daily.accept()!!)
        assertEquals(ticket.due, repeating.ringingAt)
        assertEquals(at, repeating.firstRingAt)
        assertNull(repeating.accept())
        val finished = repeating.finishUserOccurrence(one.id, ticket.due, null)!!
        assertEquals(at + 86_400_000, finished.nextFire(local.plusMinutes(11))!!.toInstant().toEpochMilli())
    }

    @Test fun snoozesNeverPostponeBackupOrAdvanceRotation() {
        val snoozed = reload(ringing.finishUserOccurrence(one.id, at, ticket.due + 60_000)!!)
        assertEquals(ticket.due, snoozed.snoozedUntilMillis)
        assertEquals(ticket, snoozed.pendingBackup)
        val result = snoozed.accept()!!
        assertEquals(ticket.due, result.ringingAt)
        assertEquals(1L, result.occurrenceCount)
        assertEquals(1, result.snoozeCount)
        assertNull(result.snoozedUntilMillis)
        assertNull(result.pendingBackup)
        assertNull(result.accept())
    }

    @Test fun timeoutLeavesBackupPendingAndShortSnoozeKeepsOriginalDeadline() {
        val missed = ringing.missOccurrence(at, at + 60_000)
        assertEquals(ticket.due, missed.snoozedUntilMillis)
        assertEquals(ticket.due, missed.accept()!!.ringingAt)
        val early = at + 180_000
        val resumed = ringing.finishUserOccurrence(one.id, at, early)!!.beginRing(early, zone)
        assertEquals(ticket, resumed.pendingBackup)
        assertEquals(at, resumed.firstRingAt)
        assertEquals(early, resumed.accept()!!.ringingAt)
    }

    @Test fun dismissalEmergencyStopAndSkippingInvalidateOldDelivery() {
        assertNull(ringing.finishUserOccurrence(one.id, at, null)!!.accept())
        assertNull(ringing.finishEmergencyOccurrence(one.id, at)!!.accept())
        assertNull(daily.beginRing(at, zone).finishUserOccurrence(one.id, at, null)!!.accept())
        assertNull(daily.copy(skippedOccurrenceMillis = at).accept())
        assertNull(daily.copy(pausedGlobally = true).accept())
        assertNull(one.copy(enabled = false).accept())
        assertNull(one.copy(isWakeCheckRetry = true).accept())
        assertNull(one.copy(time = LocalTime.NOON).accept())
        assertNull(ringing.copy(wake = one.wake.copy(backupMinutes = 15)).accept())
        assertNull(ringing.acceptBackup(ticket, at, zone))
        assertNull(ringing.asDuplicate().backupFor)
    }

    @Test fun activeMissionIsNotRestartedOrDuplicated() {
        val tasks = WakeRoutine.STRICT.profile().missions
        val live = ringing.copy(missions = tasks, missionIndex = 1)
        val after = reload(live).accept()!!
        assertEquals(at, after.ringingAt)
        assertEquals(1, after.missionIndex)
        assertEquals(live.ringMissions, after.ringMissions)
        assertNull(after.accept())
        assertNull(live.finishAfterMission(one.id, at, 1)!!.accept())
    }

    @Test fun changedAndRecurringTimesHaveIndependentTickets() {
        val changed = daily.changeOnce(at, LocalTime.of(8, 15), local.minusMinutes(30))!!
        assertNull(changed.accept())
        val later = at + 3_600_000
        assertEquals(later + 600_000, changed.planBackup(later, null, at, zone)!!.due)
        val tomorrow = at + 86_400_000
        val handled = daily.beginRing(at, zone).finishUserOccurrence(one.id, at, null)!!
        assertEquals(tomorrow, handled.planBackup(tomorrow, at, at + 45_000, zone)!!.original)
        assertNull(handled.accept())
    }

    @Test fun crossMidnightBackupDoesNotSkipTheNextCalendarAlarm() {
        val late = daily.copy(time = LocalTime.of(23, 55))
        val start = local.withHour(23).withMinute(55).toInstant().toEpochMilli()
        val live = late.beginRing(start, zone)
        val linked = live.pendingBackup!!
        assertEquals(start + 600_000, linked.due)
        val handled = live.acceptBackup(linked, linked.due, zone)!!.finishUserOccurrence(one.id, linked.due, null)!!
        assertEquals(start + 86_400_000, handled.nextFire(local.plusDays(1))!!.toInstant().toEpochMilli())
    }
}
