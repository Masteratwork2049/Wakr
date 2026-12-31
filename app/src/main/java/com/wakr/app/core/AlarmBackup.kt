package com.wakr.app.core

import java.time.Instant
import java.time.ZoneId

internal data class BackupTicket(val original: Long, val due: Long)

private fun Alarm.ticket(original: Long): BackupTicket? {
    if (isWakeCheckRetry || pausedByGroup || group?.paused == true || wake.backupMinutes !in 1..120 || original <= 0) return null
    return BackupTicket(original, original + wake.backupMinutes * 60_000L)
}

internal val Alarm.pendingBackup: BackupTicket? get() = backupFor?.let { ticket(it) }

internal fun Alarm.scheduledAt(at: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    enabled && at > 0 && skippedOccurrenceMillis != at &&
        nextFire(Instant.ofEpochMilli(at - 1).atZone(zone))?.toInstant()?.toEpochMilli() == at

/** The scheduled primary can have been missed entirely (e.g. power off during its delivery).
 * Only a previously armed occurrence still matching the stored rule may survive a restart. */
internal fun Alarm.planBackup(next: Long?, armed: Long?, now: Long, zone: ZoneId): BackupTicket? {
    pendingBackup?.takeIf { it.due >= now - BACKUP_GRACE }?.let { return it }
    if (!enabled || pausedByGroup || ringingAt != null || snoozedUntilMillis != null) return null
    if (armed != null && armed <= now) {
        ticket(armed)?.takeIf { it.due > now && scheduledAt(armed, zone) }?.let { return it }
    }
    return next?.let { ticket(it) }
}

private const val BACKUP_GRACE = 60 * 60_000L

/** Keep one mission selection and one history entry for the whole wake-up. */
internal fun Alarm.beginRing(at: Long, zone: ZoneId): Alarm {
    val continuation = snoozedUntilMillis == at
    return copy(
        backupFor = if (continuation) backupFor else ticket(at)?.original,
        occurrenceCount = if (continuation) occurrenceCount else occurrenceCount + 1,
        ringingAt = at, firstRingAt = firstRingAt?.takeIf { continuation } ?: at,
        ringSoundUri = ringSoundUri.takeIf { continuation },
        snoozeCount = if (continuation) snoozeCount else 0,
        missionMuteCount = if (continuation) missionMuteCount else 0,
        missionIndex = if (continuation) missionIndex else 0,
        rebootCount = if (continuation) rebootCount else 0,
        missedRetries = if (continuation) missedRetries else 0,
        enabled = !isOneShot, snoozedUntilMillis = null, skippedOccurrenceMillis = at,
        skippedOccurrenceDate = if (continuation) skippedOccurrenceDate
            else occurrenceDay(Instant.ofEpochMilli(at).atZone(zone)),
    )
}

/** Consume at most once. A still-running mission keeps its exact service token. */
internal fun Alarm.acceptBackup(request: BackupTicket, now: Long, zone: ZoneId): Alarm? {
    if (ticket(request.original) != request || now < request.due - 1000L ||
        now - request.due > BACKUP_GRACE) return null
    val current = when {
        backupFor == request.original -> this
        backupFor == null && ringingAt == null && snoozedUntilMillis == null &&
            scheduledAt(request.original, zone) -> beginRing(request.original, zone)
        else -> return null
    }
    // Only a ring that was live before recovery owns a service token. beginRing above
    // records the missed occurrence for history, but delivery starts at the backup time.
    return current.copy(backupFor = null, enabled = !current.isOneShot,
        ringingAt = this.ringingAt ?: request.due, snoozedUntilMillis = null)
}
