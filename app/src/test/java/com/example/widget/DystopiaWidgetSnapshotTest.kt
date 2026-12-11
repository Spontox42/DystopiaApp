package com.example.widget

import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventDay
import com.example.model.EventPhase
import com.example.model.EventStage
import com.example.model.StageColor
import com.example.model.TimetableEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DystopiaWidgetSnapshotTest {

    private val defaultEvent = DystopiaSchedule.createDefaultLibrary().activeEvent
    private val defaultDay = defaultEvent.days.first()
    private val defaultFavs = DystopiaSchedule.defaultFavIdsForEvent(defaultEvent)

    @Test
    fun livePhaseTracksCurrentArtistAndNext() {
        val now = DystopiaSchedule.toEventMinutes("20:45").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = defaultFavs,
            preferredScope = AlertScope.FAV,
            event = defaultEvent,
            day = defaultDay,
        )

        assertEquals(EventPhase.LIVE, snap.phase)
        assertEquals("20:45", snap.updatedClock)
        assertNotNull(snap.liveSlot)
        assertEquals("Felhur & Andro", snap.liveSlot?.name)
        assertEquals(45, snap.liveSlot?.durationMin)
        assertTrue(snap.liveFromSelection)
        assertEquals(33, snap.liveProgressPercent)
        assertEquals(30.0, snap.mainStage.liveRemainingMinutes ?: -1.0, 0.01)
        assertNotNull(snap.nextSlot)
        assertEquals("Al'Tarba", snap.nextSlot?.name)
        assertTrue(snap.nextIsFavorite)
        assertNotNull(snap.nextRefreshDelayMillis)
    }

    @Test
    fun changeoverGapTracksLivePhaseWithUpcomingSlot() {
        val now = DystopiaSchedule.toEventMinutes("20:20").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = defaultFavs,
            preferredScope = AlertScope.FAV,
            event = defaultEvent,
            day = defaultDay,
        )

        assertEquals(EventPhase.LIVE, snap.phase)
        assertNull(snap.liveSlot)
        assertNull(snap.mainStage.liveSlot)
        assertEquals("Felhur & Andro", snap.mainStage.nextSlot?.name)
        assertEquals("Felhur & Andro", snap.nextSlot?.name)
        assertEquals(10.0, snap.nextCountdownMinutes ?: -1.0, 0.01)
    }

    @Test
    fun midnightCrossoverSetTracksDurationAndRemainingTime() {
        val now = DystopiaSchedule.toEventMinutes("23:15").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = defaultFavs,
            preferredScope = AlertScope.FAV,
            event = defaultEvent,
            day = defaultDay,
        )

        assertEquals(EventPhase.LIVE, snap.phase)
        assertEquals("Neg'Marrons", snap.liveSlot?.name)
        assertEquals(90, snap.liveSlot?.durationMin)
        assertEquals(33, snap.liveProgressPercent)
        assertEquals(60.0, snap.liveRemainingMinutes ?: -1.0, 0.01)
        assertNull(snap.nextSlot)
    }

    @Test
    fun multiStageAndMultiNightEventComputesPerStageStateAndDayCycling() {
        val stageA = EventStage("s-a", "Grande Scène", StageColor.LEAF)
        val stageB = EventStage("s-b", "Club", StageColor.CORAL)
        val day1 = EventDay(
            id = "d1",
            title = "Vendredi 11 décembre",
            shortLabel = "Ven 11 déc",
            year = 2026,
            month = 12,
            dayOfMonth = 11,
            stages = listOf(stageA, stageB),
            slots = listOf(
                DystopiaSchedule.createSlot("d1", stageA, "20:00", "21:30", "Artist A", id = "sl-a"),
                DystopiaSchedule.createSlot("d1", stageB, "20:30", "22:00", "Artist B", id = "sl-b"),
            ),
        )
        val day2 = EventDay(
            id = "d2",
            title = "Samedi 12 décembre",
            shortLabel = "Sam 12 déc",
            year = 2026,
            month = 12,
            dayOfMonth = 12,
            stages = listOf(stageA),
            slots = listOf(
                DystopiaSchedule.createSlot("d2", stageA, "21:00", "22:30", "Headliner", id = "sl-c"),
            ),
        )
        val multiEvent = TimetableEvent("evt-multi", "Mon Festival", days = listOf(day1, day2))

        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = DystopiaSchedule.toEventMinutes("21:00").toDouble(),
            favIds = setOf("sl-b"),
            preferredScope = AlertScope.FAV,
            event = multiEvent,
            day = day1,
        )

        assertEquals(2, snap.totalDays)
        assertEquals(2, snap.stageStates.size)
        assertEquals("Artist A", snap.stageStates[0].liveSlot?.name)
        assertFalse(snap.stageStates[0].isLiveFavorite)
        assertEquals("Artist B", snap.stageStates[1].liveSlot?.name)
        assertTrue(snap.stageStates[1].isLiveFavorite)
        assertEquals("Artist B", snap.liveSlot?.name)

        val cycled = DystopiaWidgetSnapshot.nextWidgetDay(multiEvent, "d1")
        assertEquals("d2", cycled.id)
        assertEquals("d1", DystopiaWidgetSnapshot.nextWidgetDay(multiEvent, "d2").id)
    }

    @Test
    fun upcomingSelectionAgendaIncludesLiveSlotGapNoticeAndNextFavorites() {
        val now = DystopiaSchedule.toEventMinutes("20:45").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = defaultFavs,
            preferredScope = AlertScope.FAV,
            event = defaultEvent,
            day = defaultDay,
        )

        assertEquals(4, snap.dayFavCount)
        assertEquals(4, snap.upcomingAgenda.size)

        val item0 = snap.upcomingAgenda[0] as WidgetAgendaItem.SlotEntry
        assertEquals("Felhur & Andro", item0.slot.name)
        assertTrue(item0.isLive)

        val item1 = snap.upcomingAgenda[1] as WidgetAgendaItem.GapEntry
        assertEquals(DystopiaSchedule.toEventMinutes("21:15"), item1.startMin)
        assertEquals(DystopiaSchedule.toEventMinutes("21:30"), item1.endMin)
        assertEquals(15, item1.durationMin)
        assertFalse(item1.isActiveNow)

        val item2 = snap.upcomingAgenda[2] as WidgetAgendaItem.SlotEntry
        assertEquals("Al'Tarba", item2.slot.name)
        assertFalse(item2.isLive)

        val item3 = snap.upcomingAgenda[3] as WidgetAgendaItem.GapEntry
        assertEquals(DystopiaSchedule.toEventMinutes("22:15"), item3.startMin)
        assertEquals(DystopiaSchedule.toEventMinutes("22:45"), item3.endMin)
        assertEquals(30, item3.durationMin)
    }

    @Test
    fun emptyFavoritesFallsBackToAllProgramScope() {
        val now = DystopiaSchedule.toEventMinutes("20:45").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = emptySet(),
            preferredScope = AlertScope.FAV,
            event = defaultEvent,
            day = defaultDay,
        )

        assertEquals(AlertScope.ALL, snap.effectiveScope)
        assertEquals(0, snap.dayFavCount)
        assertTrue(snap.upcomingAgenda.isEmpty())
        assertNotNull(snap.liveSlot)
        assertEquals("Felhur & Andro", snap.liveSlot?.name)
        assertNotNull(snap.nextSlot)
        assertEquals("Al'Tarba", snap.nextSlot?.name)
    }

    @Test
    fun afterPhaseSchedulesNoMoreAlarms() {
        val now = DystopiaSchedule.toEventMinutes("00:30").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = defaultFavs,
            preferredScope = AlertScope.FAV,
            event = defaultEvent,
            day = defaultDay,
        )

        assertEquals(EventPhase.AFTER, snap.phase)
        assertNull(snap.liveSlot)
        assertNull(snap.nextSlot)
        assertNull(snap.nextRefreshDelayMillis)
    }

    @Test
    fun heroCountdownDurationAndDayResolutionFormatCorrectly() {
        assertEquals("<1m", DystopiaWidgetSnapshot.formatHeroCountdown(0.4))
        assertEquals("18m", DystopiaWidgetSnapshot.formatHeroCountdown(17.2))
        assertEquals("1h", DystopiaWidgetSnapshot.formatHeroCountdown(60.0))
        assertEquals("1h20", DystopiaWidgetSnapshot.formatHeroCountdown(80.0))
        assertEquals("2j", DystopiaWidgetSnapshot.formatHeroCountdown(2900.0))

        assertEquals("45 min", DystopiaWidgetSnapshot.formatDurationShort(45))
        assertEquals("1 h", DystopiaWidgetSnapshot.formatDurationShort(60))
        assertEquals("1 h 30", DystopiaWidgetSnapshot.formatDurationShort(90))

        val resolved = DystopiaWidgetSnapshot.resolveWidgetDay(defaultEvent, defaultDay.id)
        assertEquals(defaultDay.id, resolved.id)
    }
}
