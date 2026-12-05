package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.DystopiaPreferencesRepository
import com.example.model.ActiveTab
import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase
import com.example.model.Stage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DystopiaWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_REFRESH || intent.action == ACTION_WIDGET_ALARM_TICK) {
            updateAllWidgetsAsync(context)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        updateAllWidgetsAsync(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelScheduledRefresh(context)
    }

    private fun updateAllWidgetsAsync(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, DystopiaWidgetProvider::class.java))
        if (ids.isEmpty()) {
            cancelScheduledRefresh(context)
            return
        }
        updateWidgetsAsync(context, manager, ids)
    }

    private fun updateWidgetsAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = DystopiaPreferencesRepository(appContext)
                val stored = repo.storedData.first()
                val activeDay = DystopiaSchedule.defaultFestivalDay()
                val snapshot = DystopiaWidgetSnapshot.compute(
                    nowMin = DystopiaSchedule.currentParisEventMinutes(activeDay),
                    favIds = stored.favIds,
                    preferredScope = stored.prefs.scope,
                    day = activeDay,
                )
                val views = buildRemoteViews(appContext, snapshot)
                for (widgetId in appWidgetIds) {
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
                scheduleNextRefresh(appContext, snapshot.nextRefreshDelayMillis)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildRemoteViews(
        context: Context,
        snapshot: DystopiaWidgetSnapshot,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_dystopia_lockscreen)

        // Header title with active festival day, timestamp & refresh button
        views.setTextViewText(
            R.id.widget_title,
            "Dystopia · ${snapshot.day.shortLabel}",
        )
        views.setTextViewText(
            R.id.widget_updated_time,
            context.getString(R.string.widget_updated_format, snapshot.updatedClock),
        )
        views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent(context))

        // Main card click opens the app on the user's current tab
        views.setOnClickPendingIntent(
            R.id.widget_main_area,
            openAppPendingIntent(context, targetTab = null, requestCode = REQ_OPEN_APP),
        )

        // Quick-action tiles for Salles / Ma sélection / Plan
        views.setOnClickPendingIntent(
            R.id.widget_tab_salles,
            openAppPendingIntent(context, ActiveTab.SALLES, REQ_TAB_SALLES),
        )
        views.setOnClickPendingIntent(
            R.id.widget_tab_selection,
            openAppPendingIntent(context, ActiveTab.SELECTION, REQ_TAB_SELECTION),
        )
        views.setOnClickPendingIntent(
            R.id.widget_tab_plan,
            openAppPendingIntent(context, ActiveTab.PLAN, REQ_TAB_PLAN),
        )

        // Populate Live Now highlight block
        val live = snapshot.liveSlot
        when {
            live != null -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.badge_live))
                views.setTextViewText(R.id.widget_live_stage, live.stage.label)
                views.setTextViewText(
                    R.id.widget_live_time,
                    "${DystopiaSchedule.formatTime(live.startMin)} – ${DystopiaSchedule.formatTime(live.endMin)}",
                )
                views.setViewVisibility(R.id.widget_live_time, View.VISIBLE)
                views.setTextViewText(R.id.widget_live_artist, live.name.uppercase())

                val remText = snapshot.liveRemainingMinutes?.let { rem ->
                    context.getString(
                        R.string.widget_ends_in_format,
                        DystopiaWidgetSnapshot.formatCompactCountdown(rem),
                    )
                }.orEmpty()
                val subText = if (live.sub.isNotEmpty() && remText.isNotEmpty()) {
                    "${live.sub} · $remText"
                } else {
                    remText.ifEmpty { live.sub }
                }
                views.setTextViewText(R.id.widget_live_sub, subText)
                views.setViewVisibility(
                    R.id.widget_live_sub,
                    if (subText.isNotEmpty()) View.VISIBLE else View.GONE,
                )
                views.setViewVisibility(R.id.widget_live_progress, View.VISIBLE)
                views.setProgressBar(R.id.widget_live_progress, 100, snapshot.liveProgressPercent, false)
            }
            snapshot.phase == EventPhase.BEFORE -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.widget_badge_soon))
                views.setTextViewText(R.id.widget_live_stage, context.getString(R.string.widget_before_stage))
                views.setViewVisibility(R.id.widget_live_time, View.GONE)
                views.setTextViewText(R.id.widget_live_artist, context.getString(R.string.widget_before_title))
                val openCountdown = DystopiaWidgetSnapshot.formatCompactCountdown(
                    (DystopiaSchedule.OPEN - snapshot.nowMin).coerceAtLeast(0.0),
                )
                views.setTextViewText(R.id.widget_live_sub, openCountdown)
                views.setViewVisibility(R.id.widget_live_sub, View.VISIBLE)
                views.setViewVisibility(R.id.widget_live_progress, View.GONE)
            }
            snapshot.phase == EventPhase.AFTER -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.widget_badge_done))
                views.setTextViewText(R.id.widget_live_stage, context.getString(R.string.widget_before_stage))
                views.setViewVisibility(R.id.widget_live_time, View.GONE)
                views.setTextViewText(R.id.widget_live_artist, context.getString(R.string.widget_after_title))
                views.setTextViewText(R.id.widget_live_sub, context.getString(R.string.widget_after_sub))
                views.setViewVisibility(R.id.widget_live_sub, View.VISIBLE)
                views.setViewVisibility(R.id.widget_live_progress, View.GONE)
            }
            else -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.widget_badge_break))
                views.setTextViewText(R.id.widget_live_stage, context.getString(R.string.widget_before_stage))
                views.setViewVisibility(R.id.widget_live_time, View.GONE)
                views.setTextViewText(R.id.widget_live_artist, context.getString(R.string.widget_break_title))
                views.setTextViewText(R.id.widget_live_sub, context.getString(R.string.widget_break_sub))
                views.setViewVisibility(R.id.widget_live_sub, View.VISIBLE)
                views.setViewVisibility(R.id.widget_live_progress, View.GONE)
            }
        }

        // Populate Next Upcoming Artist section
        val kickerRes = if (snapshot.effectiveScope == AlertScope.FAV) {
            R.string.next_kicker_fav
        } else {
            R.string.next_kicker_all
        }
        views.setTextViewText(R.id.widget_next_kicker, context.getString(kickerRes))

        val next = snapshot.nextSlot
        if (next != null) {
            val countdown = snapshot.nextCountdownMinutes?.let {
                DystopiaWidgetSnapshot.formatCompactCountdown(it)
            }.orEmpty()
            views.setTextViewText(R.id.widget_next_countdown, countdown)
            views.setViewVisibility(R.id.widget_next_countdown, View.VISIBLE)
            views.setTextViewText(R.id.widget_next_artist, next.name.uppercase())

            val shortStage = when (next.stage) {
                Stage.HARD -> context.getString(R.string.widget_stage_short_hard)
                Stage.TECHNO -> context.getString(R.string.widget_stage_short_techno)
            }
            val baseMeta = context.getString(
                R.string.widget_next_meta_format,
                DystopiaSchedule.formatTime(next.startMin),
                shortStage,
            )
            val meta = if (snapshot.nextConcurrentCount > 0) {
                context.getString(R.string.widget_next_extra_format, baseMeta, snapshot.nextConcurrentCount)
            } else {
                baseMeta
            }
            views.setTextViewText(R.id.widget_next_meta, meta)
            views.setViewVisibility(R.id.widget_next_meta, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_next_countdown, View.GONE)
            val emptyTitle = if (snapshot.phase == EventPhase.AFTER) {
                context.getString(R.string.next_none_after)
            } else {
                context.getString(R.string.next_none_upcoming)
            }
            val emptyMeta = if (snapshot.phase == EventPhase.AFTER) {
                context.getString(R.string.next_none_after_meta)
            } else {
                context.getString(R.string.next_none_upcoming_meta)
            }
            views.setTextViewText(R.id.widget_next_artist, emptyTitle)
            views.setTextViewText(R.id.widget_next_meta, emptyMeta)
            views.setViewVisibility(R.id.widget_next_meta, View.VISIBLE)
        }

        return views
    }

    private fun refreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DystopiaWidgetProvider::class.java).apply {
            action = ACTION_WIDGET_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_REFRESH,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppPendingIntent(
        context: Context,
        targetTab: ActiveTab?,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (targetTab != null) {
                putExtra(MainActivity.EXTRA_TARGET_TAB, targetTab.key)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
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

    companion object {
        const val ACTION_WIDGET_REFRESH = "com.example.action.DYSTOPIA_WIDGET_REFRESH"
        private const val ACTION_WIDGET_ALARM_TICK = "com.example.action.DYSTOPIA_WIDGET_TICK"

        private const val REQ_REFRESH = 4200
        private const val REQ_ALARM_TICK = 4201
        private const val REQ_OPEN_APP = 4202
        private const val REQ_TAB_SALLES = 4203
        private const val REQ_TAB_SELECTION = 4204
        private const val REQ_TAB_PLAN = 4205

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, DystopiaWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return
            val intent = Intent(appContext, DystopiaWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_REFRESH
            }
            appContext.sendBroadcast(intent)
        }
    }
}
