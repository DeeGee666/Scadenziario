package com.example.domain

import java.text.Collator
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

data class DeviceCalendar(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val color: Int = 0,
    val isPrimary: Boolean = false,
) {
    val isGoogleAccount: Boolean
        get() = accountType == GOOGLE_ACCOUNT_TYPE

    fun formattedLabel(): String {
        val cleanDisplay = displayName.trim()
        val cleanAccount = accountName.trim()
        return when {
            cleanDisplay.isNotEmpty() && cleanAccount.isNotEmpty() &&
                !cleanDisplay.equals(cleanAccount, ignoreCase = true) ->
                "$cleanDisplay – $cleanAccount"
            cleanDisplay.isNotEmpty() -> cleanDisplay
            cleanAccount.isNotEmpty() -> cleanAccount
            else -> id.toString()
        }
    }

    companion object {
        const val GOOGLE_ACCOUNT_TYPE = "com.google"

        fun sort(calendars: List<DeviceCalendar>): List<DeviceCalendar> {
            val collator = Collator.getInstance(Locale.forLanguageTag("it-IT")).apply {
                strength = Collator.PRIMARY
            }
            return calendars.sortedWith { a, b ->
                val googleCmp = b.isGoogleAccount.compareTo(a.isGoogleAccount)
                if (googleCmp != 0) return@sortedWith googleCmp

                val primaryCmp = b.isPrimary.compareTo(a.isPrimary)
                if (primaryCmp != 0) return@sortedWith primaryCmp

                val displayCmp = collator.compare(a.displayName, b.displayName)
                if (displayCmp != 0) return@sortedWith displayCmp

                val accountCmp = collator.compare(a.accountName, b.accountName)
                if (accountCmp != 0) return@sortedWith accountCmp

                a.id.compareTo(b.id)
            }
        }
    }
}

data class CalendarEventSpec(
    val title: String,
    val description: String,
    val allDay: Boolean,
    val eventTimezone: String,
    val dtStartMillis: Long,
    val dtEndMillis: Long?,
    val duration: String?,
    val rrule: String?,
    val reminderMinutes: List<Int>,
)

object CalendarEventSpecBuilder {
    const val UTC_TIMEZONE_ID = "UTC"
    const val ALL_DAY_DURATION = "P1D"
    const val RRULE_MONTHLY = "FREQ=MONTHLY"
    const val RRULE_YEARLY = "FREQ=YEARLY"
    const val RRULE_BIENNIAL = "FREQ=YEARLY;INTERVAL=2"
    const val SAME_DAY_NINE_AM_MINUTES = -540
    const val SAME_DAY_FALLBACK_MINUTES = 0
    const val MINUTES_PER_DAY = 24 * 60
    const val FOOTER_TEXT = "Creato da Scadenziario"

    fun allDayUtcMillis(date: LocalDate): Pair<Long, Long> {
        val dtStart = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dtEnd = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return dtStart to dtEnd
    }

    fun rruleFor(ricorrenza: Ricorrenza): String? =
        when (ricorrenza) {
            Ricorrenza.MAI -> null
            Ricorrenza.MENSILE -> RRULE_MONTHLY
            Ricorrenza.ANNUALE -> RRULE_YEARLY
            Ricorrenza.BIENNALE -> RRULE_BIENNIAL
        }

    fun durationFor(ricorrenza: Ricorrenza): String? =
        if (ricorrenza == Ricorrenza.MAI) null else ALL_DAY_DURATION

    fun reminderMinutesForDays(days: Int): Int =
        when {
            days == 0 -> SAME_DAY_NINE_AM_MINUTES
            days > 0 -> days * MINUTES_PER_DAY
            else -> SAME_DAY_FALLBACK_MINUTES
        }

    fun buildReminderMinutes(promemoria: Set<Int>): List<Int> =
        PromemoriaConfig.ALLOWED_DAYS
            .filter { promemoria.contains(it) }
            .map { reminderMinutesForDays(it) }

    fun buildTitle(cleanName: String): String = "Scadenza: $cleanName"

    fun buildDescription(categoryLabel: String, cleanNote: String): String =
        buildString {
            append("Categoria: ")
            append(categoryLabel)
            if (cleanNote.isNotBlank()) {
                append("\n\n")
                append(cleanNote)
            }
            append("\n\n")
            append(FOOTER_TEXT)
        }

    fun build(scadenza: Scadenza, categoryLabel: String): CalendarEventSpec {
        val cleanName = DeadlineFilterAndSort.sanitizeName(scadenza.nome)
        val cleanNote = DeadlineFilterAndSort.sanitizeNote(scadenza.note)
        val (startMillis, endMillis) = allDayUtcMillis(scadenza.data)
        val rrule = rruleFor(scadenza.ricorrenza)
        val duration = durationFor(scadenza.ricorrenza)
        return CalendarEventSpec(
            title = buildTitle(cleanName),
            description = buildDescription(categoryLabel, cleanNote),
            allDay = true,
            eventTimezone = UTC_TIMEZONE_ID,
            dtStartMillis = startMillis,
            dtEndMillis = if (duration == null) endMillis else null,
            duration = duration,
            rrule = rrule,
            reminderMinutes = buildReminderMinutes(scadenza.promemoria),
        )
    }
}

enum class CalendarSaveAction {
    NONE,
    CREATE,
    UPDATE,
    ASK_DELETE_OR_UNLINK,
}

object CalendarSaveDecision {
    fun decide(
        toggleOn: Boolean,
        linkedEventId: Long?,
        eventStillExistsInCalendar: Boolean?,
    ): CalendarSaveAction =
        when {
            toggleOn && (linkedEventId == null || eventStillExistsInCalendar == false) ->
                CalendarSaveAction.CREATE
            toggleOn && linkedEventId != null ->
                CalendarSaveAction.UPDATE
            !toggleOn && linkedEventId != null && eventStillExistsInCalendar != false ->
                CalendarSaveAction.ASK_DELETE_OR_UNLINK
            else ->
                CalendarSaveAction.NONE
        }
}
