package com.wakr.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import com.wakr.app.core.Alarm
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Puts alarms into `AlarmManager` and takes them out again.
 *
 * ## Why `setAlarmClock` and not `setExactAndAllowWhileIdle`
 *
 * `setAlarmClock` is the only API that means "this is a user-visible alarm clock". It is exempt
 * from Doze and from app-standby buckets outright (no window, no batching, no deferral), and it
 * is the one that lights the alarm glyph in the status bar and feeds the system's "next alarm"
 * surfaces on the lock screen and in Assistant. `setExactAndAllowWhileIdle` gets you the timing
 * and none of the rest, and is rate-limited to roughly once every nine minutes per app, which a
 * snooze can breach.
 *
 * ## Permissions
 *
 * `USE_EXACT_ALARM` is declared and, because the app's core function genuinely is an alarm clock,
 * it is granted at install with no runtime prompt and no settings trip. `SCHEDULE_EXACT_ALARM` is
 * declared alongside it capped at API 32, where `USE_EXACT_ALARM` does not yet exist. The check in
 * [canScheduleExact] therefore only ever fails on 31–32 with the permission revoked.
 *
 * ## One primary PendingIntent per alarm, plus an optional independent backup
 *
 * The request code is the alarm's id, so rescheduling replaces rather than duplicates, and
 * cancelling needs nothing but the id. `FLAG_UPDATE_CURRENT` keeps the extras fresh when a
 * repeating alarm rolls to its next day.
 */
object AlarmScheduler {

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService<AlarmManager>() ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    }

    fun schedule(context: Context, alarm: Alarm, zone: ZoneId = ZoneId.systemDefault()) {
        val am = context.getSystemService<AlarmManager>() ?: return
        RuntimeAlarms.mirror(context, alarm)
        val next = alarm.nextFire(ZonedDateTime.now(zone))
        val backup = BackupScheduler.schedule(context, am, alarm, next?.toInstant()?.toEpochMilli(), zone)
        // A snooze or retry capped at the backup deadline needs just one callback.
        if (next == null || (backup != null && alarm.snoozedUntilMillis == backup.due)) {
            am.cancel(firePendingIntent(context, alarm.id))
            UpcomingAlarm.cancel(context, alarm.id)
            return
        }
        val at = next.toInstant().toEpochMilli()
        val fire = firePendingIntent(context, alarm.id, at)
        if (canScheduleExact(context)) {
            // The second intent is what the *system* opens when the user taps the status-bar alarm
            // chip. That is the app, not the ringer; passing the ringer here would let a tap
            // start it.
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPendingIntent(context)), fire)
        } else {
            // Degraded but not silent: a window alarm still rings, just not to the second.
            am.setWindow(AlarmManager.RTC_WAKEUP, at, 60_000L, fire)
        }
        if (!alarm.isWakeCheckRetry && RuntimeAlarms.unlocked(context)) UpcomingAlarm.schedule(context, alarm, at)
    }

    fun recoverRinging(context: Context, alarm: Alarm) {
        val at = alarm.ringingAt ?: return
        val manager = context.getSystemService<AlarmManager>() ?: return
        val pending = PendingIntent.getBroadcast(context, alarm.id.toInt(),
            Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_RESUME_RING)
                .putExtra(AlarmReceiver.EXTRA_ID, alarm.id).putExtra(UpcomingAlarm.AT, at),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val soon = System.currentTimeMillis() + 1500L
        if (canScheduleExact(context)) manager.setAlarmClock(AlarmManager.AlarmClockInfo(soon, showPendingIntent(context)), pending)
        else manager.setWindow(AlarmManager.RTC_WAKEUP, soon, 60_000L, pending)
    }

    fun scheduleAll(context: Context, alarms: List<Alarm>) {
        alarms.forEach { schedule(context, it) }
    }

    fun cancel(context: Context, id: Long) {
        RuntimeAlarms.forget(context, id)
        val am = context.getSystemService<AlarmManager>() ?: return
        BackupScheduler.cancel(context, am, id)
        am.cancel(firePendingIntent(context, id))
        UpcomingAlarm.cancel(context, id)
    }

    private fun firePendingIntent(context: Context, id: Long, at: Long = 0): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.toInt(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(AlarmReceiver.ACTION_FIRE)
                .putExtra(AlarmReceiver.EXTRA_ID, id)
                .putExtra(UpcomingAlarm.AT, at),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    internal fun showPendingIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, com.wakr.app.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(Notifications.EXTRA_TAB, Notifications.TAB_ALARMS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
