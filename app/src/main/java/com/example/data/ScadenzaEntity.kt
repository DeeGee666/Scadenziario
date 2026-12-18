package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.PromemoriaConfig
import com.example.domain.Ricorrenza
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import java.time.LocalDate

@Entity(tableName = "scadenze")
data class ScadenzaEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val nome: String,
    val categoria: String,
    @ColumnInfo(name = "data_iso")
    val dataIso: String,
    @ColumnInfo(name = "note", defaultValue = "")
    val note: String = "",
    @ColumnInfo(name = "ricorrenza", defaultValue = "MAI")
    val ricorrenza: String = Ricorrenza.DEFAULT.serializedName,
    @ColumnInfo(name = "promemoria", defaultValue = "7")
    val promemoria: String = PromemoriaConfig.encodeToColumn(PromemoriaConfig.DEFAULT_DAYS),
    @ColumnInfo(name = "calendar_event_id")
    val calendarEventId: Long? = null,
    @ColumnInfo(name = "calendar_id")
    val calendarId: Long? = null,
) {
    fun toDomain(): Scadenza =
        Scadenza(
            id = id,
            nome = nome,
            categoria = ScadenzaCategory.fromSerializedName(categoria) ?: ScadenzaCategory.DEFAULT,
            data = LocalDate.parse(dataIso),
            note = note,
            ricorrenza = Ricorrenza.fromSerializedName(ricorrenza) ?: Ricorrenza.DEFAULT,
            promemoria = PromemoriaConfig.decodeFromColumn(promemoria),
            calendarEventId = calendarEventId,
            calendarId = calendarId,
        )

    companion object {
        fun fromDomain(scadenza: Scadenza): ScadenzaEntity =
            ScadenzaEntity(
                id = scadenza.id,
                nome = scadenza.nome,
                categoria = scadenza.categoria.serializedName,
                dataIso = scadenza.data.toString(),
                note = scadenza.note,
                ricorrenza = scadenza.ricorrenza.serializedName,
                promemoria = PromemoriaConfig.encodeToColumn(scadenza.promemoria),
                calendarEventId = scadenza.calendarEventId,
                calendarId = scadenza.calendarId,
            )
    }
}
