package com.example.ui

import com.example.domain.DeadlineFilterAndSort
import com.example.domain.DeviceCalendar
import com.example.domain.MainListBreakdown
import com.example.domain.PromemoriaConfig
import com.example.domain.Ricorrenza
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import com.example.domain.SummaryCounts
import java.time.LocalDate

enum class FormNameError {
    REQUIRED,
    TOO_LONG,
}

data class MainUiState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val searchQuery: String = "",
    val selectedCategory: ScadenzaCategory? = null,
    val showNotificationDisabledBanner: Boolean = false,
    val breakdown: MainListBreakdown = MainListBreakdown(
        summaryCounts = SummaryCounts(),
        sections = emptyList(),
        totalCount = 0,
        visibleCount = 0,
    ),
) {
    val hasActiveFilter: Boolean
        get() = searchQuery.isNotBlank() || selectedCategory != null
}

data class ScadenzaFormState(
    val editingId: Long? = null,
    val initialName: String = "",
    val initialCategory: ScadenzaCategory = ScadenzaCategory.DEFAULT,
    val initialDate: LocalDate? = null,
    val initialNote: String = "",
    val initialRicorrenza: Ricorrenza = Ricorrenza.DEFAULT,
    val initialPromemoria: Set<Int> = PromemoriaConfig.DEFAULT_DAYS,
    val initialAddToCalendar: Boolean = false,
    val initialCalendarId: Long? = null,
    val linkedEventId: Long? = null,
    val linkedCalendarId: Long? = null,
    val nome: String = "",
    val categoria: ScadenzaCategory = ScadenzaCategory.DEFAULT,
    val data: LocalDate? = null,
    val note: String = "",
    val ricorrenza: Ricorrenza = Ricorrenza.DEFAULT,
    val promemoria: Set<Int> = PromemoriaConfig.DEFAULT_DAYS,
    val addToCalendar: Boolean = false,
    val selectedCalendar: DeviceCalendar? = null,
    val nameError: FormNameError? = null,
    val noteTooLongError: Boolean = false,
    val dateRequiredError: Boolean = false,
    val duplicateError: Boolean = false,
    val isSaving: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null
    val hasUnsavedChanges: Boolean
        get() = nome != initialName ||
            categoria != initialCategory ||
            data != initialDate ||
            note != initialNote ||
            ricorrenza != initialRicorrenza ||
            promemoria != initialPromemoria ||
            addToCalendar != initialAddToCalendar ||
            (addToCalendar && selectedCalendar?.id != initialCalendarId)
    val cleanedNameLength: Int
        get() = DeadlineFilterAndSort.codePointLength(DeadlineFilterAndSort.sanitizeName(nome))
    val cleanedNoteLength: Int
        get() = DeadlineFilterAndSort.codePointLength(DeadlineFilterAndSort.sanitizeNote(note))
}

enum class CalendarPickerPurpose {
    ENABLE_IN_FORM,
    CHANGE_IN_FORM,
    DEFAULT_FROM_MENU,
    PICK_AND_SAVE_FORM,
}

sealed interface AppDialogState {
    data class ConfirmDelete(
        val scadenza: Scadenza,
        val alsoDeleteCalendarEvent: Boolean = scadenza.isLinkedToCalendar,
    ) : AppDialogState

    data object ConfirmDiscardChanges : AppDialogState
    data class ImportSummary(val importedCount: Int, val alreadyPresentCount: Int) : AppDialogState
    data object ImportInvalidFormat : AppDialogState
    data object ImportUnreadable : AppDialogState
    data object ExportError : AppDialogState
    data class RenewDuplicateError(val conflictingDate: LocalDate) : AppDialogState

    data class CalendarPicker(
        val calendars: List<DeviceCalendar>,
        val selectedCalendarId: Long?,
        val purpose: CalendarPickerPurpose,
        val savedCalendarMissing: Boolean = false,
    ) : AppDialogState

    data object NoWritableCalendars : AppDialogState
    data object CalendarSyncNotice : AppDialogState
    data object ConfirmUnlinkCalendarDelete : AppDialogState

    data class CalendarPermissionDenied(
        val savedInApp: Boolean,
        val allowOpenInCalendar: Boolean,
        val rawName: String,
        val date: LocalDate?,
        val category: ScadenzaCategory,
        val rawNote: String,
        val ricorrenza: Ricorrenza,
    ) : AppDialogState

    data class CalendarOperationFailed(val isDelete: Boolean) : AppDialogState
}

sealed interface UiEvent {
    data object ShowSavedSnackbar : UiEvent
    data object ShowDeletedSnackbar : UiEvent
    data class ShowExportSuccess(val count: Int) : UiEvent
    data class ShowRenewedSnackbar(val previous: Scadenza, val newDate: LocalDate) : UiEvent
    data object RequestNotificationPermission : UiEvent
    data object RequestCalendarPermissions : UiEvent
    data object ShowNoCalendarAppError : UiEvent
}
