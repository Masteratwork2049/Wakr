package com.wakr.app.core

import com.wakr.app.data.encodeAlarms
import com.wakr.app.data.parseAlarms
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RepeatScheduleTest {
    private val alarm = Alarm(42L, LocalTime.of(7, 15), label = "College",
        days = Alarm.WEEKDAYS, wake = WakeOptions(timeZoneId = "Asia/Kolkata"))
    private val monday = ZonedDateTime.parse("2027-01-04T07:15:00+05:30[Asia/Kolkata]")

    private fun legacy(group: JSONObject, original: Alarm = alarm, pauseAll: Boolean = false): Alarm {
        val array = JSONArray(encodeAlarms(listOf(original)))
        val item = array.getJSONObject(0)
        item.remove("pausedGlobally")
        item.put("groupPaused", pauseAll).put("alarmGroup", group.put("name", "Old group"))
        val migrated = parseAlarms(array.toString()).single()
        val saved = encodeAlarms(listOf(migrated))
        assertFalse(saved.contains("alarmGroup"))
        assertFalse(saved.contains("groupPaused"))
        return parseAlarms(saved).single()
    }

    @Test fun retiredShiftLeavesTheIndividualTimeLabelAndWeekdaysIntact() {
        val a = legacy(JSONObject().put("minutes", 60).put("from", 0).put("to", 40000))
        assertEquals(alarm.label, a.label)
        assertEquals(alarm.id, a.id)
        assertEquals(alarm.days, a.days)
        assertEquals(monday, a.nextFire(monday.minusHours(1)))
    }

    @Test fun retiredManualPauseDoesNotArmAnAlarmOrItsBackup() {
        val a = legacy(JSONObject().put("paused", true), alarm.copy(backupFor = 123L))
        assertFalse(a.enabled)
        assertNull(a.backupFor)
        assertNull(a.nextFire(monday.minusHours(1)))
        assertFalse(legacy(JSONObject(), alarm.copy(enabled = false)).enabled)
    }

    @Test fun oldPauseAllCanStillBeResumed() {
        val a = legacy(JSONObject(), pauseAll = true)
        assertTrue(a.enabled && a.pausedGlobally)
        assertNull(a.nextFire(monday.minusHours(1)))
        assertEquals(monday, a.copy(pausedGlobally = false).nextFire(monday.minusHours(1)))
    }

    @Test fun activeDatePauseIsInclusiveAndNeverShortensAnIndividualPause() {
        val today = LocalDate.now(ZoneId.of("Asia/Kolkata")).toEpochDay()
        val rule = JSONObject().put("minutes", 0).put("from", today - 2).put("to", today + 3)
        assertEquals(today + 4, legacy(rule).wake.pausedUntilEpochDay)
        val longer = alarm.copy(wake = alarm.wake.copy(pausedUntilEpochDay = today + 7))
        assertEquals(today + 7, legacy(rule, longer).wake.pausedUntilEpochDay)
        assertNull(legacy(rule, alarm.copy(days = emptySet())).wake.pausedUntilEpochDay)
        assertNull(legacy(rule.put("to", today - 1)).wake.pausedUntilEpochDay)
    }

    @Test fun onceOnlyEditAndSkipDoNotChangeTheNextRegularWeekday() {
        val before = monday.minusHours(1)
        val changed = alarm.changeOnce(monday.toInstant().toEpochMilli(), LocalTime.of(8, 15), before)!!
        assertEquals(monday.plusHours(1), changed.nextFire(before))
        assertEquals(monday.plusDays(1), changed.nextFire(monday.plusHours(1)))
        assertEquals(monday.plusDays(1), changed.copy(skippedOccurrenceDate = monday.toLocalDate()).nextFire(before))
    }

    @Test fun midnightEditStillBelongsToItsOriginalWeekday() {
        val shifted = alarm.copy(days = setOf(DayOfWeek.MONDAY), onceDay = monday.toLocalDate().toEpochDay(),
            onceMinute = 1440 + 15)
        val tuesday = monday.plusDays(1).withHour(0)
        assertEquals(tuesday, shifted.nextFire(tuesday.minusMinutes(5)))
        assertEquals(monday.toLocalDate(), shifted.occurrenceDay(tuesday))
        assertEquals(monday.plusWeeks(1), shifted.nextFire(tuesday))
    }
}
