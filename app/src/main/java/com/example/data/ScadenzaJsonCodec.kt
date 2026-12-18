package com.example.data

import com.example.domain.DeadlineFilterAndSort
import com.example.domain.PromemoriaConfig
import com.example.domain.Ricorrenza
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

sealed interface JsonImportParseResult {
    data class Success(val items: List<Scadenza>) : JsonImportParseResult
    data object Invalid : JsonImportParseResult
}

object ScadenzaJsonCodec {
    const val APP_ID = "scadenziario"
    const val LEGACY_APP_ID = "scadenze-di-casa"
    const val FORMAT_VERSION_1 = 1
    const val FORMAT_VERSION = 2
    private val ISO_DATE_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun suggestedFilename(today: LocalDate): String =
        "$APP_ID-${today.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json"

    fun encode(items: List<Scadenza>): String {
        val vociArray = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("nome", DeadlineFilterAndSort.sanitizeName(item.nome))
            obj.put("categoria", item.categoria.serializedName)
            obj.put("data", item.data.format(DateTimeFormatter.ISO_LOCAL_DATE))
            obj.put("note", DeadlineFilterAndSort.sanitizeNote(item.note))
            obj.put("ricorrenza", item.ricorrenza.serializedName)
            val remindersArray = JSONArray()
            PromemoriaConfig.ALLOWED_DAYS
                .filter { item.promemoria.contains(it) }
                .forEach { remindersArray.put(it) }
            obj.put("promemoria", remindersArray)
            vociArray.put(obj)
        }
        val root = JSONObject()
        root.put("app", APP_ID)
        root.put("versione", FORMAT_VERSION)
        root.put("voci", vociArray)
        return root.toString(2)
    }

    fun parseAndValidate(rawJson: String): JsonImportParseResult {
        return try {
            val trimmedJson = rawJson.trim()
            if (!trimmedJson.startsWith("{")) return JsonImportParseResult.Invalid

            val root = JSONObject(trimmedJson)
            val app = root.opt("app") as? String ?: return JsonImportParseResult.Invalid
            if (app != APP_ID && app != LEGACY_APP_ID) return JsonImportParseResult.Invalid

            val versionRaw = root.opt("versione")
            val version = when (versionRaw) {
                is Int -> versionRaw
                is Long -> versionRaw.toInt()
                is Double -> if (versionRaw % 1.0 == 0.0) versionRaw.toInt() else return JsonImportParseResult.Invalid
                else -> return JsonImportParseResult.Invalid
            }
            if (version != FORMAT_VERSION_1 && version != FORMAT_VERSION) {
                return JsonImportParseResult.Invalid
            }

            val vociArray = root.opt("voci") as? JSONArray ?: return JsonImportParseResult.Invalid
            val parsed = ArrayList<Scadenza>(vociArray.length())

            for (i in 0 until vociArray.length()) {
                val entryObj = vociArray.opt(i) as? JSONObject ?: return JsonImportParseResult.Invalid

                val rawNome = entryObj.opt("nome") as? String ?: return JsonImportParseResult.Invalid
                val cleanNome = DeadlineFilterAndSort.sanitizeName(rawNome)
                if (
                    cleanNome.isEmpty() ||
                    DeadlineFilterAndSort.codePointLength(cleanNome) > DeadlineFilterAndSort.MAX_NAME_LENGTH
                ) {
                    return JsonImportParseResult.Invalid
                }

                val rawCategoria = entryObj.opt("categoria") as? String ?: return JsonImportParseResult.Invalid
                val category = ScadenzaCategory.fromSerializedName(rawCategoria)
                    ?: return JsonImportParseResult.Invalid

                val rawData = entryObj.opt("data") as? String ?: return JsonImportParseResult.Invalid
                if (!ISO_DATE_PATTERN.matches(rawData.trim())) {
                    return JsonImportParseResult.Invalid
                }
                val date = try {
                    LocalDate.parse(rawData.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
                } catch (_: DateTimeParseException) {
                    return JsonImportParseResult.Invalid
                }

                val note = if (version == FORMAT_VERSION_1 || !entryObj.has("note") || entryObj.isNull("note")) {
                    ""
                } else {
                    val rawNote = entryObj.opt("note") as? String ?: return JsonImportParseResult.Invalid
                    val cleanNote = DeadlineFilterAndSort.sanitizeNote(rawNote)
                    if (DeadlineFilterAndSort.codePointLength(cleanNote) > DeadlineFilterAndSort.MAX_NOTE_LENGTH) {
                        return JsonImportParseResult.Invalid
                    }
                    cleanNote
                }

                val ricorrenza = if (version == FORMAT_VERSION_1 || !entryObj.has("ricorrenza") || entryObj.isNull("ricorrenza")) {
                    Ricorrenza.DEFAULT
                } else {
                    val rawRic = entryObj.opt("ricorrenza") as? String ?: return JsonImportParseResult.Invalid
                    Ricorrenza.fromSerializedName(rawRic) ?: return JsonImportParseResult.Invalid
                }

                val promemoria = if (version == FORMAT_VERSION_1 || !entryObj.has("promemoria") || entryObj.isNull("promemoria")) {
                    PromemoriaConfig.DEFAULT_DAYS
                } else {
                    val arr = entryObj.opt("promemoria") as? JSONArray ?: return JsonImportParseResult.Invalid
                    val set = mutableSetOf<Int>()
                    for (j in 0 until arr.length()) {
                        val elem = arr.opt(j)
                        val daysInt = when (elem) {
                            is Int -> elem
                            is Long -> elem.toInt()
                            else -> return JsonImportParseResult.Invalid
                        }
                        if (daysInt !in PromemoriaConfig.ALLOWED_DAYS) {
                            return JsonImportParseResult.Invalid
                        }
                        set.add(daysInt)
                    }
                    set
                }

                parsed.add(
                    Scadenza(
                        nome = cleanNome,
                        categoria = category,
                        data = date,
                        note = note,
                        ricorrenza = ricorrenza,
                        promemoria = promemoria,
                    ),
                )
            }

            JsonImportParseResult.Success(parsed)
        } catch (_: Exception) {
            JsonImportParseResult.Invalid
        }
    }
}
