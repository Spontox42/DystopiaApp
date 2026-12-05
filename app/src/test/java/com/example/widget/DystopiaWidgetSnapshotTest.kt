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
    fun livePhasePrioritizesFavoriteLiveSetAndComputesNext() {
        val now = DystopiaSchedule.toEventMinutes("01:10").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
        )

        assertEquals(EventPhase.LIVE, snap.phase)
        assertEquals("01:10", snap.updatedClock)
        assertNotNull(snap.liveSlot)
        assertEquals("Mind Compressor vs The Dope Doctor", snap.liveSlot?.name)
        assertTrue(snap.liveFromSelection)
        assertTrue(snap.liveProgressPercent in 50..60)
        assertNotNull(snap.nextSlot)
        assertEquals("Todiefor", snap.nextSlot?.name)
        assertTrue(snap.nextIsFavorite)
        assertNotNull(snap.nextRefreshDelayMillis)
    }

    @Test
    fun dualStagesTelemetryTracksBothStagesAndUpNextPreviews() {
        val now = DystopiaSchedule.toEventMinutes("01:10").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = FestivalDay.FRIDAY,
        )

        assertEquals("Mind Compressor vs The Dope Doctor", snap.hardStage.liveSlot?.name)
        assertTrue(snap.hardStage.isLiveFavorite)
        assertTrue(snap.hardStage.liveProgressPercent in 50..60)
        assertEquals(20.0, snap.hardStage.liveRemainingMinutes ?: -1.0, 0.01)
        assertEquals("99PRBLMZ", snap.hardStage.nextSlot?.name)
        assertFalse(snap.hardStage.isNextFavorite)

        assertEquals("Karah", snap.technoStage.liveSlot?.name)
        assertFalse(snap.technoStage.isLiveFavorite)
        assertEquals(80.0, snap.technoStage.liveRemainingMinutes ?: -1.0, 0.01)
        assertEquals("Todiefor", snap.technoStage.nextSlot?.name)
        assertTrue(snap.technoStage.isNextFavorite)
    }

    @Test
    fun upcomingSelectionAgendaIncludesLiveSlotGapNoticeAndNextFavorites() {
        val now = DystopiaSchedule.toEventMinutes("01:10").toDouble()
        val favsWithUnicorn = DystopiaSchedule.defaultFavIds + "hard-0315"
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = favsWithUnicorn,
            preferredScope = AlertScope.FAV,
            day = FestivalDay.FRIDAY,
        )

        assertEquals(10, snap.dayFavCount)
        assertEquals(4, snap.upcomingAgenda.size)

        val item0 = snap.upcomingAgenda[0] as WidgetAgendaItem.SlotEntry
        assertEquals("Mind Compressor vs The Dope Doctor", item0.slot.name)
        assertTrue(item0.isLive)

        val item1 = snap.upcomingAgenda[1] as WidgetAgendaItem.GapEntry
        assertEquals(DystopiaSchedule.toEventMinutes("01:30"), item1.startMin)
        assertEquals(DystopiaSchedule.toEventMinutes("02:30"), item1.endMin)
        assertEquals(60, item1.durationMin)
        assertFalse(item1.isActiveNow)

        val item2 = snap.upcomingAgenda[2] as WidgetAgendaItem.SlotEntry
        assertEquals("Todiefor", item2.slot.name)
        assertFalse(item2.isLive)

        val item3 = snap.upcomingAgenda[3] as WidgetAgendaItem.SlotEntry
        assertEquals("Unicorn On K", item3.slot.name)
    }

    @Test
    fun emptyFavoritesFallsBackToAllStagesScope() {
        val now = DystopiaSchedule.toEventMinutes("01:10").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = now,
            favIds = emptySet(),
            preferredScope = AlertScope.FAV,
        )

        assertEquals(AlertScope.ALL, snap.effectiveScope)
        assertEquals(0, snap.dayFavCount)
        assertTrue(snap.upcomingAgenda.isEmpty())
        assertNotNull(snap.liveSlot)
        assertNotNull(snap.nextSlot)
    }

    @Test
    fun afterPhaseSchedulesNoMoreAlarms() {
        val now = DystopiaSchedule.toEventMinutes("04:30").toDouble()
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
    fun saturdayDefaultSelectionTracksSoundRushCreedsAndLekkerfaces() {
        val satDefaults = DystopiaSchedule.slotsFor(FestivalDay.SATURDAY)
            .filter { it.id in DystopiaSchedule.defaultFavIds }
            .map { it.name }
            .toSet()
        assertEquals(setOf("Sound Rush", "Creeds", "Lekkerfaces"), satDefaults)

        val at2030 = DystopiaSchedule.toEventMinutes("20:30").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = at2030,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = FestivalDay.SATURDAY,
        )
        assertEquals(3, snap.dayFavCount)
        assertEquals("Sound Rush", snap.liveSlot?.name)
        assertEquals("Creeds", snap.nextSlot?.name)

        val at0130 = DystopiaSchedule.toEventMinutes("01:30").toDouble()
        val snapLate = DystopiaWidgetSnapshot.compute(
            nowMin = at0130,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = FestivalDay.SATURDAY,
        )
        assertEquals("Creeds", snapLate.liveSlot?.name)
        assertEquals("Lekkerfaces", snapLate.nextSlot?.name)
    }

    @Test
    fun heroCountdownDurationAndDayToggleFormatCorrectly() {
        assertEquals("<1m", DystopiaWidgetSnapshot.formatHeroCountdown(0.4))
        assertEquals("18m", DystopiaWidgetSnapshot.formatHeroCountdown(17.2))
        assertEquals("1h", DystopiaWidgetSnapshot.formatHeroCountdown(60.0))
        assertEquals("1h20", DystopiaWidgetSnapshot.formatHeroCountdown(80.0))
        assertEquals("2j", DystopiaWidgetSnapshot.formatHeroCountdown(2900.0))

        assertEquals("45 min", DystopiaWidgetSnapshot.formatDurationShort(45))
        assertEquals("1 h", DystopiaWidgetSnapshot.formatDurationShort(60))
        assertEquals("1 h 30", DystopiaWidgetSnapshot.formatDurationShort(90))

        assertEquals(FestivalDay.SATURDAY, DystopiaWidgetSnapshot.toggledDay(FestivalDay.FRIDAY))
        assertEquals(FestivalDay.FRIDAY, DystopiaWidgetSnapshot.toggledDay(FestivalDay.SATURDAY))
        assertEquals(FestivalDay.FRIDAY, DystopiaWidgetSnapshot.resolveWidgetDay("fri"))
        assertEquals(FestivalDay.SATURDAY, DystopiaWidgetSnapshot.resolveWidgetDay("sat"))
    }
}
