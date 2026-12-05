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
    FRIDAY("fri", 4, "Vendredi 4 décembre", "Ven 4 déc"),
    SATURDAY("sat", 5, "Samedi 5 décembre", "Sam 5 déc"),
}

enum class Stage(val key: String, val label: String) {
    HARD("hard", "Hard Music Stage"),
    TECHNO("techno", "Techno Stage"),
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
    const val T0 = 18 * 60          // 18:00 (1080)
    const val OPEN = 18 * 60 + 15   // 18:15 (1095)
    const val T1 = 28 * 60          // 04:00 (1680)
    const val PPM = 1.7f            // 1.7 dp per minute
    const val PAD = 10f             // 10 dp top padding

    private val rawFridaySlots = listOf(
        arrayOf("hard", "18:15", "19:00", "Chaos Project", ""),
        arrayOf("hard", "19:00", "19:45", "The Masochist", ""),
        arrayOf("hard", "19:45", "20:30", "Catscan vs Negative A", ""),
        arrayOf("hard", "20:30", "21:30", "DJ The Prophet", ""),
        arrayOf("hard", "21:30", "22:15", "Korsakoff vs Predator", ""),
        arrayOf("hard", "22:15", "23:15", "Dr. Peacock", ""),
        arrayOf("hard", "23:15", "00:00", "Slaughterhouse", "by N-Vitral & Deadly Guns"),
        arrayOf("hard", "00:00", "00:45", "Partyraiser vs Spitnoise", ""),
        arrayOf("hard", "00:45", "01:30", "Mind Compressor vs The Dope Doctor", ""),
        arrayOf("hard", "01:30", "02:15", "99PRBLMZ", ""),
        arrayOf("hard", "02:15", "02:45", "Dr.Z", ""),
        arrayOf("hard", "02:45", "03:15", "MBK vs Chaotic Hostility", ""),
        arrayOf("hard", "03:15", "04:00", "Unicorn On K", ""),
        arrayOf("techno", "18:15", "19:30", "Uphoria", ""),
        arrayOf("techno", "19:30", "21:00", "Teksa", ""),
        arrayOf("techno", "21:00", "22:00", "Billx", ""),
        arrayOf("techno", "22:00", "23:30", "6EJOU", ""),
        arrayOf("techno", "23:30", "01:00", "Lesssss", ""),
        arrayOf("techno", "01:00", "02:30", "Karah", ""),
        arrayOf("techno", "02:30", "04:00", "Todiefor", ""),
    )

    private val rawSaturdaySlots = listOf(
        arrayOf("hard", "18:15", "19:00", "Zelecter", ""),
        arrayOf("hard", "19:00", "20:00", "Max Enforcer", ""),
        arrayOf("hard", "20:00", "21:00", "Sound Rush", ""),
        arrayOf("hard", "21:00", "22:00", "D-Block & S-te-Fan", ""),
        arrayOf("hard", "22:00", "23:15", "Vertile Live", "Everything Changes"),
        arrayOf("hard", "23:15", "00:00", "The Saints", ""),
        arrayOf("hard", "00:00", "00:30", "Deluzion", ""),
        arrayOf("hard", "00:30", "01:00", "Omnya", "Carnage Frozen Veins"),
        arrayOf("hard", "01:00", "01:45", "Chapter V vs Faceless", ""),
        arrayOf("hard", "01:45", "02:30", "Sickmode & Krowdexx", "presents Noisemakers"),
        arrayOf("hard", "02:30", "03:15", "Fraw pres. Super Nova", "Live"),
        arrayOf("hard", "03:15", "04:00", "Lekkerfaces", ""),
        arrayOf("techno", "18:15", "19:15", "EVN", ""),
        arrayOf("techno", "19:15", "20:30", "Dikke Baap", ""),
        arrayOf("techno", "20:30", "22:00", "CLTX", ""),
        arrayOf("techno", "22:00", "23:30", "Marie Vaunt", ""),
        arrayOf("techno", "23:30", "01:00", "Azyr", ""),
        arrayOf("techno", "01:00", "02:30", "Creeds", ""),
        arrayOf("techno", "02:30", "04:00", "Poltergst", ""),
    )

