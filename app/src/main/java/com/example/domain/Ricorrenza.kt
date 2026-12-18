package com.example.domain

import androidx.annotation.StringRes
import com.example.R

enum class Ricorrenza(
    val serializedName: String,
    @param:StringRes val labelRes: Int,
    @param:StringRes val talkBackRes: Int?,
) {
    MAI(
        serializedName = "MAI",
        labelRes = R.string.recurrence_never,
        talkBackRes = null,
    ),
    MENSILE(
        serializedName = "MENSILE",
        labelRes = R.string.recurrence_monthly,
        talkBackRes = R.string.talkback_recurrence_monthly,
    ),
    ANNUALE(
        serializedName = "ANNUALE",
        labelRes = R.string.recurrence_yearly,
        talkBackRes = R.string.talkback_recurrence_yearly,
    ),
    BIENNALE(
        serializedName = "BIENNALE",
        labelRes = R.string.recurrence_biennial,
        talkBackRes = R.string.talkback_recurrence_biennial,
    );

    companion object {
        val DEFAULT = MAI

        fun fromSerializedName(raw: String): Ricorrenza? {
            val normalized = raw.trim()
            return entries.firstOrNull { it.serializedName.equals(normalized, ignoreCase = true) }
        }
    }
}
