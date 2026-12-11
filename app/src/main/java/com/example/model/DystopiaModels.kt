package com.example.model

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

enum class StageColor(
    val key: String,
    val label: String,
    val leafHex: Long,
    val mossHex: Long,
    val accentHex: Long,
) {
    LEAF("leaf", "Vert", 0xFF5A9526, 0xFF16261A, 0xFFB6F04A),
    EMERALD("emerald", "Émeraude", 0xFF1E8462, 0xFF11261F, 0xFF4CE0B3),
    CORAL("coral", "Corail", 0xFFC24A32, 0xFF281512, 0xFFFF8369),
    AMBER("amber", "Ambre", 0xFFB87414, 0xFF261D0F, 0xFFFFC252),
    CYAN("cyan", "Cyan", 0xFF1A7B99, 0xFF112129, 0xFF5CE1FF),
    VIOLET("violet", "Violet", 0xFF6B48B8, 0xFF1B152A, 0xFFB799FF);

    companion object {
        fun fromKey(key: String?): StageColor =
            entries.firstOrNull { it.key == key } ?: LEAF
    }
}

enum class AlertScope(val key: String) {
    FAV("fav"),
    ALL("all"),
}

enum class ActiveTab(val key: String) {
    SALLES("salles"),
    SELECTION("sel"),
}

enum class EventPhase {
    BEFORE,
    LIVE,
    AFTER,
}

data class EventStage(
    val id: String,
    val name: String,
    val color: StageColor = StageColor.LEAF,
)

data class Slot(
    val id: String,
    val dayId: String,
    val stageId: String,
    val stageName: String,
    val startMin: Int,
    val endMin: Int,
    val name: String,
    val sub: String = "",
    val stageColor: StageColor = StageColor.LEAF,
) {
    val durationMin: Int get() = (endMin - startMin).coerceAtLeast(1)
}

data class EventDay(
    val id: String,
    val title: String,
    val shortLabel: String,
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
    val stages: List<EventStage>,
    val slots: List<Slot>,
) {
    fun stageById(stageId: String): EventStage? = stages.firstOrNull { it.id == stageId }
}

data class TimetableEvent(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val rulesNote: String = "",
    val days: List<EventDay>,
) {
    fun dayById(dayId: String?): EventDay =
        days.firstOrNull { it.id == dayId } ?: days.first()
}

data class TimetableLibrary(
    val events: List<TimetableEvent>,
    val activeEventId: String,
) {
    val activeEvent: TimetableEvent
        get() = events.firstOrNull { it.id == activeEventId } ?: events.first()
}

data class ScheduleBounds(
    val axisStartMin: Int,
    val openMin: Int,
    val closeMin: Int,
    val axisEndMin: Int,
    val ppm: Float,
) {
    val axisStartHour: Int get() = axisStartMin / 60
    val axisEndHour: Int get() = axisEndMin / 60

    fun yDp(minutes: Double): Float =
        DystopiaSchedule.PAD + ((minutes - axisStartMin) * ppm).toFloat()

    fun yDp(minutes: Int): Float = yDp(minutes.toDouble())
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
    val useLocalTimezone: Boolean = true,
)

sealed interface SelectionListItem {
    val stableKey: String

