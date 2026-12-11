package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CloudSyncState
import com.example.data.CloudTimetableRepository
import com.example.data.DystopiaPreferencesRepository
import com.example.data.PosterScannerRepository
import com.example.model.ActiveTab
import com.example.model.AlertScope
import com.example.model.DystopiaPrefs
import com.example.model.DystopiaSchedule
import com.example.model.EventDay
import com.example.model.EventPhase
import com.example.model.EventStage
import com.example.model.EventTemplate
import com.example.model.EventTheme
import com.example.model.LineupTextParser
import com.example.model.ScheduleBounds
import com.example.model.ScheduleMode
import com.example.model.SelectionListItem
import com.example.model.SimClock
import com.example.model.Slot
import com.example.model.StageColor
import com.example.model.TimetableEvent
import com.example.model.TimetableIcsExporter
import com.example.model.TimetableJsonCodec
import com.example.model.TimetableLibrary
import com.example.util.SetAlarmScheduler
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

sealed interface EditorModal {
    data object None : EditorModal
    data object TimetableManager : EditorModal
    data class EventMeta(val isCreating: Boolean) : EditorModal
    data class DayEditor(val day: EventDay?) : EditorModal
    data class StageEditor(val stage: EventStage?) : EditorModal
    data class SlotEditor(val slot: Slot?, val defaultStageId: String) : EditorModal
    data class BulkImport(val defaultStageId: String) : EditorModal
    data object JsonTransfer : EditorModal
    data object PosterScan : EditorModal
}

sealed interface PosterScanState {
    data object Idle : PosterScanState
    data object Scanning : PosterScanState
    data class Preview(val event: TimetableEvent) : PosterScanState
    data class Error(val message: String) : PosterScanState
}

data class DystopiaUiState(
    val library: TimetableLibrary = DystopiaSchedule.createDefaultLibrary(),
    val activeEvent: TimetableEvent = library.activeEvent,
    val selectedDay: EventDay = activeEvent.days.first(),
    val bounds: ScheduleBounds = DystopiaSchedule.boundsFor(selectedDay),
    val liveDayId: String? = null,
    val nowMin: Double = DystopiaSchedule.currentEventMinutes(selectedDay, useLocalTimezone = true),
    val phase: EventPhase = DystopiaSchedule.phaseFor(nowMin, bounds),
    val clockText: String = DystopiaSchedule.formatTime(nowMin),
    val isSimulated: Boolean = false,
    val favIds: Set<String> = DystopiaSchedule.defaultFavIdsForEvent(activeEvent),
    val prefs: DystopiaPrefs = DystopiaPrefs(),
    val onAirByStageId: Map<String, Slot?> = emptyMap(),
    val nextSlot: Slot? = null,
    val nextConcurrentCount: Int = 0,
    val selectionItems: List<SelectionListItem> = emptyList(),
    val selectionTotalMin: Int = 0,
    val selectionConflictCount: Int = 0,
    val editMode: Boolean = false,
    val searchVisible: Boolean = false,
    val searchQuery: String = "",
    val activeAlert: Slot? = null,
    val queuedAlertsCount: Int = 0,
    val settingsOpen: Boolean = false,
    val editorModal: EditorModal = EditorModal.None,
    val flashingSlotId: String? = null,
    val toastMessage: String? = null,
    val simHour: Int = 20,
    val simMinute: Int = 45,
    val cloudSyncState: CloudSyncState = CloudSyncState.Loading,
    val scanState: PosterScanState = PosterScanState.Idle,
    val lastShareCode: String? = null,
    val shareBusy: Boolean = false,
)

sealed interface DystopiaEvent {
    data class ScrollToNow(val smooth: Boolean) : DystopiaEvent
    data class ScrollToSlot(val slotId: String) : DystopiaEvent
    data class AlertTriggered(val slot: Slot, val diffMinutes: Double) : DystopiaEvent
}

