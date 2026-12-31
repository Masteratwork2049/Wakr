package com.wakr.app.ui.screens

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerLayoutTest {
    @Test fun roomyScreensKeepOriginalTargets() {
        assertEquals(76.dp, timerKeyHeight(700.dp, 120.dp, 78.dp, 70.dp))
    }
    @Test fun compactViewportReservesSpaceForPresets() {
        val height = timerKeyHeight(540.dp, 120.dp, 78.dp, 70.dp)
        assertEquals(68.dp, height)
        assertEquals(540.dp, height * 4 + 120.dp + 78.dp + 70.dp)
    }
    @Test fun shortScreensScrollRatherThanMakingTinyTargets() {
        assertEquals(60.dp, timerKeyHeight(180.dp, 120.dp, 120.dp, 70.dp))
    }
    @Test fun largerFontsCannotIncreaseKeypadHeight() {
        val ordinary = timerKeyHeight(540.dp, 120.dp, 78.dp, 70.dp)
        val enlarged = timerKeyHeight(540.dp, 120.dp, 156.dp, 70.dp)
        assertTrue(enlarged <= ordinary)
        assertTrue(enlarged >= 60.dp)
    }

    @Test fun fourTimersShareTheViewportWithNoOverlap() {
        for ((width, height) in listOf(320.dp to 216.dp, 360.dp to 432.dp, 720.dp to 122.dp)) {
            val cells = timerDialPositions(4, width, height)
            assertEquals(4, cells.size)
            for (cell in cells) {
                assertTrue(cell.x >= 0.dp && cell.y >= 0.dp && cell.diameter > 0.dp)
                assertTrue(cell.x + cell.diameter <= width && cell.y + cell.diameter <= height)
            }
            assertTrue(cells[0].x + cells[0].diameter < cells[1].x)
            assertTrue(cells[1].y + cells[1].diameter < cells[3].y)
            assertEquals(cells[0].x, cells[2].x)
            assertEquals(cells[1].x, cells[3].x)
        }
    }

    @Test fun singleAndOddDialsStayCentred() {
        for (count in listOf(1, 3)) {
            val last = timerDialPositions(count, 360.dp, 500.dp).last()
            assertEquals(180.dp, last.x + last.diameter / 2)
        }
        val pair = timerDialPositions(2, 360.dp, 500.dp)
        assertEquals(pair[0].y, pair[1].y)
        assertTrue(pair[0].x < pair[1].x)
    }
}
