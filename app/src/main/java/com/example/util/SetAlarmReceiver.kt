package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.model.DystopiaSchedule
import com.example.model.Slot
import com.example.model.StageColor

class SetAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE_SET_ALERT) return
        val slotId = intent.getStringExtra(EXTRA_SLOT_ID) ?: return
        val slotName = intent.getStringExtra(EXTRA_SLOT_NAME) ?: return
        val stageName = intent.getStringExtra(EXTRA_STAGE_NAME).orEmpty()
        val startMin = intent.getIntExtra(EXTRA_START_MIN, 0)
        val endMin = intent.getIntExtra(EXTRA_END_MIN, startMin + 45)
        val diffMin = intent.getDoubleExtra(EXTRA_LEAD_MINUTES, 10.0)

        val slot = Slot(
            id = slotId,
            dayId = "",
            stageId = "",
            stageName = stageName,
            startMin = startMin,
            endMin = endMin,
            name = slotName,
            sub = "",
            stageColor = StageColor.LEAF,
        )
        val clampedDiff = diffMin.coerceAtLeast(0.0)
        AlertHelper.postArtistNotification(context, slot, clampedDiff)
        AlertHelper.vibrateAlert(context)
    }

    companion object {
        const val ACTION_FIRE_SET_ALERT = "com.example.action.FIRE_SET_ALERT"
        const val EXTRA_SLOT_ID = "slot_id"
        const val EXTRA_SLOT_NAME = "slot_name"
        const val EXTRA_STAGE_NAME = "stage_name"
        const val EXTRA_START_MIN = "start_min"
        const val EXTRA_END_MIN = "end_min"
        const val EXTRA_LEAD_MINUTES = "lead_minutes"

        fun requestCodeFor(slotId: String): Int =
            60_000 + (slotId.hashCode() and 0x7FFF)
    }
}
