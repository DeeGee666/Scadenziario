package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.R
import com.example.domain.DeadlineFilterAndSort
import com.example.domain.ItalianDateFormatting
import com.example.domain.PromemoriaConfig
import com.example.domain.Ricorrenza
import com.example.domain.ScadenzaCategory
import com.example.ui.FormNameError
import com.example.ui.ScadenzaFormState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScadenzaFormScreen(
    formState: ScadenzaFormState,
    onNameChange: (String) -> Unit,
    onCategoryChange: (ScadenzaCategory) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onNoteChange: (String) -> Unit,
    onRicorrenzaChange: (Ricorrenza) -> Unit,
    onReminderToggle: (Int) -> Unit,
    onCalendarToggle: (Boolean) -> Unit,
    onChangeCalendarClick: () -> Unit,
    onSaveClick: () -> Unit,
    onAttemptExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var recurrenceMenuExpanded by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val notesFocusRequester = remember { FocusRequester() }
    val nameBringIntoViewRequester = remember { BringIntoViewRequester() }
    val notesBringIntoViewRequester = remember { BringIntoViewRequester() }

    BackHandler {
        onAttemptExit()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (formState.isEditing) {
                                R.string.form_title_edit
                            } else {
                                R.string.form_title_add
                            },
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onAttemptExit,
                        modifier = Modifier.testTag("form_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.form_back_description),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onSaveClick()
                        },
                        enabled = !formState.isSaving,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .heightIn(min = 48.dp)
                            .testTag("form_topbar_save_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.form_save_button),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                    )
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                OutlinedTextField(
                    value = formState.nome,
                    onValueChange = onNameChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(nameBringIntoViewRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                coroutineScope.launch {
                                    delay(220)
                                    nameBringIntoViewRequester.bringIntoView()
                                }
                            }
                        }
                        .testTag("form_name_input"),
                    label = { Text(stringResource(R.string.form_name_label)) },
                    placeholder = { Text(stringResource(R.string.form_name_placeholder)) },
                    isError = formState.nameError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            notesFocusRequester.requestFocus()
                        },
                    ),
                    shape = RoundedCornerShape(14.dp),
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val errorText = when (formState.nameError) {
                                FormNameError.REQUIRED -> stringResource(R.string.error_name_required)
                                FormNameError.TOO_LONG -> stringResource(R.string.error_name_too_long)
                                null -> ""
                            }
                            Text(
                                text = errorText,
                                color = if (formState.nameError != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f),
                            )
                            val counterLength = formState.cleanedNameLength
                            Text(
                                text = stringResource(
                                    R.string.form_name_counter,
                                    counterLength,
                                    DeadlineFilterAndSort.MAX_NAME_LENGTH,
                                ),
                                color = if (counterLength > DeadlineFilterAndSort.MAX_NAME_LENGTH) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.testTag("form_name_counter"),
                            )
                        }
                    },
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.form_category_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ScadenzaCategory.entries.forEach { category ->
                            val selected = formState.categoria == category
                            FilterChip(
                                selected = selected,
                                onClick = { onCategoryChange(category) },
                                label = { Text(stringResource(category.labelRes)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("form_category_${category.serializedName}"),
                            )
                        }
                    }
                }

                val dateInteractionSource = remember { MutableInteractionSource() }
                LaunchedEffect(dateInteractionSource) {
                    dateInteractionSource.interactions.collect { interaction ->
                        if (interaction is PressInteraction.Release) {
                            showDatePicker = true
                        }
                    }
                }

                OutlinedTextField(
                    value = formState.data?.let { ItalianDateFormatting.formatNumericDate(it) } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    interactionSource = dateInteractionSource,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_date_input"),
                    label = { Text(stringResource(R.string.form_date_label)) },
                    placeholder = { Text(stringResource(R.string.form_date_placeholder)) },
                    trailingIcon = {
                        IconButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.testTag("form_date_picker_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = stringResource(R.string.form_date_icon_description),
                            )
                        }
                    },
                    isError = formState.dateRequiredError,
                    supportingText = if (formState.dateRequiredError) {
                        {
                            Text(
                                text = stringResource(R.string.error_date_required),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )

                OutlinedTextField(
                    value = formState.note,
                    onValueChange = onNoteChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(notesFocusRequester)
                        .bringIntoViewRequester(notesBringIntoViewRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                coroutineScope.launch {
                                    delay(220)
                                    notesBringIntoViewRequester.bringIntoView()
                                }
                            }
                        }
                        .testTag("form_notes_input"),
                    label = { Text(stringResource(R.string.form_notes_label)) },
                    placeholder = { Text(stringResource(R.string.form_notes_placeholder)) },
                    isError = formState.noteTooLongError,
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                    ),
                    shape = RoundedCornerShape(14.dp),
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (formState.noteTooLongError) {
                                    stringResource(R.string.error_notes_too_long)
                                } else {
                                    ""
                                },
                                color = if (formState.noteTooLongError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f),
                            )
                            val noteLen = formState.cleanedNoteLength
                            Text(
                                text = stringResource(
                                    R.string.form_notes_counter,
                                    noteLen,
                                    DeadlineFilterAndSort.MAX_NOTE_LENGTH,
                                ),
                                color = if (noteLen > DeadlineFilterAndSort.MAX_NOTE_LENGTH) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.testTag("form_notes_counter"),
                            )
                        }
                    },
                )

                ExposedDropdownMenuBox(
                    expanded = recurrenceMenuExpanded,
                    onExpandedChange = { recurrenceMenuExpanded = it },
                ) {
                    OutlinedTextField(
                        value = stringResource(formState.ricorrenza.labelRes),
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("form_recurrence_dropdown"),
                        label = { Text(stringResource(R.string.form_recurrence_label)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = recurrenceMenuExpanded)
                        },
                        shape = RoundedCornerShape(14.dp),
                    )

                    ExposedDropdownMenu(
                        expanded = recurrenceMenuExpanded,
                        onDismissRequest = { recurrenceMenuExpanded = false },
                    ) {
                        Ricorrenza.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(stringResource(option.labelRes)) },
                                onClick = {
                                    onRicorrenzaChange(option)
                                    recurrenceMenuExpanded = false
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("form_recurrence_${option.serializedName}"),
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsNone,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.form_reminders_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PromemoriaConfig.ALLOWED_DAYS.forEach { days ->
                            val labelRes = when (days) {
                                30 -> R.string.reminder_30_days
                                7 -> R.string.reminder_7_days
                                1 -> R.string.reminder_1_day
                                else -> R.string.reminder_same_day
                            }
                            val selected = formState.promemoria.contains(days)
                            FilterChip(
                                selected = selected,
                                onClick = { onReminderToggle(days) },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("form_reminder_$days"),
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.EventAvailable,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.form_calendar_toggle_label),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Switch(
                                checked = formState.addToCalendar,
                                onCheckedChange = onCalendarToggle,
                                modifier = Modifier.testTag("form_calendar_switch"),
                            )
                        }

                        if (formState.addToCalendar) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val targetLabel = formState.selectedCalendar?.formattedLabel()
                                    ?: stringResource(R.string.form_calendar_not_selected)
                                Text(
                                    text = stringResource(R.string.form_calendar_target_label, targetLabel),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                        .testTag("form_calendar_target_name"),
                                )
                                TextButton(
                                    onClick = onChangeCalendarClick,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("form_calendar_change_button"),
                                ) {
                                    Text(stringResource(R.string.form_calendar_change_button))
                                }
                            }
                        }
                    }
                }

                if (formState.duplicateError) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("form_duplicate_error"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                            )
                            Text(
                                text = stringResource(R.string.error_duplicate_entry),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onSaveClick,
                    enabled = !formState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("form_save_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.form_save_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = onAttemptExit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("form_cancel_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.form_cancel_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = (formState.data ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val pickedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onDateChange(pickedDate)
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("date_picker_confirm"),
                ) {
                    Text(stringResource(R.string.date_picker_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.testTag("date_picker_cancel"),
                ) {
                    Text(stringResource(R.string.date_picker_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
