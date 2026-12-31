package com.wakr.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.wakr.app.core.Alarm
import com.wakr.app.core.BackupTicket
import com.wakr.app.core.planBackup
import java.time.ZoneId

/** A different action and URI from FIRE. Only the original timestamp is mirrored before unlock. */
internal object BackupScheduler {
    const val ACTION = "com.wakr.app.BACKUP"
    const val DUE = "backupDue"

    private fun storage(context: Context) = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("alarm_backups", Context.MODE_PRIVATE)

    private fun intent(context: Context, id: Long) = Intent(context, AlarmReceiver::class.java)
        .setAction(ACTION).setData(Uri.parse("wakr://backup/$id"))

    fun cancel(context: Context, manager: AlarmManager, id: Long) {
        val pending = PendingIntent.getBroadcast(context, 0, intent(context, id),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) manager.cancel(pending)
        storage(context).edit().remove(id.toString()).apply()
    }

    fun schedule(context: Context, manager: AlarmManager, alarm: Alarm, next: Long?, zone: ZoneId): BackupTicket? {
        val saved = storage(context)
        val key = alarm.id.toString()
        val armed = saved.getLong(key, 0).takeIf { it > 0 }
        if (armed == null && alarm.wake.backupMinutes == 0) return null
        val now = System.currentTimeMillis()
        val ticket = alarm.planBackup(next, armed, now, zone)
        if (ticket == null) {
            cancel(context, manager, alarm.id)
            return null
        }
        val pending = PendingIntent.getBroadcast(context, 0, intent(context, alarm.id)
            .putExtra(AlarmReceiver.EXTRA_ID, alarm.id)
            .putExtra(UpcomingAlarm.AT, ticket.original).putExtra(DUE, ticket.due),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val trigger = maxOf(now + 500L, ticket.due)
        if (AlarmScheduler.canScheduleExact(context)) {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, AlarmScheduler.showPendingIntent(context)), pending)
        } else manager.setWindow(AlarmManager.RTC_WAKEUP, trigger, 60_000L, pending)
        saved.edit().putLong(key, ticket.original).apply()
        return ticket
    }
}