    data class SlotRow(
        val slot: Slot,
        val isLive: Boolean,
        val isPast: Boolean,
        val progress: Float,
        val hasConflict: Boolean = false,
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

object LineupTextParser {
    private val timeTokenRegex = Regex("""\b([01]?\d|2[0-3])\s*[:hH]\s*([0-5]\d)\b""")
    private val trailingDurationRegex = Regex("""(\s*[\[(]?\d+\s*(?:min|mn|m|')[\])]?|\s*\d+\s*h\s*\d{0,2})$""", RegexOption.IGNORE_CASE)

    fun parse(text: String, dayId: String, stage: EventStage): List<Slot> {
        val rawLines = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (rawLines.isEmpty()) return emptyList()

        data class ParsedLine(
            val startMin: Int,
            val endMin: Int?,
            val name: String,
            val sub: String,
        )

        val entries = mutableListOf<ParsedLine>()
        for (line in rawLines) {
            val matches = timeTokenRegex.findAll(line).toList()
            if (matches.isEmpty()) continue

            val first = matches[0]
            val startStr = "${first.groupValues[1].padStart(2, '0')}:${first.groupValues[2]}"
            val startMin = DystopiaSchedule.toEventMinutes(startStr)

            var endMin: Int? = null
            var lastTimeEndIdx = first.range.last + 1
            if (matches.size >= 2) {
                val second = matches[1]
                val endStr = "${second.groupValues[1].padStart(2, '0')}:${second.groupValues[2]}"
                val rawEnd = DystopiaSchedule.toEventMinutes(endStr)
                endMin = if (rawEnd <= startMin) rawEnd + 1440 else rawEnd
                lastTimeEndIdx = second.range.last + 1
            }

            // Extract artist name from outside the matched time range
            val before = line.substring(0, first.range.first)
                .trim(' ', '-', '–', '—', ':', '|', '·', '/')
            val after = line.substring(lastTimeEndIdx)
                .trim(' ', '-', '–', '—', ':', '|', '·', '/')

            val candidate = when {
                before.isNotEmpty() && after.isNotEmpty() -> {
                    val cleanedAfter = trailingDurationRegex.replace(after, "").trim()
                    if (cleanedAfter.isEmpty()) before else "$before · $cleanedAfter"
                }
                before.isNotEmpty() -> before
                else -> trailingDurationRegex.replace(after, "").trim()
            }

            val parts = candidate.split("|", limit = 2).map { it.trim() }
            val name = parts.getOrElse(0) { "" }.ifBlank { "Artiste" }
            val sub = parts.getOrElse(1) { "" }

            entries += ParsedLine(
                startMin = startMin,
                endMin = endMin,
                name = name,
                sub = sub,
            )
        }

        return entries.mapIndexed { index, entry ->
            val inferredEnd = entry.endMin ?: run {
                val nextStart = entries.getOrNull(index + 1)?.startMin
                if (nextStart != null && nextStart > entry.startMin && nextStart - entry.startMin <= 240) {
                    nextStart
                } else {
                    entry.startMin + 45
                }
            }
            Slot(
                id = DystopiaSchedule.newSlotId(dayId, stage.id, entry.startMin),
                dayId = dayId,
                stageId = stage.id,
                stageName = stage.name,
                startMin = entry.startMin,
                endMin = max(entry.startMin + 5, inferredEnd),
                name = entry.name,
                sub = entry.sub,
                stageColor = stage.color,
            )
        }
    }
}

object DystopiaSchedule {
    const val PAD = 10f
    const val DEFAULT_T0 = 19 * 60
    const val DEFAULT_T1 = 24 * 60 + 60
    val leadTimeOptions: List<Int> = listOf(5, 10, 15, 30)
    val durationPresets: List<Int> = listOf(30, 45, 60, 75, 90, 120)

    private val frenchMonths = arrayOf(
        "janvier", "février", "mars", "avril", "mai", "juin",
        "juillet", "août", "septembre", "octobre", "novembre", "décembre",
    )
    private val frenchMonthsShort = arrayOf(
        "jan", "fév", "mar", "avr", "mai", "juin",
        "juil", "août", "sep", "oct", "nov", "déc",
    )
    private val frenchDays = arrayOf(
        "Dimanche", "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi",
    )
    private val frenchDaysShort = arrayOf(
        "Dim", "Lun", "Mar", "Mer", "Jeu", "Ven", "Sam",
    )

    fun newId(prefix: String): String =
        "$prefix-${UUID.randomUUID().toString().take(8)}"

    fun newSlotId(dayId: String, stageId: String, startMin: Int): String =
        "$dayId-$stageId-${formatTime(startMin).replace(":", "")}-${UUID.randomUUID().toString().take(4)}"

    fun formatDateTitle(year: Int, month: Int, dayOfMonth: Int): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, (month - 1).coerceIn(0, 11), dayOfMonth.coerceIn(1, 31))
        }
        val dow = frenchDays[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val mName = frenchMonths[(month - 1).coerceIn(0, 11)]
        return "$dow $dayOfMonth $mName"
    }

