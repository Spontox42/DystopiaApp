package com.example.model

import org.json.JSONArray
import org.json.JSONObject

object TimetableJsonCodec {

    private const val FORMAT_VERSION = 2

    fun encodeLibrary(library: TimetableLibrary): String {
        val root = JSONObject()
        root.put("version", FORMAT_VERSION)
        root.put("activeEventId", library.activeEventId)
        val eventsArr = JSONArray()
        library.events.forEach { eventsArr.put(eventToJson(it)) }
        root.put("events", eventsArr)
        return root.toString()
    }

    fun encodeEvent(event: TimetableEvent, pretty: Boolean = true): String {
        val obj = eventToJson(event)
        obj.put("version", FORMAT_VERSION)
        return if (pretty) obj.toString(2) else obj.toString()
    }

    fun decodeLibrary(json: String): TimetableLibrary? {
        return runCatching {
            val trimmed = json.trim()
            if (trimmed.isEmpty()) return null
            val root = JSONObject(trimmed)
            val eventsArr = root.optJSONArray("events") ?: return null
            val events = mutableListOf<TimetableEvent>()
            for (i in 0 until eventsArr.length()) {
                val obj = eventsArr.optJSONObject(i) ?: continue
                parseEvent(obj)?.let { events.add(it) }
            }
            if (events.isEmpty()) return null
            val activeId = root.optString("activeEventId", "").ifBlank { events.first().id }
            val resolvedActive = if (events.any { it.id == activeId }) activeId else events.first().id
            TimetableLibrary(events = events, activeEventId = resolvedActive)
        }.getOrNull()
    }

