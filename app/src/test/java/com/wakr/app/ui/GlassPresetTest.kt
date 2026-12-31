package com.wakr.app.ui

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wakr.app.data.*
import org.junit.Assert.*
import org.junit.Test

class GlassPresetTest {
    @Test fun existingGlassAndFutureUnknownKeysKeepTheLightLook() {
        val prefs = mutablePreferencesOf(booleanPreferencesKey("liquidGlass") to true)
        val previous = prefs.toSettings().theme.glass
        assertTrue(previous.enabled)
        assertEquals(GlassPreset.LIGHT, previous.preset)
        assertFalse(previous.full(GlassPart.CONTROLS))
        prefs[stringPreferencesKey("glassPreset")] = "other"
        assertEquals(previous, prefs.toSettings().theme.glass)
    }

    @Test fun presetAndAdjustmentsSurviveRestartAndClassicRoundTrip() {
        val prefs = mutablePreferencesOf()
        val full = GlassSettings(tint = 70, frost = 12).withPart(GlassPart.DOCK, false)
            .choose(GlassPreset.LIQUID)
        prefs.writeSettings(ClockSettings(theme = ThemeSettings(glass = full)))
        val restored = prefs.toSettings().theme.glass
        assertEquals(full, restored)
        assertTrue(restored.full(GlassPart.CONTROLS))
        assertFalse(restored.full(GlassPart.DOCK))
        val classic = restored.choose(null)
        assertTrue(GlassPart.entries.none(classic::applies))
        assertEquals(full, classic.choose(GlassPreset.LIGHT).choose(GlassPreset.LIQUID))
    }

    @Test fun eachPartCanBeDisabledWithoutAffectingOtherLenses() {
        val full = GlassSettings().choose(GlassPreset.LIQUID)
        for (part in GlassPart.entries) {
            val changed = full.withPart(part, false)
            assertFalse(changed.full(part))
            assertTrue(GlassPart.entries.filterNot { it == part }.all(changed::full))
        }
    }

    @Test fun draggingSwitchUsesPhysicalDirectionAndClampsAtBothEnds() {
        assertEquals(0f, switchProgress(0f, -50f, 20f), 0f)
        assertEquals(.75f, switchProgress(0f, 15f, 20f), 0f)
        assertEquals(.25f, switchProgress(1f, -15f, 20f), 0f)
        assertEquals(1f, switchProgress(1f, 50f, 20f), 0f)
        assertEquals(.3f, switchProgress(.3f, 0f, 20f), 0f)
    }

    @Test fun dockSlideResolvesPhysicalPositionInBothDirections() {
        for (i in 0..4) {
            val centre = (i + .5f) / 5f
            assertEquals(i, dockTarget(centre, 5, false))
            assertEquals(4 - i, dockTarget(centre, 5, true))
        }
        assertEquals(0, dockTarget(-.02f, 5, false))
        assertEquals(4, dockTarget(1f, 5, false))
    }
}
