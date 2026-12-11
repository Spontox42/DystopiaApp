package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.DystopiaSchedule
import com.example.model.EventDay
import com.example.model.ScheduleBounds
import com.example.model.Slot
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily

@Composable
fun TimelineView(
    selectedDay: EventDay,
    bounds: ScheduleBounds,
    nowMin: Double,
    favIds: Set<String>,
    editMode: Boolean,
    searchQuery: String,
    flashingSlotId: String?,
    horizontalScrollState: ScrollState,
    onToggleFav: (Slot) -> Unit,
    onEditSlot: (Slot) -> Unit,
    onAddSlot: (String) -> Unit,
    onBulkImport: (String) -> Unit,
    onAddStage: () -> Unit,
    onAddDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalHeightDp = (bounds.yDp(bounds.axisEndMin) + 16f).dp
    val stages = selectedDay.stages
    val useHorizontalScroll = stages.size >= 3
    val normalizedQuery = searchQuery.trim().lowercase()
    val defaultStageId = stages.firstOrNull()?.id ?: ""

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        if (editMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DystopiaPalette.TabTrack)
                    .border(1.dp, DystopiaPalette.Lime.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.edit_banner_hint),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = DystopiaPalette.Ink,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EditActionChip(
                        label = stringResource(R.string.edit_btn_add_set),
                        primary = true,
                        onClick = { onAddSlot(defaultStageId) },
                        testTag = "edit_add_set_btn",
                        modifier = Modifier.weight(1f),
                    )
                    EditActionChip(
                        label = stringResource(R.string.edit_btn_bulk_import),
                        primary = false,
                        onClick = { onBulkImport(defaultStageId) },
                        testTag = "edit_bulk_import_btn",
                        modifier = Modifier.weight(1.2f),
                    )
                    EditActionChip(
                        label = stringResource(R.string.edit_btn_add_stage),
                        primary = false,
                        onClick = onAddStage,
                        testTag = "edit_add_stage_btn",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.timeline_hint),
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = DystopiaPalette.Dim,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeightDp)
                .testTag("stages_timeline"),
        ) {
            // Dashed hour lines & hour labels
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftStart = 44.dp.toPx()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                for (hour in bounds.axisStartHour..bounds.axisEndHour) {
                    val yPx = bounds.yDp(hour * 60).dp.toPx()
                    drawLine(
                        color = DystopiaPalette.Line,
                        start = Offset(leftStart, yPx),
                        end = Offset(size.width, yPx),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }
            }

            for (hour in bounds.axisStartHour..bounds.axisEndHour) {
                val yDp = bounds.yDp(hour * 60).dp
                Text(
                    text = "${hour % 24}H",
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 15.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.6.sp,
                        color = DystopiaPalette.Ink,
                    ),
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .width(38.dp)
                        .offset(y = (yDp - 8.dp).coerceAtLeast(0.dp)),
                )
            }

            // Stage columns (1-2 fill width, 3+ scroll horizontally synced with StickyStageHeaders)
            Row(modifier = Modifier.fillMaxSize()) {
                Spacer(modifier = Modifier.width(44.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (useHorizontalScroll) Modifier.horizontalScroll(horizontalScrollState) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    stages.forEach { stage ->
                        val stageSlots = selectedDay.slots.filter { it.stageId == stage.id }
                        StageColumn(
                            slots = stageSlots,
                            bounds = bounds,
                            nowMin = nowMin,
                            favIds = favIds,
                            editMode = editMode,
                            normalizedQuery = normalizedQuery,
                            isSingleColumn = stages.size == 1,
                            flashingSlotId = flashingSlotId,
                            onSlotClick = { slot ->
                                if (editMode) onEditSlot(slot) else onToggleFav(slot)
                            },
                            onSlotLongClick = { slot -> onEditSlot(slot) },
                            onEmptyStageAdd = { onAddSlot(stage.id) },
                            modifier = (if (useHorizontalScroll) Modifier.width(156.dp) else Modifier.weight(1f))
                                .fillMaxHeight(),
                        )
                    }
                }
            }

            // Live coral "Now" line
            if (nowMin >= bounds.axisStartMin && nowMin <= bounds.axisEndMin) {
                val nowY by animateDpAsState(
                    targetValue = bounds.yDp(nowMin).dp,
                    animationSpec = tween(durationMillis = 800),
                    label = "nowLineY",
                )
                val nowLabel = DystopiaSchedule.formatTime(nowMin)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (nowY - 10.dp).coerceAtLeast(0.dp))
                        .zIndex(6f)
                        .testTag("timeline_now_line"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 40.dp, top = 9.dp)
                            .height(2.dp)
                            .shadow(
                                elevation = 8.dp,
                                ambientColor = DystopiaPalette.NowGlow,
                                spotColor = DystopiaPalette.NowGlow,
                            )
                            .background(DystopiaPalette.Now),
                    )
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(DystopiaPalette.Now)
                            .padding(horizontal = 3.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = nowLabel,
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                color = DystopiaPalette.NowInk,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditActionChip(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(8.dp))
            .background(if (primary) DystopiaPalette.Lime else DystopiaPalette.Bg2)
            .border(
                1.dp,
                if (primary) DystopiaPalette.Lime else DystopiaPalette.Line,
                RoundedCornerShape(8.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (primary) DystopiaPalette.LimeInk else DystopiaPalette.Ink,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StageColumn(
    slots: List<Slot>,
    bounds: ScheduleBounds,
    nowMin: Double,
    favIds: Set<String>,
    editMode: Boolean,
    normalizedQuery: String,
    isSingleColumn: Boolean,
    flashingSlotId: String?,
    onSlotClick: (Slot) -> Unit,
    onSlotLongClick: (Slot) -> Unit,
    onEmptyStageAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        if (slots.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 44.dp, start = 6.dp, end = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DystopiaPalette.TabTrack)
                    .border(1.dp, DystopiaPalette.Line, RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onEmptyStageAdd)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.empty_stage_hint),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = DystopiaPalette.Dim,
                    ),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.edit_btn_add_set),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = DystopiaPalette.Lime,
                    ),
                )
            }
        } else {
            slots.forEach { slot ->
                val isFav = slot.id in favIds
                val isLive = nowMin >= slot.startMin && nowMin < slot.endMin
                val isPast = nowMin >= slot.endMin
                val progress = if (isLive) {
                    ((nowMin - slot.startMin) / slot.durationMin)
                        .toFloat()
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }
                val matchesSearch = normalizedQuery.isEmpty() ||
                    slot.name.lowercase().contains(normalizedQuery) ||
                    slot.sub.lowercase().contains(normalizedQuery) ||
                    slot.stageName.lowercase().contains(normalizedQuery)

                TimelineSlotBlock(
                    slot = slot,
                    bounds = bounds,
                    isFav = isFav,
                    isLive = isLive,
                    isPast = isPast,
                    editMode = editMode,
                    dimmedBySearch = !matchesSearch,
                    isSingleColumn = isSingleColumn,
                    isFlashing = flashingSlotId == slot.id,
                    liveProgress = progress,
                    onClick = { onSlotClick(slot) },
                    onLongClick = { onSlotLongClick(slot) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineSlotBlock(
    slot: Slot,
    bounds: ScheduleBounds,
    isFav: Boolean,
    isLive: Boolean,
    isPast: Boolean,
    editMode: Boolean,
    dimmedBySearch: Boolean,
    isSingleColumn: Boolean,
    isFlashing: Boolean,
    liveProgress: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val topDp = (bounds.yDp(slot.startMin) + 1f).dp
    val heightDp = (slot.durationMin * bounds.ppm - 2f).coerceAtLeast(32f).dp

    val stageLeaf = Color(slot.stageColor.leafHex)
    val stageMoss = Color(slot.stageColor.mossHex)
    val stageAccent = Color(slot.stageColor.accentHex)

    val baseBg = if (isFav) stageLeaf else stageMoss
    val bgColor = if (isPast) {
        Color(
            red = (baseBg.red * 0.62f + 0.08f).coerceIn(0f, 1f),
            green = (baseBg.green * 0.62f + 0.08f).coerceIn(0f, 1f),
            blue = (baseBg.blue * 0.62f + 0.08f).coerceIn(0f, 1f),
            alpha = 1f,
        )
    } else {
        baseBg
    }

    val blockAlpha = when {
        dimmedBySearch -> 0.22f
        !isFav && isLive -> 0.82f
        !isFav && !editMode -> 0.55f
        else -> 1f
    }

    val flashAlpha = if (isFlashing) {
        val infinite = rememberInfiniteTransition(label = "slotFlash")
        val a by infinite.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 350),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "flashPulse",
        )
        a
    } else {
        0f
    }

    val shape = RoundedCornerShape(8.dp)
    val startText = DystopiaSchedule.formatTime(slot.startMin)
    val endText = DystopiaSchedule.formatTime(slot.endMin)
    val accessibilityDesc = "${slot.name}, $startText à $endText, ${slot.stageName}"
    val selectedStateText = if (isFav) "Dans ma sélection" else "Hors sélection"

    val borderWidth = when {
        isFlashing -> 3.dp
        isLive -> 2.dp
        editMode -> 1.5.dp
        else -> 1.dp
    }
    val borderColor = when {
        isFlashing -> stageAccent.copy(alpha = flashAlpha)
        isLive -> stageAccent
        editMode -> stageAccent.copy(alpha = 0.65f)
        else -> DystopiaPalette.BlockBorder
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = topDp)
            .height(heightDp)
            .zIndex(if (isLive || isFlashing) 3f else 1f)
            .testTag("slot_${slot.id}")
            .alpha(blockAlpha)
            .then(
                if (isLive) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = shape,
                        ambientColor = stageAccent.copy(alpha = 0.5f),
                        spotColor = stageAccent.copy(alpha = 0.5f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(bgColor)
            .border(borderWidth, borderColor, shape)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                contentDescription = accessibilityDesc
                stateDescription = selectedStateText
            },
    ) {
        if (isFav) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = stageAccent,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 4.dp, start = 4.dp)
                    .size(11.dp),
            )
        }

        if (editMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DystopiaPalette.Paper)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = DystopiaPalette.PaperInk,
                    modifier = Modifier.size(10.dp),
                )
            }
        } else if (isLive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(stageAccent)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = stringResource(R.string.badge_live),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 8.5.sp,
                        letterSpacing = 0.7.sp,
                        color = DystopiaPalette.LimeInk,
                    ),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "$startText – $endText · ${slot.durationMin}'",
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isSingleColumn) 11.5.sp else 10.sp,
                    letterSpacing = 0.3.sp,
                    color = DystopiaPalette.BlockInk.copy(alpha = 0.92f),
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Text(
                text = slot.name.uppercase(),
                style = TextStyle(
                    fontFamily = AntonFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = if (isSingleColumn) 17.sp else 14.5.sp,
                    lineHeight = if (isSingleColumn) 18.sp else 15.5.sp,
                    letterSpacing = 0.4.sp,
                    color = DystopiaPalette.BlockInk,
                ),
                maxLines = if (slot.durationMin <= 25) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (slot.sub.isNotEmpty() && slot.durationMin >= 45) {
                Text(
                    text = slot.sub.uppercase(),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.3.sp,
                        color = DystopiaPalette.BlockInk.copy(alpha = 0.85f),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (isLive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(liveProgress)
                    .height(3.dp)
                    .background(stageAccent),
            )
        }
    }
}
