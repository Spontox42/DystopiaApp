package com.example.widget

import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase
import com.example.model.FestivalDay
import com.example.model.Slot
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

data class DystopiaWidgetSnapshot(
    val day: FestivalDay,
    val nowMin: Double,
    val phase: EventPhase,
    val updatedClock: String,
    val effectiveScope: AlertScope,
    val liveSlot: Slot?,
    val liveFromSelection: Boolean,
    val liveProgressPercent: Int,
    val liveRemainingMinutes: Double?,
    val nextSlot: Slot?,
    val nextConcurrentCount: Int,
    val nextCountdownMinutes: Double?,
    val nextRefreshDelayMillis: Long?,
) {
    companion object {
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

            val refreshDelayMs = computeNextRefreshDelayMillis(
                nowMin = nowMin,
                phase = phase,
                liveSlot = liveSlot,
                nextSlot = next,
            )

            return DystopiaWidgetSnapshot(
                day = day,
                nowMin = nowMin,
                phase = phase,
                updatedClock = DystopiaSchedule.formatTime(nowMin),
                effectiveScope = effectiveScope,
                liveSlot = liveSlot,
                liveFromSelection = liveFromSelection,
                liveProgressPercent = liveProgressPercent,
                liveRemainingMinutes = liveRemaining,
                nextSlot = next,
                nextConcurrentCount = concurrent,
                nextCountdownMinutes = nextDiff,
                nextRefreshDelayMillis = refreshDelayMs,
            )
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

        private fun computeNextRefreshDelayMillis(
            nowMin: Double,
            phase: EventPhase,
            liveSlot: Slot?,
            nextSlot: Slot?,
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
                        liveSlot?.let { add((it.endMin - nowMin).coerceAtLeast(1.0)) }
                        nextSlot?.let { add((it.startMin - nowMin).coerceAtLeast(1.0)) }
                    }
                    val soonestMin = candidates.minOrNull() ?: 5.0
                    (soonestMin * 60_000.0).toLong().coerceIn(60_000L, 15 * 60_000L)
                }
            }
        }
    }
}
