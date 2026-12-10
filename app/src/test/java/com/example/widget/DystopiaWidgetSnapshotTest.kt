package com.example.widget

import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase
import com.example.model.FestivalDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DystopiaWidgetSnapshotTest {

    @Test
    fun livePhaseTracksCurrentArtistAndNext() {
        val now = DystopiaSchedule.toEventMinutes("20:45").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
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
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = FestivalDay.THURSDAY,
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
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = FestivalDay.THURSDAY,
        )

        assertEquals(EventPhase.LIVE, snap.phase)
        assertEquals("Neg'Marrons", snap.liveSlot?.name)
        assertEquals(90, snap.liveSlot?.durationMin)
        assertEquals(33, snap.liveProgressPercent)
        assertEquals(60.0, snap.liveRemainingMinutes ?: -1.0, 0.01)
        assertNull(snap.nextSlot)
    }

    @Test
    fun upcomingSelectionAgendaIncludesLiveSlotGapNoticeAndNextFavorites() {
        val now = DystopiaSchedule.toEventMinutes("20:45").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = FestivalDay.THURSDAY,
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
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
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

        assertEquals(FestivalDay.THURSDAY, DystopiaWidgetSnapshot.toggledDay(FestivalDay.THURSDAY))
        assertEquals(FestivalDay.THURSDAY, DystopiaWidgetSnapshot.resolveWidgetDay("thu"))
        assertEquals(FestivalDay.THURSDAY, DystopiaWidgetSnapshot.resolveWidgetDay("auto"))
    }
}
