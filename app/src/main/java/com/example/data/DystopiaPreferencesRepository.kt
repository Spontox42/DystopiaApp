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
import com.example.model.TimetableJsonCodec
import com.example.model.TimetableLibrary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dystopiaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dystopia_live_prefs",
)

data class StoredDystopiaData(
    val library: TimetableLibrary,
    val favIds: Set<String>,
    val prefs: DystopiaPrefs,
    val alertedIds: Set<String>,
    val widgetDayId: String = WIDGET_DAY_AUTO,
) {
    companion object {
        const val WIDGET_DAY_AUTO = "auto"
    }
}

class DystopiaPreferencesRepository(private val context: Context) {

    private object Keys {
        val LIBRARY_JSON = stringPreferencesKey("tt_library_json_v1")
        val THU_FAV_INITIALIZED = booleanPreferencesKey("dys_thu_favs_init_v1")
        val FAV_IDS = stringSetPreferencesKey("dys_favs_v1")
        val ALERTS_ENABLED = booleanPreferencesKey("dys_alerts_v1")
        val SCOPE = stringPreferencesKey("dys_scope_v1")
        val LEAD_MINUTES = intPreferencesKey("dys_lead_v1")
        val ACTIVE_TAB = stringPreferencesKey("dys_view_v1")
        val KEEP_SCREEN_ON = booleanPreferencesKey("dys_wake_v1")
        val USE_LOCAL_TIMEZONE = booleanPreferencesKey("tt_local_tz_v1")
        val ALERTED_IDS = stringSetPreferencesKey("dys_alerted_v1")
        val WIDGET_DAY_ID = stringPreferencesKey("tt_widget_day_id_v1")
    }

    val storedData: Flow<StoredDystopiaData> = context.dystopiaDataStore.data.map { p ->
        val decodedLibrary = p[Keys.LIBRARY_JSON]?.let { TimetableJsonCodec.decodeLibrary(it) }
        val library = decodedLibrary ?: DystopiaSchedule.createDefaultLibrary()
        val knownIds = DystopiaSchedule.knownIdsForLibrary(library)

        val favInitialized = p[Keys.THU_FAV_INITIALIZED] ?: false
        val favIds = if (favInitialized) {
            (p[Keys.FAV_IDS] ?: emptySet()).filter { it in knownIds }.toSet()
        } else {
            DystopiaSchedule.defaultFavIdsForEvent(library.activeEvent)
        }

        val scope = if (p[Keys.SCOPE] == AlertScope.ALL.key) AlertScope.ALL else AlertScope.FAV
        val activeTab = when (p[Keys.ACTIVE_TAB]) {
            ActiveTab.SELECTION.key -> ActiveTab.SELECTION
            else -> ActiveTab.SALLES
        }
        val leadMinutes = p[Keys.LEAD_MINUTES]?.takeIf { it in DystopiaSchedule.leadTimeOptions } ?: 10
        val widgetDayId = p[Keys.WIDGET_DAY_ID] ?: StoredDystopiaData.WIDGET_DAY_AUTO

        StoredDystopiaData(
            library = library,
            favIds = favIds,
            prefs = DystopiaPrefs(
                alertsEnabled = p[Keys.ALERTS_ENABLED] ?: true,
                scope = scope,
                leadMinutes = leadMinutes,
                activeTab = activeTab,
                keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: false,
                useLocalTimezone = p[Keys.USE_LOCAL_TIMEZONE] ?: true,
            ),
            alertedIds = p[Keys.ALERTED_IDS] ?: emptySet(),
            widgetDayId = widgetDayId,
        )
    }

    suspend fun saveLibrary(library: TimetableLibrary) {
        val json = TimetableJsonCodec.encodeLibrary(library)
        context.dystopiaDataStore.edit { p ->
            p[Keys.LIBRARY_JSON] = json
        }
    }

    suspend fun saveFavIds(favIds: Set<String>) {
        context.dystopiaDataStore.edit { p ->
            p[Keys.THU_FAV_INITIALIZED] = true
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
            p[Keys.USE_LOCAL_TIMEZONE] = prefs.useLocalTimezone
        }
    }

    suspend fun saveAlertedIds(alertedIds: Set<String>) {
        context.dystopiaDataStore.edit { p ->
            p[Keys.ALERTED_IDS] = alertedIds
        }
    }

    suspend fun saveWidgetDayId(dayId: String) {
        context.dystopiaDataStore.edit { p ->
            p[Keys.WIDGET_DAY_ID] = dayId
        }
    }
}
