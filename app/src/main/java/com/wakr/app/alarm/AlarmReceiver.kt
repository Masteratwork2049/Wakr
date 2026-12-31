package com.wakr.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.wakr.app.core.BackupTicket
import com.wakr.app.core.acceptBackup
import com.wakr.app.core.beginRing
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles exact alarm firings and timer expiries from `AlarmManager`.
 *
 * ## `goAsync`
 *
 * Reading DataStore suspends and `onReceive` runs on the main thread with a hard deadline. The
 * pending result keeps the process alive across the coroutine; `finish()` must be reached on every
 * path or the receiver leaks and the system eventually kills the app for it.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ACTION_RESUME_RING -> startRing(app, intent.getLongExtra(EXTRA_ID, -1L), intent.getLongExtra(UpcomingAlarm.AT, -1L))
                    BackupScheduler.ACTION -> backup(app, intent.getLongExtra(EXTRA_ID, -1L),
                        BackupTicket(intent.getLongExtra(UpcomingAlarm.AT, 0), intent.getLongExtra(BackupScheduler.DUE, 0)))
                    ACTION_FIRE -> fire(app, intent.getLongExtra(EXTRA_ID, -1L), intent.getLongExtra(UpcomingAlarm.AT, 0))
                    UpcomingAlarm.SHOW, UpcomingAlarm.SKIP -> UpcomingAlarm.receive(app, intent)
                    ACTION_TIMER_EXPIRED -> TimerRuntime.expire(app, intent.getLongExtra(EXTRA_ID, -1L))
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun fire(context: Context, id: Long, at: Long) {
        if (at > System.currentTimeMillis() + 1000) return
        var firing: com.wakr.app.core.Alarm? = null
        val cleared = RuntimeAlarms.update(context) { list -> list.map { alarm ->
            if (alarm.id != id || !alarm.enabled || (at > 0 && !UpcomingAlarm.matches(alarm, at))) alarm
            else {
                firing = alarm
                alarm.beginRing(at, ZoneId.systemDefault())
            }
        } }
        val alarm = firing ?: return
        UpcomingAlarm.hide(context,id)
        cleared.firstOrNull { it.id == id }?.let { AlarmScheduler.schedule(context, it) }

        startRing(context, alarm.id, at)
    }

    private suspend fun backup(context: Context, id: Long, ticket: BackupTicket) {
        var accepted: Long? = null
        val result = RuntimeAlarms.update(context) { alarms -> alarms.map { alarm ->
            if (alarm.id != id) alarm else alarm.acceptBackup(ticket, System.currentTimeMillis(), ZoneId.systemDefault())
                ?.also { accepted = it.ringingAt } ?: alarm
        } }
        val at = accepted ?: return
        result.firstOrNull { it.id == id }?.let { AlarmScheduler.schedule(context, it) }
        // Same token resumes a lost service or extends a live one without replacing the mission.
        startRing(context, id, at, backup = true)
    }

    private fun startRing(context: Context, id: Long, at: Long, backup: Boolean = false) {
        if (id < 0 || at <= 0) return
        ContextCompat.startForegroundService(context, Intent(context, AlarmService::class.java)
            .setAction(AlarmService.ACTION_START).putExtra(BackupScheduler.ACTION, backup).putExtra(EXTRA_ID, id).putExtra(UpcomingAlarm.AT, at))
    }

    companion object {
        const val ACTION_RESUME_RING = "com.wakr.app.RESUME_RING"
        const val ACTION_FIRE = "com.wakr.app.FIRE"
        const val ACTION_TIMER_EXPIRED = "com.wakr.app.TIMER_EXPIRED"
        const val EXTRA_ID = "id"
    }
}
