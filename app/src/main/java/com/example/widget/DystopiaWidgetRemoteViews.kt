package com.example.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.model.ActiveTab
import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase

internal object DystopiaWidgetRemoteViews {

    fun buildMainViews(context: Context, snapshot: DystopiaWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_dystopia_lockscreen)

        views.setTextViewText(R.id.widget_title, snapshot.eventTitle)
        bindCommonHeader(views, context, snapshot, hasUpdatedTime = true)

        views.setOnClickPendingIntent(
            R.id.widget_main_area,
            openAppPendingIntent(context, targetTab = null, targetDayId = snapshot.day.id, requestCode = REQ_MAIN_OPEN),
        )

        val openStr = DystopiaSchedule.formatTime(snapshot.bounds.openMin)
        val closeStr = DystopiaSchedule.formatTime(snapshot.bounds.closeMin)
        val mainStageName = snapshot.mainStage.stage.name

        val live = snapshot.liveSlot
        when {
            live != null -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.badge_live))
                views.setViewVisibility(
                    R.id.widget_live_star,
                    if (snapshot.liveFromSelection) View.VISIBLE else View.GONE,
                )
                views.setTextViewText(R.id.widget_live_stage, live.stageName)
                views.setTextViewText(
                    R.id.widget_live_time,
                    "${DystopiaSchedule.formatTime(live.startMin)} – ${DystopiaSchedule.formatTime(live.endMin)}",
                )
                views.setViewVisibility(R.id.widget_live_time, View.VISIBLE)
                views.setTextViewText(R.id.widget_live_artist, live.name.uppercase())

                val remText = snapshot.liveRemainingMinutes?.let { rem ->
                    context.getString(
                        R.string.widget_ends_in_format,
                        DystopiaWidgetSnapshot.formatCompactCountdown(rem),
                    )
                }.orEmpty()
                val subText = if (live.sub.isNotEmpty() && remText.isNotEmpty()) {
                    "${live.sub} · $remText"
                } else {
                    remText.ifEmpty { live.sub }
                }
                views.setTextViewText(R.id.widget_live_sub, subText)
                views.setViewVisibility(
                    R.id.widget_live_sub,
                    if (subText.isNotEmpty()) View.VISIBLE else View.GONE,
                )
                views.setViewVisibility(R.id.widget_live_progress, View.VISIBLE)
                views.setProgressBar(R.id.widget_live_progress, 100, snapshot.liveProgressPercent, false)
            }
            snapshot.phase == EventPhase.BEFORE -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.widget_badge_soon))
                views.setViewVisibility(R.id.widget_live_star, View.GONE)
                views.setTextViewText(R.id.widget_live_stage, mainStageName)
                views.setViewVisibility(R.id.widget_live_time, View.GONE)
                views.setTextViewText(R.id.widget_live_artist, context.getString(R.string.widget_before_time_format, openStr))
                val openCountdown = DystopiaWidgetSnapshot.formatCompactCountdown(
                    (snapshot.bounds.openMin - snapshot.nowMin).coerceAtLeast(0.0),
                )
                views.setTextViewText(R.id.widget_live_sub, openCountdown)
                views.setViewVisibility(R.id.widget_live_sub, View.VISIBLE)
                views.setViewVisibility(R.id.widget_live_progress, View.GONE)
            }
            snapshot.phase == EventPhase.AFTER -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.widget_badge_done))
                views.setViewVisibility(R.id.widget_live_star, View.GONE)
                views.setTextViewText(R.id.widget_live_stage, mainStageName)
                views.setViewVisibility(R.id.widget_live_time, View.GONE)
                views.setTextViewText(R.id.widget_live_artist, context.getString(R.string.widget_after_title))
                views.setTextViewText(R.id.widget_live_sub, context.getString(R.string.widget_after_sub))
                views.setViewVisibility(R.id.widget_live_sub, View.VISIBLE)
                views.setViewVisibility(R.id.widget_live_progress, View.GONE)
            }
            else -> {
                views.setTextViewText(R.id.widget_live_badge, context.getString(R.string.widget_badge_break))
                views.setViewVisibility(R.id.widget_live_star, View.GONE)
                views.setTextViewText(R.id.widget_live_stage, mainStageName)
                views.setViewVisibility(R.id.widget_live_time, View.GONE)
                views.setTextViewText(R.id.widget_live_artist, context.getString(R.string.widget_break_title))
                views.setTextViewText(R.id.widget_live_sub, context.getString(R.string.widget_break_sub))
                views.setViewVisibility(R.id.widget_live_sub, View.VISIBLE)
                views.setViewVisibility(R.id.widget_live_progress, View.GONE)
            }
        }

        val kickerRes = if (snapshot.effectiveScope == AlertScope.FAV) {
            R.string.next_kicker_fav
        } else {
            R.string.next_kicker_all
        }
        views.setTextViewText(R.id.widget_next_kicker, context.getString(kickerRes))

        val next = snapshot.nextSlot
        if (next != null) {
            val countdown = snapshot.nextCountdownMinutes?.let {
                DystopiaWidgetSnapshot.formatCompactCountdown(it)
            }.orEmpty()
            views.setTextViewText(R.id.widget_next_countdown, countdown)
            views.setViewVisibility(R.id.widget_next_countdown, View.VISIBLE)
            views.setTextViewText(R.id.widget_next_artist, next.name.uppercase())
            views.setTextViewText(
                R.id.widget_next_meta,
                formatNextMeta(context, next.startMin, next.stageName, snapshot.nextConcurrentCount),
            )
            views.setViewVisibility(R.id.widget_next_meta, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_next_countdown, View.GONE)
            val emptyTitle = if (snapshot.phase == EventPhase.AFTER) {
                context.getString(R.string.next_none_after)
            } else {
                context.getString(R.string.next_none_upcoming)
            }
            val emptyMeta = if (snapshot.phase == EventPhase.AFTER) {
                context.getString(R.string.next_none_after_meta)
            } else {
                context.getString(R.string.next_none_upcoming_time_format, closeStr)
            }
            views.setTextViewText(R.id.widget_next_artist, emptyTitle)
            views.setTextViewText(R.id.widget_next_meta, emptyMeta)
            views.setViewVisibility(R.id.widget_next_meta, View.VISIBLE)
        }

        return views
    }

    fun buildStagesViews(context: Context, snapshot: DystopiaWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_dystopia_stages)
        bindCommonHeader(views, context, snapshot, hasUpdatedTime = true)

        val stageCount = snapshot.stageStates.size
        val headerTitle = when {
            stageCount <= 1 -> context.getString(R.string.widget_stages_header)
            stageCount == 2 -> context.getString(R.string.widget_stages_count_format, stageCount)
            else -> context.getString(R.string.widget_stages_more_format, stageCount)
        }
        views.setTextViewText(R.id.stages_header_title, headerTitle)

        val openStagesIntent = openAppPendingIntent(
            context,
            ActiveTab.SALLES,
            snapshot.day.id,
            REQ_STAGES_OPEN,
        )
        views.setOnClickPendingIntent(R.id.stage_hard_card, openStagesIntent)
        views.setOnClickPendingIntent(R.id.stage_techno_card, openStagesIntent)

        val prioritizedStages = if (stageCount > 2) {
            snapshot.stageStates.sortedWith(
                compareByDescending<StageWidgetState> { it.isLiveFavorite }
                    .thenByDescending { it.liveSlot != null }
                    .thenByDescending { it.isNextFavorite }
                    .thenByDescending { it.nextSlot != null },
            )
        } else {
            snapshot.stageStates
        }

        val firstStage = prioritizedStages.getOrNull(0) ?: snapshot.mainStage
        val secondStage = prioritizedStages.getOrNull(1)

        views.setTextViewText(R.id.hard_stage_label, firstStage.stage.name)
        val highlightFirst = firstStage.isLiveFavorite ||
            (secondStage == null && (firstStage.liveSlot != null || snapshot.phase == EventPhase.BEFORE)) ||
            (secondStage != null && !secondStage.isLiveFavorite && firstStage.liveSlot != null)
        bindStageCard(
            views = views,
            context = context,
            snapshot = snapshot,
            state = firstStage,
            highlightCard = highlightFirst,
            cardId = R.id.stage_hard_card,
            badgeId = R.id.hard_badge,
            starId = R.id.hard_star,
            timeId = R.id.hard_time,
            artistId = R.id.hard_artist,
            progressId = R.id.hard_progress,
            nextId = R.id.hard_next,
            remainingId = R.id.hard_remaining,
        )

        if (secondStage != null) {
            views.setViewVisibility(R.id.stage_techno_card, View.VISIBLE)
            views.setTextViewText(R.id.techno_stage_label, secondStage.stage.name)
            bindStageCard(
                views = views,
                context = context,
                snapshot = snapshot,
                state = secondStage,
                highlightCard = secondStage.isLiveFavorite,
                cardId = R.id.stage_techno_card,
                badgeId = R.id.techno_badge,
                starId = R.id.techno_star,
                timeId = R.id.techno_time,
                artistId = R.id.techno_artist,
                progressId = R.id.techno_progress,
                nextId = R.id.techno_next,
                remainingId = R.id.techno_remaining,
            )
        } else {
            views.setViewVisibility(R.id.stage_techno_card, View.GONE)
        }
        return views
    }

    private fun bindStageCard(
        views: RemoteViews,
        context: Context,
        snapshot: DystopiaWidgetSnapshot,
        state: StageWidgetState,
        highlightCard: Boolean,
        cardId: Int,
        badgeId: Int,
        starId: Int,
        timeId: Int,
        artistId: Int,
        progressId: Int,
        nextId: Int,
        remainingId: Int,
    ) {
        val bgRes = if (highlightCard && snapshot.phase != EventPhase.AFTER) {
            R.drawable.bg_widget_live_pill
        } else {
            R.drawable.bg_widget_tile
        }
        views.setInt(cardId, "setBackgroundResource", bgRes)

        val live = state.liveSlot
        val next = state.nextSlot
        val openStr = DystopiaSchedule.formatTime(snapshot.bounds.openMin)
        when {
            live != null -> {
                views.setTextViewText(badgeId, context.getString(R.string.badge_live))
                views.setViewVisibility(starId, if (state.isLiveFavorite) View.VISIBLE else View.GONE)
                views.setTextViewText(
                    timeId,
                    "${DystopiaSchedule.formatTime(live.startMin)} – ${DystopiaSchedule.formatTime(live.endMin)}",
                )
                views.setViewVisibility(timeId, View.VISIBLE)
                views.setTextViewText(artistId, live.name.uppercase())
                views.setViewVisibility(progressId, View.VISIBLE)
                views.setProgressBar(progressId, 100, state.liveProgressPercent, false)

                val nextLabel = if (next != null) {
                    val fmt = if (state.isNextFavorite) {
                        R.string.widget_stage_up_next_fav_format
                    } else {
                        R.string.widget_stage_up_next_format
                    }
                    context.getString(fmt, next.name, DystopiaSchedule.formatTime(next.startMin))
                } else {
                    context.getString(R.string.widget_stage_no_more)
                }
                views.setTextViewText(nextId, nextLabel)

                val remText = state.liveRemainingMinutes?.let { rem ->
                    context.getString(
                        R.string.widget_ends_in_format,
                        DystopiaWidgetSnapshot.formatCompactCountdown(rem),
                    )
                }.orEmpty()
                views.setTextViewText(remainingId, remText)
                views.setViewVisibility(remainingId, if (remText.isNotEmpty()) View.VISIBLE else View.GONE)
            }
            snapshot.phase == EventPhase.BEFORE -> {
                views.setTextViewText(badgeId, context.getString(R.string.widget_badge_soon))
                views.setViewVisibility(starId, if (state.isNextFavorite) View.VISIBLE else View.GONE)
                if (next != null) {
                    views.setTextViewText(timeId, DystopiaSchedule.formatTime(next.startMin))
                    views.setViewVisibility(timeId, View.VISIBLE)
                    views.setTextViewText(artistId, next.name.uppercase())
                    views.setTextViewText(
                        nextId,
                        context.getString(
                            R.string.widget_stage_first_format,
                            DystopiaSchedule.formatTime(next.startMin),
                            DystopiaSchedule.formatTime(next.endMin),
                        ),
                    )
                } else {
                    views.setViewVisibility(timeId, View.GONE)
                    views.setTextViewText(artistId, context.getString(R.string.widget_before_time_format, openStr))
                    views.setTextViewText(nextId, context.getString(R.string.stage_starts_at_format, openStr))
                }
                views.setViewVisibility(progressId, View.GONE)
                val countdown = DystopiaWidgetSnapshot.formatCompactCountdown(
                    (snapshot.bounds.openMin - snapshot.nowMin).coerceAtLeast(0.0),
                )
                views.setTextViewText(remainingId, countdown)
                views.setViewVisibility(remainingId, View.VISIBLE)
            }
            snapshot.phase == EventPhase.AFTER -> {
                views.setTextViewText(badgeId, context.getString(R.string.widget_badge_done))
                views.setViewVisibility(starId, View.GONE)
                views.setViewVisibility(timeId, View.GONE)
                views.setTextViewText(artistId, context.getString(R.string.stage_ended))
                views.setViewVisibility(progressId, View.GONE)
                views.setTextViewText(nextId, context.getString(R.string.widget_after_title))
                views.setViewVisibility(remainingId, View.GONE)
            }
            else -> {
                views.setTextViewText(badgeId, context.getString(R.string.widget_badge_break))
                views.setViewVisibility(starId, View.GONE)
                views.setViewVisibility(timeId, View.GONE)
                views.setTextViewText(artistId, context.getString(R.string.widget_break_title))
                views.setViewVisibility(progressId, View.GONE)
                if (next != null) {
                    val fmt = if (state.isNextFavorite) {
                        R.string.widget_stage_up_next_fav_format
                    } else {
                        R.string.widget_stage_up_next_format
                    }
                    views.setTextViewText(
                        nextId,
                        context.getString(fmt, next.name, DystopiaSchedule.formatTime(next.startMin)),
                    )
                    views.setTextViewText(
                        remainingId,
                        DystopiaWidgetSnapshot.formatCompactCountdown((next.startMin - snapshot.nowMin).coerceAtLeast(0.0)),
                    )
                    views.setViewVisibility(remainingId, View.VISIBLE)
                } else {
                    views.setTextViewText(nextId, context.getString(R.string.widget_stage_no_more))
                    views.setViewVisibility(remainingId, View.GONE)
                }
            }
        }
    }

    fun buildSelectionViews(context: Context, snapshot: DystopiaWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_dystopia_selection)
        bindCommonHeader(views, context, snapshot, hasUpdatedTime = false)

        val countText = if (snapshot.dayFavCount == 1) {
            context.getString(R.string.widget_selection_count_one)
        } else {
            context.getString(R.string.widget_selection_count_format, snapshot.dayFavCount)
        }
        views.setTextViewText(R.id.agenda_count, countText)

        views.setOnClickPendingIntent(
            R.id.agenda_body,
            openAppPendingIntent(
                context,
                targetTab = if (snapshot.dayFavCount == 0) ActiveTab.SALLES else ActiveTab.SELECTION,
                targetDayId = snapshot.day.id,
                requestCode = REQ_SELECTION_OPEN,
            ),
        )

        val agenda = snapshot.upcomingAgenda
        val rowIds = intArrayOf(R.id.agenda_row_0, R.id.agenda_row_1, R.id.agenda_row_2, R.id.agenda_row_3)

        if (agenda.isEmpty()) {
            val emptyRes = if (snapshot.dayFavCount == 0) {
                R.string.widget_selection_empty_short
            } else {
                R.string.widget_selection_done_short
            }
            views.setTextViewText(R.id.agenda_empty, context.getString(emptyRes))
            views.setViewVisibility(R.id.agenda_empty, View.VISIBLE)
            for (rowId in rowIds) {
                views.setViewVisibility(rowId, View.GONE)
            }
            return views
        }

        views.setViewVisibility(R.id.agenda_empty, View.GONE)

        views.setViewVisibility(R.id.agenda_row_0, View.VISIBLE)
        when (val first = agenda[0]) {
            is WidgetAgendaItem.SlotEntry -> {
                views.setInt(
                    R.id.agenda_row_0,
                    "setBackgroundResource",
                    if (first.isLive) R.drawable.bg_widget_live_pill else R.drawable.bg_widget_tile,
                )
                views.setTextViewText(R.id.agenda_badge_0, context.getString(R.string.badge_live))
                views.setViewVisibility(R.id.agenda_badge_0, if (first.isLive) View.VISIBLE else View.GONE)
                views.setTextViewText(R.id.agenda_title_0, first.slot.name.uppercase())
                val meta = if (first.isLive) {
                    "${DystopiaSchedule.formatTime(first.slot.startMin)} – ${DystopiaSchedule.formatTime(first.slot.endMin)}"
                } else {
                    formatNextMeta(context, first.slot.startMin, first.slot.stageName, concurrentCount = 0)
                }
                views.setTextViewText(R.id.agenda_meta_0, meta)
                views.setViewVisibility(R.id.agenda_progress_0, if (first.isLive) View.VISIBLE else View.GONE)
                if (first.isLive) {
                    views.setProgressBar(R.id.agenda_progress_0, 100, first.progressPercent, false)
                }
            }
            is WidgetAgendaItem.GapEntry -> {
                views.setInt(R.id.agenda_row_0, "setBackgroundResource", R.drawable.bg_widget_gap_row)
                views.setTextViewText(R.id.agenda_badge_0, context.getString(R.string.widget_badge_break))
                views.setViewVisibility(
                    R.id.agenda_badge_0,
                    if (first.isActiveNow) View.VISIBLE else View.GONE,
                )
                views.setTextViewText(R.id.agenda_title_0, formatGapText(context, first))
                views.setTextViewText(R.id.agenda_meta_0, "")
                views.setViewVisibility(R.id.agenda_progress_0, View.GONE)
            }
        }

        val secondaryRows = listOf(
            Triple(R.id.agenda_row_1, R.id.agenda_title_1, R.id.agenda_meta_1),
            Triple(R.id.agenda_row_2, R.id.agenda_title_2, R.id.agenda_meta_2),
            Triple(R.id.agenda_row_3, R.id.agenda_title_3, R.id.agenda_meta_3),
        )
        for ((offset, ids) in secondaryRows.withIndex()) {
            val itemIndex = offset + 1
            val (rowId, titleId, metaId) = ids
            if (itemIndex >= agenda.size) {
                views.setViewVisibility(rowId, View.GONE)
                continue
            }
            views.setViewVisibility(rowId, View.VISIBLE)
            when (val item = agenda[itemIndex]) {
                is WidgetAgendaItem.SlotEntry -> {
                    views.setInt(
                        rowId,
                        "setBackgroundResource",
                        if (item.isLive) R.drawable.bg_widget_live_pill else R.drawable.bg_widget_tile,
                    )
                    val title = if (item.isLive) {
                        "${context.getString(R.string.badge_live)} · ${item.slot.name.uppercase()}"
                    } else {
                        item.slot.name.uppercase()
                    }
                    views.setTextViewText(titleId, title)
                    views.setTextViewText(
                        metaId,
                        formatNextMeta(context, item.slot.startMin, item.slot.stageName, concurrentCount = 0),
                    )
                }
                is WidgetAgendaItem.GapEntry -> {
                    views.setInt(rowId, "setBackgroundResource", R.drawable.bg_widget_gap_row)
                    views.setTextViewText(titleId, formatGapText(context, item))
                    views.setTextViewText(metaId, "")
                }
            }
        }

        return views
    }

    fun buildCountdownViews(context: Context, snapshot: DystopiaWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_dystopia_countdown)
        views.setTextViewText(R.id.countdown_title, snapshot.eventTitle)
        bindCommonHeader(views, context, snapshot, hasUpdatedTime = true)

        val targetTab = if (snapshot.effectiveScope == AlertScope.FAV) {
            ActiveTab.SELECTION
        } else {
            ActiveTab.SALLES
        }
        views.setOnClickPendingIntent(
            R.id.countdown_body,
            openAppPendingIntent(context, targetTab, snapshot.day.id, REQ_COUNTDOWN_OPEN),
        )

        val kickerRes = if (snapshot.effectiveScope == AlertScope.FAV) {
            R.string.next_kicker_fav
        } else {
            R.string.next_kicker_all
        }
        views.setTextViewText(R.id.countdown_kicker, context.getString(kickerRes))

        val closeStr = DystopiaSchedule.formatTime(snapshot.bounds.closeMin)
        val compactHours = "${DystopiaSchedule.formatTime(snapshot.bounds.openMin)} – $closeStr"

        val next = snapshot.nextSlot
        if (next != null) {
            views.setViewVisibility(
                R.id.countdown_star,
                if (snapshot.nextIsFavorite) View.VISIBLE else View.GONE,
            )
            views.setTextViewText(R.id.countdown_artist, next.name.uppercase())
            views.setTextViewText(
                R.id.countdown_meta,
                formatNextMeta(context, next.startMin, next.stageName, snapshot.nextConcurrentCount),
            )
            val heroText = DystopiaWidgetSnapshot.formatHeroCountdown(
                snapshot.nextCountdownMinutes ?: 0.0,
            )
            views.setTextViewText(R.id.countdown_hero_value, heroText)
        } else {
            views.setViewVisibility(R.id.countdown_star, View.GONE)
            val isAfter = snapshot.phase == EventPhase.AFTER
            views.setTextViewText(
                R.id.countdown_artist,
                context.getString(if (isAfter) R.string.next_none_after else R.string.next_none_upcoming),
            )
            views.setTextViewText(
                R.id.countdown_meta,
                if (isAfter) {
                    context.getString(R.string.next_none_after_meta)
                } else {
                    context.getString(R.string.next_none_upcoming_time_format, closeStr)
                },
            )
            views.setTextViewText(
                R.id.countdown_hero_value,
                if (isAfter) context.getString(R.string.widget_badge_done) else closeStr,
            )
        }

        val liveSub = snapshot.liveSlot?.let { live ->
            context.getString(R.string.widget_countdown_live_sub_format, live.name)
        } ?: compactHours
        views.setTextViewText(R.id.countdown_live_sub, liveSub)

        return views
    }

    fun buildHubViews(context: Context, snapshot: DystopiaWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_dystopia_hub)
        val openStr = DystopiaSchedule.formatTime(snapshot.bounds.openMin)
        val closeStr = DystopiaSchedule.formatTime(snapshot.bounds.closeMin)

        val statusTitle = when (snapshot.phase) {
            EventPhase.LIVE -> {
                val liveLabel = snapshot.liveSlot?.name?.uppercase() ?: snapshot.updatedClock
                context.getString(R.string.widget_hub_status_live_format, liveLabel)
            }
            EventPhase.BEFORE -> {
                val openCountdown = DystopiaWidgetSnapshot.formatCompactCountdown(
                    (snapshot.bounds.openMin - snapshot.nowMin).coerceAtLeast(0.0),
                )
                context.getString(R.string.widget_hub_status_before_time_format, openStr, openCountdown)
            }
            EventPhase.AFTER -> context.getString(R.string.widget_hub_status_after)
        }
        views.setTextViewText(R.id.hub_status_title, statusTitle)
        views.setTextViewText(
            R.id.hub_status_sub,
            "${snapshot.day.shortLabel} · $openStr – $closeStr",
        )

        views.setOnClickPendingIntent(
            R.id.hub_status_pill,
            openAppPendingIntent(context, targetTab = null, targetDayId = snapshot.day.id, requestCode = REQ_HUB_OPEN),
        )
        views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent(context))
        views.setOnClickPendingIntent(
            R.id.widget_tab_salles,
            openAppPendingIntent(context, ActiveTab.SALLES, snapshot.day.id, REQ_HUB_SALLES),
        )
        views.setOnClickPendingIntent(
            R.id.widget_tab_selection,
            openAppPendingIntent(context, ActiveTab.SELECTION, snapshot.day.id, REQ_HUB_SELECTION),
        )
        views.setViewVisibility(R.id.widget_tab_plan, View.GONE)
        views.setViewVisibility(
            R.id.widget_day_chip,
            if (snapshot.totalDays > 1) View.VISIBLE else View.GONE,
        )
        views.setOnClickPendingIntent(R.id.widget_day_chip, toggleDayPendingIntent(context))

        val selLabel = if (snapshot.dayFavCount > 0) {
            context.getString(R.string.widget_hub_sel_count_format, snapshot.dayFavCount)
        } else {
            context.getString(R.string.widget_tile_selection)
        }
        views.setTextViewText(R.id.hub_sel_label, selLabel)
        views.setTextViewText(R.id.hub_day_label, snapshot.day.shortLabel)

        return views
    }

    private fun bindCommonHeader(
        views: RemoteViews,
        context: Context,
        snapshot: DystopiaWidgetSnapshot,
        hasUpdatedTime: Boolean,
    ) {
        views.setTextViewText(
            R.id.widget_day_chip,
            if (snapshot.totalDays > 1) {
                context.getString(R.string.widget_day_chip_format, snapshot.day.shortLabel)
            } else {
                snapshot.day.shortLabel
            },
        )
        views.setOnClickPendingIntent(R.id.widget_day_chip, toggleDayPendingIntent(context))
        if (hasUpdatedTime) {
            views.setTextViewText(
                R.id.widget_updated_time,
                context.getString(R.string.widget_updated_format, snapshot.updatedClock),
            )
        }
        views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent(context))
    }

    private fun formatNextMeta(
        context: Context,
        startMin: Int,
        stageName: String,
        concurrentCount: Int,
    ): String {
        val base = context.getString(
            R.string.widget_next_meta_format,
            DystopiaSchedule.formatTime(startMin),
            stageName,
        )
        return if (concurrentCount > 0) {
            context.getString(R.string.widget_next_extra_format, base, concurrentCount)
        } else {
            base
        }
    }

    private fun formatGapText(context: Context, gap: WidgetAgendaItem.GapEntry): String {
        return if (gap.isActiveNow) {
            context.getString(R.string.widget_gap_now_format, DystopiaSchedule.formatTime(gap.endMin))
        } else {
            context.getString(
                R.string.widget_gap_label_format,
                DystopiaSchedule.formatTime(gap.startMin),
                DystopiaSchedule.formatTime(gap.endMin),
                DystopiaWidgetSnapshot.formatDurationShort(gap.durationMin),
            )
        }
    }

    private fun refreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DystopiaWidgetProvider::class.java).apply {
            action = DystopiaWidgetCoordinator.ACTION_WIDGET_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_REFRESH,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun toggleDayPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DystopiaWidgetProvider::class.java).apply {
            action = DystopiaWidgetCoordinator.ACTION_WIDGET_TOGGLE_DAY
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_TOGGLE_DAY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppPendingIntent(
        context: Context,
        targetTab: ActiveTab?,
        targetDayId: String,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (targetTab != null) {
                putExtra(MainActivity.EXTRA_TARGET_TAB, targetTab.key)
            }
            putExtra(MainActivity.EXTRA_TARGET_DAY, targetDayId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private const val REQ_REFRESH = 4200
    private const val REQ_TOGGLE_DAY = 4201
    private const val REQ_MAIN_OPEN = 4210
    private const val REQ_STAGES_OPEN = 4220
    private const val REQ_SELECTION_OPEN = 4230
    private const val REQ_COUNTDOWN_OPEN = 4240
    private const val REQ_HUB_OPEN = 4250
    private const val REQ_HUB_SALLES = 4251
    private const val REQ_HUB_SELECTION = 4252
}
