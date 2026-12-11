package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.DystopiaSchedule
import com.example.model.StageColor
import com.example.model.TimetableJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Timetable Live", appName)
  }

  @Test
  fun `json codec round trips generic multi-stage multi-night library`() {
    val blank = DystopiaSchedule.createBlankEvent(
      title = "Festival Test",
      subtitle = "Lyon",
      stageCount = 3,
      nightCount = 2,
      baseYear = 2026,
      baseMonth = 12,
      baseDay = 18,
    )
    val firstDay = blank.days.first()
    val secondStage = firstDay.stages[1].copy(color = StageColor.CORAL, name = "Chapiteau")
    val customSlot = DystopiaSchedule.createSlot(firstDay.id, secondStage, "23:30", "01:00", "DJ Test", "Live")
    val editedDay = firstDay.copy(
      stages = firstDay.stages.mapIndexed { idx, s -> if (idx == 1) secondStage else s },
      slots = listOf(customSlot),
    )
    val editedEvent = blank.copy(days = listOf(editedDay) + blank.days.drop(1))

    val json = TimetableJsonCodec.encodeEvent(editedEvent)
    val imported = TimetableJsonCodec.decodeImportedEvents(json)
    assertEquals(1, imported.size)
    val roundTripped = imported.first()
    assertEquals("Festival Test", roundTripped.title)
    assertEquals(2, roundTripped.days.size)
    assertEquals(3, roundTripped.days.first().stages.size)
    assertEquals("Chapiteau", roundTripped.days.first().stages[1].name)
    assertEquals(StageColor.CORAL, roundTripped.days.first().stages[1].color)
    assertEquals("DJ Test", roundTripped.days.first().slots.first().name)
    assertEquals(90, roundTripped.days.first().slots.first().durationMin)
    assertNotNull(TimetableJsonCodec.decodeLibrary(TimetableJsonCodec.encodeLibrary(DystopiaSchedule.createDefaultLibrary())))
  }
}
