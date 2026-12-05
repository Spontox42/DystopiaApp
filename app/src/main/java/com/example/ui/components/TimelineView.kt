package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.example.model.FestivalDay
import com.example.model.Slot
import com.example.model.Stage
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily

@Composable
fun TimelineView(
    selectedDay: FestivalDay,
    nowMin: Double,
    favIds: Set<String>,
    flashingSlotId: String?,
    onToggleFav: (Slot) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalHeightDp = (DystopiaSchedule.timelineYDp(DystopiaSchedule.T1) + 16f).dp
    val daySlots = DystopiaSchedule.slotsFor(selectedDay)
    val hardSlots = daySlots.filter { it.stage == Stage.HARD }
    val technoSlots = daySlots.filter { it.stage == Stage.TECHNO }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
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

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeightDp)
                .testTag("stages_timeline"),
        ) {
            // Dashed hour lines & hour labels (18H .. 4H)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftStart = 44.dp.toPx()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                for (hour in 18..28) {
                    val yPx = DystopiaSchedule.timelineYDp(hour * 60).dp.toPx()
                    drawLine(
                        color = DystopiaPalette.Line,
                        start = Offset(leftStart, yPx),
                        end = Offset(size.width, yPx),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }
            }

            for (hour in 18..28) {
                val yDp = DystopiaSchedule.timelineYDp(hour * 60).dp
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

            // Two stage columns aligned with stage headers
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Spacer(modifier = Modifier.width(44.dp))
                StageColumn(
                    slots = hardSlots,
                    nowMin = nowMin,
                    favIds = favIds,
                    flashingSlotId = flashingSlotId,
                    onToggleFav = onToggleFav,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                StageColumn(
                    slots = technoSlots,
                    nowMin = nowMin,
                    favIds = favIds,
                    flashingSlotId = flashingSlotId,
                    onToggleFav = onToggleFav,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            // Live red/coral "Now" line
            if (nowMin >= DystopiaSchedule.T0 && nowMin <= DystopiaSchedule.T1) {
                val nowY by animateDpAsState(
                    targetValue = DystopiaSchedule.timelineYDp(nowMin).dp,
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
                    // Horizontal coral line from 40dp to right edge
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
                    // Left time badge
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
private fun StageColumn(
    slots: List<Slot>,
    nowMin: Double,
    favIds: Set<String>,
    flashingSlotId: String?,
    onToggleFav: (Slot) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        slots.forEach { slot ->
            val isFav = slot.id in favIds
            val isLive = nowMin >= slot.startMin && nowMin < slot.endMin
            val isPast = nowMin >= slot.endMin
            val progress = if (isLive) {
                ((nowMin - slot.startMin) / (slot.endMin - slot.startMin))
                    .toFloat()
                    .coerceIn(0f, 1f)
            } else {
                0f
            }

            TimelineSlotBlock(
                slot = slot,
                isFav = isFav,
                isLive = isLive,
                isPast = isPast,
                isFlashing = flashingSlotId == slot.id,
                liveProgress = progress,
                onClick = { onToggleFav(slot) },
            )
        }
    }
}

@Composable
private fun TimelineSlotBlock(
    slot: Slot,
    isFav: Boolean,
    isLive: Boolean,
    isPast: Boolean,
    isFlashing: Boolean,
    liveProgress: Float,
    onClick: () -> Unit,
) {
    val topDp = (DystopiaSchedule.timelineYDp(slot.startMin) + 1f).dp
    val heightDp = (slot.durationMin * DystopiaSchedule.PPM - 2f).dp

    val baseBg = if (isFav) DystopiaPalette.Leaf else DystopiaPalette.Moss
    val bgColor = if (isPast) {
        // Simulates CSS filter: saturate(.45) brightness(.72)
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
        !isFav && isLive -> 0.8f
        !isFav -> 0.5f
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
    val accessibilityDesc = "${slot.name}, $startText à $endText, ${slot.stage.label}"
    val selectedStateText = if (isFav) "Dans ma sélection" else "Hors sélection"

    val borderWidth = when {
        isFlashing -> 3.dp
        isLive -> 2.dp
        else -> 1.dp
    }
    val borderColor = when {
        isFlashing -> DystopiaPalette.Lime.copy(alpha = flashAlpha)
        isLive -> DystopiaPalette.Lime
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
                        ambientColor = DystopiaPalette.LimeGlow,
                        spotColor = DystopiaPalette.LimeGlow,
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(bgColor)
            .border(borderWidth, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = accessibilityDesc
                stateDescription = selectedStateText
            },
    ) {
        // Favorite lime star in top-left
        if (isFav) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = DystopiaPalette.Lime,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 4.dp, start = 4.dp)
                    .size(11.dp),
            )
        }

        // LIVE pill in top-right
        if (isLive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DystopiaPalette.Lime)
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

        // Centered slot content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "$startText – $endText",
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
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
                    fontSize = 14.5.sp,
                    lineHeight = 15.5.sp,
                    letterSpacing = 0.3.sp,
                    color = DystopiaPalette.BlockInk,
                ),
                maxLines = if (slot.durationMin <= 30) 1 else 2,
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

        // Bottom live progress bar (3dp)
        if (isLive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(liveProgress)
                    .height(3.dp)
                    .background(DystopiaPalette.Lime),
            )
        }
    }
}
