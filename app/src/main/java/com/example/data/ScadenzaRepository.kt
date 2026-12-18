package com.example.data

import com.example.domain.DeadlineFilterAndSort
import com.example.domain.Scadenza
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ImportResult(
    val importedCount: Int,
    val alreadyPresentCount: Int,
)

class ScadenzaRepository(
    private val dao: ScadenzaDao,
) {
    val allScadenze: Flow<List<Scadenza>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAllSnapshot(): List<Scadenza> =
        dao.getAllOnce().map { it.toDomain() }

    suspend fun add(scadenza: Scadenza): Long =
        dao.insert(ScadenzaEntity.fromDomain(scadenza.copy(id = 0L)))

    suspend fun update(scadenza: Scadenza) {
        dao.update(ScadenzaEntity.fromDomain(scadenza))
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearCalendarLink(id: Long) {
        val current = dao.getAllOnce().firstOrNull { it.id == id } ?: return
        if (current.calendarEventId != null || current.calendarId != null) {
            dao.update(current.copy(calendarEventId = null, calendarId = null))
        }
    }

    suspend fun importMissing(candidates: List<Scadenza>): ImportResult {
        val current = dao.getAllOnce().map { it.toDomain() }.toMutableList()
        val toInsert = mutableListOf<ScadenzaEntity>()
        var skipped = 0

        for (candidate in candidates) {
            val clean = candidate.copy(
                id = 0L,
                nome = DeadlineFilterAndSort.sanitizeName(candidate.nome),
                note = DeadlineFilterAndSort.sanitizeNote(candidate.note),
                calendarEventId = null,
                calendarId = null,
            )
            if (DeadlineFilterAndSort.isDuplicate(clean.nome, clean.data, current)) {
                skipped++
            } else {
                current.add(clean)
                toInsert.add(ScadenzaEntity.fromDomain(clean))
            }
        }

        if (toInsert.isNotEmpty()) {
            dao.insertAll(toInsert)
        }

        return ImportResult(
            importedCount = toInsert.size,
            alreadyPresentCount = skipped,
        )
    }
}
