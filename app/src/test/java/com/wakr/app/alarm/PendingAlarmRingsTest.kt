package com.wakr.app.alarm

import com.wakr.app.core.Alarm
import com.wakr.app.core.BackupTicket
import com.wakr.app.core.WakeOptions
import com.wakr.app.core.acceptBackup
import com.wakr.app.core.missOccurrence
import com.wakr.app.core.finishUserOccurrence
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class PendingAlarmRingsTest {
    private val queue = PendingAlarmRings()
    private val a = Alarm(1L, LocalTime.of(7, 0), enabled = false, ringingAt = 60_000L)
    private val b = a.copy(id = 2L, ringingAt = 120_000L)
    private val Alarm.token get() = id to requireNotNull(ringingAt)

    @Test fun missionOwnerKeepsControlAndSameOccurrenceNeverQueues() {
        val owner = a.copy(missionIndex = 1, privateMissionCount = 2)
        val alarms = listOf(owner, b)
        assertSame(owner, queue.onDelivery(null, owner.token, alarms))
        assertNull(queue.onDelivery(owner.token, owner.token, alarms))
        assertTrue(queue.isEmpty)
        assertNull(queue.onDelivery(owner.token, b.token, alarms))
        assertSame(b, queue.takeNext(listOf(b)))
        assertTrue(queue.isEmpty)
    }

    @Test fun duplicateBackupUsesLatestStateOnlyOnce() {
        val pending = b.copy(wake = WakeOptions(backupMinutes = 5), backupFor = 120_000L, missionIndex = 1)
        assertNull(queue.onDelivery(a.token, pending.token, listOf(a, pending)))
        val backup = requireNotNull(pending.acceptBackup(BackupTicket(120_000L, 420_000L), 420_000L, ZoneOffset.UTC))
        assertNull(queue.onDelivery(a.token, backup.token, listOf(a, backup)))
        assertSame(backup, queue.takeNext(listOf(backup)))
        assertNull(queue.takeNext(listOf(backup)))
    }

    @Test fun alarmsWaitInTimeOrderWithDeterministicTiesIncludingWakeCheckRetry() {
        val later = b.copy(id = 3L, ringingAt = 180_000L)
        val retry = b.copy(id = 4L, isWakeCheckRetry = true)
        val alarms = listOf(later, retry, b, a)
        for (alarm in alarms.take(3)) assertNull(queue.onDelivery(a.token, alarm.token, alarms))
        assertSame(b, queue.takeNext(alarms))
        assertSame(retry, queue.takeNext(alarms))
        assertSame(later, queue.takeNext(alarms))
        assertNull(queue.takeNext(alarms))
    }

    @Test fun deletedRescheduledPausedSnoozedAndDismissedTokensAreSkipped() {
        val waiting = (2L..7L).map { b.copy(id = it) }
        for (alarm in waiting) assertNull(queue.onDelivery(a.token, alarm.token, waiting + a))
        val updated = listOf(waiting[1].copy(ringingAt = 900_000L), waiting[2].copy(pausedGlobally = true),
            waiting[3].copy(snoozedUntilMillis = 600_000L), waiting[4].copy(ringingAt = null), waiting[5])
        assertSame(waiting.last(), queue.takeNext(updated))
        assertTrue(queue.isEmpty)
    }

    @Test fun clearedOwnerCannotBlockOlderWaitingAlarmWhenAnotherArrives() {
        val c = b.copy(id = 3L, ringingAt = 180_000L)
        assertNull(queue.onDelivery(a.token, b.token, listOf(a, b)))
        assertSame(b, queue.onDelivery(a.token, c.token, listOf(b, c)))
        assertSame(c, queue.takeNext(listOf(c)))
    }

    @Test fun snoozingOwnerHandsOffAndLeavesTheOriginalBackupDeadlineIntact() {
        val owner = a.copy(wake = WakeOptions(maxSnoozes = 2, backupMinutes = 5), backupFor = 60_000L)
        assertNull(queue.onDelivery(owner.token, b.token, listOf(owner, b)))
        val snoozed = requireNotNull(owner.finishUserOccurrence(owner.id, 60_000L, 600_000L))
        assertEquals(360_000L, snoozed.snoozedUntilMillis)
        assertSame(b, queue.takeNext(listOf(snoozed, b)))
        assertSame(b, b.finishUserOccurrence(owner.id, 60_000L, null))
    }

    @Test fun dismissalReleasesOnlyTheOwnerAndKeepsWaitingMissions() {
        val waiting = b.copy(missionIndex = 1, privateMissionCount = 2)
        assertNull(queue.onDelivery(a.token, waiting.token, listOf(a, waiting)))
        val finished = requireNotNull(a.finishUserOccurrence(a.id, 60_000L, null))
        assertNull(finished.ringingAt)
        assertSame(waiting, queue.takeNext(listOf(finished, waiting)))
        assertSame(waiting, waiting.finishUserOccurrence(waiting.id, 120_000L, null))
    }

    @Test fun timeoutDoesNotReplayTheMissedOwnerOrUnrelatedStoredRings() {
        val old = a.copy(id = 10L)
        val alarms = listOf(a, b, old)
        assertNull(queue.onDelivery(a.token, b.token, alarms))
        val updated = listOf(a.missOccurrence(60_000L, 180_000L), b, old)
        assertSame(b, queue.takeNext(updated))
        assertNull(queue.takeNext(updated))
    }
}
