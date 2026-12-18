package com.example

import com.example.domain.PromemoriaConfig
import com.example.domain.ReminderEvaluator
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import com.example.notifications.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderEvaluatorTest {

    private val today = LocalDate.of(2026, 12, 18)

    @Test
    fun `evaluate selects only items whose remaining days match configured reminders`() {
        val items = listOf(
            Scadenza(
                id = 1L,
                nome = "Passaporto",
                categoria = ScadenzaCategory.DOCUMENTI,
                data = today.plusDays(7),
                promemoria = setOf(30, 7, 1),
            ),
            Scadenza(
                id = 2L,
                nome = "Bolletta",
                categoria = ScadenzaCategory.CASA,
                data = today,
                promemoria = setOf(0),
            ),
            Scadenza(
                id = 3L,
                nome = "Palestra",
                categoria = ScadenzaCategory.SALUTE,
                data = today.plusDays(5),
                promemoria = setOf(7, 1),
            ),
            Scadenza(
                id = 4L,
                nome = "Senza avvisi",
                categoria = ScadenzaCategory.ALTRO,
                data = today.plusDays(7),
                promemoria = emptySet(),
            ),
            Scadenza(
                id = 5L,
                nome = "Gia scaduta",
                categoria = ScadenzaCategory.AUTO,
                data = today.minusDays(1),
                promemoria = setOf(7, 1, 0),
            ),
        )

        val result = ReminderEvaluator.evaluate(
            items = items,
            today = today,
            storedSentRecords = emptySet(),
        )

        assertEquals(2, result.toSend.size)
        assertEquals("Bolletta", result.toSend[0].scadenza.nome)
        assertEquals(0, result.toSend[0].anticipo)
        assertEquals("Passaporto", result.toSend[1].scadenza.nome)
        assertEquals(7, result.toSend[1].anticipo)
    }

    @Test
    fun `evaluate prevents duplicate notifications on repeated runs the same day`() {
        val items = listOf(
            Scadenza(
                id = 10L,
                nome = "Assicurazione",
                categoria = ScadenzaCategory.AUTO,
                data = today.plusDays(1),
                promemoria = setOf(7, 1),
            ),
        )

        val firstRun = ReminderEvaluator.evaluate(
            items = items,
            today = today,
            storedSentRecords = emptySet(),
        )
        assertEquals(1, firstRun.toSend.size)

        val secondRunSameDay = ReminderEvaluator.evaluate(
            items = items,
            today = today,
            storedSentRecords = firstRun.updatedSentRecords,
        )
        assertTrue(secondRunSameDay.toSend.isEmpty())
    }

    @Test
    fun `evaluate prunes old sent keys while keeping active or same-day keys`() {
        val oldExpiredRecord = "99|2026-12-10|7|2026-12-03"
        val activeTodayRecord = "10|2026-12-18|0|2026-12-18"
        val pruned = ReminderEvaluator.pruneOldRecords(
            records = setOf(oldExpiredRecord, activeTodayRecord),
            today = today,
        )

        assertEquals(setOf(activeTodayRecord), pruned)
    }

    @Test
    fun `promemoria column encoding and decoding handles empty and multiple days`() {
        assertEquals("", PromemoriaConfig.encodeToColumn(emptySet()))
        assertEquals(emptySet<Int>(), PromemoriaConfig.decodeFromColumn(""))
        assertEquals("30,7,0", PromemoriaConfig.encodeToColumn(setOf(0, 30, 7)))
        assertEquals(setOf(30, 7, 0), PromemoriaConfig.decodeFromColumn("30,7,0"))
    }

    @Test
    fun `initial delay targets next 9 AM local time`() {
        val zone = ZoneId.of("Europe/Rome")
        val beforeNine = ZonedDateTime.of(2026, 12, 18, 7, 30, 0, 0, zone)
        assertEquals(90L, ReminderScheduler.calculateInitialDelayToNineAm(beforeNine).toMinutes())

        val afterNine = ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, zone)
        assertEquals(23L * 60L, ReminderScheduler.calculateInitialDelayToNineAm(afterNine).toMinutes())
    }
}
