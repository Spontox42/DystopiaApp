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
}
