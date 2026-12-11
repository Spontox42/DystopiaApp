package com.example.model

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

enum class ScheduleMode(val key: String, val label: String) {
    OVERNIGHT("overnight", "Nuit (12h–12h+)"),
    DAYTIME("daytime", "Journée (00h–24h)");

    companion object {
        fun fromKey(key: String?): ScheduleMode =
            entries.firstOrNull { it.key == key } ?: OVERNIGHT
    }
}

enum class EventTheme(
    val key: String,
    val label: String,
    val bgHex: Long,
    val bg2Hex: Long,
    val glowTopHex: Long,
    val glowRightHex: Long,
    val accentHex: Long,
    val accentInkHex: Long,
    val leafHex: Long,
    val mossHex: Long,
    val paperAccentHex: Long,
    val nowHex: Long,
    val nowInkHex: Long,
) {
    FOREST_LIME(
        key = "forest_lime",
        label = "Forêt & Citron",
        bgHex = 0xFF07110A,
        bg2Hex = 0xFF10200F,
        glowTopHex = 0xFF2B4B1B,
        glowRightHex = 0x2978BE3C,
        accentHex = 0xFFB6F04A,
        accentInkHex = 0xFF10200A,
        leafHex = 0xFF5A9526,
        mossHex = 0xFF16261A,
        paperAccentHex = 0xFF3F7A14,
        nowHex = 0xFFFF5A3C,
        nowInkHex = 0xFF2A0A03,
    ),
    CHARCOAL_RED(
        key = "charcoal_red",
        label = "Charbon & Rouge",
        bgHex = 0xFF110A0C,
        bg2Hex = 0xFF1F1215,
        glowTopHex = 0xFF4C181E,
        glowRightHex = 0x29E63946,
        accentHex = 0xFFFF4D5A,
        accentInkHex = 0xFF2A0407,
        leafHex = 0xFFB82834,
        mossHex = 0xFF291316,
        paperAccentHex = 0xFFB81D2B,
        nowHex = 0xFFFFC247,
        nowInkHex = 0xFF291B00,
    ),
    NAVY_BLUE(
        key = "navy_blue",
        label = "Nuit & Bleu",
        bgHex = 0xFF090E1A,
        bg2Hex = 0xFF111A2E,
        glowTopHex = 0xFF1B3363,
        glowRightHex = 0x293B82F6,
        accentHex = 0xFF5EA1FF,
        accentInkHex = 0xFF061630,
        leafHex = 0xFF2A5BB0,
        mossHex = 0xFF141E33,
        paperAccentHex = 0xFF1D4ED8,
        nowHex = 0xFFFF5A3C,
        nowInkHex = 0xFF2A0A03,
    ),
    OBSIDIAN_AMBER(
        key = "obsidian_amber",
        label = "Obsidienne & Ambre",
        bgHex = 0xFF120E08,
        bg2Hex = 0xFF211A10,
        glowTopHex = 0xFF473314,
        glowRightHex = 0x29F59E0B,
        accentHex = 0xFFFFBE3D,
        accentInkHex = 0xFF261700,
        leafHex = 0xFFB57214,
        mossHex = 0xFF261D0F,
        paperAccentHex = 0xFF9A5B06,
        nowHex = 0xFFFF5A3C,
        nowInkHex = 0xFF2A0A03,
    ),
    SLATE_VIOLET(
        key = "slate_violet",
        label = "Ardoise & Violet",
        bgHex = 0xFF0E0B18,
        bg2Hex = 0xFF181229,
        glowTopHex = 0xFF342261,
        glowRightHex = 0x298B5CF6,
        accentHex = 0xFFB995FF,
        accentInkHex = 0xFF190A36,
        leafHex = 0xFF6B48B8,
        mossHex = 0xFF1B152A,
        paperAccentHex = 0xFF5B35B5,
        nowHex = 0xFFFF5A3C,
        nowInkHex = 0xFF2A0A03,
    );

    companion object {
        fun fromKey(key: String?): EventTheme =
            entries.firstOrNull { it.key == key } ?: FOREST_LIME
    }
}

