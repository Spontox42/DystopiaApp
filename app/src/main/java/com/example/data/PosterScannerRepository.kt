package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.model.DystopiaSchedule
import com.example.model.EventDay
import com.example.model.EventStage
import com.example.model.EventTheme
import com.example.model.ScheduleMode
import com.example.model.StageColor
import com.example.model.TimetableEvent
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

class PosterScannerRepository(private val context: Context) {

    private val posterSchema = Schema.obj(
        mapOf(
            "title" to Schema.string("Nom de l'événement ou du festival"),
            "subtitle" to Schema.string("Lieu, ville ou sous-titre (chaîne vide si absent)"),
            "scheduleMode" to Schema.enumeration(
                values = listOf("overnight", "daytime"),
                description = "overnight si l'événement se déroule l'après-midi/soir/nuit (ex: 18h-04h), daytime si en journée (ex: 08h-20h)",
            ),
            "days" to Schema.array(
                items = Schema.obj(
                    mapOf(
                        "dateIso" to Schema.string("Date YYYY-MM-DD si visible sur l'affiche, sinon chaîne vide"),
                        "dayLabel" to Schema.string("Libellé du jour tel qu'affiché (ex: Samedi 5 décembre)"),
                        "scheduleMode" to Schema.enumeration(
                            values = listOf("overnight", "daytime"),
                            description = "Mode horaire du jour: overnight ou daytime",
                        ),
                        "stages" to Schema.array(
                            items = Schema.obj(
                                mapOf(
                                    "name" to Schema.string("Nom de la scène ou salle"),
                                    "slots" to Schema.array(
                                        items = Schema.obj(
                                            mapOf(
                                                "artist" to Schema.string("Nom de l'artiste, conférencier ou activité"),
                                                "startTime" to Schema.string("Heure de début au format strict HH:mm (24h)"),
                                                "endTime" to Schema.string("Heure de fin au format strict HH:mm (24h)"),
                                                "subtitle" to Schema.string("Précision éventuelle (Live, B2B, Talk), sinon vide"),
                                            ),
                                            optionalProperties = listOf("subtitle"),
                                        ),
                                        description = "Liste chronologique des passages sur cette scène",
                                    ),
                                ),
                            ),
                            description = "Scènes ou salles du jour",
                        ),
                    ),
                    optionalProperties = listOf("dateIso"),
                ),
                description = "Jours ou soirées extraits du programme",
            ),
        ),
        optionalProperties = listOf("subtitle"),
    )

    suspend fun scanPoster(imageUri: Uri): Result<TimetableEvent> = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeScaledBitmap(imageUri)
                ?: return@withContext Result.failure(IllegalArgumentException("Impossible de lire l'image sélectionnée."))

            val prompt = """
                Analyse cette affiche, capture ou photo de programme (timetable / running order / conférence).
                Extrais avec précision toutes les scènes/salles, journées et créneaux horaires.
                Convertis toutes les heures en format 24h strict HH:mm (par exemple "18h15" -> "18:15", "0h30" -> "00:30", "4H" -> "04:00").
                Si l'heure de fin d'un passage n'est pas écrite, déduis-la depuis le début du passage suivant sur la même scène (ou +45 min pour le dernier).
                Détermine scheduleMode="daytime" pour un événement diurne (début avant 12h sans passage entre 01h et 05h), sinon "overnight".
            """.trimIndent()

            val input = content {
                image(bitmap)
                text(prompt)
            }

            val rawJson = try {
                generateJsonWithModel(
                    modelName = "gemini-4-hydrogen",
                    thinkingLevel = ThinkingLevel.LOW,
                    timeoutMs = 25_000L,
                    input = input,
                )
            } catch (primaryErr: Exception) {
                if (primaryErr is CancellationException && primaryErr !is TimeoutCancellationException) {
                    throw primaryErr
                }
                if (!isTransientAiError(primaryErr)) {
                    throw primaryErr
                }
                generateJsonWithModel(
                    modelName = "gemini-3.5-flash-lite",
                    thinkingLevel = ThinkingLevel.MINIMAL,
                    timeoutMs = 35_000L,
                    input = input,
                )
            } finally {
                bitmap.recycle()
            }

