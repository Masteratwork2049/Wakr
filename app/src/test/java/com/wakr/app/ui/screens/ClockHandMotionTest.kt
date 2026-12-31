package com.wakr.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ClockHandMotionTest {
    private val now = Instant.parse("2026-11-17T00:15:30.500Z").toEpochMilli()
    private val sydney = ZoneId.of("Australia/Sydney")
    private val sanFrancisco = ZoneId.of("America/Los_Angeles")

    private fun sameAngles(a: Pair<Float, Float>, b: Pair<Float, Float>) {
        assertEquals(0f, shortestClockDelta(a.first, b.first), .001f)
        assertEquals(0f, shortestClockDelta(a.second, b.second), .001f)
    }

    @Test fun firstFrameRetainsDisplayedHands() {
        val old = ClockHandMotion(sydney)
        val next = old.retarget(sanFrancisco, now)
        sameAngles(old.anglesAt(now), next.anglesAt(now))
        assertTrue(kotlin.math.abs(next.hourCorrection) <= 180f)
        assertTrue(kotlin.math.abs(next.minuteCorrection) <= 180f)
    }

    @Test fun rapidSelectionsRetargetFromInFlightPositions() {
        var motion = ClockHandMotion(sydney)
        var time = now
        val zones = listOf("America/Los_Angeles", "Asia/Kathmandu", "Australia/Adelaide", "America/New_York", "Australia/Sydney")
        for ((i, id) in zones.withIndex()) {
            time += listOf(1L, 16L, 180L, 5L, 300L)[i]
            val displayed = motion.anglesAt(time)
            motion = motion.retarget(ZoneId.of(id), time)
            sameAngles(displayed, motion.anglesAt(time))
        }
        sameAngles(clockAngles(time + 680, sydney), motion.anglesAt(time + 680))
    }

    @Test fun settledHandsKeepFollowingLiveTarget() {
        val motion = ClockHandMotion(sydney).retarget(sanFrancisco, now)
        sameAngles(clockAngles(now + 10_000, sanFrancisco), motion.anglesAt(now + 10_000))
    }

    @Test fun disabledMotionUsesExactTargetImmediately() {
        val motion = ClockHandMotion(sydney).retarget(sanFrancisco, now, duration = 0)
        sameAngles(clockAngles(now, sanFrancisco), motion.anglesAt(now))
    }

    @Test fun quarterHourGlidesAcrossTwelveThenFollowsTheClock() {
        val time = Instant.parse("2026-12-31T23:59:59.950Z").toEpochMilli()
        val utc = ZoneId.of("UTC")
        val origin = ClockHandMotion(utc)
        val forward = origin.retarget(utc, time, 170L, 1)
        sameAngles(origin.anglesAt(time), forward.anglesAt(time))
        val mid = forward.anglesAt(time + 70)
        assertTrue(shortestClockDelta(mid.second, origin.anglesAt(time + 70).second) in 1f..89.99f)
        sameAngles(clockAngles(time + 900_170, utc), forward.anglesAt(time + 170))
        sameAngles(clockAngles(time + 901_000, utc), forward.anglesAt(time + 1000))
    }

    @Test fun interruptedDragAndCloseReturnContinuouslyToNow() {
        val city = ZoneId.of("Asia/Kolkata")
        var motion = ClockHandMotion(city)
        var time = now
        for (step in listOf(1, 2, 5, 6, 4, -20, -96, 96, 0)) {
            time += 16L
            val displayed = motion.anglesAt(time)
            motion = motion.retarget(city, time, 170L, step)
            sameAngles(displayed, motion.anglesAt(time))
            assertTrue(kotlin.math.abs(motion.minuteCorrection) <= 360f)
        }
        sameAngles(clockAngles(time + 170L, city), motion.anglesAt(time + 170L))
    }

    @Test fun reversePreviewRespectsDirectionAndReducedMotion() {
        val from = ClockHandMotion(sydney)
        val reverse = from.retarget(sydney, now, 170L, -2)
        assertEquals(180f, reverse.minuteCorrection, .001f)
        val snap = reverse.retarget(sanFrancisco, now + 50, 0L, 3)
        sameAngles(clockAngles(now + 50 + 2_700_000L, sanFrancisco), snap.anglesAt(now + 50))
    }

    @Test fun previewUsesTheOffsetAtTheDestinationAcrossDst() {
        val before = Instant.parse("2026-03-08T09:55:00Z").toEpochMilli()
        val city = sanFrancisco
        val motion = ClockHandMotion(city).retarget(city, before, 170L, 1)
        sameAngles(clockAngles(before + 900_170L, city), motion.anglesAt(before + 170L))
    }
}
