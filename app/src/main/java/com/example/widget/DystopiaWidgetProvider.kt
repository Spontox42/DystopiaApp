package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

abstract class BaseDystopiaWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        DystopiaWidgetCoordinator.handleCustomAction(this, context, intent.action)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        DystopiaWidgetCoordinator.updateAllWidgetsAsync(this, context, toggleDay = false)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        DystopiaWidgetCoordinator.updateAllWidgetsAsync(this, context, toggleDay = false)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        DystopiaWidgetCoordinator.onAnyProviderDisabled(context)
    }
}

class DystopiaWidgetProvider : BaseDystopiaWidgetProvider() {
    companion object {
        const val ACTION_WIDGET_REFRESH = DystopiaWidgetCoordinator.ACTION_WIDGET_REFRESH
        const val ACTION_WIDGET_TOGGLE_DAY = DystopiaWidgetCoordinator.ACTION_WIDGET_TOGGLE_DAY

        fun requestUpdate(context: Context) {
            DystopiaWidgetCoordinator.requestUpdateAll(context)
        }
    }
}
