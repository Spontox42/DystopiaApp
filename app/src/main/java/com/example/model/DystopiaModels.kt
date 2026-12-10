package com.example.model

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

enum class FestivalDay(
    val key: String,
    val dayOfMonth: Int,
    val title: String,
    val shortLabel: String,
) {
    THURSDAY("thu", 10, "Jeudi 10 décembre", "Jeu 10 déc"),
}

enum class Stage(val key: String, val label: String) {
    MAIN("main", "Scène principale"),
}

enum class AlertScope(val key: String) {
    FAV("fav"),
    ALL("all"),
}

enum class ActiveTab(val key: String) {
    SALLES("salles"),
    SELECTION("sel"),
    PLAN("plan"),
}

enum class EventPhase {
    BEFORE,
    LIVE,
    AFTER,
}

data class Slot(
    val id: String,
    val day: FestivalDay,
    val stage: Stage,
    val startMin: Int,
    val endMin: Int,
    val name: String,
    val sub: String = "",
) {
    val durationMin: Int get() = endMin - startMin
}

data class SimClock(
    val baseMinutes: Double,
    val startedAtMillis: Long,
) {
    fun currentMinutes(nowMillis: Long = System.currentTimeMillis()): Double =
        baseMinutes + (nowMillis - startedAtMillis) / 60_000.0
}

data class DystopiaPrefs(
    val alertsEnabled: Boolean = true,
    val scope: AlertScope = AlertScope.FAV,
    val leadMinutes: Int = 10,
    val activeTab: ActiveTab = ActiveTab.SALLES,
    val keepScreenOn: Boolean = false,
)

sealed interface SelectionListItem {
    val stableKey: String

    data class SlotRow(
        val slot: Slot,
        val isLive: Boolean,
        val isPast: Boolean,
        val progress: Float,
    ) : SelectionListItem {
        override val stableKey: String = "slot-${slot.id}"
    }

    data class GapRow(
        val startMin: Int,
        val endMin: Int,
        val nowFraction: Float?,
        val nowLabel: String?,
        val isPast: Boolean = false,
    ) : SelectionListItem {
        override val stableKey: String = "gap-$startMin-$endMin"
    }

    data class NowMarker(
        val timeLabel: String,
    ) : SelectionListItem {
        override val stableKey: String = "now-marker"
    }
}

object DystopiaSchedule {
    const val T0 = 19 * 60          // 19:00 (1140)
    const val OPEN = 19 * 60 + 45   // 19:45 (1185)
    const val T1 = 24 * 60 + 15     // 00:15 (1455)
    const val AXIS_END = 25 * 60    // 01:00 (1500)
    const val PPM = 2.1f            // 2.1 dp per minute
    const val PAD = 10f             // 10 dp top padding

    private val rawThursdaySlots = listOf(
        arrayOf("main", "19:45", "20:15", "Tracy De Sa", ""),
        arrayOf("main", "20:30", "21:15", "Felhur & Andro", ""),
        arrayOf("main", "21:30", "22:15", "Al'Tarba", ""),
        arrayOf("main", "22:45", "00:15", "Neg'Marrons", ""),
    )

    private val defaultThursdayNames = setOf(
        "Tracy De Sa",
        "Felhur & Andro",
        "Al'Tarba",
        "Neg'Marrons",
    )

    private fun parseSlots(day: FestivalDay, rows: List<Array<String>>): List<Slot> {
        val prefix = "${day.key}-"
        return rows.map { row ->
            val startStr = row[1]
            val endStr = row[2]
            Slot(
                id = "$prefix${row[0]}-${startStr.replace(":", "")}",
                day = day,
                stage = Stage.MAIN,
                startMin = toEventMinutes(startStr),
                endMin = toEventMinutes(endStr),
                name = row[3],
                sub = row[4],
            )
        }
    }

    val thursdaySlots: List<Slot> = parseSlots(FestivalDay.THURSDAY, rawThursdaySlots)

    val allSlots: List<Slot> = thursdaySlots

    /** Backwards-compatible alias for the event slots; prefer [slotsFor]. */
    val slots: List<Slot> = thursdaySlots

    fun slotsFor(day: FestivalDay): List<Slot> = when (day) {
        FestivalDay.THURSDAY -> thursdaySlots
    }

    val knownIds: Set<String> = allSlots.map { it.id }.toSet()

    val defaultThursdayFavIds: Set<String> = thursdaySlots
        .filter { it.name in defaultThursdayNames }
        .map { it.id }
        .toSet()

    val defaultFavIds: Set<String> = defaultThursdayFavIds

    fun defaultFavIdsFor(day: FestivalDay): Set<String> = when (day) {
        FestivalDay.THURSDAY -> defaultThursdayFavIds
    }

    val leadTimeOptions: List<Int> = listOf(5, 10, 15, 30)

