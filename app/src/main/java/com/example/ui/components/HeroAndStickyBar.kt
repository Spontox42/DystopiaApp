package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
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
import androidx.compose.ui.graphics.Shadow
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
import com.example.model.EventPhase
import com.example.model.FestivalDay
import com.example.model.Slot
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily

@Composable
fun HeroSection(
    selectedDay: FestivalDay,
    phase: EventPhase,
    nowMin: Double,
    clockText: String,
    modifier: Modifier = Modifier,
) {
    val statusText = when (phase) {
        EventPhase.BEFORE -> stringResource(
            R.string.status_before_format,
            DystopiaSchedule.formatUntil(DystopiaSchedule.OPEN - nowMin),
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
            .padding(top = 22.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.hero_logo),
            style = TextStyle(
                fontFamily = AntonFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 68.sp,
                lineHeight = 68.sp,
                letterSpacing = 4.sp,
                color = DystopiaPalette.LogoInk,
                shadow = Shadow(
                    color = DystopiaPalette.LogoGlow,
                    offset = Offset.Zero,
                    blurRadius = 36f,
                ),
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )

        Text(
            text = stringResource(R.string.hero_city),
            style = TextStyle(
                fontFamily = AntonFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 18.sp,
                letterSpacing = 4.sp,
                color = DystopiaPalette.CityInk,
            ),
            modifier = Modifier.padding(top = 2.dp),
            textAlign = TextAlign.Center,
        )

        val heroDateText = if (selectedDay == FestivalDay.SATURDAY) {
            stringResource(R.string.hero_date_saturday)
        } else {
            stringResource(R.string.hero_date)
        }
        Text(
            text = heroDateText.uppercase(),
            style = TextStyle(
                fontFamily = AntonFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 24.sp,
                letterSpacing = 1.sp,
                color = DystopiaPalette.Ink,
            ),
            modifier = Modifier
                .padding(top = 14.dp)
                .testTag("hero_date_label"),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(14.dp))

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
            text = stringResource(R.string.hero_rules),
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = DystopiaPalette.Dim,
            ),
            modifier = Modifier.padding(top = 10.dp),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun StickyToolBar(
    activeTab: ActiveTab,
    selectedDay: FestivalDay,
    liveDay: FestivalDay?,
    clockText: String,
    isSimulated: Boolean,
    alertsEnabled: Boolean,
    hasLiveLocation: Boolean,
    isOnSiteLocation: Boolean,
    onSelectTab: (ActiveTab) -> Unit,
    onSelectDay: (FestivalDay) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clockCd = stringResource(R.string.cd_paris_clock)
    val settingsCd = stringResource(R.string.cd_open_settings)

    val livePulse = rememberInfiniteTransition(label = "planTabLiveDot")
    val livePulseProgress by livePulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Restart,
        ),
        label = "planTabLivePulse",
    )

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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Segmented Tabs: Salles | Ma sélection | Plan (with live localization point)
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
                SegmentedMapTabButton(
                    label = stringResource(R.string.tab_plan),
                    selected = activeTab == ActiveTab.PLAN,
                    hasLiveLocation = hasLiveLocation,
                    isOnSiteLocation = isOnSiteLocation,
                    pulseProgress = livePulseProgress,
                    onClick = { onSelectTab(ActiveTab.PLAN) },
                    testTag = "tab_plan",
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Clock + optional SIM tag
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics { contentDescription = "$clockCd $clockText" },
            ) {
                Text(
                    text = clockText,
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 20.sp,
                        letterSpacing = 0.8.sp,
                        color = DystopiaPalette.Ink,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    modifier = Modifier.testTag("toolbar_clock"),
                )
                if (isSimulated) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.sim_tag),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.7.sp,
                            color = DystopiaPalette.Now,
                        ),
                        modifier = Modifier.testTag("sim_badge"),
                    )
                }
            }

            // Bell / Settings Icon Button (44dp touch container around 40dp visual box)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .testTag("open_settings_button")
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = settingsCd,
                        onClick = onOpenSettings,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DystopiaPalette.IconButtonBg)
                        .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = settingsCd,
                        tint = DystopiaPalette.Ink,
                        modifier = Modifier.size(20.dp),
                    )
                    if (alertsEnabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 8.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(DystopiaPalette.Lime),
                        )
                    }
                }
            }
        }
        if (activeTab != ActiveTab.PLAN) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DystopiaPalette.TabTrack)
                        .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DayTogglePill(
                        label = stringResource(R.string.day_friday_short),
                        selected = selectedDay == FestivalDay.FRIDAY,
                        isLive = liveDay == FestivalDay.FRIDAY,
                        onClick = { onSelectDay(FestivalDay.FRIDAY) },
                        testTag = "day_tab_friday",
                        modifier = Modifier.weight(1f),
                    )
                    DayTogglePill(
                        label = stringResource(R.string.day_saturday_short),
                        selected = selectedDay == FestivalDay.SATURDAY,
                        isLive = liveDay == FestivalDay.SATURDAY,
                        onClick = { onSelectDay(FestivalDay.SATURDAY) },
                        testTag = "day_tab_saturday",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = DystopiaPalette.Line)
    }
}

@Composable
private fun DayTogglePill(
    label: String,
    selected: Boolean,
    isLive: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) DystopiaPalette.Leaf else DystopiaPalette.Bg.copy(alpha = 0f))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp, vertical = 6.dp),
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
private fun SegmentedMapTabButton(
    label: String,
    selected: Boolean,
    hasLiveLocation: Boolean,
    isOnSiteLocation: Boolean,
    pulseProgress: Float,
    onClick: () -> Unit,
    testTag: String,
) {
    val dotColor = when {
        isOnSiteLocation -> DystopiaPalette.Now
        hasLiveLocation -> if (selected) DystopiaPalette.PaperAccent else DystopiaPalette.Lime
        else -> DystopiaPalette.Now
    }

    Row(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) DystopiaPalette.Paper else DystopiaPalette.Bg.copy(alpha = 0f))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .drawBehind {
                    val ringAlpha = (1f - pulseProgress) * 0.65f
                    drawCircle(
                        color = dotColor.copy(alpha = ringAlpha),
                        radius = size.minDimension / 2f + pulseProgress * 5.dp.toPx(),
                    )
                }
                .clip(CircleShape)
                .background(dotColor),
        )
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
    phase: EventPhase,
    onAirHard: Slot?,
    onAirTechno: Slot?,
    modifier: Modifier = Modifier,
) {
    val hardSubtitle = stageSubtitle(phase, onAirHard)
    val technoSubtitle = stageSubtitle(phase, onAirTechno)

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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Spacer(modifier = Modifier.width(44.dp))
            StageHeaderCard(
                title = stringResource(R.string.stage_hard),
                subtitle = hardSubtitle,
                modifier = Modifier.weight(1f),
            )
            StageHeaderCard(
                title = stringResource(R.string.stage_techno),
                subtitle = technoSubtitle,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = DystopiaPalette.Line)
    }
}

@Composable
private fun stageSubtitle(phase: EventPhase, onAir: Slot?): String = when {
    onAir != null -> stringResource(R.string.stage_on_air_format, onAir.name)
    phase == EventPhase.BEFORE -> stringResource(R.string.stage_starts_at)
    else -> stringResource(R.string.stage_ended)
}

@Composable
private fun StageHeaderCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DystopiaPalette.Paper)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title.uppercase(),
            style = TextStyle(
                fontFamily = AntonFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.5.sp,
                color = DystopiaPalette.PaperInk,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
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