enum class EventTemplate(
    val key: String,
    val label: String,
    val desc: String,
    val defaultStages: Int,
    val defaultDays: Int,
    val scheduleMode: ScheduleMode,
    val theme: EventTheme,
) {
    FESTIVAL(
        key = "festival",
        label = "Festival",
        desc = "2 scènes · 2 soirées · nuit",
        defaultStages = 2,
        defaultDays = 2,
        scheduleMode = ScheduleMode.OVERNIGHT,
        theme = EventTheme.FOREST_LIME,
    ),
    CLUB(
        key = "club",
        label = "Soirée Club",
        desc = "1 scène · 1 nuit · 22h–04h",
        defaultStages = 1,
        defaultDays = 1,
        scheduleMode = ScheduleMode.OVERNIGHT,
        theme = EventTheme.CHARCOAL_RED,
    ),
    CONFERENCE(
        key = "conference",
        label = "Conférence",
        desc = "2 salles · 1 journée · 09h–18h",
        defaultStages = 2,
        defaultDays = 1,
        scheduleMode = ScheduleMode.DAYTIME,
        theme = EventTheme.NAVY_BLUE,
    ),
    BLANK(
        key = "blank",
        label = "Vierge",
        desc = "Structure libre à compléter",
        defaultStages = 1,
        defaultDays = 1,
        scheduleMode = ScheduleMode.OVERNIGHT,
        theme = EventTheme.FOREST_LIME,
    );

    companion object {
        fun fromKey(key: String?): EventTemplate =
            entries.firstOrNull { it.key == key } ?: BLANK
    }
}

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
    CYAN("cyan", "Bleu", 0xFF2563EB, 0xFF111C33, 0xFF60A5FA),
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
    val scheduleMode: ScheduleMode = ScheduleMode.OVERNIGHT,
) {
    fun stageById(stageId: String): EventStage? = stages.firstOrNull { it.id == stageId }
}

