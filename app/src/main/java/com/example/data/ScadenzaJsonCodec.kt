package com.example.data

import com.example.domain.DeadlineFilterAndSort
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
    const val APP_ID = "scadenze-di-casa"
    const val FORMAT_VERSION = 1
    private val ISO_DATE_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun suggestedFilename(today: LocalDate): String =
        "$APP_ID-${today.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json"

    fun encode(items: List<Scadenza>): String {
        val vociArray = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("nome", item.nome.trim())
            obj.put("categoria", item.categoria.serializedName)
            obj.put("data", item.data.format(DateTimeFormatter.ISO_LOCAL_DATE))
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
            if (app != APP_ID) return JsonImportParseResult.Invalid

            val versionRaw = root.opt("versione")
            val versionValid = when (versionRaw) {
                is Int -> versionRaw == FORMAT_VERSION
                is Long -> versionRaw == FORMAT_VERSION.toLong()
                is Double -> versionRaw == FORMAT_VERSION.toDouble()
                else -> false
            }
            if (!versionValid) return JsonImportParseResult.Invalid

            val vociArray = root.opt("voci") as? JSONArray ?: return JsonImportParseResult.Invalid
            val parsed = ArrayList<Scadenza>(vociArray.length())

            for (i in 0 until vociArray.length()) {
                val entryObj = vociArray.opt(i) as? JSONObject ?: return JsonImportParseResult.Invalid

                val rawNome = entryObj.opt("nome") as? String ?: return JsonImportParseResult.Invalid
                val cleanNome = rawNome.trim()
                if (cleanNome.isEmpty() || cleanNome.length > DeadlineFilterAndSort.MAX_NAME_LENGTH) {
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

                parsed.add(
                    Scadenza(
                        nome = cleanNome,
                        categoria = category,
                        data = date,
                    ),
                )
            }

            JsonImportParseResult.Success(parsed)
        } catch (_: Exception) {
            JsonImportParseResult.Invalid
        }
    }
}