    private fun originUtcMillisFor(day: FestivalDay): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, day.dayOfMonth, 0, 0, 0)
        }.timeInMillis

    private val thursdayOriginUtcMillis: Long = originUtcMillisFor(FestivalDay.THURSDAY)

    fun toEventMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val v = h * 60 + m
        return if (v < 720) v + 1440 else v
    }

    fun toEventMinutes(hour: Int, minute: Int): Int {
        val v = hour * 60 + minute
        return if (v < 720) v + 1440 else v
    }

    fun pad2(n: Int): String = if (n < 10) "0$n" else "$n"

    fun formatTime(minutes: Double): String {
        val m = ((floor(minutes).toInt() % 1440) + 1440) % 1440
        return "${pad2(m / 60)}:${pad2(m % 60)}"
    }

    fun formatTime(minutes: Int): String = formatTime(minutes.toDouble())

    fun formatUntil(diffMinutes: Double): String {
        if (diffMinutes < 1.0) return "dans moins d'1 min"
        if (diffMinutes < 10.0) {
            val mins = floor(diffMinutes).toInt()
            val secs = floor((diffMinutes - mins) * 60.0).toInt().coerceIn(0, 59)
            return "dans $mins min ${pad2(secs)} s"
        }
        if (diffMinutes < 60.0) return "dans ${diffMinutes.roundToInt()} min"
        if (diffMinutes < 1440.0) {
            val hours = floor(diffMinutes / 60.0).toInt()
            val mins = floor(diffMinutes % 60.0).toInt()
            return "dans $hours h ${pad2(mins)}"
        }
        return "dans ${floor(diffMinutes / 1440.0).toInt()} j"
    }

    fun timelineYDp(minutes: Double): Float = PAD + ((minutes - T0) * PPM).toFloat()

    fun timelineYDp(minutes: Int): Float = timelineYDp(minutes.toDouble())

    fun defaultFestivalDay(): FestivalDay = FestivalDay.THURSDAY

    fun currentParisEventMinutes(day: FestivalDay = FestivalDay.THURSDAY): Double {
        val parisCal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Paris"))
        val utcWallCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                parisCal.get(Calendar.YEAR),
                parisCal.get(Calendar.MONTH),
                parisCal.get(Calendar.DAY_OF_MONTH),
                parisCal.get(Calendar.HOUR_OF_DAY),
                parisCal.get(Calendar.MINUTE),
                parisCal.get(Calendar.SECOND),
            )
        }
        val origin = when (day) {
            FestivalDay.THURSDAY -> thursdayOriginUtcMillis
        }
        return (utcWallCal.timeInMillis - origin) / 60_000.0
    }

    fun phaseFor(nowMin: Double): EventPhase = when {
        nowMin < OPEN -> EventPhase.BEFORE
        nowMin >= T1 -> EventPhase.AFTER
        else -> EventPhase.LIVE
    }

    fun poolFor(
        scope: AlertScope,
        favIds: Set<String>,
        day: FestivalDay = FestivalDay.THURSDAY,
    ): List<Slot> {
        val daySlots = slotsFor(day)
        return if (scope == AlertScope.FAV) daySlots.filter { it.id in favIds } else daySlots
    }

    fun nextSlot(
        nowMin: Double,
        scope: AlertScope,
        favIds: Set<String>,
        day: FestivalDay = FestivalDay.THURSDAY,
    ): Slot? =
        poolFor(scope, favIds, day)
            .filter { it.startMin > nowMin }
            .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stage.key })
            .firstOrNull()

    fun buildSelectionItems(
        favIds: Set<String>,
        nowMin: Double,
        day: FestivalDay = FestivalDay.THURSDAY,
    ): List<SelectionListItem> {
        val rows = slotsFor(day)
            .filter { it.id in favIds }
            .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stage.key })

        if (rows.isEmpty()) return emptyList()

        val raw = mutableListOf<Any>()
        var cur: Int? = null
        for (slot in rows) {
            if (cur != null && slot.startMin > cur) {
                raw += Pair(cur, slot.startMin)
            }
            raw += slot
            cur = if (cur == null) slot.endMin else max(cur, slot.endMin)
        }

        val liveOn = nowMin >= OPEN && nowMin < T1
        var markerDone = !liveOn
        val nowFormatted = formatTime(nowMin)
        val result = mutableListOf<SelectionListItem>()

        for (entry in raw) {
            if (entry is Pair<*, *>) {
                val gStart = entry.first as Int
                val gEnd = entry.second as Int
                val insideGap = liveOn && nowMin >= gStart && nowMin < gEnd
                if (!markerDone && !insideGap && gEnd > nowMin) {
                    result += SelectionListItem.NowMarker(nowFormatted)
                    markerDone = true
                }
                val fraction = if (insideGap) {
                    ((nowMin - gStart) / (gEnd - gStart)).toFloat().coerceIn(0f, 1f)
                } else {
                    null
                }
                if (insideGap) markerDone = true
                result += SelectionListItem.GapRow(
                    startMin = gStart,
                    endMin = gEnd,
                    nowFraction = fraction,
                    nowLabel = if (insideGap) nowFormatted else null,
                    isPast = nowMin >= gEnd,
                )
            } else if (entry is Slot) {
                if (!markerDone && entry.endMin > nowMin) {
                    result += SelectionListItem.NowMarker(nowFormatted)
                    markerDone = true
                }
                val isLive = nowMin >= entry.startMin && nowMin < entry.endMin
                val isPast = nowMin >= entry.endMin
                val progress = if (isLive) {
                    ((nowMin - entry.startMin) / (entry.endMin - entry.startMin))
                        .toFloat()
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }
                result += SelectionListItem.SlotRow(
                    slot = entry,
                    isLive = isLive,
                    isPast = isPast,
                    progress = progress,
                )
            }
        }

        if (!markerDone) {
            result += SelectionListItem.NowMarker(nowFormatted)
        }

        return result
    }
}
