package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ActiveTab
import com.example.model.AlertScope
import com.example.model.DystopiaPrefs
import com.example.model.DystopiaSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dystopiaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dystopia_live_prefs",
)

data class StoredDystopiaData(
    val favIds: Set<String>,
    val prefs: DystopiaPrefs,
    val alertedIds: Set<String>,
    val widgetDayKey: String = WIDGET_DAY_AUTO,
) {
    companion object {
        const val WIDGET_DAY_AUTO = "auto"
    }
}

class DystopiaPreferencesRepository(private val context: Context) {

    private object Keys {
        val FAV_INITIALIZED = booleanPreferencesKey("dys_favs_init_v1")
        val SAT_FAV_INITIALIZED = booleanPreferencesKey("dys_sat_favs_init_v1")
        val FAV_IDS = stringSetPreferencesKey("dys_favs_v1")
        val ALERTS_ENABLED = booleanPreferencesKey("dys_alerts_v1")
        val SCOPE = stringPreferencesKey("dys_scope_v1")
        val LEAD_MINUTES = intPreferencesKey("dys_lead_v1")
        val ACTIVE_TAB = stringPreferencesKey("dys_view_v1")
        val KEEP_SCREEN_ON = booleanPreferencesKey("dys_wake_v1")
        val ALERTED_IDS = stringSetPreferencesKey("dys_alerted_v1")
        val WIDGET_DAY_KEY = stringPreferencesKey("dys_widget_day_v1")
    }

    val storedData: Flow<StoredDystopiaData> = context.dystopiaDataStore.data.map { p ->
        val initialized = p[Keys.FAV_INITIALIZED] ?: false
        val satInitialized = p[Keys.SAT_FAV_INITIALIZED] ?: false
        val favIds = if (initialized) {
            val saved = (p[Keys.FAV_IDS] ?: emptySet()).filter { it in DystopiaSchedule.knownIds }.toSet()
            if (satInitialized) saved else saved + DystopiaSchedule.defaultSaturdayFavIds
        } else {
            DystopiaSchedule.defaultFavIds
        }

        val scope = if (p[Keys.SCOPE] == AlertScope.ALL.key) AlertScope.ALL else AlertScope.FAV
        val activeTab = when (p[Keys.ACTIVE_TAB]) {
            ActiveTab.SELECTION.key -> ActiveTab.SELECTION
            ActiveTab.PLAN.key -> ActiveTab.PLAN
            else -> ActiveTab.SALLES
        }
        val leadMinutes = p[Keys.LEAD_MINUTES]?.takeIf { it in DystopiaSchedule.leadTimeOptions } ?: 10
        val widgetDayKey = p[Keys.WIDGET_DAY_KEY] ?: StoredDystopiaData.WIDGET_DAY_AUTO

        StoredDystopiaData(
            favIds = favIds,
            prefs = DystopiaPrefs(
                alertsEnabled = p[Keys.ALERTS_ENABLED] ?: true,
                scope = scope,
                leadMinutes = leadMinutes,
                activeTab = activeTab,
                keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: false,
            ),
            alertedIds = p[Keys.ALERTED_IDS] ?: emptySet(),
            widgetDayKey = widgetDayKey,
        )
    }

    suspend fun saveFavIds(favIds: Set<String>) {
        context.dystopiaDataStore.edit { p ->
            p[Keys.FAV_INITIALIZED] = true
            p[Keys.SAT_FAV_INITIALIZED] = true
            p[Keys.FAV_IDS] = favIds
        }
    }

    suspend fun savePrefs(prefs: DystopiaPrefs) {
        context.dystopiaDataStore.edit { p ->
            p[Keys.ALERTS_ENABLED] = prefs.alertsEnabled
            p[Keys.SCOPE] = prefs.scope.key
            p[Keys.LEAD_MINUTES] = prefs.leadMinutes
            p[Keys.ACTIVE_TAB] = prefs.activeTab.key
            p[Keys.KEEP_SCREEN_ON] = prefs.keepScreenOn
        }
    }

    suspend fun saveAlertedIds(alertedIds: Set<String>) {
        context.dystopiaDataStore.edit { p ->
            p[Keys.ALERTED_IDS] = alertedIds
        }
    }

    suspend fun saveWidgetDayKey(dayKey: String) {
        context.dystopiaDataStore.edit { p ->
            p[Keys.WIDGET_DAY_KEY] = dayKey
        }
    }
}
