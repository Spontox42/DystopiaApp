package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ActiveTab
import com.example.model.DystopiaSchedule
import com.example.model.EventDay
import com.example.model.EventPhase
import com.example.model.EventStage
import com.example.model.ScheduleBounds
import com.example.model.Slot
import com.example.model.TimetableEvent
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily

@Composable
fun HeroSection(
    activeEvent: TimetableEvent,
    selectedDay: EventDay,
    bounds: ScheduleBounds,
    phase: EventPhase,
    nowMin: Double,
    clockText: String,
    eventCount: Int,
    onOpenTimetableManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val openStr = DystopiaSchedule.formatTime(bounds.openMin)
    val statusText = when (phase) {
        EventPhase.BEFORE -> stringResource(
            R.string.status_before_format,
            openStr,
            DystopiaSchedule.formatUntil(bounds.openMin - nowMin),
        )
        EventPhase.LIVE -> stringResource(R.string.status_live_format, clockText)
        EventPhase.AFTER -> stringResource(R.string.status_after)
    }

    val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
    val pulseRadius by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseProgress",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onOpenTimetableManager)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = activeEvent.title.uppercase(),
                style = TextStyle(
                    fontFamily = AntonFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 54.sp,
                    lineHeight = 56.sp,
                    letterSpacing = 3.sp,
                    color = DystopiaPalette.LogoInk,
                    shadow = Shadow(
                        color = DystopiaPalette.LogoGlow,
                        offset = Offset.Zero,
                        blurRadius = 32f,
                    ),
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (activeEvent.subtitle.isNotBlank()) {
                Text(
                    text = activeEvent.subtitle.uppercase(),
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 17.sp,
                        letterSpacing = 3.5.sp,
                        color = DystopiaPalette.CityInk,
                    ),
                    modifier = Modifier.padding(top = 2.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(DystopiaPalette.TabTrack)
                    .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (eventCount > 1) {
                        "${stringResource(R.string.hero_switch_event_hint)} ($eventCount)"
                    } else {
                        stringResource(R.string.hero_switch_event_hint)
                    },
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = DystopiaPalette.Dim,
                    ),
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = DystopiaPalette.Dim,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Text(
            text = selectedDay.title.uppercase(),
            style = TextStyle(
                fontFamily = AntonFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 23.sp,
                letterSpacing = 1.sp,
                color = DystopiaPalette.Ink,
            ),
            modifier = Modifier
                .padding(top = 10.dp)
                .testTag("hero_date_label"),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .testTag("hero_status_pill")
                .clip(RoundedCornerShape(999.dp))
                .background(DystopiaPalette.StatusBg)
                .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(999.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .drawBehind {
                        if (phase == EventPhase.LIVE) {
                            val ringAlpha = (1f - pulseRadius) * 0.6f
                            drawCircle(
                                color = DystopiaPalette.Now.copy(alpha = ringAlpha),
                                radius = size.minDimension / 2f + pulseRadius * 8.dp.toPx(),
                            )
                        }
                    }
                    .clip(CircleShape)
                    .background(
                        if (phase == EventPhase.LIVE) DystopiaPalette.Now else DystopiaPalette.Dim,
                    ),
            )
            Text(
                text = statusText,
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = DystopiaPalette.Ink,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Text(
            text = DystopiaSchedule.rulesSummaryFor(activeEvent, selectedDay),
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = DystopiaPalette.Dim,
            ),
            modifier = Modifier.padding(top = 8.dp),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun StickyToolBar(
    activeTab: ActiveTab,
    days: List<EventDay>,
    selectedDay: EventDay,
    liveDayId: String?,
    clockText: String,
    isSimulated: Boolean,
    alertsEnabled: Boolean,
    editMode: Boolean,
    searchVisible: Boolean,
    searchQuery: String,
    onSelectTab: (ActiveTab) -> Unit,
    onSelectDay: (String) -> Unit,
    onToggleEditMode: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onEditDay: (EventDay) -> Unit,
    onAddDay: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clockCd = stringResource(R.string.cd_paris_clock)
    val settingsCd = stringResource(R.string.cd_open_settings)
    val editCd = stringResource(R.string.cd_toggle_edit)
    val searchCd = stringResource(R.string.cd_toggle_search)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(DystopiaPalette.Bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(DystopiaPalette.TabTrack)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedTabButton(
                    label = stringResource(R.string.tab_salles),
                    selected = activeTab == ActiveTab.SALLES,
                    onClick = { onSelectTab(ActiveTab.SALLES) },
                    testTag = "tab_salles",
                )
                SegmentedTabButton(
                    label = stringResource(R.string.tab_selection),
                    selected = activeTab == ActiveTab.SELECTION,
                    onClick = { onSelectTab(ActiveTab.SELECTION) },
                    testTag = "tab_selection",
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics { contentDescription = "$clockCd $clockText" },
            ) {
                Text(
                    text = clockText,
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 19.sp,
                        letterSpacing = 0.8.sp,
                        color = DystopiaPalette.Ink,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    modifier = Modifier.testTag("toolbar_clock"),
                )
                if (isSimulated) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = stringResource(R.string.sim_tag),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            letterSpacing = 0.6.sp,
                            color = DystopiaPalette.Now,
                        ),
                        modifier = Modifier.testTag("sim_badge"),
                    )
                }
            }

            ToolbarIconButton(
                active = searchVisible,
                contentDescription = searchCd,
                testTag = "toggle_search_button",
                onClick = onToggleSearch,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = searchCd,
                    tint = if (searchVisible) DystopiaPalette.LimeInk else DystopiaPalette.Ink,
                    modifier = Modifier.size(18.dp),
                )
            }

            ToolbarIconButton(
                active = editMode,
                contentDescription = editCd,
                testTag = "toggle_edit_button",
                onClick = onToggleEditMode,
            ) {
                Icon(
                    imageVector = if (editMode) Icons.Filled.Check else Icons.Outlined.Edit,
                    contentDescription = editCd,
                    tint = if (editMode) DystopiaPalette.LimeInk else DystopiaPalette.Ink,
                    modifier = Modifier.size(18.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .testTag("open_settings_button")
                    .clip(RoundedCornerShape(10.dp))
                    .background(DystopiaPalette.IconButtonBg)
                    .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(10.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = settingsCd,
                        onClick = onOpenSettings,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = settingsCd,
                    tint = DystopiaPalette.Ink,
                    modifier = Modifier.size(19.dp),
                )
                if (alertsEnabled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 7.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(DystopiaPalette.Lime),
                    )
                }
            }
        }

        AnimatedVisibility(visible = searchVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DystopiaPalette.TabTrack)
                    .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = DystopiaPalette.Dim,
                    modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 13.5.sp,
                                color = DystopiaPalette.Dim,
                            ),
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 13.5.sp,
                            color = DystopiaPalette.Ink,
                        ),
                        cursorBrush = SolidColor(DystopiaPalette.Lime),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = DystopiaPalette.Dim,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onSearchQueryChange("") },
                    )
                }
            }
        }

        if (days.size > 1 || editMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .horizontalScroll(ScrollState(0)),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                days.forEach { day ->
                    DayTogglePill(
                        label = day.shortLabel,
                        selected = selectedDay.id == day.id,
                        isLive = liveDayId == day.id,
                        showEdit = editMode && selectedDay.id == day.id,
                        onClick = {
                            if (editMode && selectedDay.id == day.id) {
                                onEditDay(day)
                            } else {
                                onSelectDay(day.id)
                            }
                        },
                        testTag = "day_tab_${day.id}",
                    )
                }
                if (editMode) {
                    Row(
                        modifier = Modifier
                            .testTag("add_day_button")
                            .clip(RoundedCornerShape(7.dp))
                            .border(1.dp, DystopiaPalette.Lime.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                            .clickable(role = Role.Button, onClick = onAddDay)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_day),
                            tint = DystopiaPalette.Lime,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.edit_btn_add_day),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = DystopiaPalette.Lime,
                            ),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = DystopiaPalette.Line)
    }
}

