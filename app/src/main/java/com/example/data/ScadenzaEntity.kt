package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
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
) {
    fun toDomain(): Scadenza =
        Scadenza(
            id = id,
            nome = nome,
            categoria = ScadenzaCategory.fromSerializedName(categoria) ?: ScadenzaCategory.DEFAULT,
            data = LocalDate.parse(dataIso),
        )

    companion object {
        fun fromDomain(scadenza: Scadenza): ScadenzaEntity =
            ScadenzaEntity(
                id = scadenza.id,
                nome = scadenza.nome,
                categoria = scadenza.categoria.serializedName,
                dataIso = scadenza.data.toString(),
            )
    }
}
