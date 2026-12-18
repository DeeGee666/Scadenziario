package com.example

import com.example.domain.DeadlineCalculator
import com.example.domain.DeadlineFilterAndSort
import com.example.domain.ItalianDateFormatting
import com.example.domain.Ricorrenza
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import com.example.domain.ScadenzaGroup
import com.example.domain.StatusLabelKind
import com.example.domain.StatusSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DeadlineCalculatorTest {

    private val baseToday = LocalDate.of(2026, 12, 18)

    @Test
    fun `evaluate minus 2 days returns Scadute Red and Scaduta da 2 giorni`() {
        val status = DeadlineCalculator.evaluate(dueDate = baseToday.minusDays(2), today = baseToday)
        assertEquals(-2L, status.daysRemaining)
        assertEquals(ScadenzaGroup.SCADUTE, status.group)
        assertEquals(StatusSeverity.RED, status.severity)
        assertEquals(StatusLabelKind.ExpiredDaysAgo(2L), status.labelKind)
        assertEquals("Scaduta da 2 giorni", DeadlineCalculator.formatLabelText(status))
    }

    @Test
    fun `evaluate minus 1 day returns Scadute Red and Scaduta ieri`() {
        val status = DeadlineCalculator.evaluate(dueDate = baseToday.minusDays(1), today = baseToday)
        assertEquals(-1L, status.daysRemaining)
        assertEquals(ScadenzaGroup.SCADUTE, status.group)
        assertEquals(StatusSeverity.RED, status.severity)
        assertEquals(StatusLabelKind.ExpiredYesterday, status.labelKind)
        assertEquals("Scaduta ieri", DeadlineCalculator.formatLabelText(status))
    }

    @Test
    fun `evaluate 0 days returns Entro 30 giorni Amber and Scade oggi`() {
        val status = DeadlineCalculator.evaluate(dueDate = baseToday, today = baseToday)
        assertEquals(0L, status.daysRemaining)
        assertEquals(ScadenzaGroup.ENTRO_30_GIORNI, status.group)
        assertEquals(StatusSeverity.AMBER, status.severity)
        assertEquals(StatusLabelKind.DueToday, status.labelKind)
        assertEquals("Scade oggi", DeadlineCalculator.formatLabelText(status))
    }

    @Test
    fun `evaluate 1 day returns Entro 30 giorni Amber and Scade domani`() {
        val status = DeadlineCalculator.evaluate(dueDate = baseToday.plusDays(1), today = baseToday)
        assertEquals(1L, status.daysRemaining)
        assertEquals(ScadenzaGroup.ENTRO_30_GIORNI, status.group)
        assertEquals(StatusSeverity.AMBER, status.severity)
        assertEquals(StatusLabelKind.DueTomorrow, status.labelKind)
        assertEquals("Scade domani", DeadlineCalculator.formatLabelText(status))
    }

    @Test
    fun `evaluate 2 days returns Entro 30 giorni Amber and Tra 2 giorni`() {
        val status = DeadlineCalculator.evaluate(dueDate = baseToday.plusDays(2), today = baseToday)
        assertEquals(2L, status.daysRemaining)
        assertEquals(ScadenzaGroup.ENTRO_30_GIORNI, status.group)
        assertEquals(StatusSeverity.AMBER, status.severity)
        assertEquals(StatusLabelKind.DueInDays(2L), status.labelKind)
        assertEquals("Tra 2 giorni", DeadlineCalculator.formatLabelText(status))
    }

    @Test
    fun `evaluate 30 days returns Entro 30 giorni Amber and Tra 30 giorni`() {
        val status = DeadlineCalculator.evaluate(dueDate = baseToday.plusDays(30), today = baseToday)
        assertEquals(30L, status.daysRemaining)
        assertEquals(ScadenzaGroup.ENTRO_30_GIORNI, status.group)
        assertEquals(StatusSeverity.AMBER, status.severity)
        assertEquals(StatusLabelKind.DueInDays(30L), status.labelKind)
        assertEquals("Tra 30 giorni", DeadlineCalculator.formatLabelText(status))
    }

    @Test
    fun `evaluate 31 days returns Piu avanti Green and Tra 31 giorni`() {
        val status = DeadlineCalculator.evaluate(dueDate = baseToday.plusDays(31), today = baseToday)
        assertEquals(31L, status.daysRemaining)
        assertEquals(ScadenzaGroup.PIU_AVANTI, status.group)
        assertEquals(StatusSeverity.GREEN, status.severity)
        assertEquals(StatusLabelKind.DueInDays(31L), status.labelKind)
        assertEquals("Tra 31 giorni", DeadlineCalculator.formatLabelText(status))
    }

    @Test
    fun `evaluate across year boundary handles Dec 31 to Jan 1 and Jan 5`() {
        val dec31 = LocalDate.of(2026, 12, 31)
        val jan1 = LocalDate.of(2027, 1, 1)
        val dec28 = LocalDate.of(2026, 12, 28)
        val jan5 = LocalDate.of(2027, 1, 5)

        val tomorrowAcrossYear = DeadlineCalculator.evaluate(dueDate = jan1, today = dec31)
        assertEquals(1L, tomorrowAcrossYear.daysRemaining)
        assertEquals("Scade domani", DeadlineCalculator.formatLabelText(tomorrowAcrossYear))

        val yesterdayAcrossYear = DeadlineCalculator.evaluate(dueDate = dec31, today = jan1)
        assertEquals(-1L, yesterdayAcrossYear.daysRemaining)
        assertEquals("Scaduta ieri", DeadlineCalculator.formatLabelText(yesterdayAcrossYear))

        val eightDaysAcrossYear = DeadlineCalculator.evaluate(dueDate = jan5, today = dec28)
        assertEquals(8L, eightDaysAcrossYear.daysRemaining)
        assertEquals(ScadenzaGroup.ENTRO_30_GIORNI, eightDaysAcrossYear.group)
        assertEquals("Tra 8 giorni", DeadlineCalculator.formatLabelText(eightDaysAcrossYear))
    }

    @Test
    fun `evaluate leap day February 29 works accurately`() {
        val feb28 = LocalDate.of(2024, 2, 28)
        val feb29 = LocalDate.of(2024, 2, 29)
        val mar1 = LocalDate.of(2024, 3, 1)
        val nextYearFeb28 = LocalDate.of(2025, 2, 28)

        val toLeapDay = DeadlineCalculator.evaluate(dueDate = feb29, today = feb28)
        assertEquals(1L, toLeapDay.daysRemaining)
        assertEquals("Scade domani", DeadlineCalculator.formatLabelText(toLeapDay))

        val onLeapDay = DeadlineCalculator.evaluate(dueDate = feb29, today = feb29)
        assertEquals(0L, onLeapDay.daysRemaining)
        assertEquals("Scade oggi", DeadlineCalculator.formatLabelText(onLeapDay))

        val fromLeapDayToMarch1 = DeadlineCalculator.evaluate(dueDate = mar1, today = feb29)
        assertEquals(1L, fromLeapDayToMarch1.daysRemaining)
        assertEquals("Scade domani", DeadlineCalculator.formatLabelText(fromLeapDayToMarch1))

        val fromLeapDayToNextFeb28 = DeadlineCalculator.evaluate(dueDate = nextYearFeb28, today = feb29)
        assertEquals(365L, fromLeapDayToNextFeb28.daysRemaining)
        assertEquals(ScadenzaGroup.PIU_AVANTI, fromLeapDayToNextFeb28.group)
        assertEquals("Tra 365 giorni", DeadlineCalculator.formatLabelText(fromLeapDayToNextFeb28))
    }

    @Test
    fun `filtering ignores case and accents while summary counts stay unfiltered`() {
        val items = listOf(
            Scadenza(1, "Abbonamento Caffè", ScadenzaCategory.ABBONAMENTI, baseToday.minusDays(1)),
            Scadenza(2, "Assicurazione Auto", ScadenzaCategory.AUTO, baseToday.plusDays(5)),
            Scadenza(3, "Passaporto", ScadenzaCategory.DOCUMENTI, baseToday.plusDays(45)),
        )

        val breakdown = DeadlineFilterAndSort.buildBreakdown(
            allItems = items,
            today = baseToday,
            searchQuery = "CAFFE",
            categoryFilter = ScadenzaCategory.ABBONAMENTI,
        )

        // Summary counts always reflect all 3 items
        assertEquals(1, breakdown.summaryCounts.expired)
        assertEquals(1, breakdown.summaryCounts.within30Days)
        assertEquals(1, breakdown.summaryCounts.later)

        // Only 1 visible section and 1 item
        assertEquals(1, breakdown.sections.size)
        assertEquals(ScadenzaGroup.SCADUTE, breakdown.sections.first().group)
        assertEquals(1, breakdown.sections.first().items.size)
        assertEquals("Abbonamento Caffè", breakdown.sections.first().items.first().scadenza.nome)
    }

    @Test
    fun `sorting orders by closest date then alphabetically inside each group`() {
        val items = listOf(
            Scadenza(1, "Zaino garanzia", ScadenzaCategory.ALTRO, baseToday.plusDays(5)),
            Scadenza(2, "Assicurazione", ScadenzaCategory.AUTO, baseToday.plusDays(5)),
            Scadenza(3, "Bolletta luce", ScadenzaCategory.CASA, baseToday.plusDays(2)),
        )

        val breakdown = DeadlineFilterAndSort.buildBreakdown(
            allItems = items,
            today = baseToday,
            searchQuery = "",
            categoryFilter = null,
        )

        val names = breakdown.sections.single().items.map { it.scadenza.nome }
        assertEquals(listOf("Bolletta luce", "Assicurazione", "Zaino garanzia"), names)
    }

    @Test
    fun `duplicate detection trims spaces ignores case and respects excludeId`() {
        val existing = listOf(
            Scadenza(10L, "Passaporto di Marco", ScadenzaCategory.DOCUMENTI, baseToday),
        )

        assertTrue(
            DeadlineFilterAndSort.isDuplicate(
                nome = "  passaporto di marco ",
                data = baseToday,
                existing = existing,
                excludeId = null,
            ),
        )
        assertFalse(
            DeadlineFilterAndSort.isDuplicate(
                nome = "  passaporto di marco ",
                data = baseToday,
                existing = existing,
                excludeId = 10L,
            ),
        )
        assertFalse(
            DeadlineFilterAndSort.isDuplicate(
                nome = "Passaporto di Marco",
                data = baseToday.plusDays(1),
                existing = existing,
                excludeId = null,
            ),
        )
    }

    @Test
    fun `italian date formatting produces expected gg mm aaaa and header`() {
        val date = LocalDate.of(2026, 12, 18)
        assertEquals("18/12/2026", ItalianDateFormatting.formatNumericDate(date))
        assertEquals("18", ItalianDateFormatting.formatDayNumber(date))
        assertEquals("DIC", ItalianDateFormatting.formatMonthShortUpper(date))
        assertEquals("venerdì 18 dicembre 2026", ItalianDateFormatting.formatTodayPart(date))
    }

    @Test
    fun `sanitizeName replaces newlines and tabs collapses spaces and trims edges`() {
        val raw = "  \t Passaporto\n\tdi   Marco \r\n scadenza   casa \t "
        assertEquals("Passaporto di Marco scadenza casa", DeadlineFilterAndSort.sanitizeName(raw))
    }

    @Test
    fun `name length limit counts real code points on sanitized name with emoji`() {
        val seventyNineCharsPlusEmojiWithSpaces = "   " + "a".repeat(79) + "🏠   "
        val cleanedValid = DeadlineFilterAndSort.sanitizeName(seventyNineCharsPlusEmojiWithSpaces)
        assertEquals(80, DeadlineFilterAndSort.codePointLength(cleanedValid))
        assertTrue(DeadlineFilterAndSort.codePointLength(cleanedValid) <= DeadlineFilterAndSort.MAX_NAME_LENGTH)

        val eightyCharsPlusEmoji = "a".repeat(80) + "🏠"
        val cleanedTooLong = DeadlineFilterAndSort.sanitizeName(eightyCharsPlusEmoji)
        assertEquals(81, DeadlineFilterAndSort.codePointLength(cleanedTooLong))
        assertTrue(DeadlineFilterAndSort.codePointLength(cleanedTooLong) > DeadlineFilterAndSort.MAX_NAME_LENGTH)
    }

    @Test
    fun `renewal advances monthly from Jan 31 yearly from Feb 29 and biennial`() {
        // Monthly from Jan 31 -> Feb 28 (non-leap) and Feb 29 (leap)
        assertEquals(
            LocalDate.of(2026, 2, 28),
            DeadlineCalculator.nextDueDateAfterRenewal(
                currentDueDate = LocalDate.of(2026, 1, 31),
                ricorrenza = Ricorrenza.MENSILE,
                today = LocalDate.of(2026, 1, 31),
            ),
        )
        assertEquals(
            LocalDate.of(2024, 2, 29),
            DeadlineCalculator.nextDueDateAfterRenewal(
                currentDueDate = LocalDate.of(2024, 1, 31),
                ricorrenza = Ricorrenza.MENSILE,
                today = LocalDate.of(2024, 1, 31),
            ),
        )

        // Yearly from Feb 29 -> Feb 28 next year
        assertEquals(
            LocalDate.of(2025, 2, 28),
            DeadlineCalculator.nextDueDateAfterRenewal(
                currentDueDate = LocalDate.of(2024, 2, 29),
                ricorrenza = Ricorrenza.ANNUALE,
                today = LocalDate.of(2024, 2, 29),
            ),
        )

        // Biennial
        assertEquals(
            LocalDate.of(2028, 5, 10),
            DeadlineCalculator.nextDueDateAfterRenewal(
                currentDueDate = LocalDate.of(2026, 5, 10),
                ricorrenza = Ricorrenza.BIENNALE,
                today = LocalDate.of(2026, 5, 10),
            ),
        )
    }

    @Test
    fun `renewal of item expired 3 years ago advances to today or future`() {
        val expiredThreeYearsAgo = LocalDate.of(2023, 6, 10)
        val today = LocalDate.of(2026, 12, 18)

        val renewed = DeadlineCalculator.nextDueDateAfterRenewal(
            currentDueDate = expiredThreeYearsAgo,
            ricorrenza = Ricorrenza.ANNUALE,
            today = today,
        )
        assertEquals(LocalDate.of(2027, 6, 10), renewed)
    }

    @Test
    fun `renewal duplicate check blocks conflict while ignoring notes`() {
        val itemToRenew = Scadenza(
            id = 1L,
            nome = "Abbonamento",
            categoria = ScadenzaCategory.ABBONAMENTI,
            data = LocalDate.of(2026, 12, 18),
            note = "Nota vecchia",
            ricorrenza = Ricorrenza.MENSILE,
        )
        val existingNextMonth = Scadenza(
            id = 2L,
            nome = "  abbonamento ",
            categoria = ScadenzaCategory.ABBONAMENTI,
            data = LocalDate.of(2027, 1, 18),
            note = "Altra nota",
        )
        val nextDate = DeadlineCalculator.nextDueDateAfterRenewal(
            currentDueDate = itemToRenew.data,
            ricorrenza = itemToRenew.ricorrenza,
            today = LocalDate.of(2026, 12, 18),
        )!!
        assertTrue(
            DeadlineFilterAndSort.isDuplicate(
                nome = itemToRenew.nome,
                data = nextDate,
                existing = listOf(itemToRenew, existingNextMonth),
                excludeId = itemToRenew.id,
            ),
        )
    }

    @Test
    fun `search matches text inside notes as well as name`() {
        val items = listOf(
            Scadenza(
                id = 1L,
                nome = "Revisione Auto",
                categoria = ScadenzaCategory.AUTO,
                data = baseToday.plusDays(10),
                note = "Officina Bianchi in via Torino",
            ),
        )
        val breakdown = DeadlineFilterAndSort.buildBreakdown(
            allItems = items,
            today = baseToday,
            searchQuery = "bianchi",
            categoryFilter = null,
        )
        assertEquals(1, breakdown.visibleCount)
    }
}