@Composable
private fun ToolbarIconButton(
    active: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) DystopiaPalette.Lime else DystopiaPalette.IconButtonBg)
            .border(
                1.dp,
                if (active) DystopiaPalette.Lime else DystopiaPalette.Line,
                RoundedCornerShape(10.dp),
            )
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DayTogglePill(
    label: String,
    selected: Boolean,
    isLive: Boolean,
    showEdit: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) DystopiaPalette.Leaf else DystopiaPalette.TabTrack)
            .border(
                1.dp,
                if (selected) DystopiaPalette.Leaf else DystopiaPalette.Line,
                RoundedCornerShape(8.dp),
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLive) {
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(DystopiaPalette.Now),
            )
        }
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = AntonFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.5.sp,
                letterSpacing = 0.8.sp,
                color = if (selected) DystopiaPalette.BlockInk else DystopiaPalette.Dim,
            ),
            maxLines = 1,
        )
        if (showEdit) {
            Spacer(modifier = Modifier.width(5.dp))
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = stringResource(R.string.cd_edit_day),
                tint = DystopiaPalette.BlockInk,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) DystopiaPalette.Paper else DystopiaPalette.Bg.copy(alpha = 0f))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 9.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.5.sp,
                color = if (selected) DystopiaPalette.PaperInk else DystopiaPalette.Dim,
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun StickyStageHeaders(
    stages: List<EventStage>,
    bounds: ScheduleBounds,
    phase: EventPhase,
    onAirByStageId: Map<String, Slot?>,
    editMode: Boolean,
    horizontalScrollState: ScrollState,
    onEditStage: (EventStage) -> Unit,
    onAddStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val useHorizontalScroll = stages.size >= 3

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(DystopiaPalette.Bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.width(44.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .then(if (useHorizontalScroll) Modifier.horizontalScroll(horizontalScrollState) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                stages.forEach { stage ->
                    val onAir = onAirByStageId[stage.id]
                    val subtitle = stageSubtitle(phase, bounds, onAir)
                    StageHeaderCard(
                        stage = stage,
                        subtitle = subtitle,
                        editMode = editMode,
                        onClick = { if (editMode) onEditStage(stage) },
                        modifier = if (useHorizontalScroll) Modifier.width(156.dp) else Modifier.weight(1f),
                    )
                }
                if (editMode) {
                    Box(
                        modifier = Modifier
                            .testTag("add_stage_header_btn")
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, DystopiaPalette.Lime.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button, onClick = onAddStage)
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_stage),
                            tint = DystopiaPalette.Lime,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = DystopiaPalette.Line)
    }
}

@Composable
private fun stageSubtitle(phase: EventPhase, bounds: ScheduleBounds, onAir: Slot?): String = when {
    onAir != null -> stringResource(R.string.stage_on_air_format, onAir.name)
    phase == EventPhase.BEFORE -> stringResource(R.string.stage_starts_at_format, DystopiaSchedule.formatTime(bounds.openMin))
    phase == EventPhase.LIVE -> stringResource(R.string.stage_break)
    else -> stringResource(R.string.stage_ended)
}

@Composable
private fun StageHeaderCard(
    stage: EventStage,
    subtitle: String,
    editMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = Color(stage.color.leafHex)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DystopiaPalette.Paper)
            .then(
                if (editMode) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
            Text(
                text = stage.name.uppercase(),
                style = TextStyle(
                    fontFamily = AntonFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 17.sp,
                    letterSpacing = 0.5.sp,
                    color = DystopiaPalette.PaperInk,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (editMode) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.cd_edit_stage),
                    tint = DystopiaPalette.PaperAccent,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Text(
            text = subtitle,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = DystopiaPalette.PaperDim,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
