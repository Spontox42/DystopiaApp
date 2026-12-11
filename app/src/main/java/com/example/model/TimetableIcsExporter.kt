package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TimetableIcsExporter {

    private fun formatUtcStamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(epochMillis))
    }

    private fun escapeIcs(text: String): String = text
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")

    fun exportDayToIcs(
        event: TimetableEvent,
        day: EventDay,
        favIds: Set<String>?,
        useLocalTimezone: Boolean = true,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val slots = day.slots
            .filter { favIds == null || it.id in favIds }
            .sortedBy { it.startMin }

        val dtStamp = formatUtcStamp(nowMillis)
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\n")
        sb.append("VERSION:2.0\r\n")
        sb.append("PRODID:-//Timetable Live//FR\r\n")
        sb.append("CALSCALE:GREGORIAN\r\n")
        sb.append("METHOD:PUBLISH\r\n")
        sb.append("X-WR-CALNAME:").append(escapeIcs("${event.title} · ${day.shortLabel}")).append("\r\n")

        for (slot in slots) {
            val startMillis = DystopiaSchedule.slotEpochMillis(day, slot.startMin, useLocalTimezone)
            val endMillis = DystopiaSchedule.slotEpochMillis(day, slot.endMin, useLocalTimezone)
            val summary = if (slot.sub.isNotBlank()) "${slot.name} (${slot.sub})" else slot.name
            val location = buildString {
                append(slot.stageName)
                if (event.subtitle.isNotBlank()) {
                    append(" — ").append(event.subtitle)
                }
            }

            sb.append("BEGIN:VEVENT\r\n")
            sb.append("UID:").append(escapeIcs("${slot.id}@timetable.live")).append("\r\n")
            sb.append("DTSTAMP:").append(dtStamp).append("\r\n")
            sb.append("DTSTART:").append(formatUtcStamp(startMillis)).append("\r\n")
            sb.append("DTEND:").append(formatUtcStamp(endMillis)).append("\r\n")
            sb.append("SUMMARY:").append(escapeIcs(summary)).append("\r\n")
            sb.append("LOCATION:").append(escapeIcs(location)).append("\r\n")
            sb.append("DESCRIPTION:").append(escapeIcs("${event.title} · ${day.title}")).append("\r\n")
            sb.append("END:VEVENT\r\n")
        }

        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }
}
