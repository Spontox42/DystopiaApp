package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DystopiaSchedule
import com.example.model.SelectionListItem
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.InterFontFamily
import kotlin.math.max

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.example.ui.theme.LocalEventPalette

@Composable
fun SelectionSummaryHeader(
    setCount: Int,
    totalMinutes: Int,
    conflictCount: Int,
    onCopy: () -> Unit,
    onExportIcs: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEventPalette.current
    val durationText = DystopiaSchedule.formatDurationHuman(totalMinutes)
    val summaryText = if (setCount == 1) {
        stringResource(R.string.selection_summary_one_format, durationText)
    } else {
        stringResource(R.string.selection_summary_format, setCount, durationText)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = summaryText,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = palette.dim,
                fontFeatureSettings = "tnum",
            ),
        )
        if (conflictCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.now)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = if (conflictCount == 1) {
                        stringResource(R.string.selection_conflict_one)
                    } else {
                        stringResource(R.string.selection_conflict_plural, conflictCount)
                    },
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        color = palette.nowInk,
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.tabTrack)
                .border(1.dp, palette.line, RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onCopy)
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.selection_copy),
                tint = palette.ink,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = stringResource(R.string.selection_copy),
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = palette.ink,
                ),
            )
        }
        Row(
            modifier = Modifier
                .testTag("selection_export_ics_button")
                .clip(RoundedCornerShape(8.dp))
                .background(palette.tabTrack)
                .border(1.dp, palette.line, RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onExportIcs)
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = stringResource(R.string.selection_export_ics),
                tint = palette.ink,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = stringResource(R.string.selection_export_ics),
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = palette.ink,
                ),
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.tabTrack)
                .border(1.dp, palette.line, RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onShare)
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = stringResource(R.string.selection_share),
                tint = palette.lime,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = stringResource(R.string.selection_share),
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = palette.lime,
                ),
            )
        }
    }
}

@Composable
fun SelectionEmptyState(modifier: Modifier = Modifier) {
    val palette = LocalEventPalette.current
    Text(
        text = stringResource(R.string.selection_empty),
        style = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            color = palette.dim,
        ),
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .testTag("selection_empty_state"),
    )
}

@Composable
fun SelectionListItemRow(
    item: SelectionListItem,
    isFirst: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = if (isFirst) 10.dp else 10.dp),
    ) {
        when (item) {
            is SelectionListItem.SlotRow -> SelectionSlotCard(item = item)
            is SelectionListItem.GapRow -> SelectionGapCard(item = item)
            is SelectionListItem.NowMarker -> SelectionNowMarker(timeLabel = item.timeLabel)
        }
    }
}

@Composable
private fun SelectionSlotCard(item: SelectionListItem.SlotRow) {
    val palette = LocalEventPalette.current
    val slot = item.slot
    val shape = RoundedCornerShape(14.dp)
    val startText = DystopiaSchedule.formatTime(slot.startMin)
    val endText = DystopiaSchedule.formatTime(slot.endMin)
    val stageLeaf = Color(slot.stageColor.leafHex)
    val stageAccent = Color(slot.stageColor.accentHex)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selection_row_${slot.id}")
            .alpha(if (item.isPast) 0.5f else 1f)
            .then(
                if (item.isLive) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = shape,
                        ambientColor = stageAccent.copy(alpha = 0.5f),
                        spotColor = stageAccent.copy(alpha = 0.5f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(palette.paper)
            .then(
                when {
                    item.isLive -> Modifier.border(2.dp, stageAccent, shape)
                    item.hasConflict -> Modifier.border(1.5.dp, palette.now, shape)
                    else -> Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.padding(end = 14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "$startText – $endText",
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.paperDim,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                    if (item.isLive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(stageAccent)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.badge_live),
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.7.sp,
                                    color = palette.limeInk,
                                ),
                            )
                        }
                    }
                    if (item.hasConflict) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.now)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.badge_conflict),
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 8.5.sp,
                                    letterSpacing = 0.6.sp,
                                    color = palette.nowInk,
                                ),
                            )
                        }
                    }
                }
                Text(
                    text = slot.stageName.uppercase(),
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp,
                        color = stageLeaf,
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = slot.name.uppercase(),
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 24.sp,
                        lineHeight = 25.sp,
                        color = palette.paperInk,
                    ),
                    textAlign = TextAlign.End,
                )
                if (slot.sub.isNotEmpty()) {
                    Text(
                        text = slot.sub,
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            letterSpacing = 0.4.sp,
                            color = palette.paperDim,
                        ),
                        textAlign = TextAlign.End,
                    )
                }
            }
        }

        if (item.isLive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(item.progress)
                    .height(4.dp)
                    .background(stageLeaf),
            )
        }
    }
}

@Composable
private fun SelectionGapCard(item: SelectionListItem.GapRow) {
    val palette = LocalEventPalette.current
    val gapHeight = max(56f, (item.endMin - item.startMin) * 0.9f).dp
    val shape = RoundedCornerShape(14.dp)
    val startText = DystopiaSchedule.formatTime(item.startMin)
    val endText = DystopiaSchedule.formatTime(item.endMin)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(gapHeight)
            .alpha(if (item.isPast) 0.45f else 1f)
            .clip(shape),
    ) {
        val boxHeight = maxHeight

        // Diagonal hatched stripes + dashed rounded border
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 16.dp.toPx()
            val stripeWidth = 8.dp.toPx()
            val diag = size.width + size.height
            var x = -size.height
            while (x < diag) {
                drawLine(
                    color = palette.gapStripe,
                    start = Offset(x, size.height),
                    end = Offset(x + size.height, 0f),
                    strokeWidth = stripeWidth,
                )
                x += step
            }
            val strokePx = 1.5.dp.toPx()
            drawRoundRect(
                color = palette.gapBorder,
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(
                    width = strokePx,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f),
                ),
            )
        }

        // Embedded "now" line inside gap if currently inside this gap
        if (item.nowFraction != null && item.nowLabel != null) {
            val lineY = boxHeight * item.nowFraction
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (lineY - 11.dp).coerceIn(0.dp, (boxHeight - 22.dp).coerceAtLeast(0.dp)))
                    .testTag("selection_gap_now"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .height(2.dp)
                        .background(palette.now),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(palette.now)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = item.nowLabel,
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = palette.nowInk,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.bg2)
                    .padding(horizontal = 12.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "$startText – $endText",
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 22.sp,
                        letterSpacing = 0.9.sp,
                        color = palette.ink,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.bg2)
                    .padding(horizontal = 8.dp, vertical = 1.dp),
            ) {
                Text(
                    text = stringResource(R.string.gap_nothing_planned),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        color = palette.dim,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SelectionNowMarker(timeLabel: String) {
    val palette = LocalEventPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("selection_now_marker"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(palette.now),
        )
        Text(
            text = stringResource(R.string.now_marker_format, timeLabel).uppercase(),
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                color = palette.now,
                fontFeatureSettings = "tnum",
            ),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(palette.now),
        )
    }
}