    private val defaultFridayNames = setOf(
        "Teksa",
        "DJ The Prophet",
        "Billx",
        "Korsakoff vs Predator",
        "Dr. Peacock",
        "Slaughterhouse",
        "Partyraiser vs Spitnoise",
        "Mind Compressor vs The Dope Doctor",
        "Todiefor",
    )

    private val defaultSaturdayNames = setOf(
        "Sound Rush",
        "Creeds",
        "Lekkerfaces",
    )

    private fun parseSlots(day: FestivalDay, rows: List<Array<String>>): List<Slot> {
        val prefix = if (day == FestivalDay.FRIDAY) "" else "${day.key}-"
        return rows.map { row ->
            val stage = if (row[0] == "hard") Stage.HARD else Stage.TECHNO
            val startStr = row[1]
            val endStr = row[2]
            Slot(
                id = "$prefix${row[0]}-${startStr.replace(":", "")}",
                day = day,
                stage = stage,
                startMin = toEventMinutes(startStr),
                endMin = toEventMinutes(endStr),
                name = row[3],
                sub = row[4],
            )
        }
    }

    val fridaySlots: List<Slot> = parseSlots(FestivalDay.FRIDAY, rawFridaySlots)
    val saturdaySlots: List<Slot> = parseSlots(FestivalDay.SATURDAY, rawSaturdaySlots)

    val allSlots: List<Slot> = fridaySlots + saturdaySlots

    /** Backwards-compatible alias for Friday slots; prefer [slotsFor]. */
    val slots: List<Slot> = fridaySlots

    fun slotsFor(day: FestivalDay): List<Slot> = when (day) {
        FestivalDay.FRIDAY -> fridaySlots
        FestivalDay.SATURDAY -> saturdaySlots
    }

    val knownIds: Set<String> = allSlots.map { it.id }.toSet()

    val defaultFridayFavIds: Set<String> = fridaySlots
        .filter { it.name in defaultFridayNames }
        .map { it.id }
        .toSet()

    val defaultSaturdayFavIds: Set<String> = saturdaySlots
        .filter { it.name in defaultSaturdayNames }
        .map { it.id }
        .toSet()

    val defaultFavIds: Set<String> = defaultFridayFavIds + defaultSaturdayFavIds

    fun defaultFavIdsFor(day: FestivalDay): Set<String> = when (day) {
        FestivalDay.FRIDAY -> defaultFridayFavIds
        FestivalDay.SATURDAY -> defaultSaturdayFavIds
    }

    val leadTimeOptions: List<Int> = listOf(5, 10, 15, 30)

    private fun originUtcMillisFor(day: FestivalDay): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, day.dayOfMonth, 0, 0, 0)
        }.timeInMillis

    private val fridayOriginUtcMillis: Long = originUtcMillisFor(FestivalDay.FRIDAY)
    private val saturdayOriginUtcMillis: Long = originUtcMillisFor(FestivalDay.SATURDAY)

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

    /**
     * Automatically selects Friday up until Saturday Dec 5 12:00 (Paris time),
     * then switches to Saturday so the active night is shown by default.
     */
    fun defaultFestivalDay(): FestivalDay {
        val satMin = currentParisEventMinutes(FestivalDay.SATURDAY)
        return if (satMin >= 12 * 60.0) FestivalDay.SATURDAY else FestivalDay.FRIDAY
    }

    fun currentParisEventMinutes(day: FestivalDay = FestivalDay.FRIDAY): Double {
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
            FestivalDay.FRIDAY -> fridayOriginUtcMillis
            FestivalDay.SATURDAY -> saturdayOriginUtcMillis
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
        day: FestivalDay = FestivalDay.FRIDAY,
    ): List<Slot> {
        val daySlots = slotsFor(day)
        return if (scope == AlertScope.FAV) daySlots.filter { it.id in favIds } else daySlots
    }

    fun nextSlot(
        nowMin: Double,
        scope: AlertScope,
        favIds: Set<String>,
        day: FestivalDay = FestivalDay.FRIDAY,
    ): Slot? =
        poolFor(scope, favIds, day)
            .filter { it.startMin > nowMin }
            .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stage.key })
            .firstOrNull()

    fun buildSelectionItems(
        favIds: Set<String>,
        nowMin: Double,
        day: FestivalDay = FestivalDay.FRIDAY,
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
