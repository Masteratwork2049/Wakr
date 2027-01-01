package com.wakr.app.ui.screens

import org.junit.Assert.*
import org.junit.Test

class AlarmVolumeWarningTest {
    @Test fun warningAndHealthUseTheSameThreshold() {
        val low = AlarmVolume(79, 100, false)
        assertTrue(low.isLow)
        assertEquals("79% · Low", low.healthLabel)
        for (step in 80..100) {
            val normal = low.copy(level = step)
            assertFalse(normal.isLow)
            assertEquals("$step%", normal.healthLabel)
        }
    }

    @Test fun targetIsFirstAudibleStepAtOrAboveEightyPercent() {
        for (max in 1..200) {
            val v = AlarmVolume(0, max, false)
            assertTrue(v.target in 1..max)
            assertTrue(5 * v.target >= 4 * max)
            assertTrue(5 * (v.target - 1) < 4 * max)
            assertTrue(v.copy(level = v.target - 1).isLow)
            assertFalse(v.copy(level = v.target).isLow)
        }
        assertEquals(86, AlarmVolume(1, 7, false).targetPercent)
        assertEquals(80, AlarmVolume(1, 15, false).targetPercent)
    }

    @Test fun zeroAndMutedAreBothSilent() {
        for (v in listOf(AlarmVolume(0, 10, false), AlarmVolume(9, 10, true))) {
            assertTrue(v.isLow)
            assertEquals(0, v.percent)
            assertEquals("Muted", v.healthLabel)
        }
    }

    @Test fun unavailableStreamAndStaleWarningNeverWrite() {
        for (v in listOf(AlarmVolume(0, 0, true), AlarmVolume(8, 10, false), AlarmVolume(9, 10, false))) {
            assertFalse(v.isLow)
            assertEquals(v, restoreAlarmVolume({ v }, { fail() }, { fail() }))
        }
    }

    @Test fun lowVolumeIsRaisedOnceAndReadBack() {
        var v = AlarmVolume(4, 10, false)
        var writes = 0
        val result = restoreAlarmVolume({ v }, { fail() }) {
            writes++
            v = v.copy(level = it)
        }
        assertEquals(1, writes)
        assertEquals(80, result.percent)
        assertFalse(result.isLow)
    }

    @Test fun unmutingPreservesLouderSavedLevel() {
        var v = AlarmVolume(0, 10, true)
        val result = restoreAlarmVolume({ v }, { v = AlarmVolume(9, 10, false) }, { fail() })
        assertEquals(90, result.percent)
        assertFalse(result.isLow)
    }

    @Test fun unmutingQuietStreamAlsoRaisesIt() {
        var v = AlarmVolume(0, 7, true)
        val result = restoreAlarmVolume({ v }, { v = AlarmVolume(3, 7, false) }) {
            assertFalse(v.muted)
            v = v.copy(level = it)
        }
        assertEquals(6, result.level)
        assertFalse(result.isLow)
    }

    @Test fun blockedOrIgnoredWriteStillShowsWarning() {
        val low = AlarmVolume(2, 10, false)
        assertTrue(restoreAlarmVolume({ low }, { fail() }, { throw SecurityException() }).isLow)
        assertTrue(restoreAlarmVolume({ low }, { fail() }, { }).isLow)
        assertTrue(restoreAlarmVolume({ low.copy(muted = true) }, { throw SecurityException() }, { fail() }).isLow)
    }
}