data class TimetableEvent(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val rulesNote: String = "",
    val days: List<EventDay>,
    val theme: EventTheme = EventTheme.FOREST_LIME,
    val scheduleMode: ScheduleMode = ScheduleMode.OVERNIGHT,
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

    fun parse(
        text: String,
        dayId: String,
        stage: EventStage,
        scheduleMode: ScheduleMode = ScheduleMode.OVERNIGHT,
    ): List<Slot> {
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
            val startMin = DystopiaSchedule.toEventMinutes(startStr, scheduleMode)

            var endMin: Int? = null
            var lastTimeEndIdx = first.range.last + 1
            if (matches.size >= 2) {
                val second = matches[1]
                val endStr = "${second.groupValues[1].padStart(2, '0')}:${second.groupValues[2]}"
                val rawEnd = DystopiaSchedule.toEventMinutes(endStr, scheduleMode)
                endMin = if (rawEnd <= startMin) rawEnd + 1440 else rawEnd
                lastTimeEndIdx = second.range.last + 1
            }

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
    const val DEFAULT_DAYTIME_T0 = 9 * 60
    const val DEFAULT_DAYTIME_T1 = 18 * 60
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
            theme = EventTheme.FOREST_LIME,
            scheduleMode = ScheduleMode.OVERNIGHT,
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
                    scheduleMode = ScheduleMode.OVERNIGHT,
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
        scheduleMode: ScheduleMode = ScheduleMode.OVERNIGHT,
        theme: EventTheme = EventTheme.FOREST_LIME,
        template: EventTemplate = EventTemplate.BLANK,
    ): TimetableEvent {
        val nowCal = Calendar.getInstance()
        val y = baseYear ?: nowCal.get(Calendar.YEAR)
        val m = baseMonth ?: (nowCal.get(Calendar.MONTH) + 1)
        val d = baseDay ?: nowCal.get(Calendar.DAY_OF_MONTH)

        val stageColors = StageColor.entries
        val stagesTemplate = (0 until stageCount.coerceIn(1, 6)).map { idx ->
            val stName = when (template) {
                EventTemplate.CONFERENCE -> when (idx) {
                    0 -> "Auditorium"
                    1 -> "Atelier"
                    else -> "Salle ${idx + 1}"
                }
                EventTemplate.CLUB -> if (idx == 0) "Club Room" else "Room ${idx + 1}"
                EventTemplate.FESTIVAL -> when {
                    stageCount == 1 -> "Grande Scène"
                    idx == 0 -> "Main Stage"
                    idx == 1 -> "Club / Chapiteau"
                    else -> "Scène ${idx + 1}"
                }
                EventTemplate.BLANK -> if (stageCount == 1) "Scène principale" else "Scène ${idx + 1}"
            }
            EventStage(
                id = newId("stg"),
                name = stName,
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
            val dayId = newId("day")
            val dayStages = stagesTemplate.map { it.copy(id = newId("stg")) }
            val starterSlots = buildStarterSlots(template, dayId, dayStages, scheduleMode)
            EventDay(
                id = dayId,
                title = formatDateTitle(dy, dm, dd),
                shortLabel = formatDateShort(dy, dm, dd),
                year = dy,
                month = dm,
                dayOfMonth = dd,
                stages = dayStages,
                slots = starterSlots,
                scheduleMode = scheduleMode,
            )
        }

        val defaultTitle = when (template) {
            EventTemplate.FESTIVAL -> "Mon Festival"
            EventTemplate.CLUB -> "Soirée Club"
            EventTemplate.CONFERENCE -> "Conférence Journée"
            EventTemplate.BLANK -> "Mon Événement"
        }

        return TimetableEvent(
            id = newId("evt"),
            title = title.ifBlank { defaultTitle },
            subtitle = subtitle,
            rulesNote = "",
            days = days,
            theme = theme,
            scheduleMode = scheduleMode,
        )
    }

    private fun buildStarterSlots(
        template: EventTemplate,
        dayId: String,
        stages: List<EventStage>,
        mode: ScheduleMode,
    ): List<Slot> {
        val s0 = stages.firstOrNull() ?: return emptyList()
        val s1 = stages.getOrNull(1)
        return when (template) {
            EventTemplate.BLANK -> emptyList()
            EventTemplate.FESTIVAL -> buildList {
                add(createSlot(dayId, s0, "19:30", "20:30", "Ouverture", "Warm-up", mode = mode))
                add(createSlot(dayId, s0, "21:00", "22:30", "Headliner", "Live", mode = mode))
                if (s1 != null) {
                    add(createSlot(dayId, s1, "20:00", "21:30", "Guest DJ", "DJ Set", mode = mode))
                    add(createSlot(dayId, s1, "22:30", "00:00", "Closing Set", "", mode = mode))
                }
            }
            EventTemplate.CLUB -> listOf(
                createSlot(dayId, s0, "22:00", "23:30", "Warm-Up Resident", "", mode = mode),
                createSlot(dayId, s0, "23:30", "01:30", "Main Guest", "Extended", mode = mode),
                createSlot(dayId, s0, "01:30", "03:30", "Closing", "", mode = mode),
            )
            EventTemplate.CONFERENCE -> buildList {
                add(createSlot(dayId, s0, "09:00", "10:00", "Accueil & Keynote", "Plénière", mode = mode))
                add(createSlot(dayId, s0, "10:30", "12:00", "Table Ronde", "", mode = mode))
                add(createSlot(dayId, s0, "14:00", "15:30", "Session Après-Midi", "", mode = mode))
                if (s1 != null) {
                    add(createSlot(dayId, s1, "10:30", "12:00", "Atelier Pratique", "Workshop", mode = mode))
                    add(createSlot(dayId, s1, "14:00", "16:00", "Démonstrations", "", mode = mode))
                }
            }
        }
    }

    fun createSlot(
        dayId: String,
        stage: EventStage,
        startTime: String,
        endTime: String,
        name: String,
        sub: String = "",
        mode: ScheduleMode = ScheduleMode.OVERNIGHT,
        id: String = newSlotId(dayId, stage.id, toEventMinutes(startTime, mode)),
    ): Slot {
        val (s, e) = toSlotMinutes(startTime, endTime, mode)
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
            val t0 = if (day.scheduleMode == ScheduleMode.DAYTIME) DEFAULT_DAYTIME_T0 else DEFAULT_T0
            val t1 = if (day.scheduleMode == ScheduleMode.DAYTIME) DEFAULT_DAYTIME_T1 else DEFAULT_T1
            return ScheduleBounds(
                axisStartMin = t0,
                openMin = t0,
                closeMin = t1,
                axisEndMin = t1,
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

    fun toEventMinutes(hhmm: String, mode: ScheduleMode = ScheduleMode.OVERNIGHT): Int {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return toEventMinutes(h, m, mode)
    }

    fun toEventMinutes(hour: Int, minute: Int, mode: ScheduleMode = ScheduleMode.OVERNIGHT): Int {
        val v = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)
        return if (mode == ScheduleMode.OVERNIGHT && v < 720) v + 1440 else v
    }

    fun toSlotMinutes(
        startHhmm: String,
        endHhmm: String,
        mode: ScheduleMode = ScheduleMode.OVERNIGHT,
    ): Pair<Int, Int> {
        val s = toEventMinutes(startHhmm, mode)
        var e = toEventMinutes(endHhmm, mode)
        if (e <= s) e += 1440
        return s to e
    }

    fun reindexDayScheduleMode(day: EventDay, newMode: ScheduleMode): EventDay {
        if (day.scheduleMode == newMode) return day
        val convertedSlots = day.slots.map { slot ->
            val startStr = formatTime(slot.startMin)
            val endStr = formatTime(slot.endMin)
            val (newStart, newEnd) = toSlotMinutes(startStr, endStr, newMode)
            slot.copy(startMin = newStart, endMin = newEnd)
        }.sortedBy { it.startMin }
        return day.copy(scheduleMode = newMode, slots = convertedSlots)
    }

    fun slotEpochMillis(day: EventDay, eventMinute: Int, useLocalTimezone: Boolean = true): Long {
        val tz = if (useLocalTimezone) TimeZone.getDefault() else TimeZone.getTimeZone("Europe/Paris")
        return Calendar.getInstance(tz).apply {
            clear()
            set(day.year, (day.month - 1).coerceIn(0, 11), day.dayOfMonth.coerceIn(1, 31), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, eventMinute)
        }.timeInMillis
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

    fun findStageOverlaps(
        slots: List<Slot>,
        stageId: String,
        startMin: Int,
        endMin: Int,
        excludeSlotId: String? = null,
    ): List<Slot> =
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
