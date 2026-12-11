package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.model.DystopiaPrefs
import com.example.model.DystopiaSchedule
import com.example.model.TimetableEvent

object SetAlarmScheduler {
    private const val PREFS_NAME = "set_alarm_tracker"
    private const val KEY_SCHEDULED_CODES = "codes"
    private const val MAX_ALARMS = 12
    private const val HORIZON_MS = 72L * 3600L * 1000L

    fun rescheduleForEvent(
        context: Context,
        event: TimetableEvent,
        favIds: Set<String>,
        prefs: DystopiaPrefs,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAllTrackedAlarms(appContext, alarmManager)

        if (!prefs.alertsEnabled) return

        val upcoming = mutableListOf<Triple<Long, com.example.model.EventDay, com.example.model.Slot>>()
        for (day in event.days) {
            val pool = DystopiaSchedule.poolFor(prefs.scope, favIds, day)
            for (slot in pool) {
                val startMillis = DystopiaSchedule.slotEpochMillis(day, slot.startMin, prefs.useLocalTimezone)
                val triggerMillis = startMillis - prefs.leadMinutes * 60_000L
                if (triggerMillis > nowMillis + 5_000L && triggerMillis <= nowMillis + HORIZON_MS) {
                    upcoming += Triple(triggerMillis, day, slot)
                }
            }
        }

        val selected = upcoming.sortedBy { it.first }.take(MAX_ALARMS)
        val trackedCodes = mutableSetOf<String>()

        for ((triggerMillis, _, slot) in selected) {
            val reqCode = SetAlarmReceiver.requestCodeFor(slot.id)
            val intent = Intent(appContext, SetAlarmReceiver::class.java).apply {
                action = SetAlarmReceiver.ACTION_FIRE_SET_ALERT
                putExtra(SetAlarmReceiver.EXTRA_SLOT_ID, slot.id)
                putExtra(SetAlarmReceiver.EXTRA_SLOT_NAME, slot.name)
                putExtra(SetAlarmReceiver.EXTRA_STAGE_NAME, slot.stageName)
                putExtra(SetAlarmReceiver.EXTRA_START_MIN, slot.startMin)
                putExtra(SetAlarmReceiver.EXTRA_END_MIN, slot.endMin)
                putExtra(SetAlarmReceiver.EXTRA_LEAD_MINUTES, prefs.leadMinutes.toDouble())
            }
            val pi = PendingIntent.getBroadcast(
                appContext,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
                trackedCodes += reqCode.toString()
            }
        }

        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_SCHEDULED_CODES, trackedCodes)
            .apply()
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAllTrackedAlarms(appContext, alarmManager)
    }

    private fun cancelAllTrackedAlarms(context: Context, alarmManager: AlarmManager) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val oldCodes = sp.getStringSet(KEY_SCHEDULED_CODES, emptySet()).orEmpty()
        for (raw in oldCodes) {
            val reqCode = raw.toIntOrNull() ?: continue
            val intent = Intent(context, SetAlarmReceiver::class.java).apply {
                action = SetAlarmReceiver.ACTION_FIRE_SET_ALERT
            }
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
        sp.edit().remove(KEY_SCHEDULED_CODES).apply()
    }
}
