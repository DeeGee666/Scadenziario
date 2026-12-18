package com.example.domain

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class ScadenzaCategory(
    val serializedName: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    DOCUMENTI(
        serializedName = "Documenti",
        labelRes = R.string.category_documenti,
        icon = Icons.Outlined.Badge,
    ),
    AUTO(
        serializedName = "Auto",
        labelRes = R.string.category_auto,
        icon = Icons.Outlined.DirectionsCar,
    ),
    CASA(
        serializedName = "Casa",
        labelRes = R.string.category_casa,
        icon = Icons.Outlined.Home,
    ),
    SALUTE(
        serializedName = "Salute",
        labelRes = R.string.category_salute,
        icon = Icons.Outlined.MedicalServices,
    ),
    ABBONAMENTI(
        serializedName = "Abbonamenti",
        labelRes = R.string.category_abbonamenti,
        icon = Icons.Outlined.Autorenew,
    ),
    ALTRO(
        serializedName = "Altro",
        labelRes = R.string.category_altro,
        icon = Icons.Outlined.Category,
    );

    companion object {
        val DEFAULT = ALTRO

        fun fromSerializedName(raw: String): ScadenzaCategory? {
            val normalized = raw.trim()
            return entries.firstOrNull { it.serializedName.equals(normalized, ignoreCase = true) }
        }
    }
}
