package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase
import com.example.model.ScheduleBounds
import com.example.model.Slot
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily

@Composable
fun BottomNextArtistBar(
    scope: AlertScope,
    phase: EventPhase,
    bounds: ScheduleBounds,
    nowMin: Double,
    nextSlot: Slot?,
    concurrentCount: Int,
    onToggleScope: () -> Unit,
    onScrollToNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kickerText = if (scope == AlertScope.FAV) {
        stringResource(R.string.next_kicker_fav)
    } else {
        stringResource(R.string.next_kicker_all)
    }
    val scopeCd = stringResource(R.string.cd_toggle_scope)
    val nowCd = stringResource(R.string.cd_scroll_now)

    val artistTitle = when {
        nextSlot != null -> nextSlot.name.uppercase()
        phase == EventPhase.AFTER -> stringResource(R.string.next_none_after).uppercase()
        else -> stringResource(R.string.next_none_upcoming).uppercase()
    }
    val metaText = when {
        nextSlot != null -> {
            val base = "${DystopiaSchedule.formatTime(nextSlot.startMin)} · ${nextSlot.stageName} · ${DystopiaSchedule.formatUntil(nextSlot.startMin - nowMin)}"
            if (concurrentCount > 0) {
                val plural = if (concurrentCount > 1) "s" else ""
                "$base · +$concurrentCount autre$plural"
            } else {
                base
            }
        }
        phase == EventPhase.AFTER -> stringResource(R.string.next_none_after_meta)
        else -> stringResource(R.string.next_none_upcoming_time_format, DystopiaSchedule.formatTime(bounds.closeMin))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 16.dp, shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .testTag("bottom_next_bar"),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = DystopiaPalette.Paper,
        contentColor = DystopiaPalette.PaperInk,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .testTag("next_scope_toggle")
                        .clickable(role = Role.Button, onClick = onToggleScope)
                        .semantics { contentDescription = scopeCd }
                        .padding(vertical = 2.dp),
                ) {
                    Text(
                        text = kickerText.uppercase(),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.05.sp,
                            color = DystopiaPalette.PaperAccent,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.drawBehind {
                            val y = size.height + 1.5.dp.toPx()
                            drawLine(
                                color = DystopiaPalette.PaperAccent,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()), 0f),
                            )
                        },
                    )
                }

                Text(
                    text = artistTitle,
                    style = TextStyle(
                        fontFamily = AntonFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 23.sp,
                        lineHeight = 24.sp,
                        color = DystopiaPalette.PaperInk,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .testTag("next_artist_name"),
                )

                Text(
                    text = metaText,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = DystopiaPalette.PaperDim,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .testTag("next_artist_meta"),
                )
            }

            // Circular coral "Go to Now" button (52dp >= 48dp)
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .testTag("scroll_now_button")
                    .clip(CircleShape)
                    .background(DystopiaPalette.Now)
                    .clickable(role = Role.Button, onClick = onScrollToNow),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = nowCd,
                    tint = DystopiaPalette.NowInk,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
fun FloatingToastPill(
    message: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        if (message != null) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .shadow(8.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(DystopiaPalette.Ink)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
                    .testTag("toast_pill"),
            ) {
                Text(
                    text = message,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = DystopiaPalette.PaperInk,
                    ),
                )
            }
        }
    }
}
