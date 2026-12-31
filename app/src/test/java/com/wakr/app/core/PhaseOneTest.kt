package com.wakr.app.core

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wakr.app.data.*
import com.wakr.app.ui.theme.Palette
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class PhaseOneTest {
    private val local = ZonedDateTime.parse("2026-12-31T06:00:00+05:30[Asia/Kolkata]")
    private val weekOrder = DayOfWeek.entries.toList()
    private val alarm = Alarm(7, LocalTime.of(7, 15), label = "College")
    private fun Alarm.info() = present(local, weekOrder, Locale.US)

    @Test fun firstInstallGetsFirstLightAndAmoled() {
        val t = mutablePreferencesOf().toSettings().theme
        assertEquals(ThemeSettings(), t)
        assertEquals(WakrStyle.FIRST_LIGHT, t.style)
        assertEquals(DarkMode.DARK, t.darkMode)
        assertFalse(t.dynamicColor)
        assertTrue(t.amoledBlack)
    }

    @Test fun upgradeRetainsWallpaperAndPaletteChoices() {
        val old = mutablePreferencesOf(booleanPreferencesKey("dynamicColor") to false,
            stringPreferencesKey("palette") to "FOREST")
        assertEquals(WakrStyle.PALETTE, old.toSettings().theme.style)
        assertEquals(Palette.FOREST, old.toSettings().theme.palette)
        assertEquals(DarkMode.SYSTEM, old.toSettings().theme.darkMode)
        assertFalse(old.toSettings().theme.amoledBlack)
        old[booleanPreferencesKey("dynamicColor")] = true
        assertTrue(old.toSettings().theme.dynamicColor)
    }

    @Test fun monochromeAndMotionSurviveReload() {
        val prefs = mutablePreferencesOf()
        for (mode in WakrMotion.entries) {
            val theme = ThemeSettings(style = WakrStyle.MONOCHROME, motion = mode, darkMode = DarkMode.LIGHT)
            prefs.writeSettings(ClockSettings(theme = theme))
            assertEquals(theme, prefs.toSettings().theme)
        }
        assertEquals(0, WakrMotion.REDUCED.duration(250))
        assertEquals(180, WakrMotion.BALANCED.duration(240))
    }

    @Test fun friendlySchedulesAndCustomWeekOrder() {
        assertEquals("Weekdays", alarm.copy(days = weekOrder.take(5).toSet()).info().repeat)
        assertEquals("Every day", alarm.copy(days = weekOrder.toSet()).info().repeat)
        assertEquals("Weekends", alarm.copy(days = weekOrder.takeLast(2).toSet()).info().repeat)
        assertEquals("Sun, Mon", alarm.copy(days = setOf(weekOrder.first(), weekOrder.last()))
            .present(local, weekOrder.reversed(), Locale.US).repeat)
    }

    @Test fun dateLabelsUseActualNextOccurrence() {
        assertEquals("Today", alarm.info().repeat)
        assertEquals("Tomorrow", alarm.copy(time = LocalTime.of(5, 30)).info().repeat)
        assertEquals("Once", alarm.copy(enabled = false).info().repeat)
        assertEquals("Paused", alarm.copy(pausedGlobally = true).info().status)
        assertEquals("Snoozed", alarm.copy(snoozedUntilMillis = local.plusMinutes(8).toInstant().toEpochMilli()).info().status)
    }

    @Test fun changedOnceStatusExpiresWithOccurrence() {
        val recurring = alarm.copy(days = weekOrder.toSet())
        val due = recurring.nextFire(local)!!.toInstant().toEpochMilli()
        val changed = recurring.changeOnce(due, LocalTime.of(8, 45), local)!!
        assertEquals("Changed once", changed.info().status)
        assertNull(changed.present(local.plusDays(1), weekOrder, Locale.US).status)
    }

    @Test fun displayedMissionCountReflectsExecutionMode() {
        val tasks = WakeRoutine.STRICT.profile().missions
        assertEquals(2, alarm.copy(missions = tasks).info().missions)
        for (mode in listOf(MissionMode.RANDOM, MissionMode.ROTATION)) {
            assertEquals(1, alarm.copy(missions = tasks, wake = WakeOptions(missionMode = mode)).info().missions)
            assertEquals(0, alarm.copy(wake = WakeOptions(missionMode = mode)).info().missions)
        }
    }
}
