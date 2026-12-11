package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.example.data.DystopiaPreferencesRepository
import com.example.model.DystopiaSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object DystopiaWidgetCoordinator {
    const val ACTION_WIDGET_REFRESH = "com.example.action.DYSTOPIA_WIDGET_REFRESH"
    const val ACTION_WIDGET_TOGGLE_DAY = "com.example.action.DYSTOPIA_WIDGET_TOGGLE_DAY"
    const val ACTION_WIDGET_ALARM_TICK = "com.example.action.DYSTOPIA_WIDGET_TICK"

    private const val REQ_ALARM_TICK = 4299

    private val allProviders: List<Class<out AppWidgetProvider>> = listOf(
        DystopiaWidgetProvider::class.java,
        DualStagesWidgetProvider::class.java,
        SelectionAgendaWidgetProvider::class.java,
        CountdownWidgetProvider::class.java,
        QuickHubWidgetProvider::class.java,
    )

    fun handleCustomAction(
        receiver: BroadcastReceiver,
        context: Context,
        action: String?,
    ) {
        when (action) {
            ACTION_WIDGET_REFRESH, ACTION_WIDGET_ALARM_TICK -> {
                updateAllWidgetsAsync(receiver, context, toggleDay = false)
            }
            ACTION_WIDGET_TOGGLE_DAY -> {
                updateAllWidgetsAsync(receiver, context, toggleDay = true)
            }
        }
    }

    fun updateAllWidgetsAsync(
        receiver: BroadcastReceiver,
        context: Context,
        toggleDay: Boolean = false,
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (!hasAnyActiveWidgets(appContext, manager)) {
            cancelScheduledRefresh(appContext)
            return
        }

        val pendingResult = receiver.goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = DystopiaPreferencesRepository(appContext)
                val stored = repo.storedData.first()
                val activeEvent = stored.library.activeEvent
                val useLocalTz = stored.prefs.useLocalTimezone
                var activeDay = DystopiaWidgetSnapshot.resolveWidgetDay(
                    event = activeEvent,
                    dayId = stored.widgetDayId,
                    useLocalTimezone = useLocalTz,
                )
                if (toggleDay && activeEvent.days.size > 1) {
                    activeDay = DystopiaWidgetSnapshot.nextWidgetDay(activeEvent, activeDay.id)
                    repo.saveWidgetDayId(activeDay.id)
                }

                val snapshot = DystopiaWidgetSnapshot.compute(
                    nowMin = DystopiaSchedule.currentEventMinutes(activeDay, useLocalTz),
                    favIds = stored.favIds,
                    preferredScope = stored.prefs.scope,
                    event = activeEvent,
                    day = activeDay,
                )

                var anyUpdated = false
                for (providerClass in allProviders) {
                    val ids = manager.getAppWidgetIds(ComponentName(appContext, providerClass))
                    if (ids.isEmpty()) continue
                    anyUpdated = true
                    val views = when (providerClass) {
                        DystopiaWidgetProvider::class.java ->
                            DystopiaWidgetRemoteViews.buildMainViews(appContext, snapshot)
                        DualStagesWidgetProvider::class.java ->
                            DystopiaWidgetRemoteViews.buildStagesViews(appContext, snapshot)
                        SelectionAgendaWidgetProvider::class.java ->
                            DystopiaWidgetRemoteViews.buildSelectionViews(appContext, snapshot)
                        CountdownWidgetProvider::class.java ->
                            DystopiaWidgetRemoteViews.buildCountdownViews(appContext, snapshot)
                        QuickHubWidgetProvider::class.java ->
                            DystopiaWidgetRemoteViews.buildHubViews(appContext, snapshot)
                        else -> continue
                    }
                    for (widgetId in ids) {
                        manager.updateAppWidget(widgetId, views)
                    }
                }

                if (anyUpdated) {
                    scheduleNextRefresh(appContext, snapshot.nextRefreshDelayMillis)
                } else {
                    cancelScheduledRefresh(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    fun onAnyProviderDisabled(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (!hasAnyActiveWidgets(appContext, manager)) {
            cancelScheduledRefresh(appContext)
        }
    }

    fun requestUpdateAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        if (!hasAnyActiveWidgets(appContext, manager)) return
        val intent = Intent(appContext, DystopiaWidgetProvider::class.java).apply {
            action = ACTION_WIDGET_REFRESH
        }
        appContext.sendBroadcast(intent)
    }

    private fun hasAnyActiveWidgets(context: Context, manager: AppWidgetManager): Boolean {
        return allProviders.any { providerClass ->
            manager.getAppWidgetIds(ComponentName(context, providerClass)).isNotEmpty()
        }
    }

    private fun scheduleNextRefresh(context: Context, delayMillis: Long?) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent(context)
        alarmManager.cancel(pi)
        if (delayMillis == null) return
        val triggerAt = SystemClock.elapsedRealtime() + delayMillis
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME, triggerAt, pi)
        }
    }

    private fun cancelScheduledRefresh(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(alarmPendingIntent(context))
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DystopiaWidgetProvider::class.java).apply {
            action = ACTION_WIDGET_ALARM_TICK
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_ALARM_TICK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
