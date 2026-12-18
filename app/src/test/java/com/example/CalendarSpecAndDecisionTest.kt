package com.example

import com.example.domain.CalendarEventSpecBuilder
import com.example.domain.CalendarSaveAction
import com.example.domain.CalendarSaveDecision
import com.example.domain.DeviceCalendar
import com.example.domain.Ricorrenza
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class CalendarSpecAndDecisionTest {

    @Test
    fun `all day conversion uses UTC midnight start and next day end including DST boundaries`() {
        val dates = listOf(
            LocalDate.of(2026, 3, 29), // Italy spring DST switch
            LocalDate.of(2026, 10, 25), // Italy autumn DST switch
            LocalDate.of(2024, 2, 29), // Leap day
            LocalDate.of(2026, 12, 31), // Year boundary
        )

        for (date in dates) {
            val (startMillis, endMillis) = CalendarEventSpecBuilder.allDayUtcMillis(date)
            val startUtc = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC)
            val endUtc = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC)

            assertEquals(date, startUtc.toLocalDate())
            assertEquals(0, startUtc.hour)
            assertEquals(0, startUtc.minute)
            assertEquals(date.plusDays(1), endUtc.toLocalDate())
            assertEquals(0, endUtc.hour)
            assertEquals(0, endUtc.minute)
            assertEquals(86_400_000L, endMillis - startMillis)
        }
    }

    @Test
    fun `rrule and duration match recurrence specification`() {
        assertNull(CalendarEventSpecBuilder.rruleFor(Ricorrenza.MAI))
        assertNull(CalendarEventSpecBuilder.durationFor(Ricorrenza.MAI))

        assertEquals("FREQ=MONTHLY", CalendarEventSpecBuilder.rruleFor(Ricorrenza.MENSILE))
        assertEquals("P1D", CalendarEventSpecBuilder.durationFor(Ricorrenza.MENSILE))

        assertEquals("FREQ=YEARLY", CalendarEventSpecBuilder.rruleFor(Ricorrenza.ANNUALE))
        assertEquals("P1D", CalendarEventSpecBuilder.durationFor(Ricorrenza.ANNUALE))

        assertEquals("FREQ=YEARLY;INTERVAL=2", CalendarEventSpecBuilder.rruleFor(Ricorrenza.BIENNALE))
        assertEquals("P1D", CalendarEventSpecBuilder.durationFor(Ricorrenza.BIENNALE))

        val recurringItem = Scadenza(
            id = 1L,
            nome = "Assicurazione Auto",
            categoria = ScadenzaCategory.AUTO,
            data = LocalDate.of(2027, 4, 15),
            note = "Polizza annuale",
            ricorrenza = Ricorrenza.ANNUALE,
            promemoria = setOf(30, 7, 0),
        )
        val spec = CalendarEventSpecBuilder.build(recurringItem, "Auto")
        assertTrue(spec.allDay)
        assertEquals("UTC", spec.eventTimezone)
        assertEquals("Scadenza: Assicurazione Auto", spec.title)
        assertTrue(spec.description.contains("Categoria: Auto"))
        assertTrue(spec.description.contains("Polizza annuale"))
        assertTrue(spec.description.endsWith("Creato da Scadenziario"))
        assertEquals("P1D", spec.duration)
        assertNull(spec.dtEndMillis)
        assertEquals("FREQ=YEARLY", spec.rrule)

        val nonRecurringSpec = CalendarEventSpecBuilder.build(
            recurringItem.copy(ricorrenza = Ricorrenza.MAI),
            "Auto",
        )
        assertNull(nonRecurringSpec.duration)
        assertNull(nonRecurringSpec.rrule)
        assertEquals(86_400_000L, nonRecurringSpec.dtEndMillis!! - nonRecurringSpec.dtStartMillis)
    }

    @Test
    fun `reminder lead days convert accurately to calendar minutes including 9am same day`() {
        assertEquals(43_200, CalendarEventSpecBuilder.reminderMinutesForDays(30))
        assertEquals(10_080, CalendarEventSpecBuilder.reminderMinutesForDays(7))
        assertEquals(1_440, CalendarEventSpecBuilder.reminderMinutesForDays(1))
        assertEquals(-540, CalendarEventSpecBuilder.reminderMinutesForDays(0))

        val ordered = CalendarEventSpecBuilder.buildReminderMinutes(setOf(0, 30, 1, 7))
        assertEquals(listOf(43_200, 10_080, 1_440, -540), ordered)
    }

    @Test
    fun `save decision chooses create update ask delete or none based on toggle and link state`() {
        assertEquals(
            CalendarSaveAction.CREATE,
            CalendarSaveDecision.decide(
                toggleOn = true,
                linkedEventId = null,
                eventStillExistsInCalendar = null,
            ),
        )
        assertEquals(
            CalendarSaveAction.UPDATE,
            CalendarSaveDecision.decide(
                toggleOn = true,
                linkedEventId = 123L,
                eventStillExistsInCalendar = true,
            ),
        )
        assertEquals(
            CalendarSaveAction.CREATE,
            CalendarSaveDecision.decide(
                toggleOn = true,
                linkedEventId = 123L,
                eventStillExistsInCalendar = false,
            ),
        )
        assertEquals(
            CalendarSaveAction.ASK_DELETE_OR_UNLINK,
            CalendarSaveDecision.decide(
                toggleOn = false,
                linkedEventId = 123L,
                eventStillExistsInCalendar = true,
            ),
        )
        assertEquals(
            CalendarSaveAction.NONE,
            CalendarSaveDecision.decide(
                toggleOn = false,
                linkedEventId = 123L,
                eventStillExistsInCalendar = false,
            ),
        )
        assertEquals(
            CalendarSaveAction.NONE,
            CalendarSaveDecision.decide(
                toggleOn = false,
                linkedEventId = null,
                eventStillExistsInCalendar = null,
            ),
        )
    }

    @Test
    fun `device calendar sorting puts Google calendars first and formats display label`() {
        val localCal = DeviceCalendar(1L, "Locale", "local", "LOCAL")
        val googleSecondary = DeviceCalendar(2L, "Famiglia", "mario@gmail.com", DeviceCalendar.GOOGLE_ACCOUNT_TYPE, isPrimary = false)
        val googlePrimary = DeviceCalendar(3L, "Personale", "mario@gmail.com", DeviceCalendar.GOOGLE_ACCOUNT_TYPE, isPrimary = true)

        val sorted = DeviceCalendar.sort(listOf(localCal, googleSecondary, googlePrimary))
        assertEquals(listOf(3L, 2L, 1L), sorted.map { it.id })
        assertEquals("Personale – mario@gmail.com", googlePrimary.formattedLabel())
    }
}
