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
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily
import kotlin.math.max

@Composable
fun SelectionEmptyState(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.selection_empty),
        style = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            color = DystopiaPalette.Dim,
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
            .padding(top = if (isFirst) 14.dp else 10.dp),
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
    val slot = item.slot
    val shape = RoundedCornerShape(14.dp)
    val startText = DystopiaSchedule.formatTime(slot.startMin)
    val endText = DystopiaSchedule.formatTime(slot.endMin)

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
                        ambientColor = DystopiaPalette.LimeGlow,
                        spotColor = DystopiaPalette.LimeGlow,
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(DystopiaPalette.Paper)
            .then(
                if (item.isLive) {
                    Modifier.border(2.dp, DystopiaPalette.Lime, shape)
                } else {
                    Modifier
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$startText – $endText",
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = DystopiaPalette.PaperDim,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                    if (item.isLive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(DystopiaPalette.Lime)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.badge_live),
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.7.sp,
                                    color = DystopiaPalette.LimeInk,
                                ),
                            )
                        }
                    }
                }
                Text(
                    text = slot.stage.label.uppercase(),
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp,
                        color = DystopiaPalette.PaperStageLabel,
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
                        color = DystopiaPalette.PaperInk,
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
                            color = DystopiaPalette.PaperDim,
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
                    .background(DystopiaPalette.Leaf),
            )
        }
    }
}

@Composable
private fun SelectionGapCard(item: SelectionListItem.GapRow) {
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
                    color = DystopiaPalette.GapStripe,
                    start = Offset(x, size.height),
                    end = Offset(x + size.height, 0f),
                    strokeWidth = stripeWidth,
                )
                x += step
            }
            val strokePx = 1.5.dp.toPx()
            drawRoundRect(
                color = DystopiaPalette.GapBorder,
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
                        .background(DystopiaPalette.Now),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(DystopiaPalette.Now)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = item.nowLabel,
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = DystopiaPalette.NowInk,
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
                    .background(DystopiaPalette.Bg2)
                    .padding(horizontal = 12.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "$startText – $endText",
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 22.sp,
                        letterSpacing = 0.9.sp,
                        color = DystopiaPalette.Ink,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(DystopiaPalette.Bg2)
                    .padding(horizontal = 8.dp, vertical = 1.dp),
            ) {
                Text(
                    text = stringResource(R.string.gap_nothing_planned),
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        color = DystopiaPalette.Dim,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SelectionNowMarker(timeLabel: String) {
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
                .background(DystopiaPalette.Now),
        )
        Text(
            text = stringResource(R.string.now_marker_format, timeLabel).uppercase(),
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                color = DystopiaPalette.Now,
                fontFeatureSettings = "tnum",
            ),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(DystopiaPalette.Now),
        )
    }
}