    fun decodeImportedEvents(json: String): List<TimetableEvent> {
        return runCatching {
            val trimmed = json.trim()
            if (trimmed.isEmpty()) return emptyList()
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                val list = mutableListOf<TimetableEvent>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { parseEvent(it) }?.let { list.add(it) }
                }
                return list
            }
            val root = JSONObject(trimmed)
            val eventsArr = root.optJSONArray("events")
            if (eventsArr != null) {
                val list = mutableListOf<TimetableEvent>()
                for (i in 0 until eventsArr.length()) {
                    eventsArr.optJSONObject(i)?.let { parseEvent(it) }?.let { list.add(it) }
                }
                list
            } else {
                listOfNotNull(parseEvent(root))
            }
        }.getOrElse { emptyList() }
    }

    private fun eventToJson(event: TimetableEvent): JSONObject {
        val obj = JSONObject()
        obj.put("id", event.id)
        obj.put("title", event.title)
        obj.put("subtitle", event.subtitle)
        obj.put("rulesNote", event.rulesNote)
        obj.put("themeKey", event.theme.key)
        obj.put("scheduleMode", event.scheduleMode.key)
        val daysArr = JSONArray()
        event.days.forEach { day ->
            val dayObj = JSONObject()
            dayObj.put("id", day.id)
            dayObj.put("title", day.title)
            dayObj.put("shortLabel", day.shortLabel)
            dayObj.put("year", day.year)
            dayObj.put("month", day.month)
            dayObj.put("dayOfMonth", day.dayOfMonth)
            dayObj.put("scheduleMode", day.scheduleMode.key)

            val stagesArr = JSONArray()
            day.stages.forEach { stage ->
                val stObj = JSONObject()
                stObj.put("id", stage.id)
                stObj.put("name", stage.name)
                stObj.put("color", stage.color.key)
                stagesArr.put(stObj)
            }
            dayObj.put("stages", stagesArr)

            val slotsArr = JSONArray()
            day.slots.forEach { slot ->
                val slObj = JSONObject()
                slObj.put("id", slot.id)
                slObj.put("stageId", slot.stageId)
                slObj.put("start", DystopiaSchedule.formatTime(slot.startMin))
                slObj.put("end", DystopiaSchedule.formatTime(slot.endMin))
                slObj.put("name", slot.name)
                slObj.put("sub", slot.sub)
                slotsArr.put(slObj)
            }
            dayObj.put("slots", slotsArr)
            daysArr.put(dayObj)
        }
        obj.put("days", daysArr)
        return obj
    }

    private fun parseEvent(obj: JSONObject): TimetableEvent? {
        val title = obj.optString("title", "").trim().ifBlank { return null }
        val eventId = obj.optString("id", "").ifBlank { DystopiaSchedule.newId("evt") }
        val subtitle = obj.optString("subtitle", "").trim()
        val rulesNote = obj.optString("rulesNote", "").trim()
        val theme = EventTheme.fromKey(obj.optString("themeKey", ""))
        val eventMode = ScheduleMode.fromKey(obj.optString("scheduleMode", ""))
        val daysArr = obj.optJSONArray("days") ?: return null
        val days = mutableListOf<EventDay>()

        for (i in 0 until daysArr.length()) {
            val dayObj = daysArr.optJSONObject(i) ?: continue
            val dayId = dayObj.optString("id", "").ifBlank { DystopiaSchedule.newId("day") }
            val year = dayObj.optInt("year", 2026)
            val month = dayObj.optInt("month", 12).coerceIn(1, 12)
            val dom = dayObj.optInt("dayOfMonth", 1).coerceIn(1, 31)
            val dayModeRaw = dayObj.optString("scheduleMode", "")
            val dayMode = if (dayModeRaw.isBlank()) eventMode else ScheduleMode.fromKey(dayModeRaw)
            val dayTitle = dayObj.optString("title", "").trim()
                .ifBlank { DystopiaSchedule.formatDateTitle(year, month, dom) }
            val shortLabel = dayObj.optString("shortLabel", "").trim()
                .ifBlank { DystopiaSchedule.formatDateShort(year, month, dom) }

            val stagesArr = dayObj.optJSONArray("stages")
            val stages = mutableListOf<EventStage>()
            if (stagesArr != null) {
                for (j in 0 until stagesArr.length()) {
                    val stObj = stagesArr.optJSONObject(j) ?: continue
                    val stName = stObj.optString("name", "").trim().ifBlank { continue }
                    val stId = stObj.optString("id", "").ifBlank { DystopiaSchedule.newId("stg") }
                    val color = StageColor.fromKey(stObj.optString("color", "leaf"))
                    stages += EventStage(id = stId, name = stName, color = color)
                }
            }
            if (stages.isEmpty()) {
                stages += EventStage(
                    id = DystopiaSchedule.newId("stg"),
                    name = "Scène principale",
                    color = StageColor.LEAF,
                )
            }
            val stageMap = stages.associateBy { it.id }

            val slotsArr = dayObj.optJSONArray("slots")
            val slots = mutableListOf<Slot>()
            if (slotsArr != null) {
                for (j in 0 until slotsArr.length()) {
                    val slObj = slotsArr.optJSONObject(j) ?: continue
                    val slName = slObj.optString("name", "").trim().ifBlank { continue }
                    val startStr = slObj.optString("start", "").trim().ifBlank { continue }
                    val endStr = slObj.optString("end", "").trim().ifBlank { continue }
                    val stageId = slObj.optString("stageId", "").let { sid ->
                        if (sid in stageMap) sid else stages.first().id
                    }
                    val stage = stageMap[stageId] ?: stages.first()
                    val (sMin, eMin) = DystopiaSchedule.toSlotMinutes(startStr, endStr, dayMode)
                    val slId = slObj.optString("id", "").ifBlank {
                        DystopiaSchedule.newSlotId(dayId, stage.id, sMin)
                    }
                    slots += Slot(
                        id = slId,
                        dayId = dayId,
                        stageId = stage.id,
                        stageName = stage.name,
                        startMin = sMin,
                        endMin = eMin,
                        name = slName,
                        sub = slObj.optString("sub", "").trim(),
                        stageColor = stage.color,
                    )
                }
            }

            days += EventDay(
                id = dayId,
                title = dayTitle,
                shortLabel = shortLabel,
                year = year,
                month = month,
                dayOfMonth = dom,
                stages = stages,
                slots = slots.sortedBy { it.startMin },
                scheduleMode = dayMode,
            )
        }

        if (days.isEmpty()) return null
        return TimetableEvent(
            id = eventId,
            title = title,
            subtitle = subtitle,
            rulesNote = rulesNote,
            days = days,
            theme = theme,
            scheduleMode = eventMode,
        )
    }
}
