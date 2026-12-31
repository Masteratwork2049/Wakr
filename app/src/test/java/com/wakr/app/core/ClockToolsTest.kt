package com.wakr.app.core

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.wakr.app.data.*
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ClockToolsTest {
    @Test fun freshInstallUsesFirstLightAndClassic() {
        val saved = mutablePreferencesOf().toSettings()
        assertEquals(WakrStyle.FIRST_LIGHT, saved.theme.style)
        assertFalse(saved.theme.glass.enabled)
        assertTrue(GlassPart.entries.none(saved.theme.glass::applies))
        assertEquals(DEFAULT_TIMER_PRESETS, saved.timers.presets)
    }

    @Test fun independentPartsAndGlobalSwitchSurviveRestart() {
        val prefs = mutablePreferencesOf()
        val glass = GlassSettings(true, 67, 23).withPart(GlassPart.ACTIVE, false)
            .withPart(GlassPart.CONTROLS, false)
        val s = ClockSettings(theme = ThemeSettings(glass = glass, style = WakrStyle.MONOCHROME))
        prefs.writeSettings(s)
        assertEquals(s.theme, prefs.toSettings().theme)
        prefs.writeSettings(s.copy(theme = s.theme.copy(glass = glass.copy(enabled = false))))
        val off = prefs.toSettings().theme.glass
        assertTrue(GlassPart.entries.none(off::applies))
        val restored = off.copy(enabled = true)
        assertEquals(glass, restored)
        assertTrue(restored.applies(GlassPart.INACTIVE))
        assertFalse(restored.applies(GlassPart.ACTIVE))
        assertTrue(restored.withPart(GlassPart.CONTROLS, true).applies(GlassPart.CONTROLS))
    }

    @Test fun invalidGlassValuesAreBounded() {
        val glass = mutablePreferencesOf(intPreferencesKey("glassTint") to -5,
            intPreferencesKey("glassFrost") to 160).toSettings().theme.glass
        assertEquals(0, glass.tint)
        assertEquals(100, glass.frost)
    }

    @Test fun namedPresetsAreIndependentOfTheirDuration() {
        val timers = TimerSettings().editPreset(0, 125, "  Chai, चाय  ").editPreset(5, 125, "Stretch")
        val prefs = mutablePreferencesOf()
        prefs.writeSettings(ClockSettings(timers = timers))
        val restored = prefs.toSettings().timers
        assertEquals("Chai, चाय", restored.names.first())
        assertEquals("Stretch", restored.names.last())
        assertEquals(125, restored.presets.first())
        assertEquals(timers, restored)
        assertEquals(timers, timers.editPreset(6, 300, "Extra"))
        assertEquals(timers, timers.editPreset(0, 0, "Empty"))
    }

    @Test fun compareUsesTheSameInstantAcrossMidnightAndDaylightSaving() {
        val start = Instant.parse("2025-03-09T06:45:00Z").toEpochMilli()
        val next = Instant.ofEpochMilli(previewInstant(start, 1))
        assertEquals(3, next.atZone(ZoneId.of("America/New_York")).hour)
        assertEquals(12, next.atZone(ZoneId.of("Asia/Kolkata")).hour)
        assertEquals(8, next.atZone(ZoneId.of("America/Los_Angeles")).dayOfMonth)
        assertEquals(start, previewInstant(start, 0))
        assertEquals(start + 86_400_000L, previewInstant(start, 200))
        assertEquals(start - 86_400_000L, previewInstant(start, -200))
    }

    @Test fun shareListsLapSplitsAndTotalsInTimeOrder() {
        val first = Duration.ofMillis(12345)
        val second = Duration.ofMillis(1000)
        assertEquals("101:01.02", stopwatchStamp(6_061_020))
        assertEquals("00:00.00", stopwatchStamp(-1))
        val report = lapReport(listOf(Lap(2, second, first.plus(second)), Lap(1, first, first)))
        assertEquals(listOf("1\t00:12.34\t00:12.34", "2\t00:01.00\t00:13.34"), report.lines().drop(2))
    }

    @Test fun translucentWorldDialPreservesBackgroundAndColourChoice() {
        val config = WidgetConfig(faceFill = FaceFill.SMOKED, analogPrimaryColor = 12L)
            .withWidgetStyle(ColourSource.MONOCHROME).withWorldDial()
        assertEquals(FaceFill.SMOKED, config.faceFill)
        assertEquals(ColourSource.MONOCHROME, config.colour)
        assertEquals(FitMode.UNIFORM, config.fit)
        assertEquals(IndexSet.ALL_TWELVE, config.indexSet)
        assertNull(config.analogPrimaryColor)
    }
}