            val parsed = parseScannedEvent(rawJson)
                ?: return@withContext Result.failure(
                    IllegalStateException("Aucun créneau horaire exploitable n'a été détecté sur cette image."),
                )
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(friendlyAiError(e), e))
        }
    }

    private suspend fun generateJsonWithModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        timeoutMs: Long,
        input: com.google.firebase.ai.type.Content,
    ): String = withTimeout(timeoutMs) {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = posterSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
        )
        val sb = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        sb.toString().trim()
    }

    private fun isTransientAiError(e: Exception): Boolean {
        if (e is TimeoutCancellationException ||
            e is RequestTimeoutException ||
            e is QuotaExceededException
        ) {
            return true
        }
        val msg = e.message?.lowercase().orEmpty()
        if (e is ServerException) {
            return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
                msg.contains("overloaded") || msg.contains("quota") || msg.contains("timeout")
        }
        return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
            msg.contains("timeout") || msg.contains("overloaded") || msg.contains("quota")
    }

    private fun friendlyAiError(e: Exception): String {
        val msg = e.message?.lowercase().orEmpty()
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException || msg.contains("timeout") ->
                "Le scan a pris trop de temps. Réessayez avec une photo plus nette ou recadrée."
            e is QuotaExceededException || msg.contains("429") || msg.contains("quota") ->
                "Service IA temporairement saturé. Réessayez dans quelques instants."
            msg.contains("appcheck") || msg.contains("403") ->
                "Vérification de sécurité App Check refusée. Vérifiez la connexion ou les identifiants Firebase."
            else -> e.message?.takeIf { it.isNotBlank() } ?: "Erreur lors de l'analyse de l'image."
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sample = 1
        while (maxDim / sample > 1600) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val largest = max(raw.width, raw.height)
        if (largest <= 1600) return raw
        val scale = 1600f / largest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            raw,
            (raw.width * scale).roundToInt().coerceAtLeast(1),
            (raw.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== raw) raw.recycle()
        return scaled
    }

    private fun parseScannedEvent(rawJson: String): TimetableEvent? {
        if (rawJson.isBlank()) return null
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val title = root.optString("title", "").trim().ifBlank { "Programme scanné" }
        val subtitle = root.optString("subtitle", "").trim()
        val rootMode = ScheduleMode.fromKey(root.optString("scheduleMode", "overnight"))
        val daysArr = root.optJSONArray("days") ?: return null
        val nowCal = Calendar.getInstance()
        val stageColors = StageColor.entries
        val parsedDays = mutableListOf<EventDay>()

        for (i in 0 until daysArr.length()) {
            val dayObj = daysArr.optJSONObject(i) ?: continue
            val dayMode = ScheduleMode.fromKey(dayObj.optString("scheduleMode", rootMode.key))
            val dateIso = dayObj.optString("dateIso", "").trim()
            val (year, month, dom) = parseIsoDate(dateIso) ?: run {
                val c = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                Triple(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            }
            val customLabel = dayObj.optString("dayLabel", "").trim()
            val dayTitle = customLabel.ifBlank { DystopiaSchedule.formatDateTitle(year, month, dom) }
            val shortLabel = if (customLabel.isNotBlank()) {
                customLabel.take(14)
            } else {
                DystopiaSchedule.formatDateShort(year, month, dom)
            }

            val dayId = DystopiaSchedule.newId("day")
            val stagesArr = dayObj.optJSONArray("stages")
            val stages = mutableListOf<EventStage>()
            val slots = mutableListOf<com.example.model.Slot>()

            if (stagesArr != null) {
                for (j in 0 until stagesArr.length()) {
                    val stObj = stagesArr.optJSONObject(j) ?: continue
                    val stName = stObj.optString("name", "").trim().ifBlank { "Scène ${j + 1}" }
                    val stage = EventStage(
                        id = DystopiaSchedule.newId("stg"),
                        name = stName,
                        color = stageColors[j % stageColors.size],
                    )
                    stages += stage

                    val slotsArr = stObj.optJSONArray("slots") ?: continue
                    for (k in 0 until slotsArr.length()) {
                        val slObj = slotsArr.optJSONObject(k) ?: continue
                        val artist = slObj.optString("artist", "").trim().ifBlank { continue }
                        val startStr = normalizeHhmm(slObj.optString("startTime", "")) ?: continue
                        val endStr = normalizeHhmm(slObj.optString("endTime", "")) ?: run {
                            val sMin = DystopiaSchedule.toEventMinutes(startStr, dayMode)
                            DystopiaSchedule.formatTime(sMin + 45)
                        }
                        val sub = slObj.optString("subtitle", "").trim()
                        slots += DystopiaSchedule.createSlot(
                            dayId = dayId,
                            stage = stage,
                            startTime = startStr,
                            endTime = endStr,
                            name = artist,
                            sub = sub,
                            mode = dayMode,
                        )
                    }
                }
            }

            if (stages.isNotEmpty() && slots.isNotEmpty()) {
                parsedDays += EventDay(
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
        }

        if (parsedDays.isEmpty()) return null
        val theme = if (rootMode == ScheduleMode.DAYTIME) EventTheme.NAVY_BLUE else EventTheme.FOREST_LIME
        return TimetableEvent(
            id = DystopiaSchedule.newId("evt"),
            title = title,
            subtitle = subtitle,
            rulesNote = "",
            days = parsedDays,
            theme = theme,
            scheduleMode = rootMode,
        )
    }

    private fun parseIsoDate(iso: String): Triple<Int, Int, Int>? {
        val m = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""").find(iso) ?: return null
        val y = m.groupValues[1].toIntOrNull()?.coerceIn(2020, 2100) ?: return null
        val mo = m.groupValues[2].toIntOrNull()?.coerceIn(1, 12) ?: return null
        val d = m.groupValues[3].toIntOrNull()?.coerceIn(1, 31) ?: return null
        return Triple(y, mo, d)
    }

    private fun normalizeHhmm(raw: String): String? {
        val m = Regex("""(\d{1,2})\s*[:hH]\s*(\d{2})""").find(raw.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return null
        val min = m.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return null
        return "${DystopiaSchedule.pad2(h)}:${DystopiaSchedule.pad2(min)}"
    }
}
