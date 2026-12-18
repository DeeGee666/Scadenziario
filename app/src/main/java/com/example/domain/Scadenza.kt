package com.example.domain

import java.text.Collator
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Scadenza(
    val id: Long = 0L,
    val nome: String,
    val categoria: ScadenzaCategory = ScadenzaCategory.DEFAULT,
    val data: LocalDate,
    val note: String = "",
    val ricorrenza: Ricorrenza = Ricorrenza.DEFAULT,
    val promemoria: Set<Int> = PromemoriaConfig.DEFAULT_DAYS,
    val calendarEventId: Long? = null,
    val calendarId: Long? = null,
) {
    val isLinkedToCalendar: Boolean
        get() = calendarEventId != null
}

data class ScadenzaWithStatus(
    val scadenza: Scadenza,
    val status: DeadlineStatus,
)

data class SummaryCounts(
    val expired: Int = 0,
    val within30Days: Int = 0,
    val later: Int = 0,
)

data class ScadenzaSection(
    val group: ScadenzaGroup,
    val items: List<ScadenzaWithStatus>,
)

data class MainListBreakdown(
    val summaryCounts: SummaryCounts,
    val sections: List<ScadenzaSection>,
    val totalCount: Int,
    val visibleCount: Int,
)

object DeadlineFilterAndSort {
    const val MAX_NAME_LENGTH = 80
    const val MAX_NOTE_LENGTH = 500
    private val COMBINING_DIACRITICAL_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val MULTI_SPACE_REGEX = Regex(" {2,}")
    private val ITALIAN_LOCALE: Locale = Locale.forLanguageTag("it-IT")

    fun sanitizeName(raw: String): String =
        raw
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace('\t', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

    fun sanitizeNote(raw: String): String = raw.trim()

    fun codePointLength(text: String): Int =
        text.codePointCount(0, text.length)

    fun normalizeForSearch(input: String): String {
        val decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return COMBINING_DIACRITICAL_MARKS.replace(decomposed, "").lowercase(ITALIAN_LOCALE)
    }

    fun normalizeKeyForDuplicate(name: String): String =
        sanitizeName(name).lowercase(ITALIAN_LOCALE)

    fun isDuplicate(
        nome: String,
        data: LocalDate,
        existing: List<Scadenza>,
        excludeId: Long? = null,
    ): Boolean {
        val targetKey = normalizeKeyForDuplicate(nome)
        if (targetKey.isEmpty()) return false
        return existing.any { item ->
            (excludeId == null || item.id != excludeId) &&
                item.data == data &&
                normalizeKeyForDuplicate(item.nome) == targetKey
        }
    }

    fun buildBreakdown(
        allItems: List<Scadenza>,
        today: LocalDate,
        searchQuery: String,
        categoryFilter: ScadenzaCategory?,
    ): MainListBreakdown {
        val allEvaluated = allItems.map { item ->
            ScadenzaWithStatus(
                scadenza = item,
                status = DeadlineCalculator.evaluate(dueDate = item.data, today = today),
            )
        }

        val summaryCounts = SummaryCounts(
            expired = allEvaluated.count { it.status.group == ScadenzaGroup.SCADUTE },
            within30Days = allEvaluated.count { it.status.group == ScadenzaGroup.ENTRO_30_GIORNI },
            later = allEvaluated.count { it.status.group == ScadenzaGroup.PIU_AVANTI },
        )

        val normalizedQuery = normalizeForSearch(searchQuery)
        val filtered = allEvaluated.filter { entry ->
            val matchesCategory = categoryFilter == null || entry.scadenza.categoria == categoryFilter
            val matchesQuery = normalizedQuery.isEmpty() ||
                normalizeForSearch(entry.scadenza.nome).contains(normalizedQuery) ||
                normalizeForSearch(entry.scadenza.note).contains(normalizedQuery)
            matchesCategory && matchesQuery
        }

        val collator = Collator.getInstance(ITALIAN_LOCALE).apply {
            strength = Collator.PRIMARY
        }
        val sorted = filtered.sortedWith { a, b ->
            val dateCmp = a.scadenza.data.compareTo(b.scadenza.data)
            if (dateCmp != 0) {
                dateCmp
            } else {
                val primaryCmp = collator.compare(a.scadenza.nome, b.scadenza.nome)
                if (primaryCmp != 0) {
                    primaryCmp
                } else {
                    a.scadenza.nome.compareTo(b.scadenza.nome, ignoreCase = true)
                }
            }
        }

        val grouped = sorted.groupBy { it.status.group }
        val orderedGroups = listOf(
            ScadenzaGroup.SCADUTE,
            ScadenzaGroup.ENTRO_30_GIORNI,
            ScadenzaGroup.PIU_AVANTI,
        )
        val sections = orderedGroups.mapNotNull { group ->
            val items = grouped[group].orEmpty()
            if (items.isEmpty()) null else ScadenzaSection(group = group, items = items)
        }

        return MainListBreakdown(
            summaryCounts = summaryCounts,
            sections = sections,
            totalCount = allItems.size,
            visibleCount = filtered.size,
        )
    }
}

object ItalianDateFormatting {
    private val ITALIAN_LOCALE: Locale = Locale.forLanguageTag("it-IT")
    private val TODAY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", ITALIAN_LOCALE)
    private val NUMERIC_DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", ITALIAN_LOCALE)
    private val SPOKEN_DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy", ITALIAN_LOCALE)
    private val MONTH_ABBR_UPPER = listOf(
        "GEN", "FEB", "MAR", "APR", "MAG", "GIU",
        "LUG", "AGO", "SET", "OTT", "NOV", "DIC",
    )

    fun formatTodayPart(today: LocalDate): String = today.format(TODAY_FORMATTER)

    fun formatNumericDate(date: LocalDate): String = date.format(NUMERIC_DATE_FORMATTER)

    fun formatSpokenDate(date: LocalDate): String = date.format(SPOKEN_DATE_FORMATTER)

    fun formatDayNumber(date: LocalDate): String = date.dayOfMonth.toString()

    fun formatMonthShortUpper(date: LocalDate): String =
        MONTH_ABBR_UPPER[date.monthValue - 1]
}
