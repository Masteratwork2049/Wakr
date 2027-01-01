package com.wakr.app.alarm

import com.wakr.app.core.Alarm

/** Called under AlarmService.starts. Keep only delivered tokens, never snapshots of missions or sound. */
internal class PendingAlarmRings {
    private val waiting = sortedSetOf(compareBy<Pair<Long, Long>>({ it.second }, { it.first }))

    val isEmpty: Boolean get() = waiting.isEmpty()

    fun onDelivery(owner: Pair<Long, Long>?, incoming: Pair<Long, Long>, alarms: List<Alarm>): Alarm? {
        if (incoming == owner) return null
        waiting.add(incoming)
        if (owner != null && alarms.any { it.id == owner.first && it.ringingAt == owner.second }) return null
        return takeNext(alarms)
    }

    fun takeNext(alarms: List<Alarm>): Alarm? {
        while (waiting.isNotEmpty()) {
            val (id, at) = waiting.first()
            waiting.remove(id to at)
            // A one-shot disarms when it fires. Its live occurrence is identified by ringingAt.
            val next = alarms.firstOrNull {
                it.id == id && it.ringingAt == at && !it.pausedGlobally && it.snoozedUntilMillis == null
            }
            if (next != null) return next
        }
        return null
    }
}
