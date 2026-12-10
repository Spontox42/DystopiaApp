package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.DystopiaPreferencesRepository
import com.example.model.ActiveTab
import com.example.model.AlertScope
import com.example.model.DystopiaPrefs
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase
import com.example.model.FestivalDay
import com.example.model.SelectionListItem
import com.example.model.SimClock
import com.example.model.Slot
import com.example.model.Stage
import com.example.widget.DystopiaWidgetCoordinator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DystopiaUiState(
    val selectedDay: FestivalDay = DystopiaSchedule.defaultFestivalDay(),
    val liveDay: FestivalDay? = null,
    val nowMin: Double = DystopiaSchedule.currentParisEventMinutes(DystopiaSchedule.defaultFestivalDay()),
    val phase: EventPhase = DystopiaSchedule.phaseFor(
        DystopiaSchedule.currentParisEventMinutes(DystopiaSchedule.defaultFestivalDay()),
    ),
    val clockText: String = DystopiaSchedule.formatTime(
        DystopiaSchedule.currentParisEventMinutes(DystopiaSchedule.defaultFestivalDay()),
    ),
    val isSimulated: Boolean = false,
    val favIds: Set<String> = DystopiaSchedule.defaultFavIds,
    val prefs: DystopiaPrefs = DystopiaPrefs(),
    val onAirMain: Slot? = null,
    val nextSlot: Slot? = null,
    val nextConcurrentCount: Int = 0,
    val selectionItems: List<SelectionListItem> = emptyList(),
    val activeAlert: Slot? = null,
    val queuedAlertsCount: Int = 0,
    val settingsOpen: Boolean = false,
    val flashingSlotId: String? = null,
    val toastMessage: String? = null,
    val simHour: Int = 20,
    val simMinute: Int = 45,
)

sealed interface DystopiaEvent {
    data class ScrollToNow(val smooth: Boolean) : DystopiaEvent
    data class ScrollToSlot(val slotId: String) : DystopiaEvent
    data class AlertTriggered(val slot: Slot, val diffMinutes: Double) : DystopiaEvent
}

class DystopiaViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = DystopiaPreferencesRepository(appContext)

    private var selectedDay: FestivalDay = DystopiaSchedule.defaultFestivalDay()
    private var favIds: Set<String> = DystopiaSchedule.defaultFavIds
    private var prefs: DystopiaPrefs = DystopiaPrefs()
    private var alertedIds: MutableSet<String> = mutableSetOf()
    private var simClock: SimClock? = null
    private val alertQueue: ArrayDeque<Slot> = ArrayDeque()
    private var activeAlert: Slot? = null
    private var settingsOpen: Boolean = false
    private var flashingSlotId: String? = null
    private var toastMessage: String? = null
    private var simHour: Int = 20
    private var simMinute: Int = 45
    private var pendingDeepLinkTab: ActiveTab? = null
    private var pendingDeepLinkDay: FestivalDay? = null
    private var initialLoadComplete: Boolean = false

    private var toastJob: Job? = null
    private var flashJob: Job? = null

    private val _uiState = MutableStateFlow(computeState(currentMinutes()))
    val uiState: StateFlow<DystopiaUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DystopiaEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<DystopiaEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val stored = repository.storedData.first()
            favIds = stored.favIds
            val deepLinkTab = pendingDeepLinkTab
            val deepLinkDay = pendingDeepLinkDay
            if (deepLinkDay != null) {
                selectedDay = deepLinkDay
                pendingDeepLinkDay = null
            }
            prefs = if (deepLinkTab != null) {
                stored.prefs.copy(activeTab = deepLinkTab)
            } else {
                stored.prefs
            }
            alertedIds = stored.alertedIds.toMutableSet()
            initialLoadComplete = true
            if (deepLinkTab != null) {
                pendingDeepLinkTab = null
                repository.savePrefs(prefs)
            }
            refresh(checkForAlerts = true)
            val n0 = currentMinutes()
            if (n0 >= DystopiaSchedule.OPEN && n0 < DystopiaSchedule.T1) {
                _events.tryEmit(DystopiaEvent.ScrollToNow(smooth = false))
            }
            while (isActive) {
                delay(1000L)
                refresh(checkForAlerts = true)
            }
        }
    }

    private fun currentMinutes(day: FestivalDay = selectedDay): Double =
        simClock?.currentMinutes() ?: DystopiaSchedule.currentParisEventMinutes(day)

    private fun activeLiveDay(): FestivalDay? {
        if (simClock != null) {
            val simMin = simClock!!.currentMinutes()
            return if (DystopiaSchedule.phaseFor(simMin) == EventPhase.LIVE) selectedDay else null
        }
        return FestivalDay.entries.firstOrNull { day ->
            DystopiaSchedule.phaseFor(DystopiaSchedule.currentParisEventMinutes(day)) == EventPhase.LIVE
        }
    }

    private fun computeState(nowMin: Double): DystopiaUiState {
        val phase = DystopiaSchedule.phaseFor(nowMin)
        val daySlots = DystopiaSchedule.slotsFor(selectedDay)
        val onAirMain = daySlots.firstOrNull {
            it.stage == Stage.MAIN && nowMin >= it.startMin && nowMin < it.endMin
        }
        val pool = DystopiaSchedule.poolFor(prefs.scope, favIds, selectedDay)
        val next = DystopiaSchedule.nextSlot(nowMin, prefs.scope, favIds, selectedDay)
        val sameStartCount = if (next != null) {
            pool.count { it.startMin == next.startMin && it.id != next.id }
        } else {
            0
        }
        return DystopiaUiState(
            selectedDay = selectedDay,
            liveDay = activeLiveDay(),
            nowMin = nowMin,
            phase = phase,
            clockText = DystopiaSchedule.formatTime(nowMin),
            isSimulated = simClock != null,
            favIds = favIds,
            prefs = prefs,
            onAirMain = onAirMain,
            nextSlot = next,
            nextConcurrentCount = sameStartCount,
            selectionItems = DystopiaSchedule.buildSelectionItems(favIds, nowMin, selectedDay),
            activeAlert = activeAlert,
            queuedAlertsCount = alertQueue.size,
            settingsOpen = settingsOpen,
            flashingSlotId = flashingSlotId,
            toastMessage = toastMessage,
            simHour = simHour,
            simMinute = simMinute,
        )
    }

    fun refreshNow() {
        refresh(checkForAlerts = true)
    }

    fun selectDay(day: FestivalDay) {
        if (selectedDay == day) return
        selectedDay = day
        refresh(checkForAlerts = false)
        val n = currentMinutes(day)
        if (n >= DystopiaSchedule.OPEN && n < DystopiaSchedule.T1) {
            _events.tryEmit(DystopiaEvent.ScrollToNow(smooth = false))
        }
    }

    private fun refresh(checkForAlerts: Boolean) {
        val nowMin = currentMinutes()
        if (checkForAlerts) {
            checkAlerts(nowMin)
        }
        _uiState.value = computeState(nowMin)
    }

    private fun checkAlerts(nowMin: Double) {
        if (!prefs.alertsEnabled) return
        val pool = DystopiaSchedule.poolFor(prefs.scope, favIds, selectedDay)
        var alertedChanged = false
        for (slot in pool) {
            val diff = slot.startMin - nowMin
            if (diff > 0.0 && diff <= prefs.leadMinutes && slot.id !in alertedIds) {
                alertedIds.add(slot.id)
                alertedChanged = true
                enqueueAlert(slot, nowMin)
            }
        }
        if (alertedChanged) {
            val snapshot = alertedIds.toSet()
            viewModelScope.launch { repository.saveAlertedIds(snapshot) }
        }
    }

    private fun enqueueAlert(slot: Slot, nowMin: Double) {
        alertQueue.addLast(slot)
        if (activeAlert == null) {
            advanceAlertQueue(nowMin)
        }
    }

    private fun advanceAlertQueue(nowMin: Double = currentMinutes()) {
        activeAlert = if (alertQueue.isNotEmpty()) alertQueue.removeFirst() else null
        activeAlert?.let { shown ->
            _events.tryEmit(DystopiaEvent.AlertTriggered(shown, shown.startMin - nowMin))
        }
    }

    fun onDismissAlert() {
        advanceAlertQueue()
        refresh(checkForAlerts = false)
    }

    fun onViewAlertSlot() {
        val targetId = activeAlert?.id
        advanceAlertQueue()
        if (targetId != null) {
            setActiveTab(ActiveTab.SALLES)
            flashingSlotId = targetId
            flashJob?.cancel()
            flashJob = viewModelScope.launch {
                delay(2200L)
                flashingSlotId = null
                refresh(checkForAlerts = false)
            }
            _events.tryEmit(DystopiaEvent.ScrollToSlot(targetId))
        }
        refresh(checkForAlerts = false)
    }

    fun openFromWidget(tab: ActiveTab?, day: FestivalDay?) {
        val normalizedTab = if (tab == ActiveTab.PLAN) ActiveTab.SALLES else tab
        if (!initialLoadComplete) {
            if (normalizedTab != null) pendingDeepLinkTab = normalizedTab
            if (day != null) pendingDeepLinkDay = day
        }
        if (day != null) {
            selectedDay = day
        }
        if (normalizedTab != null) {
            prefs = prefs.copy(activeTab = normalizedTab)
            val snapshot = prefs
            viewModelScope.launch { repository.savePrefs(snapshot) }
        }
        refresh(checkForAlerts = false)
    }

    fun setActiveTab(tab: ActiveTab) {
        val normalizedTab = if (tab == ActiveTab.PLAN) ActiveTab.SALLES else tab
        if (prefs.activeTab == normalizedTab) return
        prefs = prefs.copy(activeTab = normalizedTab)
        val snapshot = prefs
        viewModelScope.launch { repository.savePrefs(snapshot) }
        refresh(checkForAlerts = false)
    }

    fun toggleFavorite(slot: Slot) {
        val nextFavs = favIds.toMutableSet()
        val added = if (slot.id in nextFavs) {
            nextFavs.remove(slot.id)
            false
        } else {
            nextFavs.add(slot.id)
            true
        }
        favIds = nextFavs
        val snapshot = favIds
        viewModelScope.launch {
            repository.saveFavIds(snapshot)
            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
        }
        val msg = if (added) {
            appContext.getString(R.string.toast_added_format, slot.name)
        } else {
            appContext.getString(R.string.toast_removed_format, slot.name)
        }
        showToast(msg)
        refresh(checkForAlerts = true)
    }

    fun toggleNextBarScope() {
        val newScope = if (prefs.scope == AlertScope.FAV) AlertScope.ALL else AlertScope.FAV
        prefs = prefs.copy(scope = newScope)
        val snapshot = prefs
        viewModelScope.launch {
            repository.savePrefs(snapshot)
            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
        }
        val msg = if (newScope == AlertScope.FAV) {
            appContext.getString(R.string.toast_scope_fav)
        } else {
            appContext.getString(R.string.toast_scope_all)
        }
        showToast(msg)
        refresh(checkForAlerts = true)
    }

    fun requestScrollToNow() {
        _events.tryEmit(DystopiaEvent.ScrollToNow(smooth = true))
    }

    fun openSettings() {
        settingsOpen = true
        refresh(checkForAlerts = false)
    }

    fun closeSettings() {
        settingsOpen = false
        refresh(checkForAlerts = false)
    }

    fun setAlertsEnabled(enabled: Boolean) {
        prefs = prefs.copy(alertsEnabled = enabled)
        val snapshot = prefs
        viewModelScope.launch { repository.savePrefs(snapshot) }
        refresh(checkForAlerts = true)
    }

    fun setScope(scope: AlertScope) {
        prefs = prefs.copy(scope = scope)
        val snapshot = prefs
        viewModelScope.launch {
            repository.savePrefs(snapshot)
            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
        }
        refresh(checkForAlerts = true)
    }

    fun setLeadMinutes(minutes: Int) {
        prefs = prefs.copy(leadMinutes = minutes)
        val snapshot = prefs
        viewModelScope.launch { repository.savePrefs(snapshot) }
        refresh(checkForAlerts = true)
    }

    fun setKeepScreenOn(enabled: Boolean) {
        prefs = prefs.copy(keepScreenOn = enabled)
        val snapshot = prefs
        viewModelScope.launch { repository.savePrefs(snapshot) }
        refresh(checkForAlerts = false)
    }

    fun testAlert() {
        val nowMin = currentMinutes()
        val slot = DystopiaSchedule.nextSlot(nowMin, prefs.scope, favIds, selectedDay)
            ?: DystopiaSchedule.slotsFor(selectedDay).first()
        settingsOpen = false
        enqueueAlert(slot, nowMin)
        refresh(checkForAlerts = false)
    }

    fun updateSimTimeInput(hour: Int, minute: Int) {
        simHour = hour.coerceIn(0, 23)
        simMinute = minute.coerceIn(0, 59)
        refresh(checkForAlerts = false)
    }

    fun applySimulation(hour: Int = simHour, minute: Int = simMinute) {
        simHour = hour.coerceIn(0, 23)
        simMinute = minute.coerceIn(0, 59)
        val targetMin = DystopiaSchedule.toEventMinutes(simHour, simMinute).toDouble()
        simClock = SimClock(baseMinutes = targetMin, startedAtMillis = System.currentTimeMillis())
        alertedIds.clear()
        viewModelScope.launch { repository.saveAlertedIds(emptySet()) }
        settingsOpen = false
        refresh(checkForAlerts = true)
        _events.tryEmit(DystopiaEvent.ScrollToNow(smooth = false))
    }

    fun clearSimulation() {
        simClock = null
        alertedIds.clear()
        viewModelScope.launch { repository.saveAlertedIds(emptySet()) }
        settingsOpen = false
        refresh(checkForAlerts = true)
        _events.tryEmit(DystopiaEvent.ScrollToNow(smooth = false))
    }

    fun resetDefaultFavorites() {
        favIds = DystopiaSchedule.defaultFavIds
        val snapshot = favIds
        viewModelScope.launch {
            repository.saveFavIds(snapshot)
            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
        }
        showToast(appContext.getString(R.string.toast_reset_done))
        refresh(checkForAlerts = true)
    }

    private fun showToast(message: String) {
        toastMessage = message
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2200L)
            toastMessage = null
            refresh(checkForAlerts = false)
        }
    }
}
