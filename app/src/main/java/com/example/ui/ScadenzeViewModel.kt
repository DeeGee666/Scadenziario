package com.example.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.DeviceCalendarRepository
import com.example.data.JsonImportParseResult
import com.example.data.ReminderPreferencesStore
import com.example.data.ScadenzaJsonCodec
import com.example.data.ScadenzaRepository
import com.example.domain.CalendarEventSpecBuilder
import com.example.domain.CalendarSaveAction
import com.example.domain.CalendarSaveDecision
import com.example.domain.DeadlineCalculator
import com.example.domain.DeadlineFilterAndSort
import com.example.domain.DeviceCalendar
import com.example.domain.Ricorrenza
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import com.example.notifications.ReminderNotificationHelper
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

private enum class PendingCalendarAction {
    ENABLE_TOGGLE_IN_FORM,
    CHANGE_CALENDAR_IN_FORM,
    PICK_DEFAULT_FROM_MENU,
    RESUME_SAVE_FORM,
}

class ScadenzeViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val repository = ScadenzaRepository(
        AppDatabase.getInstance(application).scadenzaDao(),
    )
    private val prefsStore = ReminderPreferencesStore(application)
    private val calendarRepository = DeviceCalendarRepository(application)

    private val _today = MutableStateFlow(LocalDate.now())
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<ScadenzaCategory?>(null)
    private val _notificationPermissionGranted = MutableStateFlow(
        ReminderNotificationHelper.hasNotificationPermission(application),
    )
    private val _formState = MutableStateFlow<ScadenzaFormState?>(null)
    private val _dialogState = MutableStateFlow<AppDialogState?>(null)
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    private var pendingCalendarAction: PendingCalendarAction? = null

    val formState: StateFlow<ScadenzaFormState?> = _formState.asStateFlow()
    val dialogState: StateFlow<AppDialogState?> = _dialogState.asStateFlow()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val filterFlow = combine(
        _today,
        _searchQuery,
        _selectedCategory,
    ) { today, query, category ->
        Triple(today, query, category)
    }

    private val notificationBannerFlow = combine(
        _notificationPermissionGranted,
        prefsStore.permissionRequestedFlow,
        prefsStore.bannerDismissedFlow,
    ) { granted, requested, dismissed ->
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !granted &&
            requested &&
            !dismissed
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.allScadenze,
        filterFlow,
        notificationBannerFlow,
    ) { items, (today, query, category), showBanner ->
        MainUiState(
            isLoading = false,
            today = today,
            searchQuery = query,
            selectedCategory = category,
            showNotificationDisabledBanner = showBanner,
            breakdown = DeadlineFilterAndSort.buildBreakdown(
                allItems = items,
                today = today,
                searchQuery = query,
                categoryFilter = category,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(isLoading = true, today = _today.value),
    )

    init {
        startMidnightWatcher()
    }

    private fun startMidnightWatcher() {
        viewModelScope.launch {
            while (currentCoroutineContext().isActive) {
                val now = ZonedDateTime.now()
                val nextMidnight = now.toLocalDate()
                    .plusDays(1)
                    .atStartOfDay(ZoneId.systemDefault())
                val millisUntilMidnight = Duration.between(now, nextMidnight)
                    .toMillis()
                    .coerceAtLeast(1000L) + 250L
                delay(millisUntilMidnight)
                refreshToday()
            }
        }
    }

    fun refreshToday() {
        val current = LocalDate.now()
        if (_today.value != current) {
            _today.value = current
        }
    }

    fun refreshNotificationPermission() {
        _notificationPermissionGranted.value =
            ReminderNotificationHelper.hasNotificationPermission(getApplication())
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        _notificationPermissionGranted.value = granted
        if (!granted) {
            viewModelScope.launch {
                prefsStore.setBannerDismissed(false)
            }
        }
    }

    fun dismissNotificationBanner() {
        viewModelScope.launch {
            prefsStore.setBannerDismissed(true)
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onCategoryFilterChange(category: ScadenzaCategory?) {
        _selectedCategory.value = category
    }

    fun openAddForm() {
        _formState.value = ScadenzaFormState()
    }

    fun openEditForm(scadenza: Scadenza) {
        val initiallyLinked = scadenza.isLinkedToCalendar
        _formState.value = ScadenzaFormState(
            editingId = scadenza.id,
            initialName = scadenza.nome,
            initialCategory = scadenza.categoria,
            initialDate = scadenza.data,
            initialNote = scadenza.note,
            initialRicorrenza = scadenza.ricorrenza,
            initialPromemoria = scadenza.promemoria,
            initialAddToCalendar = initiallyLinked,
            initialCalendarId = scadenza.calendarId,
            linkedEventId = scadenza.calendarEventId,
            linkedCalendarId = scadenza.calendarId,
            nome = scadenza.nome,
            categoria = scadenza.categoria,
            data = scadenza.data,
            note = scadenza.note,
            ricorrenza = scadenza.ricorrenza,
            promemoria = scadenza.promemoria,
            addToCalendar = initiallyLinked,
        )

        if (initiallyLinked && calendarRepository.hasCalendarPermissions()) {
            viewModelScope.launch {
                val eventId = scadenza.calendarEventId ?: return@launch
                val exists = calendarRepository.doesEventExist(eventId)
                if (!exists) {
                    repository.clearCalendarLink(scadenza.id)
                    _formState.update { state ->
                        if (state?.editingId != scadenza.id) return@update state
                        state.copy(
                            initialAddToCalendar = false,
                            initialCalendarId = null,
                            linkedEventId = null,
                            linkedCalendarId = null,
                            addToCalendar = false,
                            selectedCalendar = null,
                        )
                    }
                    return@launch
                }

                val calendars = calendarRepository.queryWritableCalendars()
                val preferredId = scadenza.calendarId ?: prefsStore.getDefaultCalendarId()
                val resolved = calendars.firstOrNull { it.id == preferredId }
                _formState.update { state ->
                    if (state?.editingId != scadenza.id) return@update state
                    state.copy(
                        selectedCalendar = resolved,
                        initialCalendarId = resolved?.id ?: state.initialCalendarId,
                    )
                }
            }
        }
    }

    fun onFormNameChange(value: String) {
        _formState.update { it?.copy(nome = value, nameError = null, duplicateError = false) }
    }

    fun onFormCategoryChange(category: ScadenzaCategory) {
        _formState.update { it?.copy(categoria = category) }
    }

    fun onFormDateChange(date: LocalDate) {
        _formState.update { it?.copy(data = date, dateRequiredError = false, duplicateError = false) }
    }

    fun onFormNoteChange(value: String) {
        _formState.update { it?.copy(note = value, noteTooLongError = false) }
    }

    fun onFormRicorrenzaChange(ricorrenza: Ricorrenza) {
        _formState.update { it?.copy(ricorrenza = ricorrenza) }
    }

    fun onFormReminderToggle(days: Int) {
        _formState.update { state ->
            if (state == null) return@update null
            val updated = state.promemoria.toMutableSet()
            if (!updated.add(days)) updated.remove(days)
            state.copy(promemoria = updated)
        }
    }

    fun onFormCalendarToggle(enabled: Boolean) {
        if (!enabled) {
            _formState.update { it?.copy(addToCalendar = false) }
            return
        }
        viewModelScope.launch {
            if (!calendarRepository.hasCalendarPermissions()) {
                pendingCalendarAction = PendingCalendarAction.ENABLE_TOGGLE_IN_FORM
                _events.emit(UiEvent.RequestCalendarPermissions)
            } else {
                resolveOrPickCalendarForForm(CalendarPickerPurpose.ENABLE_IN_FORM)
            }
        }
    }

    fun onChangeCalendarInFormClick() {
        viewModelScope.launch {
            if (!calendarRepository.hasCalendarPermissions()) {
                pendingCalendarAction = PendingCalendarAction.CHANGE_CALENDAR_IN_FORM
                _events.emit(UiEvent.RequestCalendarPermissions)
            } else {
                openCalendarPicker(CalendarPickerPurpose.CHANGE_IN_FORM, savedMissing = false)
            }
        }
    }

    fun onOpenDefaultCalendarMenu() {
        viewModelScope.launch {
            if (!calendarRepository.hasCalendarPermissions()) {
                pendingCalendarAction = PendingCalendarAction.PICK_DEFAULT_FROM_MENU
                _events.emit(UiEvent.RequestCalendarPermissions)
            } else {
                openCalendarPicker(CalendarPickerPurpose.DEFAULT_FROM_MENU, savedMissing = false)
            }
        }
    }

    fun onCalendarPermissionsResult(granted: Boolean) {
        val action = pendingCalendarAction
        pendingCalendarAction = null
        viewModelScope.launch {
            if (!granted) {
                handleCalendarPermissionDenied(action)
                return@launch
            }
            when (action) {
                PendingCalendarAction.ENABLE_TOGGLE_IN_FORM ->
                    resolveOrPickCalendarForForm(CalendarPickerPurpose.ENABLE_IN_FORM)
                PendingCalendarAction.CHANGE_CALENDAR_IN_FORM ->
                    openCalendarPicker(CalendarPickerPurpose.CHANGE_IN_FORM, savedMissing = false)
                PendingCalendarAction.PICK_DEFAULT_FROM_MENU ->
                    openCalendarPicker(CalendarPickerPurpose.DEFAULT_FROM_MENU, savedMissing = false)
                PendingCalendarAction.RESUME_SAVE_FORM ->
                    executeValidatedSave()
                null -> Unit
            }
        }
    }

    private suspend fun handleCalendarPermissionDenied(action: PendingCalendarAction?) {
        val current = _formState.value
        when (action) {
            PendingCalendarAction.RESUME_SAVE_FORM -> {
                if (current != null) {
                    val savedItem = saveItemOnlyInRoom(current, clearCalendarLink = true)
                    _formState.value = null
                    _events.emit(UiEvent.ShowSavedSnackbar)
                    _dialogState.value = AppDialogState.CalendarPermissionDenied(
                        savedInApp = true,
                        allowOpenInCalendar = true,
                        rawName = savedItem.nome,
                        date = savedItem.data,
                        category = savedItem.categoria,
                        rawNote = savedItem.note,
                        ricorrenza = savedItem.ricorrenza,
                    )
                }
            }
            PendingCalendarAction.ENABLE_TOGGLE_IN_FORM,
            PendingCalendarAction.CHANGE_CALENDAR_IN_FORM,
            -> {
                _formState.update { it?.copy(addToCalendar = false, isSaving = false) }
                if (current != null) {
                    _dialogState.value = AppDialogState.CalendarPermissionDenied(
                        savedInApp = false,
                        allowOpenInCalendar = true,
                        rawName = current.nome,
                        date = current.data,
                        category = current.categoria,
                        rawNote = current.note,
                        ricorrenza = current.ricorrenza,
                    )
                }
            }
            PendingCalendarAction.PICK_DEFAULT_FROM_MENU -> {
                _dialogState.value = AppDialogState.CalendarPermissionDenied(
                    savedInApp = false,
                    allowOpenInCalendar = false,
                    rawName = "",
                    date = null,
                    category = ScadenzaCategory.DEFAULT,
                    rawNote = "",
                    ricorrenza = Ricorrenza.DEFAULT,
                )
            }
            null -> Unit
        }
    }

    private suspend fun resolveOrPickCalendarForForm(purpose: CalendarPickerPurpose) {
        val calendars = calendarRepository.queryWritableCalendars()
        if (calendars.isEmpty()) {
            _formState.update { it?.copy(addToCalendar = false, selectedCalendar = null) }
            _dialogState.value = AppDialogState.NoWritableCalendars
            return
        }

        val currentForm = _formState.value ?: return
        val savedId = currentForm.selectedCalendar?.id
            ?: currentForm.linkedCalendarId
            ?: prefsStore.getDefaultCalendarId()

        if (savedId != null) {
            val match = calendars.firstOrNull { it.id == savedId }
            if (match != null) {
                _formState.update { it?.copy(addToCalendar = true, selectedCalendar = match) }
                return
            }
            prefsStore.setDefaultCalendarId(null)
            _dialogState.value = AppDialogState.CalendarPicker(
                calendars = calendars,
                selectedCalendarId = null,
                purpose = purpose,
                savedCalendarMissing = true,
            )
            return
        }

        _dialogState.value = AppDialogState.CalendarPicker(
            calendars = calendars,
            selectedCalendarId = null,
            purpose = purpose,
            savedCalendarMissing = false,
        )
    }

    private suspend fun openCalendarPicker(purpose: CalendarPickerPurpose, savedMissing: Boolean) {
        val calendars = calendarRepository.queryWritableCalendars()
        if (calendars.isEmpty()) {
            if (purpose != CalendarPickerPurpose.DEFAULT_FROM_MENU) {
                _formState.update { it?.copy(addToCalendar = false, selectedCalendar = null, isSaving = false) }
            }
            _dialogState.value = AppDialogState.NoWritableCalendars
            return
        }
        val currentId = if (purpose == CalendarPickerPurpose.DEFAULT_FROM_MENU) {
            prefsStore.getDefaultCalendarId()
        } else {
            _formState.value?.selectedCalendar?.id ?: prefsStore.getDefaultCalendarId()
        }
        _dialogState.value = AppDialogState.CalendarPicker(
            calendars = calendars,
            selectedCalendarId = currentId,
            purpose = purpose,
            savedCalendarMissing = savedMissing,
        )
    }

    fun onCalendarSelected(calendar: DeviceCalendar, purpose: CalendarPickerPurpose) {
        _dialogState.value = null
        viewModelScope.launch {
            prefsStore.setDefaultCalendarId(calendar.id)
            when (purpose) {
                CalendarPickerPurpose.DEFAULT_FROM_MENU -> {
                    _formState.update { state ->
                        if (state?.addToCalendar == true && state.selectedCalendar == null) {
                            state.copy(selectedCalendar = calendar)
                        } else {
                            state
                        }
                    }
                }
                CalendarPickerPurpose.ENABLE_IN_FORM,
                CalendarPickerPurpose.CHANGE_IN_FORM,
                -> {
                    _formState.update { it?.copy(addToCalendar = true, selectedCalendar = calendar) }
                }
                CalendarPickerPurpose.PICK_AND_SAVE_FORM -> {
                    _formState.update { it?.copy(addToCalendar = true, selectedCalendar = calendar) }
                    executeValidatedSave()
                }
            }
        }
    }

    fun onDismissCalendarPicker(purpose: CalendarPickerPurpose) {
        _dialogState.value = null
        if (purpose == CalendarPickerPurpose.PICK_AND_SAVE_FORM) {
            _formState.update { it?.copy(isSaving = false) }
        }
    }

    fun onFormAttemptExit() {
        val current = _formState.value ?: return
        if (current.hasUnsavedChanges) {
            _dialogState.value = AppDialogState.ConfirmDiscardChanges
        } else {
            _formState.value = null
        }
    }

    fun confirmDiscardFormChanges() {
        _dialogState.value = null
        _formState.value = null
    }

    fun saveForm() {
        val current = _formState.value ?: return
        if (current.isSaving) return

        val cleanName = DeadlineFilterAndSort.sanitizeName(current.nome)
        val cleanLength = DeadlineFilterAndSort.codePointLength(cleanName)
        val nameError = when {
            cleanName.isEmpty() -> FormNameError.REQUIRED
            cleanLength > DeadlineFilterAndSort.MAX_NAME_LENGTH -> FormNameError.TOO_LONG
            else -> null
        }
        val cleanNote = DeadlineFilterAndSort.sanitizeNote(current.note)
        val noteTooLong = DeadlineFilterAndSort.codePointLength(cleanNote) > DeadlineFilterAndSort.MAX_NOTE_LENGTH
        val dateMissing = current.data == null

        if (nameError != null || noteTooLong || dateMissing) {
            _formState.value = current.copy(
                nameError = nameError,
                noteTooLongError = noteTooLong,
                dateRequiredError = dateMissing,
                duplicateError = false,
            )
            return
        }

        val chosenDate = current.data ?: return
        _formState.value = current.copy(isSaving = true, duplicateError = false)

        viewModelScope.launch {
            val existing = repository.getAllSnapshot()
            val duplicate = DeadlineFilterAndSort.isDuplicate(
                nome = cleanName,
                data = chosenDate,
                existing = existing,
                excludeId = current.editingId,
            )
            if (duplicate) {
                _formState.update { it?.copy(isSaving = false, duplicateError = true) }
                return@launch
            }
            executeValidatedSave()
        }
    }

    private suspend fun executeValidatedSave() {
        val current = _formState.value ?: return
        val hasPermissions = calendarRepository.hasCalendarPermissions()

        if (current.addToCalendar) {
            if (!hasPermissions) {
                pendingCalendarAction = PendingCalendarAction.RESUME_SAVE_FORM
                _formState.update { it?.copy(isSaving = false) }
                _events.emit(UiEvent.RequestCalendarPermissions)
                return
            }

            if (!prefsStore.isCalendarSyncNoticeShown()) {
                _formState.update { it?.copy(isSaving = false) }
                _dialogState.value = AppDialogState.CalendarSyncNotice
                return
            }

            val calendars = calendarRepository.queryWritableCalendars()
            if (calendars.isEmpty()) {
                saveItemOnlyInRoom(current, clearCalendarLink = true)
                _formState.value = null
                _events.emit(UiEvent.ShowSavedSnackbar)
                _dialogState.value = AppDialogState.NoWritableCalendars
                return
            }

            val preferredId = current.selectedCalendar?.id
                ?: current.linkedCalendarId
                ?: prefsStore.getDefaultCalendarId()
            val targetCalendar = calendars.firstOrNull { it.id == preferredId }
            if (targetCalendar == null) {
                prefsStore.setDefaultCalendarId(null)
                _formState.update { it?.copy(isSaving = false, selectedCalendar = null) }
                _dialogState.value = AppDialogState.CalendarPicker(
                    calendars = calendars,
                    selectedCalendarId = null,
                    purpose = CalendarPickerPurpose.PICK_AND_SAVE_FORM,
                    savedCalendarMissing = preferredId != null,
                )
                return
            }

            val eventExists = current.linkedEventId?.let { calendarRepository.doesEventExist(it) }
            val decision = CalendarSaveDecision.decide(
                toggleOn = true,
                linkedEventId = current.linkedEventId,
                eventStillExistsInCalendar = eventExists,
            )

            val savedBase = buildSanitizedScadenza(current)
            val categoryLabel = getApplication<Application>().getString(savedBase.categoria.labelRes)
            val spec = CalendarEventSpecBuilder.build(savedBase, categoryLabel)

            var finalEventId: Long? = null
            var finalCalendarId: Long? = null
            var calendarFailed = false

            when (decision) {
                CalendarSaveAction.CREATE -> {
                    val created = calendarRepository.createEvent(targetCalendar.id, spec)
                    created.onSuccess { newId ->
                        finalEventId = newId
                        finalCalendarId = targetCalendar.id
                    }.onFailure {
                        calendarFailed = true
                    }
                }
                CalendarSaveAction.UPDATE -> {
                    val oldEventId = current.linkedEventId!!
                    val movingCalendars = current.linkedCalendarId != null &&
                        current.linkedCalendarId != targetCalendar.id
                    if (movingCalendars) {
                        val created = calendarRepository.createEvent(targetCalendar.id, spec)
                        created.onSuccess { newId ->
                            calendarRepository.deleteEvent(oldEventId)
                            finalEventId = newId
                            finalCalendarId = targetCalendar.id
                        }.onFailure {
                            calendarFailed = true
                        }
                    } else {
                        val updated = calendarRepository.updateEvent(oldEventId, spec)
                        updated.onSuccess {
                            finalEventId = oldEventId
                            finalCalendarId = targetCalendar.id
                        }.onFailure {
                            calendarFailed = true
                        }
                    }
                }
                CalendarSaveAction.ASK_DELETE_OR_UNLINK, CalendarSaveAction.NONE -> Unit
            }

            val finalItem = savedBase.copy(
                calendarEventId = finalEventId,
                calendarId = finalCalendarId,
            )
            persistAndFinishSave(finalItem)
            if (calendarFailed) {
                _dialogState.value = AppDialogState.CalendarOperationFailed(isDelete = false)
            }
            return
        }

        // Toggle is OFF
        val linkedId = current.linkedEventId
        val eventExists = if (linkedId != null && hasPermissions) {
            calendarRepository.doesEventExist(linkedId)
        } else {
            null
        }
        val decision = CalendarSaveDecision.decide(
            toggleOn = false,
            linkedEventId = linkedId,
            eventStillExistsInCalendar = eventExists,
        )
        if (decision == CalendarSaveAction.ASK_DELETE_OR_UNLINK) {
            _formState.update { it?.copy(isSaving = false) }
            _dialogState.value = AppDialogState.ConfirmUnlinkCalendarDelete
            return
        }

        val item = saveItemOnlyInRoom(current, clearCalendarLink = true)
        finishAfterRoomSave(item)
    }

    fun onConfirmCalendarSyncNotice() {
        _dialogState.value = null
        viewModelScope.launch {
            prefsStore.markCalendarSyncNoticeShown()
            _formState.update { it?.copy(isSaving = true) }
            executeValidatedSave()
        }
    }

    fun onCancelCalendarSyncNotice() {
        _dialogState.value = null
        _formState.update { it?.copy(isSaving = false) }
    }

    fun onConfirmUnlinkCalendar(deleteEventFromCalendar: Boolean) {
        _dialogState.value = null
        val current = _formState.value ?: return
        viewModelScope.launch {
            var deleteFailed = false
            val linkedId = current.linkedEventId
            if (deleteEventFromCalendar && linkedId != null) {
                if (calendarRepository.hasCalendarPermissions()) {
                    if (calendarRepository.doesEventExist(linkedId)) {
                        calendarRepository.deleteEvent(linkedId).onFailure {
                            deleteFailed = true
                        }
                    }
                } else {
                    deleteFailed = true
                }
            }
            val saved = saveItemOnlyInRoom(current, clearCalendarLink = true)
            finishAfterRoomSave(saved)
            if (deleteFailed) {
                _dialogState.value = AppDialogState.CalendarOperationFailed(isDelete = true)
            }
        }
    }

    private fun buildSanitizedScadenza(current: ScadenzaFormState): Scadenza =
        Scadenza(
            id = current.editingId ?: 0L,
            nome = DeadlineFilterAndSort.sanitizeName(current.nome),
            categoria = current.categoria,
            data = current.data!!,
            note = DeadlineFilterAndSort.sanitizeNote(current.note),
            ricorrenza = current.ricorrenza,
            promemoria = current.promemoria,
            calendarEventId = current.linkedEventId,
            calendarId = current.linkedCalendarId,
        )

    private suspend fun saveItemOnlyInRoom(
        current: ScadenzaFormState,
        clearCalendarLink: Boolean,
    ): Scadenza {
        val base = buildSanitizedScadenza(current)
        val toSave = if (clearCalendarLink) {
            base.copy(calendarEventId = null, calendarId = null)
        } else {
            base
        }
        if (current.editingId == null) {
            val newId = repository.add(toSave)
            return toSave.copy(id = newId)
        } else {
            repository.update(toSave)
            return toSave
        }
    }

    private suspend fun persistAndFinishSave(toSave: Scadenza) {
        if (toSave.id == 0L) {
            repository.add(toSave)
        } else {
            repository.update(toSave)
        }
        finishAfterRoomSave(toSave)
    }

    private suspend fun finishAfterRoomSave(toSave: Scadenza) {
        val appContext = getApplication<Application>()
        var shouldRequestNotifPermission = false
        if (toSave.promemoria.isNotEmpty()) {
            ReminderScheduler.scheduleDailyReminder(appContext)
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !ReminderNotificationHelper.hasNotificationPermission(appContext) &&
                !prefsStore.isPermissionRequested()
            ) {
                prefsStore.markPermissionRequested()
                shouldRequestNotifPermission = true
            }
        }

        _formState.value = null
        _events.emit(UiEvent.ShowSavedSnackbar)
        if (shouldRequestNotifPermission) {
            _events.emit(UiEvent.RequestNotificationPermission)
        }
    }

    fun markAsRenewed(scadenza: Scadenza) {
        val nextDate = DeadlineCalculator.nextDueDateAfterRenewal(
            currentDueDate = scadenza.data,
            ricorrenza = scadenza.ricorrenza,
            today = _today.value,
        ) ?: return

        viewModelScope.launch {
            val existing = repository.getAllSnapshot()
            val duplicate = DeadlineFilterAndSort.isDuplicate(
                nome = scadenza.nome,
                data = nextDate,
                existing = existing,
                excludeId = scadenza.id,
            )
            if (duplicate) {
                _dialogState.value = AppDialogState.RenewDuplicateError(nextDate)
                return@launch
            }

            // Never touch recurring calendar event on renewal; it already repeats in the calendar.
            repository.update(scadenza.copy(data = nextDate))
            _events.emit(UiEvent.ShowRenewedSnackbar(previous = scadenza, newDate = nextDate))
        }
    }

    fun undoRenewal(previous: Scadenza) {
        viewModelScope.launch {
            repository.update(previous)
        }
    }

    fun requestDelete(scadenza: Scadenza) {
        _dialogState.value = AppDialogState.ConfirmDelete(
            scadenza = scadenza,
            alsoDeleteCalendarEvent = scadenza.isLinkedToCalendar,
        )
    }

    fun onToggleDeleteCalendarCheckbox(checked: Boolean) {
        _dialogState.update { state ->
            if (state is AppDialogState.ConfirmDelete) {
                state.copy(alsoDeleteCalendarEvent = checked)
            } else {
                state
            }
        }
    }

    fun confirmDelete(scadenza: Scadenza, alsoDeleteCalendarEvent: Boolean) {
        _dialogState.value = null
        viewModelScope.launch {
            repository.deleteById(scadenza.id)
            var calendarDeleteFailed = false
            val eventId = scadenza.calendarEventId
            if (alsoDeleteCalendarEvent && eventId != null) {
                if (calendarRepository.hasCalendarPermissions()) {
                    if (calendarRepository.doesEventExist(eventId)) {
                        calendarRepository.deleteEvent(eventId).onFailure {
                            calendarDeleteFailed = true
                        }
                    }
                } else {
                    calendarDeleteFailed = true
                }
            }
            _events.emit(UiEvent.ShowDeletedSnackbar)
            if (calendarDeleteFailed) {
                _dialogState.value = AppDialogState.CalendarOperationFailed(isDelete = true)
            }
        }
    }

    fun notifyNoCalendarAppFound() {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowNoCalendarAppError)
        }
    }

    fun dismissDialog() {
        _dialogState.value = null
    }

    fun suggestedExportFilename(): String =
        ScadenzaJsonCodec.suggestedFilename(_today.value)

    fun exportToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val items = repository.getAllSnapshot()
                val json = ScadenzaJsonCodec.encode(items)
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val outputStream = resolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Cannot open output stream")
                    outputStream.use { stream ->
                        OutputStreamWriter(stream, StandardCharsets.UTF_8).use { writer ->
                            writer.write(json)
                            writer.flush()
                        }
                    }
                }
                _events.emit(UiEvent.ShowExportSuccess(items.size))
            } catch (_: Exception) {
                _dialogState.value = AppDialogState.ExportError
            }
        }
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            val rawJson = try {
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val inputStream = resolver.openInputStream(uri)
                        ?: throw IllegalStateException("Cannot open input stream")
                    inputStream.use { stream ->
                        BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
                            reader.readText()
                        }
                    }
                }
            } catch (_: Exception) {
                _dialogState.value = AppDialogState.ImportUnreadable
                return@launch
            }

            when (val parsed = ScadenzaJsonCodec.parseAndValidate(rawJson)) {
                JsonImportParseResult.Invalid -> {
                    _dialogState.value = AppDialogState.ImportInvalidFormat
                }
                is JsonImportParseResult.Success -> {
                    val result = repository.importMissing(parsed.items)
                    _dialogState.value = AppDialogState.ImportSummary(
                        importedCount = result.importedCount,
                        alreadyPresentCount = result.alreadyPresentCount,
                    )
                }
            }
        }
    }
}
