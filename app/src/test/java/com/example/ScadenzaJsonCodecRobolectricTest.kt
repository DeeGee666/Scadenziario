package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.JsonImportParseResult
import com.example.data.ScadenzaJsonCodec
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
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
        assertEquals("Scadenze di casa", context.getString(R.string.app_name))
        assertEquals("Scaduta ieri", context.getString(R.string.status_expired_yesterday))
        assertEquals("Scaduta da 2 giorni", context.getString(R.string.status_expired_days_ago, 2))
        assertEquals("Scade oggi", context.getString(R.string.status_due_today))
        assertEquals("Scade domani", context.getString(R.string.status_due_tomorrow))
        assertEquals("Tra 30 giorni", context.getString(R.string.status_due_in_days, 30))
        assertEquals("Eliminare «Passaporto di Marco»?", context.getString(R.string.delete_confirm_title, "Passaporto di Marco"))
    }

    @Test
    fun `encode and parse roundtrip preserves items`() {
        val original = listOf(
            Scadenza(1L, "Passaporto", ScadenzaCategory.DOCUMENTI, LocalDate.of(2027, 5, 14)),
            Scadenza(2L, "Revisione Panda", ScadenzaCategory.AUTO, LocalDate.of(2024, 2, 29)),
        )
        val json = ScadenzaJsonCodec.encode(original)
        val parsed = ScadenzaJsonCodec.parseAndValidate(json)
        assertTrue(parsed is JsonImportParseResult.Success)
        val items = (parsed as JsonImportParseResult.Success).items
        assertEquals(2, items.size)
        assertEquals("Passaporto", items[0].nome)
        assertEquals(ScadenzaCategory.DOCUMENTI, items[0].categoria)
        assertEquals(LocalDate.of(2027, 5, 14), items[0].data)
        assertEquals(LocalDate.of(2024, 2, 29), items[1].data)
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
}
