package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.WidgetDeepLinkRequest
import com.example.model.ActiveTab
import com.example.model.SelectionListItem
import com.example.ui.components.AlertOverlayDialog
import com.example.ui.components.BottomNextArtistBar
import com.example.ui.components.BulkImportDialog
import com.example.ui.components.DayEditorDialog
import com.example.ui.components.EventMetaDialog
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.HeroSection
import com.example.ui.components.JsonTransferDialog
import com.example.ui.components.PosterScanDialog
import com.example.ui.components.SelectionEmptyState
import com.example.ui.components.SelectionListItemRow
import com.example.ui.components.SelectionSummaryHeader
import com.example.ui.components.SettingsOverlayDialog
import com.example.ui.components.SlotEditorDialog
import com.example.ui.components.StageEditorDialog
import com.example.ui.components.StickyStageHeaders
import com.example.ui.components.StickyToolBar
import com.example.ui.components.TimelineView
import com.example.ui.components.TimetableManagerDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalEventPalette
import com.example.util.AlertHelper
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DystopiaScreen(
    widgetDeepLinkRequest: WidgetDeepLinkRequest? = null,
    onConsumeWidgetDeepLinkRequest: () -> Unit = {},
    userDisplayName: String,
    userEmail: String?,
    onSignOut: () -> Unit,
    viewModel: DystopiaViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalEventPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()

    LaunchedEffect(widgetDeepLinkRequest) {
        val request = widgetDeepLinkRequest ?: return@LaunchedEffect
        viewModel.openFromWidget(request.tab, request.dayId)
        onConsumeWidgetDeepLinkRequest()
    }

    var notifGranted by remember { mutableStateOf(AlertHelper.hasNotificationPermission(context)) }
    var notifDeniedBefore by remember { mutableStateOf(false) }
    var pendingIcsSelectedOnly by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted || AlertHelper.hasNotificationPermission(context)
        if (!notifGranted) notifDeniedBefore = true
    }

    val fileSavedMsg = stringResource(R.string.toast_file_saved)
    val fileErrorMsg = stringResource(R.string.toast_file_error)
    val invalidJsonMsg = stringResource(R.string.toast_import_invalid)

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(viewModel.exportActiveEventJson().toByteArray(Charsets.UTF_8))
            } ?: error("OutputStream null")
        }.onSuccess {
            viewModel.notifyMessage(fileSavedMsg)
        }.onFailure {
            viewModel.notifyMessage(fileErrorMsg)
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: error("InputStream null")
        }.onSuccess { raw ->
            val count = viewModel.importEventsFromJson(raw)
            if (count == 0) viewModel.notifyMessage(invalidJsonMsg)
        }.onFailure {
            viewModel.notifyMessage(fileErrorMsg)
        }
    }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val ics = viewModel.exportActiveDayIcs(pendingIcsSelectedOnly)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(ics.toByteArray(Charsets.UTF_8))
            } ?: error("OutputStream null")
        }.onSuccess {
            viewModel.notifyMessage(fileSavedMsg)
        }.onFailure {
            viewModel.notifyMessage(fileErrorMsg)
        }
    }

    val posterPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.scanPosterUri(uri)
        }
    }

    val copyToClipboard: (String, String) -> Unit = { text, toastMsg ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Timetable", text))
        viewModel.notifyMessage(toastMsg)
    }

    val shareText: (String, String) -> Unit = { text, title ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, title))
        }
    }

    DisposableEffect(uiState.prefs.keepScreenOn) {
        val window = (context as? Activity)?.window
        if (uiState.prefs.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = AlertHelper.hasNotificationPermission(context)
                viewModel.refreshNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DystopiaEvent.AlertTriggered -> {
                    AlertHelper.vibrateAlert(context)
                    AlertHelper.postArtistNotification(context, event.slot, event.diffMinutes)
                }
                is DystopiaEvent.ScrollToNow -> {
                    val state = viewModel.uiState.value
                    when (state.prefs.activeTab) {
                        ActiveTab.SALLES -> {
                            val clamped = state.nowMin.coerceIn(
                                state.bounds.axisStartMin.toDouble(),
                                state.bounds.axisEndMin.toDouble(),
                            )
                            val yDp = state.bounds.yDp(clamped)
                            val offsetPx = with(density) { (yDp - 140f).coerceAtLeast(0f).dp.roundToPx() }
                            if (event.smooth) {
                                listState.animateScrollToItem(index = 2, scrollOffset = offsetPx)
                            } else {
                                listState.scrollToItem(index = 2, scrollOffset = offsetPx)
                            }
                        }
                        ActiveTab.SELECTION -> {
                            val targetIdx = state.selectionItems.indexOfFirst { item ->
                                item is SelectionListItem.NowMarker ||
                                    (item is SelectionListItem.GapRow && item.nowFraction != null) ||
                                    (item is SelectionListItem.SlotRow && item.isLive)
                            }
                            if (targetIdx >= 0) {
                                val listIndex = 3 + targetIdx
                                if (event.smooth) {
                                    listState.animateScrollToItem(index = listIndex, scrollOffset = -80)
                                } else {
                                    listState.scrollToItem(index = listIndex, scrollOffset = -80)
                                }
                            } else {
                                if (event.smooth) {
                                    listState.animateScrollToItem(0)
                                } else {
                                    listState.scrollToItem(0)
                                }
                            }
                        }
                    }
                }
                is DystopiaEvent.ScrollToSlot -> {
                    delay(60L)
                    val state = viewModel.uiState.value
                    val slot = state.selectedDay.slots.firstOrNull { it.id == event.slotId }
                    if (slot != null) {
                        val yDp = state.bounds.yDp(slot.startMin)
                        val offsetPx = with(density) { (yDp - 140f).coerceAtLeast(0f).dp.roundToPx() }
                        listState.animateScrollToItem(index = 2, scrollOffset = offsetPx)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.bgGlowTop, Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = maxOf(size.width * 0.85f, 380.dp.toPx()),
                    ),
                    radius = maxOf(size.width * 0.85f, 380.dp.toPx()),
                    center = Offset(size.width * 0.5f, 0f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.bgGlowRight, Color.Transparent),
                        center = Offset(size.width, 520.dp.toPx()),
                        radius = 320.dp.toPx(),
                    ),
                    radius = 320.dp.toPx(),
                    center = Offset(size.width, 520.dp.toPx()),
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(palette.bg),
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(bottom = 136.dp),
                ) {
                    item(key = "hero") {
                        HeroSection(
                            activeEvent = uiState.activeEvent,
                            selectedDay = uiState.selectedDay,
                            bounds = uiState.bounds,
                            phase = uiState.phase,
                            nowMin = uiState.nowMin,
                            clockText = uiState.clockText,
                            eventCount = uiState.library.events.size,
                            onOpenTimetableManager = { viewModel.openEditor(EditorModal.TimetableManager) },
                        )
                    }

                    stickyHeader(key = "sticky_bar_and_stages") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            StickyToolBar(
                                activeTab = uiState.prefs.activeTab,
                                days = uiState.activeEvent.days,
                                selectedDay = uiState.selectedDay,
                                liveDayId = uiState.liveDayId,
                                clockText = uiState.clockText,
                                isSimulated = uiState.isSimulated,
                                alertsEnabled = uiState.prefs.alertsEnabled,
                                editMode = uiState.editMode,
                                searchVisible = uiState.searchVisible,
                                searchQuery = uiState.searchQuery,
                                onSelectTab = viewModel::setActiveTab,
                                onSelectDay = viewModel::selectDay,
                                onToggleEditMode = viewModel::toggleEditMode,
                                onToggleSearch = viewModel::toggleSearch,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onEditDay = { day -> viewModel.openEditor(EditorModal.DayEditor(day)) },
                                onAddDay = { viewModel.openEditor(EditorModal.DayEditor(null)) },
                                onOpenSettings = viewModel::openSettings,
                            )
                            if (uiState.prefs.activeTab == ActiveTab.SALLES) {
                                StickyStageHeaders(
                                    stages = uiState.selectedDay.stages,
                                    bounds = uiState.bounds,
                                    phase = uiState.phase,
                                    onAirByStageId = uiState.onAirByStageId,
                                    editMode = uiState.editMode,
                                    horizontalScrollState = horizontalScrollState,
                                    onEditStage = { stage -> viewModel.openEditor(EditorModal.StageEditor(stage)) },
                                    onAddStage = { viewModel.openEditor(EditorModal.StageEditor(null)) },
                                )
                            }
                        }
                    }

                    when (uiState.prefs.activeTab) {
                        ActiveTab.SALLES -> {
                            item(key = "timeline") {
                                TimelineView(
                                    selectedDay = uiState.selectedDay,
                                    bounds = uiState.bounds,
                                    nowMin = uiState.nowMin,
                                    favIds = uiState.favIds,
                                    editMode = uiState.editMode,
                                    searchQuery = uiState.searchQuery,
                                    flashingSlotId = uiState.flashingSlotId,
                                    horizontalScrollState = horizontalScrollState,
                                    onToggleFav = viewModel::toggleFavorite,
                                    onEditSlot = { slot ->
                                        viewModel.openEditor(EditorModal.SlotEditor(slot, slot.stageId))
                                    },
                                    onAddSlot = { stageId ->
                                        viewModel.openEditor(EditorModal.SlotEditor(null, stageId))
                                    },
                                    onBulkImport = { stageId ->
                                        viewModel.openEditor(EditorModal.BulkImport(stageId))
                                    },
                                    onAddStage = {
                                        viewModel.openEditor(EditorModal.StageEditor(null))
                                    },
                                    onAddDay = {
                                        viewModel.openEditor(EditorModal.DayEditor(null))
                                    },
                                )
                            }
                        }
                        ActiveTab.SELECTION -> {
                            if (uiState.selectionItems.isEmpty()) {
                                item(key = "selection_empty") {
                                    SelectionEmptyState()
                                }
                            } else {
                                item(key = "selection_summary") {
                                    val copiedMsg = stringResource(R.string.toast_selection_copied)
                                    val selectedCount = uiState.selectionItems.count { it is SelectionListItem.SlotRow }
                                    SelectionSummaryHeader(
                                        setCount = selectedCount,
                                        totalMinutes = uiState.selectionTotalMin,
                                        conflictCount = uiState.selectionConflictCount,
                                        onCopy = {
                                            val text = viewModel.getSelectionShareText()
                                            if (text.isNotEmpty()) copyToClipboard(text, copiedMsg)
                                        },
                                        onExportIcs = {
                                            pendingIcsSelectedOnly = true
                                            exportIcsLauncher.launch(viewModel.suggestedIcsFilename(selectedOnly = true))
                                        },
                                        onShare = {
                                            val text = viewModel.getSelectionShareText()
                                            if (text.isNotEmpty()) {
                                                shareText(text, "${uiState.activeEvent.title} · ${uiState.selectedDay.shortLabel}")
                                            }
                                        },
                                    )
                                }
                                itemsIndexed(
                                    items = uiState.selectionItems,
                                    key = { _, it -> it.stableKey },
                                ) { index, item ->
                                    SelectionListItemRow(
                                        item = item,
                                        isFirst = index == 0,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "footer") {
                        Text(
                            text = stringResource(R.string.footer_note),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 12.sp,
                                color = palette.dim,
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 22.dp, bottom = 12.dp),
                        )
                    }
                }
            }
        }

        FloatingToastPill(
            message = uiState.toastMessage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 104.dp),
        )

        BottomNextArtistBar(
            scope = uiState.prefs.scope,
            phase = uiState.phase,
            bounds = uiState.bounds,
            nowMin = uiState.nowMin,
            nextSlot = uiState.nextSlot,
            concurrentCount = uiState.nextConcurrentCount,
            onToggleScope = viewModel::toggleNextBarScope,
            onScrollToNow = viewModel::requestScrollToNow,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    uiState.activeAlert?.let { alertSlot ->
        AlertOverlayDialog(
            slot = alertSlot,
            nowMin = uiState.nowMin,
            moreQueuedCount = uiState.queuedAlertsCount,
            onView = viewModel::onViewAlertSlot,
            onDismiss = viewModel::onDismissAlert,
        )
    }

    if (uiState.settingsOpen) {
        SettingsOverlayDialog(
            prefs = uiState.prefs,
            notificationsGranted = notifGranted,
            notificationsDeniedBefore = notifDeniedBefore,
            simHour = uiState.simHour,
            simMinute = uiState.simMinute,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            cloudSyncState = uiState.cloudSyncState,
            onDismiss = viewModel::closeSettings,
            onOpenTimetableManager = { viewModel.openEditor(EditorModal.TimetableManager) },
            onSignOut = {
                viewModel.closeSettings()
                onSignOut()
            },
            onAlertsChanged = viewModel::setAlertsEnabled,
            onScopeChanged = viewModel::setScope,
            onLeadChanged = viewModel::setLeadMinutes,
            onTimezoneChanged = viewModel::setUseLocalTimezone,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifDeniedBefore && !notifGranted) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    runCatching {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        context.startActivity(intent)
                    }
                }
            },
            onKeepScreenOnChanged = viewModel::setKeepScreenOn,
            onTestAlert = viewModel::testAlert,
            onSimTimeChanged = viewModel::updateSimTimeInput,
            onApplySimulation = { viewModel.applySimulation() },
            onUseRealTime = viewModel::clearSimulation,
            onSelectAllDay = viewModel::selectAllInCurrentDay,
        )
    }

    when (val modal = uiState.editorModal) {
        EditorModal.None -> Unit
        EditorModal.TimetableManager -> {
            TimetableManagerDialog(
                library = uiState.library,
                onDismiss = viewModel::closeEditor,
                onSelectEvent = viewModel::selectEvent,
                onNewEvent = { viewModel.openEditor(EditorModal.EventMeta(isCreating = true)) },
                onOpenPosterScan = viewModel::openPosterScan,
                onEditCurrentEvent = { viewModel.openEditor(EditorModal.EventMeta(isCreating = false)) },
                onDuplicateCurrentEvent = viewModel::duplicateActiveEvent,
                onDeleteEvent = viewModel::deleteEvent,
                onOpenJsonTransfer = { viewModel.openEditor(EditorModal.JsonTransfer) },
            )
        }
        is EditorModal.EventMeta -> {
            EventMetaDialog(
                isCreating = modal.isCreating,
                initialEvent = uiState.activeEvent,
                onDismiss = viewModel::closeEditor,
                onCreate = viewModel::createNewEvent,
                onSaveEdit = viewModel::updateActiveEventMeta,
            )
        }
        is EditorModal.DayEditor -> {
            DayEditorDialog(
                existingDay = modal.day,
                canDelete = uiState.activeEvent.days.size > 1,
                defaultBaseDay = uiState.selectedDay,
                onDismiss = viewModel::closeEditor,
                onSave = { year, month, dayOfMonth, customTitle, customShort, scheduleMode ->
                    viewModel.saveDay(
                        existingDayId = modal.day?.id,
                        year = year,
                        month = month,
                        dayOfMonth = dayOfMonth,
                        customTitle = customTitle,
                        customShort = customShort,
                        scheduleMode = scheduleMode,
                    )
                },
                onDelete = viewModel::deleteDay,
            )
        }
        is EditorModal.StageEditor -> {
            val stages = uiState.selectedDay.stages
            val idx = modal.stage?.let { s -> stages.indexOfFirst { it.id == s.id } } ?: -1
            StageEditorDialog(
                existingStage = modal.stage,
                canMoveLeft = idx > 0,
                canMoveRight = idx in 0 until (stages.size - 1),
                canDelete = stages.size > 1,
                onDismiss = viewModel::closeEditor,
                onSave = { name, color ->
                    viewModel.saveStage(
                        existingStageId = modal.stage?.id,
                        name = name,
                        color = color,
                    )
                },
                onMove = { delta ->
                    modal.stage?.let { viewModel.moveStage(it.id, delta) }
                },
                onDelete = viewModel::deleteStage,
            )
        }
        is EditorModal.SlotEditor -> {
            SlotEditorDialog(
                existingSlot = modal.slot,
                day = uiState.selectedDay,
                defaultStageId = modal.defaultStageId,
                isFavorite = modal.slot?.id?.let { it in uiState.favIds } ?: true,
                onDismiss = viewModel::closeEditor,
                onSave = { stageId, name, startHhmm, endHhmm, sub, addToFav ->
                    viewModel.saveSlot(
                        existingSlotId = modal.slot?.id,
                        stageId = stageId,
                        name = name,
                        startHhmm = startHhmm,
                        endHhmm = endHhmm,
                        sub = sub,
                        addToFavorites = addToFav,
                    )
                },
                onDelete = viewModel::deleteSlot,
            )
        }
        is EditorModal.BulkImport -> {
            val emptyMsg = stringResource(R.string.toast_bulk_empty)
            BulkImportDialog(
                day = uiState.selectedDay,
                defaultStageId = modal.defaultStageId,
                onDismiss = viewModel::closeEditor,
                onImport = { rawText, stageId, addToFav ->
                    val count = viewModel.bulkImportSlots(rawText, stageId, addToFav)
                    if (count == 0) viewModel.notifyMessage(emptyMsg)
                },
            )
        }
        EditorModal.JsonTransfer -> {
            val jsonCopiedMsg = stringResource(R.string.toast_json_copied)
            JsonTransferDialog(
                exportedJson = viewModel.exportActiveEventJson(),
                lastShareCode = uiState.lastShareCode,
                shareBusy = uiState.shareBusy,
                onDismiss = viewModel::closeEditor,
                onSaveJsonFile = {
                    saveJsonLauncher.launch(viewModel.suggestedJsonFilename())
                },
                onOpenJsonFile = {
                    openJsonLauncher.launch(arrayOf("application/json", "text/plain"))
                },
                onExportIcsAll = {
                    pendingIcsSelectedOnly = false
                    exportIcsLauncher.launch(viewModel.suggestedIcsFilename(selectedOnly = false))
                },
                onExportIcsSelection = {
                    pendingIcsSelectedOnly = true
                    exportIcsLauncher.launch(viewModel.suggestedIcsFilename(selectedOnly = true))
                },
                onGenerateShareCode = {
                    viewModel.publishActiveEventShareCode(userDisplayName)
                },
                onCopyShareCode = { code ->
                    copyToClipboard(code, jsonCopiedMsg)
                },
                onImportShareCode = viewModel::importFromShareCode,
                onCopyJson = { json -> copyToClipboard(json, jsonCopiedMsg) },
                onShareJson = { json -> shareText(json, "${uiState.activeEvent.title}.json") },
                onImportJson = { json ->
                    val count = viewModel.importEventsFromJson(json)
                    if (count == 0) viewModel.notifyMessage(invalidJsonMsg)
                },
            )
        }
        EditorModal.PosterScan -> {
            PosterScanDialog(
                scanState = uiState.scanState,
                onDismiss = viewModel::closeEditor,
                onPickImage = {
                    posterPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onConfirmEvent = viewModel::confirmScannedEvent,
            )
        }
    }
}
