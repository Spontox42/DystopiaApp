package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableScheduleAndParserTest {

    @Test
    fun lineupTextParserHandlesPhotoAndStandardFormats() {
        val stage = EventStage("stg-1", "Scène A", StageColor.LEAF)
        val input = """
            TRACY DE SA 19:45 20:15 30'
            20:30 - 21:15 Felhur & Andro | Live
            21h30 Al'Tarba
            NEG'MARRONS 22:45 - 00:15 (90 min)
        """.trimIndent()

        val parsed = LineupTextParser.parse(input, "day-1", stage)
        assertEquals(4, parsed.size)

        assertEquals("TRACY DE SA", parsed[0].name)
        assertEquals(30, parsed[0].durationMin)

        assertEquals("Felhur & Andro", parsed[1].name)
        assertEquals("Live", parsed[1].sub)
        assertEquals(45, parsed[1].durationMin)

        assertEquals("Al'Tarba", parsed[2].name)
        assertEquals(DystopiaSchedule.toEventMinutes("21:30"), parsed[2].startMin)
        assertEquals(DystopiaSchedule.toEventMinutes("22:45"), parsed[2].endMin)

        assertEquals("NEG'MARRONS", parsed[3].name)
        assertEquals(90, parsed[3].durationMin)
    }

    @Test
    fun dynamicBoundsWrapStartAndEndHoursCleanly() {
        val stage = EventStage("stg-1", "Main")
        val day = EventDay(
            id = "d1",
            title = "Jeudi 10 décembre",
            shortLabel = "Jeu 10 déc",
            year = 2026,
            month = 12,
            dayOfMonth = 10,
            stages = listOf(stage),
            slots = listOf(
                DystopiaSchedule.createSlot("d1", stage, "19:45", "20:15", "Set 1"),
                DystopiaSchedule.createSlot("d1", stage, "22:45", "00:15", "Set 2"),
            ),
        )

        val bounds = DystopiaSchedule.boundsFor(day)
        assertEquals(19, bounds.axisStartHour)
        assertEquals(25, bounds.axisEndHour)
        assertEquals(DystopiaSchedule.toEventMinutes("19:45"), bounds.openMin)
        assertEquals(DystopiaSchedule.toEventMinutes("00:15"), bounds.closeMin)
    }

    @Test
    fun conflictDetectionFlagsOverlappingSelectedSetsAcrossStages() {
        val stageA = EventStage("s-a", "Scène 1")
        val stageB = EventStage("s-b", "Scène 2")
        val slotA = DystopiaSchedule.createSlot("d1", stageA, "20:00", "21:00", "Alpha", id = "a")
        val slotB = DystopiaSchedule.createSlot("d1", stageB, "20:30", "21:30", "Beta", id = "b")
        val slotC = DystopiaSchedule.createSlot("d1", stageA, "21:30", "22:30", "Gamma", id = "c")

        val day = EventDay(
            id = "d1",
            title = "Vendredi",
            shortLabel = "Ven",
            year = 2026,
            month = 12,
            dayOfMonth = 11,
            stages = listOf(stageA, stageB),
            slots = listOf(slotA, slotB, slotC),
        )

        val conflicts = DystopiaSchedule.findConflictingSlotIds(day.slots)
        assertEquals(setOf("a", "b"), conflicts)

        val items = DystopiaSchedule.buildSelectionItems(
            favIds = setOf("a", "b", "c"),
            nowMin = DystopiaSchedule.toEventMinutes("19:00").toDouble(),
            day = day,
        )
        val rows = items.filterIsInstance<SelectionListItem.SlotRow>()
        assertEquals(3, rows.size)
        assertTrue(rows[0].hasConflict)
        assertTrue(rows[1].hasConflict)
        assertTrue(!rows[2].hasConflict)
    }

    @Test
    fun daytimeScheduleModeAndReindexingHandleMorningToEveningHours() {
        val stage = EventStage("s-conf", "Auditorium", StageColor.CYAN)
        val morning = DystopiaSchedule.toEventMinutes("09:00", ScheduleMode.DAYTIME)
        val afternoon = DystopiaSchedule.toEventMinutes("17:30", ScheduleMode.DAYTIME)
        assertEquals(9 * 60, morning)
        assertEquals(17 * 60 + 30, afternoon)

        val conf = DystopiaSchedule.createBlankEvent(
            title = "Tech Conf",
            stageCount = 2,
            nightCount = 1,
            baseYear = 2026,
            baseMonth = 12,
            baseDay = 15,
            scheduleMode = ScheduleMode.DAYTIME,
            theme = EventTheme.NAVY_BLUE,
            template = EventTemplate.CONFERENCE,
        )
        assertEquals(EventTheme.NAVY_BLUE, conf.theme)
        assertEquals(ScheduleMode.DAYTIME, conf.scheduleMode)
        val day = conf.days.first()
        assertEquals(ScheduleMode.DAYTIME, day.scheduleMode)
        assertTrue(day.slots.isNotEmpty())
        assertEquals(9 * 60, day.slots.minOf { it.startMin })

        val reindexed = DystopiaSchedule.reindexDayScheduleMode(day, ScheduleMode.OVERNIGHT)
        assertEquals(ScheduleMode.OVERNIGHT, reindexed.scheduleMode)
        assertTrue(reindexed.slots.any { it.startMin >= 1440 })

        val roundBack = DystopiaSchedule.reindexDayScheduleMode(reindexed, ScheduleMode.DAYTIME)
        assertEquals(ScheduleMode.DAYTIME, roundBack.scheduleMode)
        assertEquals(day.slots.first().startMin, roundBack.slots.first().startMin)
    }

    @Test
    fun icsExporterProducesValidVcalendarAndFiltersFavorites() {
        val stage = EventStage("s-1", "Main Stage", StageColor.LEAF)
        val slotA = DystopiaSchedule.createSlot("d1", stage, "19:30", "20:30", "Alpha", "Live", id = "sl-a")
        val slotB = DystopiaSchedule.createSlot("d1", stage, "21:00", "22:00", "Beta", "", id = "sl-b")
        val day = EventDay(
            id = "d1",
            title = "Vendredi 11 décembre",
            shortLabel = "Ven 11 déc",
            year = 2026,
            month = 12,
            dayOfMonth = 11,
            stages = listOf(stage),
            slots = listOf(slotA, slotB),
        )
        val event = TimetableEvent(
            id = "evt-ics",
            title = "Fest ICS",
            subtitle = "Lyon",
            days = listOf(day),
        )

        val favOnlyIcs = TimetableIcsExporter.exportDayToIcs(
            event = event,
            day = day,
            favIds = setOf("sl-a"),
            useLocalTimezone = false,
            nowMillis = 1_700_000_000_000L,
        )
        assertTrue(favOnlyIcs.contains("BEGIN:VCALENDAR"))
        assertTrue(favOnlyIcs.contains("END:VCALENDAR"))
        assertTrue(favOnlyIcs.contains("BEGIN:VEVENT"))
        assertTrue(favOnlyIcs.contains("SUMMARY:Alpha (Live)"))
        assertTrue(!favOnlyIcs.contains("SUMMARY:Beta"))
        assertTrue(favOnlyIcs.contains("DTSTART:"))
        assertTrue(favOnlyIcs.contains("DTEND:"))
    }
}

