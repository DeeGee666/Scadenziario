package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.JsonImportParseResult
import com.example.data.ScadenzaJsonCodec
import com.example.data.ScadenzaRepository
import com.example.domain.DeadlineFilterAndSort
import com.example.domain.MainListBreakdown
import com.example.domain.Scadenza
import com.example.domain.ScadenzaCategory
import com.example.domain.SummaryCounts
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

data class MainUiState(
    val today: LocalDate = LocalDate.now(),
    val searchQuery: String = "",
    val selectedCategory: ScadenzaCategory? = null,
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
    val nome: String = "",
    val categoria: ScadenzaCategory = ScadenzaCategory.DEFAULT,
    val data: LocalDate? = null,
    val nameRequiredError: Boolean = false,
    val dateRequiredError: Boolean = false,
    val duplicateError: Boolean = false,
    val isSaving: Boolean = false,
) {
    val isEditing: Boolean get() = editingId != null
    val hasUnsavedChanges: Boolean
        get() = nome != initialName || categoria != initialCategory || data != initialDate
}

sealed interface AppDialogState {
    data class ConfirmDelete(val scadenza: Scadenza) : AppDialogState
    data object ConfirmDiscardChanges : AppDialogState
    data class ImportSummary(val importedCount: Int, val alreadyPresentCount: Int) : AppDialogState
    data object ImportInvalidFormat : AppDialogState
    data object ImportUnreadable : AppDialogState
    data object ExportError : AppDialogState
}

sealed interface UiEvent {
    data object ShowSavedSnackbar : UiEvent
    data object ShowDeletedSnackbar : UiEvent
    data class ShowExportSuccess(val count: Int) : UiEvent
}

class ScadenzeViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val repository = ScadenzaRepository(
        AppDatabase.getInstance(application).scadenzaDao(),
    )

    private val _today = MutableStateFlow(LocalDate.now())
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<ScadenzaCategory?>(null)
    private val _formState = MutableStateFlow<ScadenzaFormState?>(null)
    private val _dialogState = MutableStateFlow<AppDialogState?>(null)
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)

    val formState: StateFlow<ScadenzaFormState?> = _formState.asStateFlow()
    val dialogState: StateFlow<AppDialogState?> = _dialogState.asStateFlow()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        repository.allScadenze,
        _today,
        _searchQuery,
        _selectedCategory,
    ) { items, today, query, category ->
        MainUiState(
            today = today,
            searchQuery = query,
            selectedCategory = category,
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
        initialValue = MainUiState(today = _today.value),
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
        _formState.value = ScadenzaFormState(
            editingId = scadenza.id,
            initialName = scadenza.nome,
            initialCategory = scadenza.categoria,
            initialDate = scadenza.data,
            nome = scadenza.nome,
            categoria = scadenza.categoria,
            data = scadenza.data,
        )
    }

    fun onFormNameChange(value: String) {
        val clipped = if (value.length > DeadlineFilterAndSort.MAX_NAME_LENGTH) {
            value.take(DeadlineFilterAndSort.MAX_NAME_LENGTH)
        } else {
            value
        }
        _formState.update { state ->
            state?.copy(
                nome = clipped,
                nameRequiredError = false,
                duplicateError = false,
            )
        }
    }

    fun onFormCategoryChange(category: ScadenzaCategory) {
        _formState.update { state ->
            state?.copy(categoria = category)
        }
    }

    fun onFormDateChange(date: LocalDate) {
        _formState.update { state ->
            state?.copy(
                data = date,
                dateRequiredError = false,
                duplicateError = false,
            )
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

        val trimmedName = current.nome.trim()
        val nameMissing = trimmedName.isEmpty()
        val dateMissing = current.data == null

        if (nameMissing || dateMissing) {
            _formState.value = current.copy(
                nameRequiredError = nameMissing,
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
                nome = trimmedName,
                data = chosenDate,
                existing = existing,
                excludeId = current.editingId,
            )
            if (duplicate) {
                _formState.update { state ->
                    state?.copy(
                        isSaving = false,
                        duplicateError = true,
                    )
                }
                return@launch
            }

            val toSave = Scadenza(
                id = current.editingId ?: 0L,
                nome = trimmedName,
                categoria = current.categoria,
                data = chosenDate,
            )
            if (current.editingId == null) {
                repository.add(toSave)
            } else {
                repository.update(toSave)
            }

            _formState.value = null
            _events.emit(UiEvent.ShowSavedSnackbar)
        }
    }

    fun requestDelete(scadenza: Scadenza) {
        _dialogState.value = AppDialogState.ConfirmDelete(scadenza)
    }

    fun confirmDelete(scadenza: Scadenza) {
        _dialogState.value = null
        viewModelScope.launch {
            repository.deleteById(scadenza.id)
            _events.emit(UiEvent.ShowDeletedSnackbar)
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
