package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.JsonImportParseResult
import com.example.data.ScadenzaJsonCodec
import com.example.data.ScadenzaRepository
import com.example.domain.Ricorrenza
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScadenzaJsonCodecRobolectricTest {

    @Test
    fun `app name and status strings match italian specification`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Scadenziario", context.getString(R.string.app_name))
        assertEquals("Scaduta ieri", context.getString(R.string.status_expired_yesterday))
        assertEquals("Scaduta da 2 giorni", context.getString(R.string.status_expired_days_ago, 2))
        assertEquals("Scade oggi", context.getString(R.string.status_due_today))
        assertEquals("Scade domani", context.getString(R.string.status_due_tomorrow))
        assertEquals("Tra 30 giorni", context.getString(R.string.status_due_in_days, 30))
        assertEquals("Eliminare «Passaporto di Marco»?", context.getString(R.string.delete_confirm_title, "Passaporto di Marco"))
    }

    @Test
    fun `encode and parse v2 roundtrip preserves notes recurrence and reminders`() {
        val original = listOf(
            Scadenza(
                id = 1L,
                nome = "Passaporto",
                categoria = ScadenzaCategory.DOCUMENTI,
                data = LocalDate.of(2027, 5, 14),
                note = "Portare due foto\ntessera",
                ricorrenza = Ricorrenza.ANNUALE,
                promemoria = setOf(30, 7, 0),
            ),
            Scadenza(
                id = 2L,
                nome = "Revisione Panda",
                categoria = ScadenzaCategory.AUTO,
                data = LocalDate.of(2024, 2, 29),
                note = "",
                ricorrenza = Ricorrenza.BIENNALE,
                promemoria = emptySet(),
            ),
        )
        val json = ScadenzaJsonCodec.encode(original)
        val parsed = ScadenzaJsonCodec.parseAndValidate(json)
        assertTrue(parsed is JsonImportParseResult.Success)
        val items = (parsed as JsonImportParseResult.Success).items
        assertEquals(2, items.size)
        assertEquals("Passaporto", items[0].nome)
        assertEquals("Portare due foto\ntessera", items[0].note)
        assertEquals(Ricorrenza.ANNUALE, items[0].ricorrenza)
        assertEquals(setOf(30, 7, 0), items[0].promemoria)
        assertEquals(LocalDate.of(2024, 2, 29), items[1].data)
        assertEquals(Ricorrenza.BIENNALE, items[1].ricorrenza)
        assertEquals(emptySet<Int>(), items[1].promemoria)
    }

    @Test
    fun `parse accepts version 1 with defaults and rejects version 3`() {
        val v1Json = """
            {
              "app": "scadenze-di-casa",
              "versione": 1,
              "voci": [
                {"nome": "Bolletta gas", "categoria": "Casa", "data": "2027-01-10"}
              ]
            }
        """.trimIndent()
        val parsedV1 = ScadenzaJsonCodec.parseAndValidate(v1Json)
        assertTrue(parsedV1 is JsonImportParseResult.Success)
        val v1Item = (parsedV1 as JsonImportParseResult.Success).items.single()
        assertEquals("Bolletta gas", v1Item.nome)
        assertEquals("", v1Item.note)
        assertEquals(Ricorrenza.MAI, v1Item.ricorrenza)
        assertEquals(setOf(7), v1Item.promemoria)

        val v3Json = """
            {
              "app": "scadenze-di-casa",
              "versione": 3,
              "voci": [
                {"nome": "Bolletta gas", "categoria": "Casa", "data": "2027-01-10"}
              ]
            }
        """.trimIndent()
        assertEquals(JsonImportParseResult.Invalid, ScadenzaJsonCodec.parseAndValidate(v3Json))
    }

    @Test
    fun `parse rejects broken json wrong app unknown category and invalid dates`() {
        assertEquals(JsonImportParseResult.Invalid, ScadenzaJsonCodec.parseAndValidate("{broken"))

        val wrongApp = """{"app":"altra-app","versione":1,"voci":[]}"""
        assertEquals(JsonImportParseResult.Invalid, ScadenzaJsonCodec.parseAndValidate(wrongApp))

        val unknownCategory = """
            {"app":"scadenze-di-casa","versione":1,"voci":[{"nome":"Test","categoria":"Sconosciuta","data":"2026-12-20"}]}
        """.trimIndent()
        assertEquals(JsonImportParseResult.Invalid, ScadenzaJsonCodec.parseAndValidate(unknownCategory))

        val invalidLeapDate = """
            {"app":"scadenze-di-casa","versione":1,"voci":[{"nome":"Test","categoria":"Altro","data":"2026-02-29"}]}
        """.trimIndent()
        assertEquals(JsonImportParseResult.Invalid, ScadenzaJsonCodec.parseAndValidate(invalidLeapDate))

        val blankName = """
            {"app":"scadenze-di-casa","versione":1,"voci":[{"nome":"   ","categoria":"Altro","data":"2026-12-20"}]}
        """.trimIndent()
        assertEquals(JsonImportParseResult.Invalid, ScadenzaJsonCodec.parseAndValidate(blankName))
    }

    @Test
    fun `import with newline and extra spaces in name saves sanitized name into database`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ScadenzaRepository(db.scadenzaDao())
            val json = """
                {
                  "app": "scadenze-di-casa",
                  "versione": 1,
                  "voci": [
                    {
                      "nome": "  Assicurazione\nAuto\t  Famiglia  ",
                      "categoria": "Auto",
                      "data": "2027-03-15"
                    }
                  ]
                }
            """.trimIndent()

            val parsed = ScadenzaJsonCodec.parseAndValidate(json)
            assertTrue(parsed is JsonImportParseResult.Success)
            val result = repository.importMissing((parsed as JsonImportParseResult.Success).items)
            assertEquals(1, result.importedCount)
            assertEquals(0, result.alreadyPresentCount)

            val saved = repository.getAllSnapshot()
            assertEquals(1, saved.size)
            assertEquals("Assicurazione Auto Famiglia", saved[0].nome)
        } finally {
            db.close()
        }
    }

    @Test
    fun `export uses scadenziario name and import accepts both scadenze-di-casa and scadenziario`() {
        assertEquals("scadenziario-2026-12-18.json", ScadenzaJsonCodec.suggestedFilename(LocalDate.of(2026, 12, 18)))

        val exportedJson = ScadenzaJsonCodec.encode(
            listOf(
                Scadenza(
                    id = 5L,
                    nome = "Passaporto",
                    categoria = ScadenzaCategory.DOCUMENTI,
                    data = LocalDate.of(2027, 5, 14),
                    calendarEventId = 777L,
                    calendarId = 3L,
                ),
            ),
        )
        assertTrue(exportedJson.contains("\"app\": \"scadenziario\""))
        assertTrue(!exportedJson.contains("calendar_event_id"))
        assertTrue(!exportedJson.contains("calendar_id"))

        val legacyJson = """
            {
              "app": "scadenze-di-casa",
              "versione": 2,
              "voci": [
                {
                  "nome": "Revisione Auto",
                  "categoria": "Auto",
                  "data": "2027-06-01",
                  "note": "",
                  "ricorrenza": "BIENNALE",
                  "promemoria": [7]
                }
              ]
            }
        """.trimIndent()

        val currentJson = """
            {
              "app": "scadenziario",
              "versione": 2,
              "voci": [
                {
                  "nome": "Bolletta Luce",
                  "categoria": "Casa",
                  "data": "2027-02-15",
                  "note": "Addebito diretto",
                  "ricorrenza": "MENSILE",
                  "promemoria": [7, 1]
                }
              ]
            }
        """.trimIndent()

        val parsedLegacy = ScadenzaJsonCodec.parseAndValidate(legacyJson)
        val parsedCurrent = ScadenzaJsonCodec.parseAndValidate(currentJson)
        assertTrue(parsedLegacy is JsonImportParseResult.Success)
        assertTrue(parsedCurrent is JsonImportParseResult.Success)

        val legacyItem = (parsedLegacy as JsonImportParseResult.Success).items.single()
        val currentItem = (parsedCurrent as JsonImportParseResult.Success).items.single()
        assertEquals("Revisione Auto", legacyItem.nome)
        assertEquals(null, legacyItem.calendarEventId)
        assertEquals(null, legacyItem.calendarId)
        assertEquals("Bolletta Luce", currentItem.nome)
        assertEquals(null, currentItem.calendarEventId)
        assertEquals(null, currentItem.calendarId)
    }
}
