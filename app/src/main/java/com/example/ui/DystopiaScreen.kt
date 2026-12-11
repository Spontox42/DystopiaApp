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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.WidgetDeepLinkRequest
import com.example.model.ActiveTab
import com.example.model.DystopiaSchedule
import com.example.model.SelectionListItem
import com.example.ui.components.AlertOverlayDialog
import com.example.ui.components.BottomNextArtistBar
import com.example.ui.components.BulkImportDialog
import com.example.ui.components.DayEditorDialog
import com.example.ui.components.EventMetaDialog
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.HeroSection
import com.example.ui.components.JsonTransferDialog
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
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily
import com.example.util.AlertHelper
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DystopiaScreen(
    widgetDeepLinkRequest: WidgetDeepLinkRequest? = null,
    onConsumeWidgetDeepLinkRequest: () -> Unit = {},
    viewModel: DystopiaViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted || AlertHelper.hasNotificationPermission(context)
        if (!notifGranted) notifDeniedBefore = true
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

    // Keep screen on flag synced with user preference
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

    // Refresh clock and permissions whenever returning to foreground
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

    // Handle one-shot ViewModel events (scrolling & alert feedback)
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
            .background(DystopiaPalette.Bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(DystopiaPalette.BgGlowTop, Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = maxOf(size.width * 0.85f, 380.dp.toPx()),
                    ),
                    radius = maxOf(size.width * 0.85f, 380.dp.toPx()),
                    center = Offset(size.width * 0.5f, 0f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(DystopiaPalette.BgGlowRight, Color.Transparent),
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
                    .background(DystopiaPalette.Bg),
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
                    // Index 0: Poster Hero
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

                    // Index 1: Sticky Top Bar + Sticky Stage Headers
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

                    // Index 2+: Tab Content
                    when (uiState.prefs.activeTab) {
                        ActiveTab.SALLES -> {
                            item(key = "timeline") {
                                val defaultStageId = uiState.selectedDay.stages.firstOrNull()?.id ?: ""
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

                    // Footer note
                    item(key = "footer") {
                        Text(
                            text = stringResource(R.string.footer_note),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 12.sp,
                                color = DystopiaPalette.Dim,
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

        // Floating Toast above Bottom Next Artist Bar
        FloatingToastPill(
            message = uiState.toastMessage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 104.dp),
        )

        // Fixed Bottom Next-Artist Bar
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

    // Active upcoming artist alert dialog
    uiState.activeAlert?.let { alertSlot ->
        AlertOverlayDialog(
            slot = alertSlot,
            nowMin = uiState.nowMin,
            moreQueuedCount = uiState.queuedAlertsCount,
            onView = viewModel::onViewAlertSlot,
            onDismiss = viewModel::onDismissAlert,
        )
    }

    // Settings dialog
    if (uiState.settingsOpen) {
        SettingsOverlayDialog(
            prefs = uiState.prefs,
            notificationsGranted = notifGranted,
            notificationsDeniedBefore = notifDeniedBefore,
            simHour = uiState.simHour,
            simMinute = uiState.simMinute,
            onDismiss = viewModel::closeSettings,
            onOpenTimetableManager = { viewModel.openEditor(EditorModal.TimetableManager) },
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

    // Generic Timetable / Night / Stage / Set Editor Modals
    when (val modal = uiState.editorModal) {
        EditorModal.None -> Unit
        EditorModal.TimetableManager -> {
            TimetableManagerDialog(
                library = uiState.library,
                onDismiss = viewModel::closeEditor,
                onSelectEvent = viewModel::selectEvent,
                onNewEvent = { viewModel.openEditor(EditorModal.EventMeta(isCreating = true)) },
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
                onSave = { year, month, dayOfMonth, customTitle, customShort ->
                    viewModel.saveDay(
                        existingDayId = modal.day?.id,
                        year = year,
                        month = month,
                        dayOfMonth = dayOfMonth,
                        customTitle = customTitle,
                        customShort = customShort,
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
            val invalidJsonMsg = stringResource(R.string.toast_import_invalid)
            JsonTransferDialog(
                exportedJson = viewModel.exportActiveEventJson(),
                onDismiss = viewModel::closeEditor,
                onCopyJson = { json -> copyToClipboard(json, jsonCopiedMsg) },
                onShareJson = { json -> shareText(json, "${uiState.activeEvent.title}.json") },
                onImportJson = { json ->
                    val count = viewModel.importEventsFromJson(json)
                    if (count == 0) viewModel.notifyMessage(invalidJsonMsg)
                },
            )
        }
    }
}