    fun formatDateShort(year: Int, month: Int, dayOfMonth: Int): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, (month - 1).coerceIn(0, 11), dayOfMonth.coerceIn(1, 31))
        }
        val dow = frenchDaysShort[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val mShort = frenchMonthsShort[(month - 1).coerceIn(0, 11)]
        return "$dow $dayOfMonth $mShort"
    }

    fun createDefaultLibrary(): TimetableLibrary {
        val mainStage = EventStage(
            id = "stage-main",
            name = "Scène principale",
            color = StageColor.LEAF,
        )
        val thuDayId = "day-2026-12-10"
        val defaultSlots = listOf(
            createSlot(thuDayId, mainStage, "19:45", "20:15", "Tracy De Sa", id = "thu-main-1945"),
            createSlot(thuDayId, mainStage, "20:30", "21:15", "Felhur & Andro", id = "thu-main-2030"),
            createSlot(thuDayId, mainStage, "21:30", "22:15", "Al'Tarba", id = "thu-main-2130"),
            createSlot(thuDayId, mainStage, "22:45", "00:15", "Neg'Marrons", id = "thu-main-2245"),
        )
        val defaultEvent = TimetableEvent(
            id = "event-default",
            title = "TIMETABLE",
            subtitle = "CONCERT LIVE",
            rulesNote = "",
            days = listOf(
                EventDay(
                    id = thuDayId,
                    title = formatDateTitle(2026, 12, 10),
                    shortLabel = formatDateShort(2026, 12, 10),
                    year = 2026,
                    month = 12,
                    dayOfMonth = 10,
                    stages = listOf(mainStage),
                    slots = defaultSlots,
                ),
            ),
        )
        return TimetableLibrary(
            events = listOf(defaultEvent),
            activeEventId = defaultEvent.id,
        )
    }

    fun createBlankEvent(
        title: String,
        subtitle: String = "",
        stageCount: Int = 1,
        nightCount: Int = 1,
        baseYear: Int? = null,
        baseMonth: Int? = null,
        baseDay: Int? = null,
    ): TimetableEvent {
        val nowCal = Calendar.getInstance()
        val y = baseYear ?: nowCal.get(Calendar.YEAR)
        val m = baseMonth ?: (nowCal.get(Calendar.MONTH) + 1)
        val d = baseDay ?: nowCal.get(Calendar.DAY_OF_MONTH)

        val stageColors = StageColor.entries
        val stagesTemplate = (0 until stageCount.coerceIn(1, 6)).map { idx ->
            EventStage(
                id = newId("stg"),
                name = if (stageCount == 1) "Scène principale" else "Scène ${idx + 1}",
                color = stageColors[idx % stageColors.size],
            )
        }

        val days = (0 until nightCount.coerceIn(1, 7)).map { offset ->
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(y, m - 1, d)
                add(Calendar.DAY_OF_MONTH, offset)
            }
            val dy = cal.get(Calendar.YEAR)
            val dm = cal.get(Calendar.MONTH) + 1
            val dd = cal.get(Calendar.DAY_OF_MONTH)
            EventDay(
                id = newId("day"),
                title = formatDateTitle(dy, dm, dd),
                shortLabel = formatDateShort(dy, dm, dd),
                year = dy,
                month = dm,
                dayOfMonth = dd,
                stages = stagesTemplate.map { it.copy(id = newId("stg")) },
                slots = emptyList(),
            )
        }

        return TimetableEvent(
            id = newId("evt"),
            title = title.ifBlank { "Mon Événement" },
            subtitle = subtitle,
            rulesNote = "",
            days = days,
        )
    }

    fun createSlot(
        dayId: String,
        stage: EventStage,
        startTime: String,
        endTime: String,
        name: String,
        sub: String = "",
        id: String = newSlotId(dayId, stage.id, toEventMinutes(startTime)),
    ): Slot {
        val (s, e) = toSlotMinutes(startTime, endTime)
        return Slot(
            id = id,
            dayId = dayId,
            stageId = stage.id,
            stageName = stage.name,
            startMin = s,
            endMin = e,
            name = name.trim(),
            sub = sub.trim(),
            stageColor = stage.color,
        )
    }

    fun defaultFavIdsForEvent(event: TimetableEvent): Set<String> =
        event.days.flatMap { it.slots }.map { it.id }.toSet()

    fun knownIdsForLibrary(library: TimetableLibrary): Set<String> =
        library.events.flatMap { it.days }.flatMap { it.slots }.map { it.id }.toSet()

    fun boundsFor(day: EventDay): ScheduleBounds {
        if (day.slots.isEmpty()) {
            return ScheduleBounds(
                axisStartMin = DEFAULT_T0,
                openMin = DEFAULT_T0,
                closeMin = DEFAULT_T1,
                axisEndMin = DEFAULT_T1,
                ppm = 2.0f,
            )
        }
        val openMin = day.slots.minOf { it.startMin }
        val closeMin = day.slots.maxOf { it.endMin }
        val axisStartMin = (floor(openMin / 60.0).toInt()) * 60
        val axisEndHour = ceil(closeMin / 60.0).toInt()
        val axisEndMin = max(axisStartMin + 60, axisEndHour * 60)
        val span = axisEndMin - axisStartMin
        val ppm = when {
            span <= 360 -> 2.1f
            span <= 540 -> 1.85f
            else -> 1.65f
        }
        return ScheduleBounds(
            axisStartMin = axisStartMin,
            openMin = openMin,
            closeMin = closeMin,
            axisEndMin = axisEndMin,
            ppm = ppm,
        )
    }

    fun rulesSummaryFor(event: TimetableEvent, day: EventDay): String {
        if (event.rulesNote.isNotBlank()) return event.rulesNote
        val stageText = if (day.stages.size <= 1) {
            day.stages.firstOrNull()?.name ?: "1 scène"
        } else {
            "${day.stages.size} scènes"
        }
        if (day.slots.isEmpty()) {
            return "$stageText · Aucun set programmé"
        }
        val bounds = boundsFor(day)
        val setWord = if (day.slots.size == 1) "set" else "sets"
        return "${formatTime(bounds.openMin)} – ${formatTime(bounds.closeMin)} · ${day.slots.size} $setWord · $stageText"
    }

    fun toEventMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return toEventMinutes(h, m)
    }

    fun toEventMinutes(hour: Int, minute: Int): Int {
        val v = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)
        return if (v < 720) v + 1440 else v
    }

    fun toSlotMinutes(startHhmm: String, endHhmm: String): Pair<Int, Int> {
        val s = toEventMinutes(startHhmm)
        var e = toEventMinutes(endHhmm)
        if (e <= s) e += 1440
        return s to e
    }

    fun pad2(n: Int): String = if (n < 10) "0$n" else "$n"

    fun formatTime(minutes: Double): String {
        val m = ((floor(minutes).toInt() % 1440) + 1440) % 1440
        return "${pad2(m / 60)}:${pad2(m % 60)}"
    }

    fun formatTime(minutes: Int): String = formatTime(minutes.toDouble())

    fun formatDurationHuman(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return when {
            h <= 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h ${pad2(m)}"
        }
    }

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

    private fun originUtcMillisFor(day: EventDay): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(day.year, (day.month - 1).coerceIn(0, 11), day.dayOfMonth.coerceIn(1, 31), 0, 0, 0)
        }.timeInMillis

    fun currentEventMinutes(day: EventDay, useLocalTimezone: Boolean = true): Double {
        val tz = if (useLocalTimezone) TimeZone.getDefault() else TimeZone.getTimeZone("Europe/Paris")
        val cal = Calendar.getInstance(tz)
        val utcWallCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH),
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                cal.get(Calendar.SECOND),
            )
        }
        return (utcWallCal.timeInMillis - originUtcMillisFor(day)) / 60_000.0
    }

    fun defaultDayFor(event: TimetableEvent, useLocalTimezone: Boolean = true): EventDay {
        if (event.days.size <= 1) return event.days.first()
        val liveDay = event.days.firstOrNull { day ->
            val bounds = boundsFor(day)
            phaseFor(currentEventMinutes(day, useLocalTimezone), bounds) == EventPhase.LIVE
        }
        if (liveDay != null) return liveDay
        // Otherwise pick the earliest upcoming day (not yet ended), or the last day if all passed
        val upcoming = event.days.firstOrNull { day ->
            val bounds = boundsFor(day)
            currentEventMinutes(day, useLocalTimezone) < bounds.closeMin
        }
        return upcoming ?: event.days.last()
    }

    fun phaseFor(nowMin: Double, bounds: ScheduleBounds): EventPhase = when {
        nowMin < bounds.openMin -> EventPhase.BEFORE
        nowMin >= bounds.closeMin -> EventPhase.AFTER
        else -> EventPhase.LIVE
    }

    fun phaseFor(nowMin: Double, day: EventDay): EventPhase =
        phaseFor(nowMin, boundsFor(day))

    fun poolFor(
        scope: AlertScope,
        favIds: Set<String>,
        day: EventDay,
    ): List<Slot> =
        if (scope == AlertScope.FAV) day.slots.filter { it.id in favIds } else day.slots

    fun nextSlot(
        nowMin: Double,
        scope: AlertScope,
        favIds: Set<String>,
        day: EventDay,
    ): Slot? =
        poolFor(scope, favIds, day)
            .filter { it.startMin > nowMin }
            .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stageName.lowercase(Locale.ROOT) })
            .firstOrNull()

    fun findConflictingSlotIds(slots: List<Slot>): Set<String> {
        if (slots.size < 2) return emptySet()
        val sorted = slots.sortedBy { it.startMin }
        val conflicts = mutableSetOf<String>()
        for (i in sorted.indices) {
            val a = sorted[i]
            for (j in (i + 1) until sorted.size) {
                val b = sorted[j]
                if (b.startMin >= a.endMin) break
                conflicts += a.id
                conflicts += b.id
            }
        }
        return conflicts
    }

    fun findStageOverlaps(slots: List<Slot>, stageId: String, startMin: Int, endMin: Int, excludeSlotId: String? = null): List<Slot> =
        slots.filter {
            it.stageId == stageId &&
                it.id != excludeSlotId &&
                startMin < it.endMin &&
                it.startMin < endMin
        }

    fun buildSelectionItems(
        favIds: Set<String>,
        nowMin: Double,
        day: EventDay,
    ): List<SelectionListItem> {
        val rows = day.slots
            .filter { it.id in favIds }
            .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stageName.lowercase(Locale.ROOT) })

        if (rows.isEmpty()) return emptyList()

        val conflictIds = findConflictingSlotIds(rows)
        val bounds = boundsFor(day)

        val raw = mutableListOf<Any>()
        var cur: Int? = null
        for (slot in rows) {
            if (cur != null && slot.startMin > cur) {
                raw += Pair(cur, slot.startMin)
            }
            raw += slot
            cur = if (cur == null) slot.endMin else max(cur, slot.endMin)
        }

        val liveOn = nowMin >= bounds.openMin && nowMin < bounds.closeMin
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
                    ((nowMin - entry.startMin) / entry.durationMin)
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
                    hasConflict = entry.id in conflictIds,
                )
            }
        }

        if (!markerDone) {
            result += SelectionListItem.NowMarker(nowFormatted)
        }

        return result
    }

    fun formatSelectionShareText(event: TimetableEvent, day: EventDay, favIds: Set<String>): String {
        val selected = day.slots
            .filter { it.id in favIds }
            .sortedWith(compareBy<Slot> { it.startMin }.thenBy { it.stageName.lowercase(Locale.ROOT) })
        if (selected.isEmpty()) return ""
        val sb = StringBuilder()
        sb.append(event.title)
        if (event.subtitle.isNotBlank()) sb.append(" · ").append(event.subtitle)
        sb.append('\n')
        sb.append(day.title).append('\n').append('\n')
        val multiStage = day.stages.size > 1
        for (slot in selected) {
            sb.append("${formatTime(slot.startMin)}–${formatTime(slot.endMin)} · ${slot.name}")
            if (multiStage) sb.append(" (${slot.stageName})")
            if (slot.sub.isNotBlank()) sb.append(" — ${slot.sub}")
            sb.append('\n')
        }
        return sb.toString().trim()
    }
}
