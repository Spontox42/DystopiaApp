package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CloudSyncState
import com.example.model.AlertScope
import com.example.model.DystopiaPrefs
import com.example.model.DystopiaSchedule
import com.example.model.Slot
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalEventPalette

@Composable
fun AlertOverlayDialog(
    slot: Slot,
    nowMin: Double,
    moreQueuedCount: Int,
    onView: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEventPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            PaperModalCard(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .testTag("artist_alert_dialog"),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = stringResource(R.string.alert_kicker).uppercase(),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.3.sp,
                            color = palette.paperAccent,
                        ),
                    )
                    Text(
                        text = slot.name.uppercase(),
                        style = TextStyle(
                            fontFamily = AntonFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 34.sp,
                            lineHeight = 36.sp,
                            color = palette.paperInk,
                        ),
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                    )
                    Text(
                        text = "${DystopiaSchedule.formatTime(slot.startMin)} · ${slot.stageName}",
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            color = palette.paperDim,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.now)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = DystopiaSchedule.formatUntil(slot.startMin - nowMin),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = palette.nowInk,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                    if (moreQueuedCount > 0) {
                        Text(
                            text = if (moreQueuedCount == 1) {
                                stringResource(R.string.alert_more_singular)
                            } else {
                                stringResource(R.string.alert_more_plural, moreQueuedCount)
                            },
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 12.sp,
                                color = palette.paperDim,
                            ),
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaperActionButton(
                            label = stringResource(R.string.alert_view),
                            primary = false,
                            onClick = onView,
                            testTag = "alert_view_button",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.alert_ok),
                            primary = true,
                            onClick = onDismiss,
                            testTag = "alert_ok_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsOverlayDialog(
    prefs: DystopiaPrefs,
    notificationsGranted: Boolean,
    notificationsDeniedBefore: Boolean,
    simHour: Int,
    simMinute: Int,
    userDisplayName: String,
    userEmail: String?,
    cloudSyncState: CloudSyncState,
    onDismiss: () -> Unit,
    onOpenTimetableManager: () -> Unit,
    onSignOut: () -> Unit,
    onAlertsChanged: (Boolean) -> Unit,
    onScopeChanged: (AlertScope) -> Unit,
    onLeadChanged: (Int) -> Unit,
    onTimezoneChanged: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onTestAlert: () -> Unit,
    onSimTimeChanged: (Int, Int) -> Unit,
    onApplySimulation: () -> Unit,
    onUseRealTime: () -> Unit,
    onSelectAllDay: () -> Unit,
) {
    val palette = LocalEventPalette.current
    var leadDropdownExpanded by remember { mutableStateOf(false) }
    var simExpanded by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val permStatusText = when {
        notificationsGranted -> stringResource(R.string.settings_notif_granted)
        notificationsDeniedBefore -> stringResource(R.string.settings_notif_denied)
        else -> stringResource(R.string.settings_notif_not_asked)
    }

    val syncLabel = when (cloudSyncState) {
        CloudSyncState.Loading -> stringResource(R.string.cloud_sync_loading)
        CloudSyncState.Synced -> stringResource(R.string.cloud_sync_ok)
        is CloudSyncState.Error -> cloudSyncState.message
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            PaperModalCard(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .testTag("settings_dialog"),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title).uppercase(),
                            style = TextStyle(
                                fontFamily = AntonFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 24.sp,
                                letterSpacing = 0.7.sp,
                                color = palette.paperInk,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_close_button")
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, palette.paperBorder, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = palette.paperInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // Cloud account card
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, palette.paperBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    when (cloudSyncState) {
                                        CloudSyncState.Synced -> palette.paperAccent
                                        CloudSyncState.Loading -> Color(0xFFB57214)
                                        is CloudSyncState.Error -> palette.now
                                    },
                                ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName,
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = palette.paperInk,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    if (!userEmail.isNullOrBlank() && userEmail != userDisplayName) {
                                        append(userEmail).append(" · ")
                                    }
                                    append(syncLabel)
                                },
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    color = palette.paperDim,
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        PaperActionButton(
                            label = stringResource(R.string.auth_sign_out),
                            primary = false,
                            onClick = onSignOut,
                            testTag = "settings_sign_out_button",
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PaperActionButton(
                        label = stringResource(R.string.settings_manage_timetables),
                        primary = true,
                        onClick = onOpenTimetableManager,
                        testTag = "settings_manage_timetables_btn",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    PaperCheckboxRow(
                        label = stringResource(R.string.settings_alerts_label),
                        checked = prefs.alertsEnabled,
                        onCheckedChange = onAlertsChanged,
                        testTag = "settings_alerts_checkbox",
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    FieldLabel(stringResource(R.string.settings_scope_label))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaperActionButton(
                            label = stringResource(R.string.settings_scope_fav),
                            primary = prefs.scope == AlertScope.FAV,
                            onClick = { onScopeChanged(AlertScope.FAV) },
                            testTag = "settings_scope_fav",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.settings_scope_all),
                            primary = prefs.scope == AlertScope.ALL,
                            onClick = { onScopeChanged(AlertScope.ALL) },
                            testTag = "settings_scope_all",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    FieldLabel(stringResource(R.string.settings_lead_label))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_lead_dropdown")
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .border(1.dp, palette.paperBorder, RoundedCornerShape(12.dp))
                                .clickable(role = Role.DropdownList) { leadDropdownExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_lead_option_format, prefs.leadMinutes),
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    color = palette.paperInk,
                                ),
                            )
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = null,
                                tint = palette.paperInk,
                            )
                        }
                        DropdownMenu(
                            expanded = leadDropdownExpanded,
                            onDismissRequest = { leadDropdownExpanded = false },
                            modifier = Modifier.background(Color.White),
                        ) {
                            DystopiaSchedule.leadTimeOptions.forEach { mins ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.settings_lead_option_format, mins),
                                            style = TextStyle(
                                                fontFamily = InterFontFamily,
                                                fontWeight = if (mins == prefs.leadMinutes) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 15.sp,
                                                color = palette.paperInk,
                                            ),
                                        )
                                    },
                                    onClick = {
                                        leadDropdownExpanded = false
                                        onLeadChanged(mins)
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    FieldLabel(stringResource(R.string.settings_notif_label))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = permStatusText,
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 14.sp,
                                color = palette.paperDim,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.settings_notif_allow),
                            primary = false,
                            onClick = onRequestNotificationPermission,
                            testTag = "settings_notif_allow_button",
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    PaperCheckboxRow(
                        label = stringResource(R.string.settings_wake_label),
                        checked = prefs.keepScreenOn,
                        onCheckedChange = onKeepScreenOnChanged,
                        testTag = "settings_wake_checkbox",
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    PaperActionButton(
                        label = stringResource(R.string.settings_test_alert),
                        primary = false,
                        onClick = onTestAlert,
                        testTag = "settings_test_alert_button",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = stringResource(R.string.settings_note),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            lineHeight = 16.5.sp,
                            color = palette.paperDim,
                        ),
                        modifier = Modifier.padding(top = 14.dp),
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(thickness = 1.dp, color = palette.paperSubtleDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_sim_toggle")
                            .clickable(role = Role.Button) { simExpanded = !simExpanded }
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (simExpanded) {
                                Icons.Filled.KeyboardArrowDown
                            } else {
                                Icons.Filled.KeyboardArrowRight
                            },
                            contentDescription = null,
                            tint = palette.paperInk,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings_sim_title),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = palette.paperInk,
                            ),
                        )
                    }

                    AnimatedVisibility(visible = simExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1.1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_sim_time_picker")
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .border(1.dp, palette.paperBorder, RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button) { showTimePicker = true }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${DystopiaSchedule.pad2(simHour)}:${DystopiaSchedule.pad2(simMinute)}",
                                    style = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = palette.paperInk,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                            PaperActionButton(
                                label = stringResource(R.string.settings_sim_apply),
                                primary = false,
                                onClick = onApplySimulation,
                                testTag = "settings_sim_apply_button",
                                modifier = Modifier.weight(1f),
                            )
                            PaperActionButton(
                                label = stringResource(R.string.settings_sim_real),
                                primary = false,
                                onClick = onUseRealTime,
                                testTag = "settings_sim_real_button",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    FieldLabel(stringResource(R.string.settings_timezone_label))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaperActionButton(
                            label = stringResource(R.string.settings_tz_local),
                            primary = prefs.useLocalTimezone,
                            onClick = { onTimezoneChanged(true) },
                            testTag = "settings_tz_local",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.settings_tz_paris),
                            primary = !prefs.useLocalTimezone,
                            onClick = { onTimezoneChanged(false) },
                            testTag = "settings_tz_paris",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    PaperActionButton(
                        label = stringResource(R.string.settings_select_all_day),
                        primary = false,
                        onClick = onSelectAllDay,
                        testTag = "settings_reset_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = simHour,
            initialMinute = simMinute,
            is24Hour = true,
        )
        Dialog(onDismissRequest = { showTimePicker = false }) {
            PaperModalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.settings_sim_title).uppercase(),
                        style = TextStyle(
                            fontFamily = AntonFontFamily,
                            fontSize = 22.sp,
                            color = palette.paperInk,
                        ),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = Color(0xFFE9EDF2),
                            selectorColor = palette.paperInk,
                            containerColor = palette.paper,
                            clockDialSelectedContentColor = palette.paper,
                            clockDialUnselectedContentColor = palette.paperInk,
                            timeSelectorSelectedContainerColor = palette.paperInk,
                            timeSelectorUnselectedContainerColor = Color(0xFFE9EDF2),
                            timeSelectorSelectedContentColor = palette.paper,
                            timeSelectorUnselectedContentColor = palette.paperInk,
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaperActionButton(
                            label = stringResource(R.string.cd_close),
                            primary = false,
                            onClick = { showTimePicker = false },
                            testTag = "sim_picker_cancel",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.alert_ok),
                            primary = true,
                            onClick = {
                                onSimTimeChanged(pickerState.hour, pickerState.minute)
                                showTimePicker = false
                            },
                            testTag = "sim_picker_confirm",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PaperModalCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalEventPalette.current
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = palette.paper,
        contentColor = palette.paperInk,
        shadowElevation = 24.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(palette.lime),
            )
            content()
        }
    }
}

@Composable
internal fun FieldLabel(text: String) {
    val palette = LocalEventPalette.current
    Text(
        text = text.uppercase(),
        style = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 0.5.sp,
            color = palette.paperDim,
        ),
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
internal fun PaperCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val palette = LocalEventPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = palette.paperAccent,
                uncheckedColor = palette.paperDim,
                checkmarkColor = Color.White,
            ),
        )
        Text(
            text = label,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = palette.paperInk,
            ),
        )
    }
}

@Composable
internal fun PaperActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEventPalette.current
    val shape = RoundedCornerShape(12.dp)
    val bg = if (primary) palette.paperInk else Color.Transparent
    val fg = if (primary) palette.paper else palette.paperInk
    val borderColor = if (primary) palette.paperInk else palette.paperBorder

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = fg,
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}
