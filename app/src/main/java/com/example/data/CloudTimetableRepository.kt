package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AlertScope
import com.example.model.DystopiaPrefs
import com.example.model.DystopiaSchedule
import com.example.model.EventDay
import com.example.model.EventStage
import com.example.model.EventTheme
import com.example.model.ScheduleMode
import com.example.model.Slot
import com.example.model.StageColor
import com.example.model.TimetableEvent
import com.example.model.TimetableLibrary
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

sealed interface CloudSyncState {
    data object Loading : CloudSyncState
    data object Synced : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

data class CloudPrefsSnapshot(
    val activeEventId: String,
    val favIds: Set<String>,
    val alertsEnabled: Boolean,
    val scope: AlertScope,
    val leadMinutes: Int,
    val useLocalTimezone: Boolean,
    val keepScreenOn: Boolean,
)

class CloudTimetableRepository(context: Context) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id),
    )

    private val existingEventIds = mutableSetOf<String>()
    private var prefsDocExists = false
    private val random = SecureRandom()

    private fun eventsCollection(userId: String) =
        db.collection("users").document(userId).collection("events")

    private fun prefsDocument(userId: String) =
        db.collection("users").document(userId).collection("preferences").document("state")

    private fun sharedCollection() =
        db.collection("shared_timetables")

    fun observeUserEvents(userId: String): Flow<Result<List<TimetableEvent>>> = callbackFlow {
        val registration = eventsCollection(userId)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(FirestoreErrorHandler.handleFirestoreError(error, "lecture cloud")))
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toTimetableEvent()?.also { existingEventIds += it.id }
                }
                trySend(Result.success(list))
            }
        awaitClose { registration.remove() }
    }

    fun observeUserPreferences(userId: String): Flow<Result<CloudPrefsSnapshot?>> = callbackFlow {
        val registration = prefsDocument(userId)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(FirestoreErrorHandler.handleFirestoreError(error, "lecture préférences")))
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    prefsDocExists = false
                    trySend(Result.success(null))
                    return@addSnapshotListener
                }
                prefsDocExists = true
                val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.filterValues { it != null }
                    ?: emptyMap()
                val activeEventId = (data["activeEventId"] as? String).orEmpty()
                val favRaw = (data["favIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val alertsEnabled = (data["alertsEnabled"] as? Boolean) ?: true
                val scope = if (data["scope"] == AlertScope.ALL.key) AlertScope.ALL else AlertScope.FAV
                val lead = ((data["leadMinutes"] as? Number)?.toInt())?.takeIf { it in DystopiaSchedule.leadTimeOptions } ?: 10
                val useLocal = (data["useLocalTimezone"] as? Boolean) ?: true
                val keepOn = (data["keepScreenOn"] as? Boolean) ?: false
                trySend(
                    Result.success(
                        CloudPrefsSnapshot(
                            activeEventId = activeEventId,
                            favIds = favRaw.toSet(),
                            alertsEnabled = alertsEnabled,
                            scope = scope,
                            leadMinutes = lead,
                            useLocalTimezone = useLocal,
                            keepScreenOn = keepOn,
                        ),
                    ),
                )
            }
        awaitClose { registration.remove() }
    }

    suspend fun migrateLocalLibraryIfEmpty(
        userId: String,
        localLibrary: TimetableLibrary,
        localFavIds: Set<String>,
        localPrefs: DystopiaPrefs,
    ): Result<Boolean> {
        return try {
            val existing = eventsCollection(userId).limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(false)
            }
            localLibrary.events.forEach { event ->
                saveEvent(userId, event).getOrThrow()
            }
            savePreferences(
                userId = userId,
                activeEventId = localLibrary.activeEventId,
                favIds = localFavIds,
                prefs = localPrefs,
            ).getOrThrow()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, "migration cloud"))
        }
    }

    suspend fun saveEvent(userId: String, event: TimetableEvent): Result<Unit> {
        return try {
            val docRef = eventsCollection(userId).document(event.id)
            if (event.id in existingEventIds) {
                try {
                    docRef.update(eventDocumentMap(userId, event, includeCreatedAt = false)).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(eventDocumentMap(userId, event, includeCreatedAt = true)).await()
                        existingEventIds += event.id
                    } else {
                        throw e
                    }
                }
            } else {
                try {
                    docRef.set(eventDocumentMap(userId, event, includeCreatedAt = true)).await()
                    existingEventIds += event.id
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        docRef.update(eventDocumentMap(userId, event, includeCreatedAt = false)).await()
                        existingEventIds += event.id
                    } else {
                        throw e
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, "sauvegarde programme"))
        }
    }

    suspend fun deleteEvent(userId: String, eventId: String): Result<Unit> {
        return try {
            eventsCollection(userId).document(eventId).delete().await()
            existingEventIds -= eventId
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, "suppression programme"))
        }
    }

    suspend fun savePreferences(
        userId: String,
        activeEventId: String,
        favIds: Set<String>,
        prefs: DystopiaPrefs,
    ): Result<Unit> {
        return try {
            val docRef = prefsDocument(userId)
            val boundedFavs = favIds.take(500)
            if (prefsDocExists) {
                try {
                    docRef.update(
                        prefsDocumentMap(
                            userId = userId,
                            activeEventId = activeEventId,
                            favIds = boundedFavs,
                            prefs = prefs,
                            includeCreatedAt = false,
                        ),
                    ).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(
                            prefsDocumentMap(
                                userId = userId,
                                activeEventId = activeEventId,
                                favIds = boundedFavs,
                                prefs = prefs,
                                includeCreatedAt = true,
                            ),
                        ).await()
                        prefsDocExists = true
                    } else {
                        throw e
                    }
                }
            } else {
                try {
                    docRef.set(
                        prefsDocumentMap(
                            userId = userId,
                            activeEventId = activeEventId,
                            favIds = boundedFavs,
                            prefs = prefs,
                            includeCreatedAt = true,
                        ),
                    ).await()
                    prefsDocExists = true
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        docRef.update(
                            prefsDocumentMap(
                                userId = userId,
                                activeEventId = activeEventId,
                                favIds = boundedFavs,
                                prefs = prefs,
                                includeCreatedAt = false,
                            ),
                        ).await()
                        prefsDocExists = true
                    } else {
                        throw e
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, "sauvegarde préférences"))
        }
    }

    suspend fun publishSharedTimetable(
        ownerId: String,
        ownerName: String,
        event: TimetableEvent,
    ): Result<String> {
        return try {
            val code = generateShareCode()
            val docRef = sharedCollection().document(code)
            val payload = mapOf(
                "ownerId" to ownerId,
                "ownerName" to ownerName.take(120),
                "event" to eventCoreMap(event),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, "partage cloud"))
        }
    }

    suspend fun fetchSharedTimetable(rawCode: String): Result<TimetableEvent> {
        val code = rawCode.trim().uppercase()
        if (!SHARE_CODE_REGEX.matches(code)) {
            return Result.failure(IllegalArgumentException("Code invalide (6 à 12 caractères alphanumériques)."))
        }
        return try {
            val snap = sharedCollection().document(code).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Aucun programme trouvé pour le code $code."))
            }
            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.filterValues { it != null }
                ?: return Result.failure(IllegalStateException("Programme partagé vide."))
            @Suppress("UNCHECKED_CAST")
            val eventMap = data["event"] as? Map<String, Any?>
                ?: return Result.failure(IllegalStateException("Structure de programme invalide."))
            val parsed = parseEventFromMap(DystopiaSchedule.newId("evt"), eventMap)
                ?: return Result.failure(IllegalStateException("Impossible de décoder ce timetable."))
            Result.success(reIdEvent(parsed))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, "récupération du code"))
        }
    }

    private fun reIdEvent(evt: TimetableEvent): TimetableEvent {
        val newDays = evt.days.map { day ->
            val newDayId = DystopiaSchedule.newId("day")
            val stageIdMap = day.stages.associate { it.id to DystopiaSchedule.newId("stg") }
            val newStages = day.stages.map { it.copy(id = stageIdMap.getValue(it.id)) }
            val stageMap = newStages.associateBy { it.id }
            val newSlots = day.slots.map { slot ->
                val sid = stageIdMap[slot.stageId] ?: newStages.first().id
                val st = stageMap.getValue(sid)
                slot.copy(
                    id = DystopiaSchedule.newSlotId(newDayId, sid, slot.startMin),
                    dayId = newDayId,
                    stageId = sid,
                    stageName = st.name,
                    stageColor = st.color,
                )
            }
            day.copy(id = newDayId, stages = newStages, slots = newSlots)
        }
        return evt.copy(id = DystopiaSchedule.newId("evt"), days = newDays)
    }

    private fun generateShareCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(chars[random.nextInt(chars.length)])
            }
        }
    }

    private fun eventCoreMap(event: TimetableEvent): Map<String, Any> = mapOf(
        "title" to event.title.take(160).ifBlank { "Événement" },
        "subtitle" to event.subtitle.take(200),
        "rulesNote" to event.rulesNote.take(300),
        "themeKey" to event.theme.key,
        "scheduleMode" to event.scheduleMode.key,
        "days" to event.days.take(31).map { day ->
            mapOf(
                "id" to day.id,
                "title" to day.title,
                "shortLabel" to day.shortLabel,
                "year" to day.year,
                "month" to day.month,
                "dayOfMonth" to day.dayOfMonth,
                "scheduleMode" to day.scheduleMode.key,
                "stages" to day.stages.map { st ->
                    mapOf(
                        "id" to st.id,
                        "name" to st.name,
                        "color" to st.color.key,
                    )
                },
                "slots" to day.slots.map { sl ->
                    mapOf(
                        "id" to sl.id,
                        "stageId" to sl.stageId,
                        "stageName" to sl.stageName,
                        "startMin" to sl.startMin,
                        "endMin" to sl.endMin,
                        "name" to sl.name,
                        "sub" to sl.sub,
                        "stageColor" to sl.stageColor.key,
                    )
                },
            )
        },
    )

    private fun eventDocumentMap(
        userId: String,
        event: TimetableEvent,
        includeCreatedAt: Boolean,
    ): MutableMap<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        map.putAll(eventCoreMap(event))
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    private fun prefsDocumentMap(
        userId: String,
        activeEventId: String,
        favIds: List<String>,
        prefs: DystopiaPrefs,
        includeCreatedAt: Boolean,
    ): MutableMap<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId,
            "activeEventId" to activeEventId.take(128),
            "favIds" to favIds,
            "alertsEnabled" to prefs.alertsEnabled,
            "scope" to prefs.scope.key,
            "leadMinutes" to prefs.leadMinutes,
            "useLocalTimezone" to prefs.useLocalTimezone,
            "keepScreenOn" to prefs.keepScreenOn,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    private fun DocumentSnapshot.toTimetableEvent(): TimetableEvent? {
        val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.filterValues { it != null }
            ?: return null
        return parseEventFromMap(id, data)
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseEventFromMap(eventId: String, data: Map<String, Any?>): TimetableEvent? {
        val title = (data["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val subtitle = (data["subtitle"] as? String)?.trim().orEmpty()
        val rulesNote = (data["rulesNote"] as? String)?.trim().orEmpty()
        val theme = EventTheme.fromKey(data["themeKey"] as? String)
        val eventMode = ScheduleMode.fromKey(data["scheduleMode"] as? String)
        val rawDays = data["days"] as? List<*> ?: return null

        val days = rawDays.mapNotNull { dayAny ->
            val dMap = dayAny as? Map<String, Any?> ?: return@mapNotNull null
            val dayId = (dMap["id"] as? String)?.takeIf { it.isNotBlank() } ?: DystopiaSchedule.newId("day")
            val year = (dMap["year"] as? Number)?.toInt() ?: 2026
            val month = ((dMap["month"] as? Number)?.toInt() ?: 12).coerceIn(1, 12)
            val dom = ((dMap["dayOfMonth"] as? Number)?.toInt() ?: 1).coerceIn(1, 31)
            val dayMode = ScheduleMode.fromKey((dMap["scheduleMode"] as? String) ?: eventMode.key)
            val dayTitle = (dMap["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: DystopiaSchedule.formatDateTitle(year, month, dom)
            val shortLabel = (dMap["shortLabel"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: DystopiaSchedule.formatDateShort(year, month, dom)

            val stages = ((dMap["stages"] as? List<*>) ?: emptyList<Any>()).mapNotNull { stAny ->
                val sMap = stAny as? Map<String, Any?> ?: return@mapNotNull null
                val sName = (sMap["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val sId = (sMap["id"] as? String)?.takeIf { it.isNotBlank() } ?: DystopiaSchedule.newId("stg")
                val color = StageColor.fromKey(sMap["color"] as? String)
                EventStage(id = sId, name = sName, color = color)
            }.ifEmpty {
                listOf(EventStage(id = DystopiaSchedule.newId("stg"), name = "Scène principale"))
            }
            val stageMap = stages.associateBy { it.id }

            val slots = ((dMap["slots"] as? List<*>) ?: emptyList<Any>()).mapNotNull { slAny ->
                val slMap = slAny as? Map<String, Any?> ?: return@mapNotNull null
                val slName = (slMap["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val stageId = (slMap["stageId"] as? String)?.takeIf { it in stageMap } ?: stages.first().id
                val stage = stageMap.getValue(stageId)
                val startMin = (slMap["startMin"] as? Number)?.toInt() ?: return@mapNotNull null
                val endMin = (slMap["endMin"] as? Number)?.toInt() ?: (startMin + 45)
                val slId = (slMap["id"] as? String)?.takeIf { it.isNotBlank() }
                    ?: DystopiaSchedule.newSlotId(dayId, stage.id, startMin)
                Slot(
                    id = slId,
                    dayId = dayId,
                    stageId = stage.id,
                    stageName = stage.name,
                    startMin = startMin,
                    endMin = endMin,
                    name = slName,
                    sub = (slMap["sub"] as? String)?.trim().orEmpty(),
                    stageColor = stage.color,
                )
            }.sortedBy { it.startMin }

            EventDay(
                id = dayId,
                title = dayTitle,
                shortLabel = shortLabel,
                year = year,
                month = month,
                dayOfMonth = dom,
                stages = stages,
                slots = slots,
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

    companion object {
        private val SHARE_CODE_REGEX = Regex("^[A-Z0-9]{6,12}$")
    }
}
