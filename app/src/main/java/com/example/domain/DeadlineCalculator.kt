package com.example.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class ScadenzaGroup {
    SCADUTE,
    ENTRO_30_GIORNI,
    PIU_AVANTI,
}

enum class StatusSeverity {
    RED,
    AMBER,
    GREEN,
}

sealed interface StatusLabelKind {
    data object ExpiredYesterday : StatusLabelKind
    data class ExpiredDaysAgo(val days: Long) : StatusLabelKind
    data object DueToday : StatusLabelKind
    data object DueTomorrow : StatusLabelKind
    data class DueInDays(val days: Long) : StatusLabelKind
}

data class DeadlineStatus(
    val daysRemaining: Long,
    val group: ScadenzaGroup,
    val severity: StatusSeverity,
    val labelKind: StatusLabelKind,
)

object DeadlineCalculator {
    const val SOON_THRESHOLD_DAYS = 30L

    fun evaluate(dueDate: LocalDate, today: LocalDate): DeadlineStatus {
        val days = ChronoUnit.DAYS.between(today, dueDate)
        val group = when {
            days < 0L -> ScadenzaGroup.SCADUTE
            days <= SOON_THRESHOLD_DAYS -> ScadenzaGroup.ENTRO_30_GIORNI
            else -> ScadenzaGroup.PIU_AVANTI
        }
        val severity = when {
            days < 0L -> StatusSeverity.RED
            days <= SOON_THRESHOLD_DAYS -> StatusSeverity.AMBER
            else -> StatusSeverity.GREEN
        }
        val labelKind = when {
            days == -1L -> StatusLabelKind.ExpiredYesterday
            days <= -2L -> StatusLabelKind.ExpiredDaysAgo(abs(days))
            days == 0L -> StatusLabelKind.DueToday
            days == 1L -> StatusLabelKind.DueTomorrow
            else -> StatusLabelKind.DueInDays(days)
        }
        return DeadlineStatus(
            daysRemaining = days,
            group = group,
            severity = severity,
            labelKind = labelKind,
        )
    }

    fun formatLabelText(status: DeadlineStatus): String =
        when (val kind = status.labelKind) {
            StatusLabelKind.ExpiredYesterday -> "Scaduta ieri"
            is StatusLabelKind.ExpiredDaysAgo -> "Scaduta da ${kind.days} giorni"
            StatusLabelKind.DueToday -> "Scade oggi"
            StatusLabelKind.DueTomorrow -> "Scade domani"
            is StatusLabelKind.DueInDays -> "Tra ${kind.days} giorni"
        }

    fun nextDueDateAfterRenewal(
        currentDueDate: LocalDate,
        ricorrenza: Ricorrenza,
        today: LocalDate,
    ): LocalDate? {
        if (ricorrenza == Ricorrenza.MAI) return null
        var next = advanceOnePeriod(currentDueDate, ricorrenza)
        while (next.isBefore(today)) {
            next = advanceOnePeriod(next, ricorrenza)
        }
        return next
    }

    private fun advanceOnePeriod(date: LocalDate, ricorrenza: Ricorrenza): LocalDate =
        when (ricorrenza) {
            Ricorrenza.MAI -> date
            Ricorrenza.MENSILE -> date.plusMonths(1)
            Ricorrenza.ANNUALE -> date.plusYears(1)
            Ricorrenza.BIENNALE -> date.plusYears(2)
        }
}
