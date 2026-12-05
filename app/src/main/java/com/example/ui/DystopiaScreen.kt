package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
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
import com.example.ui.components.FestivalMapView
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.HeroSection
import com.example.ui.components.SelectionEmptyState
import com.example.ui.components.SelectionListItemRow
import com.example.ui.components.SettingsOverlayDialog
import com.example.ui.components.StickyStageHeaders
import com.example.ui.components.StickyToolBar
import com.example.ui.components.TimelineView
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily
import com.example.util.AlertHelper
import com.example.util.ParcExpoLocationTracker
import com.example.util.ProjectedMapLocation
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

    LaunchedEffect(widgetDeepLinkRequest) {
        val request = widgetDeepLinkRequest ?: return@LaunchedEffect
        viewModel.openFromWidget(request.tab, request.day)
        onConsumeWidgetDeepLinkRequest()
    }

    var notifGranted by remember { mutableStateOf(AlertHelper.hasNotificationPermission(context)) }
    var notifDeniedBefore by remember { mutableStateOf(false) }

    var locationGranted by remember {
        mutableStateOf(ParcExpoLocationTracker.hasLocationPermission(context))
    }
    var locationDeniedBefore by remember { mutableStateOf(false) }
    var projectedLocation by remember { mutableStateOf<ProjectedMapLocation?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted || AlertHelper.hasNotificationPermission(context)
        if (!notifGranted) notifDeniedBefore = true
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it } || ParcExpoLocationTracker.hasLocationPermission(context)
        locationGranted = granted
        if (!granted) locationDeniedBefore = true
    }

    val requestLocationPermission: () -> Unit = {
        if (!locationDeniedBefore && !locationGranted) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        } else if (!locationGranted) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            }
        }
    }

    // Collect live GPS updates whenever foreground location permission is granted
    LaunchedEffect(locationGranted) {
        if (locationGranted) {
            ParcExpoLocationTracker.locationUpdates(context).collect { projected ->
                projectedLocation = projected
            }
        } else {
            projectedLocation = null
        }
    }

    // Prompt once for location permission when opening the Plan tab if not yet granted/denied
    LaunchedEffect(uiState.prefs.activeTab, locationGranted, locationDeniedBefore) {
        if (uiState.prefs.activeTab == ActiveTab.PLAN && !locationGranted && !locationDeniedBefore) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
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
                locationGranted = ParcExpoLocationTracker.hasLocationPermission(context)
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
                                DystopiaSchedule.T0.toDouble(),
                                DystopiaSchedule.T1.toDouble(),
                            )
                            val yDp = DystopiaSchedule.timelineYDp(clamped)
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
                                val listIndex = 2 + targetIdx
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
                        ActiveTab.PLAN -> {
                            if (event.smooth) {
                                listState.animateScrollToItem(index = 2)
                            } else {
                                listState.scrollToItem(index = 2)
                            }
                        }
                    }
                }
                is DystopiaEvent.ScrollToSlot -> {
                    delay(60L)
                    val slot = DystopiaSchedule.allSlots.firstOrNull { it.id == event.slotId }
                    if (slot != null) {
                        val yDp = DystopiaSchedule.timelineYDp(slot.startMin)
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
                            selectedDay = uiState.selectedDay,
                            phase = uiState.phase,
                            nowMin = uiState.nowMin,
                            clockText = uiState.clockText,
                        )
                    }

                    // Index 1: Sticky Top Bar + Sticky Stage Headers (when on Salles tab)
                    stickyHeader(key = "sticky_bar_and_stages") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            StickyToolBar(
                                activeTab = uiState.prefs.activeTab,
                                selectedDay = uiState.selectedDay,
                                liveDay = uiState.liveDay,
                                clockText = uiState.clockText,
                                isSimulated = uiState.isSimulated,
                                alertsEnabled = uiState.prefs.alertsEnabled,
                                hasLiveLocation = projectedLocation != null,
                                isOnSiteLocation = projectedLocation?.isOnSite == true,
                                onSelectTab = viewModel::setActiveTab,
                                onSelectDay = viewModel::selectDay,
                                onOpenSettings = viewModel::openSettings,
                            )
                            if (uiState.prefs.activeTab == ActiveTab.SALLES) {
                                StickyStageHeaders(
                                    phase = uiState.phase,
                                    onAirHard = uiState.onAirHard,
                                    onAirTechno = uiState.onAirTechno,
                                )
                            }
                        }
                    }

                    // Index 2+: Tab Content
                    when (uiState.prefs.activeTab) {
                        ActiveTab.SALLES -> {
                            item(key = "timeline") {
                                TimelineView(
                                    selectedDay = uiState.selectedDay,
                                    nowMin = uiState.nowMin,
                                    favIds = uiState.favIds,
                                    flashingSlotId = uiState.flashingSlotId,
                                    onToggleFav = viewModel::toggleFavorite,
                                )
                            }
                        }
                        ActiveTab.SELECTION -> {
                            if (uiState.selectionItems.isEmpty()) {
                                item(key = "selection_empty") {
                                    SelectionEmptyState()
                                }
                            } else {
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
                        ActiveTab.PLAN -> {
                            item(key = "festival_map") {
                                FestivalMapView(
                                    locationGranted = locationGranted,
                                    locationDeniedBefore = locationDeniedBefore,
                                    projectedLocation = projectedLocation,
                                    onRequestLocationPermission = requestLocationPermission,
                                )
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
            onAlertsChanged = viewModel::setAlertsEnabled,
            onScopeChanged = viewModel::setScope,
            onLeadChanged = viewModel::setLeadMinutes,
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
            onResetFavorites = viewModel::resetDefaultFavorites,
        )
    }
}
