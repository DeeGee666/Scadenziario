package com.example.domain

import java.time.LocalDate

object PromemoriaConfig {
    val ALLOWED_DAYS: List<Int> = listOf(30, 7, 1, 0)
    val DEFAULT_DAYS: Set<Int> = setOf(7)

    fun encodeToColumn(days: Set<Int>): String =
        ALLOWED_DAYS
            .filter { days.contains(it) }
            .joinToString(separator = ",")

    fun decodeFromColumn(raw: String): Set<Int> {
        if (raw.isBlank()) return emptySet()
        return raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in ALLOWED_DAYS }
            .toSet()
    }
}

data class SentNotificationRecord(
    val scadenzaId: Long,
    val dataIso: String,
    val anticipo: Int,
    val sentDateIso: String,
) {
    val dedupKey: String get() = "$scadenzaId|$dataIso|$anticipo"

    fun encode(): String = "$scadenzaId|$dataIso|$anticipo|$sentDateIso"

    companion object {
        fun parse(raw: String): SentNotificationRecord? {
            val parts = raw.split("|")
            if (parts.size != 4) return null
            val id = parts[0].toLongOrNull() ?: return null
            val dataIso = parts[1]
            val anticipo = parts[2].toIntOrNull() ?: return null
            val sentDateIso = parts[3]
            return try {
                LocalDate.parse(dataIso)
                LocalDate.parse(sentDateIso)
                SentNotificationRecord(
                    scadenzaId = id,
                    dataIso = dataIso,
                    anticipo = anticipo,
                    sentDateIso = sentDateIso,
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class ReminderNotificationCandidate(
    val scadenza: Scadenza,
    val daysRemaining: Long,
    val anticipo: Int,
)

data class ReminderEvaluationResult(
    val toSend: List<ReminderNotificationCandidate>,
    val updatedSentRecords: Set<String>,
)

object ReminderEvaluator {

    fun evaluate(
        items: List<Scadenza>,
        today: LocalDate,
        storedSentRecords: Set<String>,
    ): ReminderEvaluationResult {
        val activeRecords = pruneOldRecords(storedSentRecords, today)
        val alreadySentKeys = activeRecords
            .mapNotNull { SentNotificationRecord.parse(it)?.dedupKey }
            .toMutableSet()

        val updatedRecords = activeRecords.toMutableSet()
        val toSend = mutableListOf<ReminderNotificationCandidate>()

        val sortedItems = items.sortedWith(
            compareBy<Scadenza> { it.data }.thenBy { it.nome.lowercase() },
        )

        for (item in sortedItems) {
            if (item.promemoria.isEmpty()) continue
            val status = DeadlineCalculator.evaluate(dueDate = item.data, today = today)
            val days = status.daysRemaining
            if (days < 0L) continue
            val daysInt = days.toInt()
            if (daysInt.toLong() != days || !item.promemoria.contains(daysInt)) continue

            val record = SentNotificationRecord(
                scadenzaId = item.id,
                dataIso = item.data.toString(),
                anticipo = daysInt,
                sentDateIso = today.toString(),
            )
            if (alreadySentKeys.add(record.dedupKey)) {
                toSend.add(
                    ReminderNotificationCandidate(
                        scadenza = item,
                        daysRemaining = days,
                        anticipo = daysInt,
                    ),
                )
                updatedRecords.add(record.encode())
            }
        }

        return ReminderEvaluationResult(
            toSend = toSend,
            updatedSentRecords = updatedRecords,
        )
    }

    fun pruneOldRecords(records: Set<String>, today: LocalDate): Set<String> {
        val kept = mutableSetOf<String>()
        for (raw in records) {
            val parsed = SentNotificationRecord.parse(raw) ?: continue
            val dueDate = LocalDate.parse(parsed.dataIso)
            val sentDate = LocalDate.parse(parsed.sentDateIso)
            // Keep if due date hasn't passed OR it was sent today (prevents duplicate runs on same day)
            if (!dueDate.isBefore(today) || !sentDate.isBefore(today)) {
                kept.add(parsed.encode())
            }
        }
        return kept
    }
}
