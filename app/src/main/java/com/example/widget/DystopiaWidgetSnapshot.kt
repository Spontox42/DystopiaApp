package com.example.widget

import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase
import com.example.model.FestivalDay
import com.example.model.Slot
import com.example.model.Stage
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class StageWidgetState(
    val stage: Stage,
    val liveSlot: Slot?,
    val isLiveFavorite: Boolean,
    val liveProgressPercent: Int,
    val liveRemainingMinutes: Double?,
    val nextSlot: Slot?,
    val isNextFavorite: Boolean,
)

sealed interface WidgetAgendaItem {
    data class SlotEntry(
        val slot: Slot,
        val isLive: Boolean,
        val progressPercent: Int,
        val remainingMinutes: Double?,
        val countdownMinutes: Double?,
    ) : WidgetAgendaItem

    data class GapEntry(
        val startMin: Int,
        val endMin: Int,
        val isActiveNow: Boolean,
    ) : WidgetAgendaItem {
        val durationMin: Int get() = endMin - startMin
    }
}

data class DystopiaWidgetSnapshot(
    val day: FestivalDay,
    val nowMin: Double,
    val phase: EventPhase,
    val updatedClock: String,
    val effectiveScope: AlertScope,
    val dayFavCount: Int,
    val liveSlot: Slot?,
    val liveFromSelection: Boolean,
    val liveProgressPercent: Int,
    val liveRemainingMinutes: Double?,
    val nextSlot: Slot?,
    val nextIsFavorite: Boolean,
    val nextConcurrentCount: Int,
    val nextCountdownMinutes: Double?,
    val hardStage: StageWidgetState,
    val technoStage: StageWidgetState,
    val upcomingAgenda: List<WidgetAgendaItem>,
    val nextRefreshDelayMillis: Long?,
) {
    companion object {
        fun resolveWidgetDay(dayKey: String): FestivalDay = when (dayKey) {
            FestivalDay.FRIDAY.key -> FestivalDay.FRIDAY
            FestivalDay.SATURDAY.key -> FestivalDay.SATURDAY
            else -> DystopiaSchedule.defaultFestivalDay()
        }

        fun toggledDay(current: FestivalDay): FestivalDay = when (current) {
            FestivalDay.FRIDAY -> FestivalDay.SATURDAY
            FestivalDay.SATURDAY -> FestivalDay.FRIDAY
        }

        fun compute(
            nowMin: Double,
            favIds: Set<String>,
            preferredScope: AlertScope,
            day: FestivalDay = FestivalDay.FRIDAY,
        ): DystopiaWidgetSnapshot {
            val phase = DystopiaSchedule.phaseFor(nowMin)
            val daySlots = DystopiaSchedule.slotsFor(day)
            val dayFavIds = favIds.filterTo(mutableSetOf()) { id -> daySlots.any { it.id == id } }
            val effectiveScope = if (preferredScope == AlertScope.FAV && dayFavIds.isEmpty()) {
                AlertScope.ALL
            } else {
                preferredScope
            }

            val hardStage = computeStageState(Stage.HARD, daySlots, dayFavIds, nowMin, phase)
            val technoStage = computeStageState(Stage.TECHNO, daySlots, dayFavIds, nowMin, phase)

            val liveInFav = if (phase == EventPhase.LIVE) {
                daySlots
                    .filter { it.id in dayFavIds && nowMin >= it.startMin && nowMin < it.endMin }
                    .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stage.key })
                    .firstOrNull()
            } else {
                null
            }

            val liveAny = if (phase == EventPhase.LIVE && liveInFav == null) {
                daySlots
                    .filter { nowMin >= it.startMin && nowMin < it.endMin }
                    .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stage.key })
                    .firstOrNull()
            } else {
                null
            }

            val liveSlot = liveInFav ?: liveAny
            val liveFromSelection = liveInFav != null

            val liveProgressPercent = if (liveSlot != null && liveSlot.durationMin > 0) {
                (((nowMin - liveSlot.startMin) / liveSlot.durationMin) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
            } else {
                0
            }

            val liveRemaining = liveSlot?.let { (it.endMin - nowMin).coerceAtLeast(0.0) }

            val pool = DystopiaSchedule.poolFor(effectiveScope, dayFavIds, day)
            val next = DystopiaSchedule.nextSlot(nowMin, effectiveScope, dayFavIds, day)
            val concurrent = if (next != null) {
                pool.count { it.startMin == next.startMin && it.id != next.id }
            } else {
                0
            }
            val nextDiff = next?.let { (it.startMin - nowMin).coerceAtLeast(0.0) }

            val agenda = buildUpcomingAgenda(
                daySlots = daySlots,
                dayFavIds = dayFavIds,
                nowMin = nowMin,
                phase = phase,
                maxItems = 4,
            )

            val refreshDelayMs = computeNextRefreshDelayMillis(
                nowMin = nowMin,
                phase = phase,
                liveSlots = listOfNotNull(liveSlot, hardStage.liveSlot, technoStage.liveSlot),
                nextSlots = listOfNotNull(next, hardStage.nextSlot, technoStage.nextSlot),
            )

            return DystopiaWidgetSnapshot(
                day = day,
                nowMin = nowMin,
                phase = phase,
                updatedClock = DystopiaSchedule.formatTime(nowMin),
                effectiveScope = effectiveScope,
                dayFavCount = dayFavIds.size,
                liveSlot = liveSlot,
                liveFromSelection = liveFromSelection,
                liveProgressPercent = liveProgressPercent,
                liveRemainingMinutes = liveRemaining,
                nextSlot = next,
                nextIsFavorite = next != null && next.id in dayFavIds,
                nextConcurrentCount = concurrent,
                nextCountdownMinutes = nextDiff,
                hardStage = hardStage,
                technoStage = technoStage,
                upcomingAgenda = agenda,
                nextRefreshDelayMillis = refreshDelayMs,
            )
        }

        private fun computeStageState(
            stage: Stage,
            daySlots: List<Slot>,
            dayFavIds: Set<String>,
            nowMin: Double,
            phase: EventPhase,
        ): StageWidgetState {
            val stageSlots = daySlots.filter { it.stage == stage }.sortedBy { it.startMin }
            val live = if (phase == EventPhase.LIVE) {
                stageSlots.firstOrNull { nowMin >= it.startMin && nowMin < it.endMin }
            } else {
                null
            }
            val progress = if (live != null && live.durationMin > 0) {
                (((nowMin - live.startMin) / live.durationMin) * 100.0).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
            val remaining = live?.let { (it.endMin - nowMin).coerceAtLeast(0.0) }
            val next = stageSlots.firstOrNull { it.startMin > nowMin }
            return StageWidgetState(
                stage = stage,
                liveSlot = live,
                isLiveFavorite = live != null && live.id in dayFavIds,
                liveProgressPercent = progress,
                liveRemainingMinutes = remaining,
                nextSlot = next,
                isNextFavorite = next != null && next.id in dayFavIds,
            )
        }

        private fun buildUpcomingAgenda(
            daySlots: List<Slot>,
            dayFavIds: Set<String>,
            nowMin: Double,
            phase: EventPhase,
            maxItems: Int,
        ): List<WidgetAgendaItem> {
            val favSlots = daySlots
                .filter { it.id in dayFavIds }
                .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stage.key })

            if (favSlots.isEmpty()) return emptyList()

            val fullTimeline = mutableListOf<WidgetAgendaItem>()
            var curEnd: Int? = null
            for (slot in favSlots) {
                if (curEnd != null && slot.startMin > curEnd) {
                    val gStart = curEnd
                    val gEnd = slot.startMin
                    val activeNow = phase == EventPhase.LIVE && nowMin >= gStart && nowMin < gEnd
                    fullTimeline += WidgetAgendaItem.GapEntry(
                        startMin = gStart,
                        endMin = gEnd,
                        isActiveNow = activeNow,
                    )
                }
                val isLive = phase == EventPhase.LIVE && nowMin >= slot.startMin && nowMin < slot.endMin
                val progress = if (isLive && slot.durationMin > 0) {
                    (((nowMin - slot.startMin) / slot.durationMin) * 100.0).roundToInt().coerceIn(0, 100)
                } else {
                    0
                }
                fullTimeline += WidgetAgendaItem.SlotEntry(
                    slot = slot,
                    isLive = isLive,
                    progressPercent = progress,
                    remainingMinutes = if (isLive) (slot.endMin - nowMin).coerceAtLeast(0.0) else null,
                    countdownMinutes = if (slot.startMin > nowMin) (slot.startMin - nowMin) else null,
                )
                curEnd = if (curEnd == null) slot.endMin else max(curEnd, slot.endMin)
            }

            val upcoming = fullTimeline.filter { item ->
                when (item) {
                    is WidgetAgendaItem.SlotEntry -> item.slot.endMin > nowMin
                    is WidgetAgendaItem.GapEntry -> item.endMin > nowMin
                }
            }
            return upcoming.take(maxItems)
        }

        fun formatCompactCountdown(diffMinutes: Double): String {
            if (diffMinutes < 1.0) return "dans < 1 min"
            if (diffMinutes < 60.0) return "dans ${ceil(diffMinutes).toInt()} min"
            if (diffMinutes < 1440.0) {
                val totalMin = floor(diffMinutes).toInt()
                val hours = totalMin / 60
                val mins = totalMin % 60
                return "dans $hours h ${DystopiaSchedule.pad2(mins)}"
            }
            return "dans ${floor(diffMinutes / 1440.0).toInt()} j"
        }

        /** Big Weather-style hero value for the Compact Countdown widget (e.g. "42m", "1h20", "2j"). */
        fun formatHeroCountdown(diffMinutes: Double): String {
            if (diffMinutes < 1.0) return "<1m"
            if (diffMinutes < 60.0) return "${ceil(diffMinutes).toInt()}m"
            if (diffMinutes < 1440.0) {
                val totalMin = floor(diffMinutes).toInt()
                val hours = totalMin / 60
                val mins = totalMin % 60
                return if (mins == 0) "${hours}h" else "${hours}h${DystopiaSchedule.pad2(mins)}"
            }
            return "${floor(diffMinutes / 1440.0).toInt()}j"
        }

        fun formatDurationShort(durationMin: Int): String {
            val hours = durationMin / 60
            val mins = durationMin % 60
            return when {
                hours == 0 -> "$mins min"
                mins == 0 -> "$hours h"
                else -> "$hours h ${DystopiaSchedule.pad2(mins)}"
            }
        }

        private fun computeNextRefreshDelayMillis(
            nowMin: Double,
            phase: EventPhase,
            liveSlots: List<Slot>,
            nextSlots: List<Slot>,
        ): Long? {
            return when (phase) {
                EventPhase.AFTER -> null
                EventPhase.BEFORE -> {
                    val minsUntilOpen = (DystopiaSchedule.OPEN - nowMin).coerceAtLeast(1.0)
                    val targetMin = min(minsUntilOpen, 30.0)
                    (targetMin * 60_000.0).toLong().coerceAtLeast(60_000L)
                }
                EventPhase.LIVE -> {
                    val candidates = buildList {
                        add(5.0)
                        liveSlots.forEach { add((it.endMin - nowMin).coerceAtLeast(1.0)) }
                        nextSlots.forEach { add((it.startMin - nowMin).coerceAtLeast(1.0)) }
                    }
                    val soonestMin = candidates.minOrNull() ?: 5.0
                    (soonestMin * 60_000.0).toLong().coerceIn(60_000L, 15 * 60_000L)
                }
            }
        }
    }
}