class DystopiaViewModel(
    application: Application,
    private val userId: String,
) : ViewModel() {
    private val appContext = application.applicationContext
    private val repository = DystopiaPreferencesRepository(appContext)
    private val cloudRepository = CloudTimetableRepository(appContext)
    private val posterScanner = PosterScannerRepository(appContext)

    private var library: TimetableLibrary = DystopiaSchedule.createDefaultLibrary()
    private var selectedDayId: String = library.activeEvent.days.first().id
    private var favIds: Set<String> = DystopiaSchedule.defaultFavIdsForEvent(library.activeEvent)
    private var prefs: DystopiaPrefs = DystopiaPrefs()
    private var alertedIds: MutableSet<String> = mutableSetOf()
    private var simClock: SimClock? = null
    private val alertQueue: ArrayDeque<Slot> = ArrayDeque()
    private var activeAlert: Slot? = null
    private var settingsOpen: Boolean = false
    private var editorModal: EditorModal = EditorModal.None
    private var editMode: Boolean = false
    private var searchVisible: Boolean = false
    private var searchQuery: String = ""
    private var flashingSlotId: String? = null
    private var toastMessage: String? = null
    private var simHour: Int = 20
    private var simMinute: Int = 45
    private var cloudSyncState: CloudSyncState = CloudSyncState.Loading
    private var scanState: PosterScanState = PosterScanState.Idle
    private var lastShareCode: String? = null
    private var shareBusy: Boolean = false
    private var pendingDeepLinkTab: ActiveTab? = null
    private var pendingDeepLinkDayId: String? = null
    private var initialLoadComplete: Boolean = false
    private var cloudHydratedOnce: Boolean = false

    private var toastJob: Job? = null
    private var flashJob: Job? = null
    private var scanJob: Job? = null

    private val _uiState = MutableStateFlow(computeState(currentMinutes()))
    val uiState: StateFlow<DystopiaUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DystopiaEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<DystopiaEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val stored = repository.storedData.first()
            library = stored.library
            favIds = stored.favIds
            prefs = stored.prefs
            alertedIds = stored.alertedIds.toMutableSet()

            val activeEvent = library.activeEvent
            val deepLinkDayId = pendingDeepLinkDayId
            selectedDayId = if (deepLinkDayId != null && activeEvent.days.any { it.id == deepLinkDayId }) {
                pendingDeepLinkDayId = null
                deepLinkDayId
            } else {
                DystopiaSchedule.defaultDayFor(activeEvent, prefs.useLocalTimezone).id
            }

            val deepLinkTab = pendingDeepLinkTab
            if (deepLinkTab != null) {
                prefs = prefs.copy(activeTab = deepLinkTab)
                pendingDeepLinkTab = null
                repository.savePrefs(prefs)
            }
            initialLoadComplete = true
            rescheduleBackgroundAlarms()
            refresh(checkForAlerts = true)

            val day = currentDay()
            val bounds = DystopiaSchedule.boundsFor(day)
            val n0 = currentMinutes(day)
            if (n0 >= bounds.openMin && n0 < bounds.closeMin) {
                _events.tryEmit(DystopiaEvent.ScrollToNow(smooth = false))
            }

            // Migrate existing device library to cloud if this user has no cloud events yet
            cloudRepository.migrateLocalLibraryIfEmpty(
                userId = userId,
                localLibrary = library,
                localFavIds = favIds,
                localPrefs = prefs,
            ).onFailure { err ->
                cloudSyncState = CloudSyncState.Error(err.message ?: "Erreur de migration cloud")
                refresh(checkForAlerts = false)
            }

            // Real-time cloud events listener
            launch {
                cloudRepository.observeUserEvents(userId).collect { result ->
                    result.onSuccess { remoteEvents ->
                        cloudSyncState = CloudSyncState.Synced
                        if (remoteEvents.isNotEmpty()) {
                            val nextActiveId = if (remoteEvents.any { it.id == library.activeEventId }) {
                                library.activeEventId
                            } else {
                                remoteEvents.first().id
                            }
                            library = TimetableLibrary(events = remoteEvents, activeEventId = nextActiveId)
                            val known = DystopiaSchedule.knownIdsForLibrary(library)
                            if (cloudHydratedOnce) {
                                favIds = favIds.filter { it in known }.toSet()
                            } else {
                                cloudHydratedOnce = true
                            }
                            val active = library.activeEvent
                            if (active.days.none { it.id == selectedDayId }) {
                                selectedDayId = DystopiaSchedule.defaultDayFor(active, prefs.useLocalTimezone).id
                            }
                            repository.saveLibrary(library)
                            repository.saveFavIds(favIds)
                            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
                            rescheduleBackgroundAlarms()
                        }
                        refresh(checkForAlerts = false)
                    }.onFailure { err ->
                        cloudSyncState = CloudSyncState.Error(err.message ?: "Synchronisation indisponible")
                        refresh(checkForAlerts = false)
                    }
                }
            }

            // Real-time cloud preferences listener
            launch {
                cloudRepository.observeUserPreferences(userId).collect { result ->
                    result.onSuccess { remotePrefs ->
                        if (remotePrefs != null) {
                            val known = DystopiaSchedule.knownIdsForLibrary(library)
                            favIds = remotePrefs.favIds.filter { it in known }.toSet()
                            val targetEventId = if (
                                remotePrefs.activeEventId.isNotBlank() &&
                                library.events.any { it.id == remotePrefs.activeEventId }
                            ) {
                                remotePrefs.activeEventId
                            } else {
                                library.activeEventId
                            }
                            if (targetEventId != library.activeEventId) {
                                library = library.copy(activeEventId = targetEventId)
                                val active = library.activeEvent
                                if (active.days.none { it.id == selectedDayId }) {
                                    selectedDayId = DystopiaSchedule.defaultDayFor(active, remotePrefs.useLocalTimezone).id
                                }
                                repository.saveLibrary(library)
                            }
                            prefs = prefs.copy(
                                alertsEnabled = remotePrefs.alertsEnabled,
                                scope = remotePrefs.scope,
                                leadMinutes = remotePrefs.leadMinutes,
                                useLocalTimezone = remotePrefs.useLocalTimezone,
                                keepScreenOn = remotePrefs.keepScreenOn,
                            )
                            repository.saveFavIds(favIds)
                            repository.savePrefs(prefs)
                            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
                            rescheduleBackgroundAlarms()
                            refresh(checkForAlerts = false)
                        }
                    }.onFailure { err ->
                        cloudSyncState = CloudSyncState.Error(err.message ?: "Préférences cloud indisponibles")
                        refresh(checkForAlerts = false)
                    }
                }
            }

            while (isActive) {
                delay(1000L)
                refresh(checkForAlerts = true)
            }
        }
    }

    private fun currentEvent(): TimetableEvent = library.activeEvent

    private fun currentDay(): EventDay = currentEvent().dayById(selectedDayId)

    private fun currentMinutes(day: EventDay = currentDay()): Double =
        simClock?.currentMinutes() ?: DystopiaSchedule.currentEventMinutes(day, prefs.useLocalTimezone)

    private fun activeLiveDayId(event: TimetableEvent): String? {
        if (simClock != null) {
            val simMin = simClock!!.currentMinutes()
            val day = currentDay()
            return if (DystopiaSchedule.phaseFor(simMin, day) == EventPhase.LIVE) day.id else null
        }
        return event.days.firstOrNull { day ->
            DystopiaSchedule.phaseFor(
                DystopiaSchedule.currentEventMinutes(day, prefs.useLocalTimezone),
                day,
            ) == EventPhase.LIVE
        }?.id
    }

    private fun computeState(nowMin: Double): DystopiaUiState {
        val event = currentEvent()
        val day = event.dayById(selectedDayId)
        selectedDayId = day.id
        val bounds = DystopiaSchedule.boundsFor(day)
        val phase = DystopiaSchedule.phaseFor(nowMin, bounds)

        val onAirByStageId = day.stages.associate { stage ->
            stage.id to day.slots.firstOrNull {
                it.stageId == stage.id && nowMin >= it.startMin && nowMin < it.endMin
            }
        }

        val pool = DystopiaSchedule.poolFor(prefs.scope, favIds, day)
        val next = DystopiaSchedule.nextSlot(nowMin, prefs.scope, favIds, day)
        val sameStartCount = if (next != null) {
            pool.count { it.startMin == next.startMin && it.id != next.id }
        } else {
            0
        }

        val selectedDaySlots = day.slots.filter { it.id in favIds }
        val conflictIds = DystopiaSchedule.findConflictingSlotIds(selectedDaySlots)
        val totalSelectedMin = selectedDaySlots.sumOf { it.durationMin }

        return DystopiaUiState(
            library = library,
            activeEvent = event,
            selectedDay = day,
            bounds = bounds,
            liveDayId = activeLiveDayId(event),
            nowMin = nowMin,
            phase = phase,
            clockText = DystopiaSchedule.formatTime(nowMin),
            isSimulated = simClock != null,
            favIds = favIds,
            prefs = prefs,
            onAirByStageId = onAirByStageId,
            nextSlot = next,
            nextConcurrentCount = sameStartCount,
            selectionItems = DystopiaSchedule.buildSelectionItems(favIds, nowMin, day),
            selectionTotalMin = totalSelectedMin,
            selectionConflictCount = conflictIds.size,
            editMode = editMode,
            searchVisible = searchVisible,
            searchQuery = searchQuery,
            activeAlert = activeAlert,
            queuedAlertsCount = alertQueue.size,
            settingsOpen = settingsOpen,
            editorModal = editorModal,
            flashingSlotId = flashingSlotId,
            toastMessage = toastMessage,
            simHour = simHour,
            simMinute = simMinute,
            cloudSyncState = cloudSyncState,
            scanState = scanState,
            lastShareCode = lastShareCode,
            shareBusy = shareBusy,
        )
    }

    private fun rescheduleBackgroundAlarms() {
        SetAlarmScheduler.rescheduleForEvent(
            context = appContext,
            event = currentEvent(),
            favIds = favIds,
            prefs = prefs,
        )
    }

    fun refreshNow() {
        refresh(checkForAlerts = true)
    }

    fun selectDay(dayId: String) {
        if (selectedDayId == dayId) return
        val day = currentEvent().days.firstOrNull { it.id == dayId } ?: return
        selectedDayId = day.id
        refresh(checkForAlerts = false)
        val bounds = DystopiaSchedule.boundsFor(day)
        val n = currentMinutes(day)
        if (n >= bounds.openMin && n < bounds.closeMin) {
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

    private fun persistLibraryAndRefresh(
        nextLibrary: TimetableLibrary,
        nextFavs: Set<String> = favIds,
        syncWidgets: Boolean = true,
        changedEvents: List<TimetableEvent> = emptyList(),
        deletedEventId: String? = null,
        syncPrefsToCloud: Boolean = true,
    ) {
        library = nextLibrary
        val known = DystopiaSchedule.knownIdsForLibrary(library)
        favIds = nextFavs.filter { it in known }.toSet()
        val libSnap = library
        val favSnap = favIds
        val prefsSnap = prefs
        rescheduleBackgroundAlarms()
        viewModelScope.launch {
            repository.saveLibrary(libSnap)
            repository.saveFavIds(favSnap)
            if (syncWidgets) {
                DystopiaWidgetCoordinator.requestUpdateAll(appContext)
            }
            if (deletedEventId != null) {
                cloudRepository.deleteEvent(userId, deletedEventId).onFailure { err ->
                    cloudSyncState = CloudSyncState.Error(err.message ?: "Erreur suppression cloud")
                    refresh(checkForAlerts = false)
                }
            }
            changedEvents.forEach { evt ->
                cloudRepository.saveEvent(userId, evt).onFailure { err ->
                    cloudSyncState = CloudSyncState.Error(err.message ?: "Erreur sauvegarde cloud")
                    refresh(checkForAlerts = false)
                }
            }
            if (syncPrefsToCloud) {
                cloudRepository.savePreferences(
                    userId = userId,
                    activeEventId = libSnap.activeEventId,
                    favIds = favSnap,
                    prefs = prefsSnap,
                ).onFailure { err ->
                    cloudSyncState = CloudSyncState.Error(err.message ?: "Erreur préférences cloud")
                    refresh(checkForAlerts = false)
                }
            }
        }
        refresh(checkForAlerts = false)
    }

    private fun syncPrefsOnlyToCloud() {
        val activeId = library.activeEventId
        val favSnap = favIds
        val prefsSnap = prefs
        rescheduleBackgroundAlarms()
        viewModelScope.launch {
            cloudRepository.savePreferences(
                userId = userId,
                activeEventId = activeId,
                favIds = favSnap,
                prefs = prefsSnap,
            ).onFailure { err ->
                cloudSyncState = CloudSyncState.Error(err.message ?: "Erreur préférences cloud")
                refresh(checkForAlerts = false)
            }
        }
    }

    private fun updateActiveEvent(transform: (TimetableEvent) -> TimetableEvent) {
        val updated = transform(currentEvent())
        val nextEvents = library.events.map { if (it.id == updated.id) updated else it }
        persistLibraryAndRefresh(
            nextLibrary = library.copy(events = nextEvents),
            changedEvents = listOf(updated),
            syncPrefsToCloud = false,
        )
    }

    private fun updateSelectedDay(transform: (EventDay) -> EventDay) {
        val day = currentDay()
        val updatedDay = transform(day)
        updateActiveEvent { evt ->
            evt.copy(days = evt.days.map { if (it.id == day.id) updatedDay else it })
        }
    }

    // --- Edit Mode & Search ---

    fun toggleEditMode() {
        editMode = !editMode
        if (editMode) {
            setActiveTab(ActiveTab.SALLES)
        }
        refresh(checkForAlerts = false)
    }

    fun setEditMode(enabled: Boolean) {
        editMode = enabled
        refresh(checkForAlerts = false)
    }

    fun toggleSearch() {
        searchVisible = !searchVisible
        if (!searchVisible) searchQuery = ""
        refresh(checkForAlerts = false)
    }

    fun setSearchQuery(query: String) {
        searchQuery = query
        refresh(checkForAlerts = false)
    }

    fun openEditor(modal: EditorModal) {
        editorModal = modal
        settingsOpen = false
        if (modal is EditorModal.JsonTransfer) {
            lastShareCode = null
        }
        if (modal is EditorModal.PosterScan) {
            scanState = PosterScanState.Idle
        }
        refresh(checkForAlerts = false)
    }

    fun closeEditor() {
        scanJob?.cancel()
        editorModal = EditorModal.None
        scanState = PosterScanState.Idle
        refresh(checkForAlerts = false)
    }

    // --- AI Poster / Photo Scanner ---

    fun openPosterScan() {
        openEditor(EditorModal.PosterScan)
    }

    fun scanPosterUri(imageUri: Uri) {
        scanJob?.cancel()
        scanState = PosterScanState.Scanning
        editorModal = EditorModal.PosterScan
        refresh(checkForAlerts = false)

        scanJob = viewModelScope.launch {
            val result = posterScanner.scanPoster(imageUri)
            result.onSuccess { scanned ->
                scanState = PosterScanState.Preview(scanned)
            }.onFailure { err ->
                scanState = PosterScanState.Error(
                    err.message?.takeIf { it.isNotBlank() }
                        ?: appContext.getString(R.string.scan_error_generic),
                )
            }
            refresh(checkForAlerts = false)
        }
    }

    fun confirmScannedEvent(editedEvent: TimetableEvent) {
        val cleanTitle = editedEvent.title.trim().ifBlank { "Programme scanné" }
        val cleanEvent = editedEvent.copy(title = cleanTitle)
        val addedFavs = DystopiaSchedule.defaultFavIdsForEvent(cleanEvent)
        selectedDayId = cleanEvent.days.first().id
        editMode = true
        scanState = PosterScanState.Idle
        editorModal = EditorModal.None
        persistLibraryAndRefresh(
            nextLibrary = library.copy(
                events = library.events + cleanEvent,
                activeEventId = cleanEvent.id,
            ),
            nextFavs = favIds + addedFavs,
            changedEvents = listOf(cleanEvent),
        )
        showToast(appContext.getString(R.string.toast_event_created_format, cleanEvent.title))
    }

    // --- Event / Timetable CRUD ---

    fun selectEvent(eventId: String) {
        val target = library.events.firstOrNull { it.id == eventId } ?: return
        val nextLib = library.copy(activeEventId = target.id)
        selectedDayId = DystopiaSchedule.defaultDayFor(target, prefs.useLocalTimezone).id
        persistLibraryAndRefresh(nextLibrary = nextLib)
        editorModal = EditorModal.None
        showToast(appContext.getString(R.string.toast_event_switched_format, target.title))
        refresh(checkForAlerts = false)
    }

    fun createNewEvent(
        title: String,
        subtitle: String,
        stageCount: Int,
        nightCount: Int,
        year: Int,
        month: Int,
        dayOfMonth: Int,
        scheduleMode: ScheduleMode = ScheduleMode.OVERNIGHT,
        theme: EventTheme = EventTheme.FOREST_LIME,
        template: EventTemplate = EventTemplate.BLANK,
    ) {
        val newEvent = DystopiaSchedule.createBlankEvent(
            title = title,
            subtitle = subtitle,
            stageCount = stageCount,
            nightCount = nightCount,
            baseYear = year,
            baseMonth = month,
            baseDay = dayOfMonth,
            scheduleMode = scheduleMode,
            theme = theme,
            template = template,
        )
        val templateFavs = DystopiaSchedule.defaultFavIdsForEvent(newEvent)
        val nextLib = library.copy(
            events = library.events + newEvent,
            activeEventId = newEvent.id,
        )
        selectedDayId = newEvent.days.first().id
        editMode = true
        editorModal = EditorModal.None
        persistLibraryAndRefresh(
            nextLibrary = nextLib,
            nextFavs = favIds + templateFavs,
            changedEvents = listOf(newEvent),
        )
        showToast(appContext.getString(R.string.toast_event_created_format, newEvent.title))
    }

    fun updateActiveEventMeta(
        title: String,
        subtitle: String,
        rulesNote: String,
        theme: EventTheme = currentEvent().theme,
        scheduleMode: ScheduleMode = currentEvent().scheduleMode,
    ) {
        val cleanTitle = title.trim().ifBlank { currentEvent().title }
        updateActiveEvent { evt ->
            val updatedDays = if (evt.scheduleMode != scheduleMode) {
                evt.days.map { day -> DystopiaSchedule.reindexDayScheduleMode(day, scheduleMode) }
            } else {
                evt.days
            }
            evt.copy(
                title = cleanTitle,
                subtitle = subtitle.trim(),
                rulesNote = rulesNote.trim(),
                theme = theme,
                scheduleMode = scheduleMode,
                days = updatedDays,
            )
        }
        editorModal = EditorModal.None
        showToast(appContext.getString(R.string.toast_saved))
    }

    fun duplicateActiveEvent() {
        val src = currentEvent()
        val copiedDays = src.days.map { day ->
            val newDayId = DystopiaSchedule.newId("day")
            val stageIdMap = day.stages.associate { it.id to DystopiaSchedule.newId("stg") }
            val newStages = day.stages.map { it.copy(id = stageIdMap.getValue(it.id)) }
            val stageMap = newStages.associateBy { it.id }
            val newSlots = day.slots.map { slot ->
                val newStageId = stageIdMap[slot.stageId] ?: newStages.first().id
                val st = stageMap.getValue(newStageId)
                slot.copy(
                    id = DystopiaSchedule.newSlotId(newDayId, newStageId, slot.startMin),
                    dayId = newDayId,
                    stageId = newStageId,
                    stageName = st.name,
                    stageColor = st.color,
                )
            }
            day.copy(id = newDayId, stages = newStages, slots = newSlots)
        }
        val copy = src.copy(
            id = DystopiaSchedule.newId("evt"),
            title = "${src.title} (copie)",
            days = copiedDays,
        )
        val nextFavs = favIds + DystopiaSchedule.defaultFavIdsForEvent(copy)
        selectedDayId = copy.days.first().id
        editorModal = EditorModal.None
        persistLibraryAndRefresh(
            nextLibrary = library.copy(events = library.events + copy, activeEventId = copy.id),
            nextFavs = nextFavs,
            changedEvents = listOf(copy),
        )
        showToast(appContext.getString(R.string.toast_event_created_format, copy.title))
    }

    fun deleteEvent(eventId: String) {
        val remaining = library.events.filterNot { it.id == eventId }
        val createdFallback = if (remaining.isEmpty()) {
            DystopiaSchedule.createBlankEvent(title = "Mon Événement")
        } else {
            null
        }
        val nextEvents = remaining.ifEmpty { listOfNotNull(createdFallback) }
        val nextActive = if (library.activeEventId == eventId) nextEvents.first() else library.activeEvent
        selectedDayId = DystopiaSchedule.defaultDayFor(nextActive, prefs.useLocalTimezone).id
        persistLibraryAndRefresh(
            nextLibrary = TimetableLibrary(events = nextEvents, activeEventId = nextActive.id),
            changedEvents = listOfNotNull(createdFallback),
            deletedEventId = eventId,
        )
        showToast(appContext.getString(R.string.toast_event_deleted))
    }

    fun exportActiveEventJson(): String =
        TimetableJsonCodec.encodeEvent(currentEvent(), pretty = true)

    fun exportActiveDayIcs(selectedOnly: Boolean): String =
        TimetableIcsExporter.exportDayToIcs(
            event = currentEvent(),
            day = currentDay(),
            favIds = if (selectedOnly) favIds else null,
            useLocalTimezone = prefs.useLocalTimezone,
        )

    fun suggestedJsonFilename(): String =
        "${sanitizeFilename(currentEvent().title)}.json"

    fun suggestedIcsFilename(selectedOnly: Boolean): String {
        val prefix = sanitizeFilename("${currentEvent().title}-${currentDay().shortLabel}")
        return if (selectedOnly) "$prefix-selection.ics" else "$prefix.ics"
    }

    private fun sanitizeFilename(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "timetable" }

    fun importEventsFromJson(rawJson: String): Int {
        val parsed = TimetableJsonCodec.decodeImportedEvents(rawJson)
        if (parsed.isEmpty()) return 0
        val imported = parsed.map { evt ->
            val newEvtId = DystopiaSchedule.newId("evt")
            val newDays = evt.days.map { day ->
                val newDayId = DystopiaSchedule.newId("day")
                val stageIdMap = day.stages.associate { it.id to DystopiaSchedule.newId("stg") }
                val newStages = day.stages.map { it.copy(id = stageIdMap.getValue(it.id)) }
                val stageMap = newStages.associateBy { it.id }
                val newSlots = day.slots.map { slot ->
                    val sid = stageIdMap[slot.stageId] ?: newStages.first().id
                    val st = stageMap.getValue(sid)
                    slot.copy(
                        id = DystopiaSchedule.newSlotId(newDayId, sid, slot.startMin),
                        dayId = newDayId,
                        stageId = sid,
                        stageName = st.name,
                        stageColor = st.color,
                    )
                }
                day.copy(id = newDayId, stages = newStages, slots = newSlots)
            }
            evt.copy(id = newEvtId, days = newDays)
        }
        val firstImported = imported.first()
        val importedFavs = imported.flatMap { DystopiaSchedule.defaultFavIdsForEvent(it) }.toSet()
        selectedDayId = firstImported.days.first().id
        editorModal = EditorModal.None
        persistLibraryAndRefresh(
            nextLibrary = TimetableLibrary(
                events = library.events + imported,
                activeEventId = firstImported.id,
            ),
            nextFavs = favIds + importedFavs,
            changedEvents = imported,
        )
        showToast(appContext.getString(R.string.toast_import_success_format, imported.size))
        return imported.size
    }

    // --- Cloud Share Codes ---

    fun publishActiveEventShareCode(ownerName: String) {
        if (shareBusy) return
        shareBusy = true
        lastShareCode = null
        refresh(checkForAlerts = false)
        viewModelScope.launch {
            val result = cloudRepository.publishSharedTimetable(
                ownerId = userId,
                ownerName = ownerName.ifBlank { "Utilisateur" },
                event = currentEvent(),
            )
            shareBusy = false
            result.onSuccess { code ->
                lastShareCode = code
                showToast(appContext.getString(R.string.toast_share_code_created_format, code))
            }.onFailure { err ->
                showToast(err.message ?: appContext.getString(R.string.toast_share_error))
            }
            refresh(checkForAlerts = false)
        }
    }

    fun importFromShareCode(code: String) {
        if (shareBusy) return
        val cleanCode = code.trim().uppercase()
        if (cleanCode.isEmpty()) return
        shareBusy = true
        refresh(checkForAlerts = false)
        viewModelScope.launch {
            val result = cloudRepository.fetchSharedTimetable(cleanCode)
            shareBusy = false
            result.onSuccess { importedEvent ->
                val importedFavs = DystopiaSchedule.defaultFavIdsForEvent(importedEvent)
                selectedDayId = importedEvent.days.first().id
                editorModal = EditorModal.None
                persistLibraryAndRefresh(
                    nextLibrary = library.copy(
                        events = library.events + importedEvent,
                        activeEventId = importedEvent.id,
                    ),
                    nextFavs = favIds + importedFavs,
                    changedEvents = listOf(importedEvent),
                )
                showToast(appContext.getString(R.string.toast_event_created_format, importedEvent.title))
            }.onFailure { err ->
                showToast(err.message ?: appContext.getString(R.string.toast_share_not_found))
                refresh(checkForAlerts = false)
            }
        }
    }

    // --- Day / Night CRUD ---

    fun saveDay(
        existingDayId: String?,
        year: Int,
        month: Int,
        dayOfMonth: Int,
        customTitle: String,
        customShort: String,
        scheduleMode: ScheduleMode = currentDay().scheduleMode,
    ) {
        val m = month.coerceIn(1, 12)
        val d = dayOfMonth.coerceIn(1, 31)
        val y = year.coerceIn(2020, 2100)
        val title = customTitle.trim().ifBlank { DystopiaSchedule.formatDateTitle(y, m, d) }
        val shortLabel = customShort.trim().ifBlank { DystopiaSchedule.formatDateShort(y, m, d) }

        if (existingDayId == null) {
            val newDayId = DystopiaSchedule.newId("day")
            val clonedStages = currentDay().stages.map { st ->
                st.copy(id = DystopiaSchedule.newId("stg"))
            }.ifEmpty {
                listOf(EventStage(id = DystopiaSchedule.newId("stg"), name = "Scène principale"))
            }
            val newDay = EventDay(
                id = newDayId,
                title = title,
                shortLabel = shortLabel,
                year = y,
                month = m,
                dayOfMonth = d,
                stages = clonedStages,
                slots = emptyList(),
                scheduleMode = scheduleMode,
            )
            updateActiveEvent { evt ->
                val sortedDays = (evt.days + newDay).sortedBy { it.year * 10000 + it.month * 100 + it.dayOfMonth }
                evt.copy(days = sortedDays)
            }
            selectedDayId = newDayId
            refresh(checkForAlerts = false)
            showToast(appContext.getString(R.string.toast_day_added_format, shortLabel))
        } else {
            updateActiveEvent { evt ->
                val updatedDays = evt.days.map { day ->
                    if (day.id == existingDayId) {
                        val baseUpdated = day.copy(
                            title = title,
                            shortLabel = shortLabel,
                            year = y,
                            month = m,
                            dayOfMonth = d,
                        )
                        DystopiaSchedule.reindexDayScheduleMode(baseUpdated, scheduleMode)
                    } else {
                        day
                    }
                }.sortedBy { it.year * 10000 + it.month * 100 + it.dayOfMonth }
                evt.copy(days = updatedDays)
            }
            showToast(appContext.getString(R.string.toast_saved))
        }
        editorModal = EditorModal.None
    }

    fun deleteDay(dayId: String) {
        val evt = currentEvent()
        if (evt.days.size <= 1) {
            showToast(appContext.getString(R.string.toast_cannot_delete_last_day))
            return
        }
        val nextDays = evt.days.filterNot { it.id == dayId }
        if (selectedDayId == dayId) {
            selectedDayId = nextDays.first().id
        }
        updateActiveEvent { it.copy(days = nextDays) }
        editorModal = EditorModal.None
        showToast(appContext.getString(R.string.toast_day_deleted))
    }

    // --- Stage CRUD ---

    fun saveStage(existingStageId: String?, name: String, color: StageColor) {
        val cleanName = name.trim().ifBlank { "Scène" }
        if (existingStageId == null) {
            val newStage = EventStage(
                id = DystopiaSchedule.newId("stg"),
                name = cleanName,
                color = color,
            )
            updateSelectedDay { day -> day.copy(stages = day.stages + newStage) }
            showToast(appContext.getString(R.string.toast_stage_added_format, cleanName))
        } else {
            updateSelectedDay { day ->
                val updatedStages = day.stages.map {
                    if (it.id == existingStageId) it.copy(name = cleanName, color = color) else it
                }
                val updatedSlots = day.slots.map { slot ->
                    if (slot.stageId == existingStageId) {
                        slot.copy(stageName = cleanName, stageColor = color)
                    } else {
                        slot
                    }
                }
                day.copy(stages = updatedStages, slots = updatedSlots)
            }
            showToast(appContext.getString(R.string.toast_saved))
        }
        editorModal = EditorModal.None
    }

    fun moveStage(stageId: String, delta: Int) {
        val day = currentDay()
        val idx = day.stages.indexOfFirst { it.id == stageId }
        val target = idx + delta
        if (idx < 0 || target !in day.stages.indices) return
        val mutable = day.stages.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        updateSelectedDay { it.copy(stages = mutable) }
    }

    fun deleteStage(stageId: String) {
        val day = currentDay()
        if (day.stages.size <= 1) {
            showToast(appContext.getString(R.string.toast_cannot_delete_last_stage))
            return
        }
        updateSelectedDay { d ->
            d.copy(
                stages = d.stages.filterNot { it.id == stageId },
                slots = d.slots.filterNot { it.stageId == stageId },
            )
        }
        editorModal = EditorModal.None
        showToast(appContext.getString(R.string.toast_stage_deleted))
    }

    // --- Slot CRUD ---

    fun saveSlot(
        existingSlotId: String?,
        stageId: String,
        name: String,
        startHhmm: String,
        endHhmm: String,
        sub: String,
        addToFavorites: Boolean,
    ) {
        val day = currentDay()
        val stage = day.stageById(stageId) ?: day.stages.first()
        val cleanName = name.trim().ifBlank { return }
        val (startMin, endMin) = DystopiaSchedule.toSlotMinutes(startHhmm, endHhmm, day.scheduleMode)

        if (existingSlotId == null) {
            val newSlot = Slot(
                id = DystopiaSchedule.newSlotId(day.id, stage.id, startMin),
                dayId = day.id,
                stageId = stage.id,
                stageName = stage.name,
                startMin = startMin,
                endMin = endMin,
                name = cleanName,
                sub = sub.trim(),
                stageColor = stage.color,
            )
            val nextFavs = if (addToFavorites) favIds + newSlot.id else favIds
            val updatedDay = day.copy(slots = (day.slots + newSlot).sortedBy { it.startMin })
            val updatedEvt = currentEvent().copy(
                days = currentEvent().days.map { if (it.id == day.id) updatedDay else it },
            )
            persistLibraryAndRefresh(
                nextLibrary = library.copy(events = library.events.map { if (it.id == updatedEvt.id) updatedEvt else it }),
                nextFavs = nextFavs,
                changedEvents = listOf(updatedEvt),
            )
            showToast(appContext.getString(R.string.toast_slot_added_format, cleanName))
        } else {
            val updatedSlots = day.slots.map { sl ->
                if (sl.id == existingSlotId) {
                    sl.copy(
                        stageId = stage.id,
                        stageName = stage.name,
                        startMin = startMin,
                        endMin = endMin,
                        name = cleanName,
                        sub = sub.trim(),
                        stageColor = stage.color,
                    )
                } else {
                    sl
                }
            }.sortedBy { it.startMin }
            val nextFavs = if (addToFavorites) favIds + existingSlotId else favIds - existingSlotId
            val updatedDay = day.copy(slots = updatedSlots)
            val updatedEvt = currentEvent().copy(
                days = currentEvent().days.map { if (it.id == day.id) updatedDay else it },
            )
            persistLibraryAndRefresh(
                nextLibrary = library.copy(events = library.events.map { if (it.id == updatedEvt.id) updatedEvt else it }),
                nextFavs = nextFavs,
                changedEvents = listOf(updatedEvt),
            )
            showToast(appContext.getString(R.string.toast_saved))
        }
        editorModal = EditorModal.None
    }

    fun deleteSlot(slotId: String) {
        updateSelectedDay { day ->
            day.copy(slots = day.slots.filterNot { it.id == slotId })
        }
        editorModal = EditorModal.None
        showToast(appContext.getString(R.string.toast_slot_deleted))
    }

    fun bulkImportSlots(rawText: String, stageId: String, addToFavorites: Boolean): Int {
        val day = currentDay()
        val stage = day.stageById(stageId) ?: day.stages.first()
        val parsed = LineupTextParser.parse(rawText, day.id, stage, day.scheduleMode)
        if (parsed.isEmpty()) return 0

        val nextFavs = if (addToFavorites) favIds + parsed.map { it.id } else favIds
        val updatedDay = day.copy(slots = (day.slots + parsed).sortedBy { it.startMin })
        val updatedEvt = currentEvent().copy(
            days = currentEvent().days.map { if (it.id == day.id) updatedDay else it },
        )
        persistLibraryAndRefresh(
            nextLibrary = library.copy(events = library.events.map { if (it.id == updatedEvt.id) updatedEvt else it }),
            nextFavs = nextFavs,
            changedEvents = listOf(updatedEvt),
        )
        editorModal = EditorModal.None
        showToast(appContext.getString(R.string.toast_bulk_added_format, parsed.size))
        return parsed.size
    }

    // --- Alerts, Favorites, Navigation & Settings ---

    private fun checkAlerts(nowMin: Double) {
        if (!prefs.alertsEnabled) return
        val day = currentDay()
        val pool = DystopiaSchedule.poolFor(prefs.scope, favIds, day)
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

    fun openFromWidget(tab: ActiveTab?, dayId: String?) {
        if (!initialLoadComplete) {
            if (tab != null) pendingDeepLinkTab = tab
            if (dayId != null) pendingDeepLinkDayId = dayId
        }
        if (dayId != null && currentEvent().days.any { it.id == dayId }) {
            selectedDayId = dayId
        }
        if (tab != null) {
            prefs = prefs.copy(activeTab = tab)
            val snapshot = prefs
            viewModelScope.launch { repository.savePrefs(snapshot) }
        }
        refresh(checkForAlerts = false)
    }

    fun setActiveTab(tab: ActiveTab) {
        if (prefs.activeTab == tab) return
        prefs = prefs.copy(activeTab = tab)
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
        syncPrefsOnlyToCloud()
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
        syncPrefsOnlyToCloud()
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
        syncPrefsOnlyToCloud()
        refresh(checkForAlerts = true)
    }

    fun setScope(scope: AlertScope) {
        prefs = prefs.copy(scope = scope)
        val snapshot = prefs
        viewModelScope.launch {
            repository.savePrefs(snapshot)
            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
        }
        syncPrefsOnlyToCloud()
        refresh(checkForAlerts = true)
    }

    fun setLeadMinutes(minutes: Int) {
        prefs = prefs.copy(leadMinutes = minutes)
        val snapshot = prefs
        viewModelScope.launch { repository.savePrefs(snapshot) }
        syncPrefsOnlyToCloud()
        refresh(checkForAlerts = true)
    }

    fun setKeepScreenOn(enabled: Boolean) {
        prefs = prefs.copy(keepScreenOn = enabled)
        val snapshot = prefs
        viewModelScope.launch { repository.savePrefs(snapshot) }
        syncPrefsOnlyToCloud()
        refresh(checkForAlerts = false)
    }

    fun setUseLocalTimezone(useLocal: Boolean) {
        prefs = prefs.copy(useLocalTimezone = useLocal)
        val snapshot = prefs
        viewModelScope.launch {
            repository.savePrefs(snapshot)
            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
        }
        syncPrefsOnlyToCloud()
        refresh(checkForAlerts = true)
    }

    fun testAlert() {
        val nowMin = currentMinutes()
        val day = currentDay()
        val slot = DystopiaSchedule.nextSlot(nowMin, prefs.scope, favIds, day)
            ?: day.slots.firstOrNull()
        if (slot == null) {
            showToast(appContext.getString(R.string.toast_no_slots_for_alert))
            return
        }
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
        val targetMin = DystopiaSchedule.toEventMinutes(simHour, simMinute, currentDay().scheduleMode).toDouble()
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

    fun selectAllInCurrentDay() {
        val day = currentDay()
        val nextFavs = favIds + day.slots.map { it.id }
        favIds = nextFavs
        viewModelScope.launch {
            repository.saveFavIds(nextFavs)
            DystopiaWidgetCoordinator.requestUpdateAll(appContext)
        }
        syncPrefsOnlyToCloud()
        showToast(appContext.getString(R.string.toast_reset_done))
        refresh(checkForAlerts = true)
    }

    fun getSelectionShareText(): String =
        DystopiaSchedule.formatSelectionShareText(currentEvent(), currentDay(), favIds)

    fun notifyMessage(message: String) {
        showToast(message)
        refresh(checkForAlerts = false)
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
