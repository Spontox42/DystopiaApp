package com.example.widget

import com.example.model.AlertScope
import com.example.model.DystopiaSchedule
import com.example.model.EventPhase
import org.junit.Assert.assertEquals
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
        assertNotNull(snap.nextRefreshDelayMillis)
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
        val satDefaults = DystopiaSchedule.slotsFor(com.example.model.FestivalDay.SATURDAY)
            .filter { it.id in DystopiaSchedule.defaultFavIds }
            .map { it.name }
            .toSet()
        assertEquals(setOf("Sound Rush", "Creeds", "Lekkerfaces"), satDefaults)

        val at2030 = DystopiaSchedule.toEventMinutes("20:30").toDouble()
        val snap = DystopiaWidgetSnapshot.compute(
            nowMin = at2030,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = com.example.model.FestivalDay.SATURDAY,
        )
        assertEquals("Sound Rush", snap.liveSlot?.name)
        assertEquals("Creeds", snap.nextSlot?.name)

        val at0130 = DystopiaSchedule.toEventMinutes("01:30").toDouble()
        val snapLate = DystopiaWidgetSnapshot.compute(
            nowMin = at0130,
            favIds = DystopiaSchedule.defaultFavIds,
            preferredScope = AlertScope.FAV,
            day = com.example.model.FestivalDay.SATURDAY,
        )
        assertEquals("Creeds", snapLate.liveSlot?.name)
        assertEquals("Lekkerfaces", snapLate.nextSlot?.name)
    }
}
