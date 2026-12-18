package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DeviceCalendar
import com.example.domain.ItalianDateFormatting
import com.example.domain.Scadenza
import com.example.ui.AppDialogState
import com.example.ui.CalendarPickerPurpose

@Composable
fun AppDialogs(
    dialogState: AppDialogState?,
    onDismiss: () -> Unit,
    onToggleDeleteCalendarCheckbox: (Boolean) -> Unit,
    onConfirmDelete: (Scadenza, Boolean) -> Unit,
    onConfirmDiscardChanges: () -> Unit,
    onCalendarSelected: (DeviceCalendar, CalendarPickerPurpose) -> Unit,
    onDismissCalendarPicker: (CalendarPickerPurpose) -> Unit,
    onConfirmCalendarSyncNotice: () -> Unit,
    onCancelCalendarSyncNotice: () -> Unit,
    onConfirmUnlinkCalendar: (Boolean) -> Unit,
    onOpenInCalendar: (AppDialogState.CalendarPermissionDenied) -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    when (dialogState) {
        null -> Unit

        is AppDialogState.ConfirmDelete -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        text = stringResource(
                            R.string.delete_confirm_title,
                            dialogState.scadenza.nome,
                        ),
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(text = stringResource(R.string.delete_confirm_message))
                        if (dialogState.scadenza.isLinkedToCalendar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Checkbox) {
                                        onToggleDeleteCalendarCheckbox(!dialogState.alsoDeleteCalendarEvent)
                                    }
                                    .padding(vertical = 4.dp)
                                    .testTag("delete_also_calendar_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = dialogState.alsoDeleteCalendarEvent,
                                    onCheckedChange = null,
                                )
                                Text(
                                    text = stringResource(R.string.delete_confirm_also_calendar),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onConfirmDelete(
                                dialogState.scadenza,
                                dialogState.alsoDeleteCalendarEvent,
                            )
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_delete_button"),
                    ) {
                        Text(stringResource(R.string.delete_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cancel_delete_button"),
                    ) {
                        Text(stringResource(R.string.delete_confirm_cancel))
                    }
                },
            )
        }

        AppDialogState.ConfirmDiscardChanges -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.unsaved_changes_title)) },
                text = { Text(stringResource(R.string.unsaved_changes_message)) },
                confirmButton = {
                    TextButton(
                        onClick = onConfirmDiscardChanges,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_discard_button"),
                    ) {
                        Text(stringResource(R.string.unsaved_changes_discard))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cancel_discard_button"),
                    ) {
                        Text(stringResource(R.string.unsaved_changes_stay))
                    }
                },
            )
        }

        is AppDialogState.ImportSummary -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.import_result_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.import_result_summary,
                            dialogState.importedCount,
                            dialogState.alreadyPresentCount,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("import_summary_ok_button"),
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }

        AppDialogState.ImportInvalidFormat -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.import_error_title)) },
                text = { Text(stringResource(R.string.import_error_invalid_format)) },
                confirmButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }

        AppDialogState.ImportUnreadable -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.import_error_title)) },
                text = { Text(stringResource(R.string.import_error_unreadable)) },
                confirmButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }

        AppDialogState.ExportError -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.export_error_title)) },
                text = { Text(stringResource(R.string.export_error_message)) },
                confirmButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }

        is AppDialogState.RenewDuplicateError -> {
            val formattedDate = ItalianDateFormatting.formatNumericDate(dialogState.conflictingDate)
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.renew_duplicate_title)) },
                text = { Text(stringResource(R.string.renew_duplicate_message, formattedDate)) },
                confirmButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }

        is AppDialogState.CalendarPicker -> {
            AlertDialog(
                onDismissRequest = { onDismissCalendarPicker(dialogState.purpose) },
                title = {
                    Text(
                        text = stringResource(
                            if (dialogState.savedCalendarMissing) {
                                R.string.calendar_missing_saved_title
                            } else {
                                R.string.calendar_picker_title
                            },
                        ),
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (dialogState.savedCalendarMissing) {
                            Text(
                                text = stringResource(R.string.calendar_missing_saved_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(
                                items = dialogState.calendars,
                                key = { it.id },
                            ) { calendar ->
                                val selected = calendar.id == dialogState.selectedCalendarId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.RadioButton) {
                                            onCalendarSelected(calendar, dialogState.purpose)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                        .testTag("calendar_option_${calendar.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = null,
                                    )
                                    val dotColor = if (calendar.color != 0) {
                                        Color(calendar.color)
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = calendar.displayName.ifBlank { calendar.accountName },
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (calendar.isGoogleAccount) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.calendar_picker_google_tag),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        if (calendar.accountName.isNotBlank()) {
                                            Text(
                                                text = calendar.accountName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { onDismissCalendarPicker(dialogState.purpose) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("calendar_picker_cancel_button"),
                    ) {
                        Text(stringResource(R.string.calendar_picker_cancel))
                    }
                },
            )
        }

        AppDialogState.NoWritableCalendars -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.calendar_none_available_title)) },
                text = { Text(stringResource(R.string.calendar_none_available_message)) },
                confirmButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }

        AppDialogState.CalendarSyncNotice -> {
            AlertDialog(
                onDismissRequest = onCancelCalendarSyncNotice,
                title = { Text(stringResource(R.string.calendar_sync_notice_title)) },
                text = { Text(stringResource(R.string.calendar_sync_notice_message)) },
                confirmButton = {
                    TextButton(
                        onClick = onConfirmCalendarSyncNotice,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("calendar_sync_notice_continue"),
                    ) {
                        Text(stringResource(R.string.calendar_sync_notice_continue))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onCancelCalendarSyncNotice,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("calendar_sync_notice_cancel"),
                    ) {
                        Text(stringResource(R.string.calendar_sync_notice_cancel))
                    }
                },
            )
        }

        AppDialogState.ConfirmUnlinkCalendarDelete -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.calendar_unlink_confirm_title)) },
                text = { Text(stringResource(R.string.calendar_unlink_confirm_message)) },
                confirmButton = {
                    TextButton(
                        onClick = { onConfirmUnlinkCalendar(true) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("calendar_unlink_delete_button"),
                    ) {
                        Text(stringResource(R.string.calendar_unlink_confirm_delete))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { onConfirmUnlinkCalendar(false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("calendar_unlink_keep_button"),
                    ) {
                        Text(stringResource(R.string.calendar_unlink_confirm_keep))
                    }
                },
            )
        }

        is AppDialogState.CalendarPermissionDenied -> {
            val messageRes = when {
                dialogState.savedInApp -> R.string.calendar_permission_denied_saved_message
                dialogState.allowOpenInCalendar -> R.string.calendar_permission_denied_form_message
                else -> R.string.calendar_permission_denied_settings_only_message
            }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.calendar_permission_denied_title)) },
                text = { Text(stringResource(messageRes)) },
                confirmButton = {
                    if (dialogState.allowOpenInCalendar) {
                        TextButton(
                            onClick = { onOpenInCalendar(dialogState) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("calendar_permission_open_calendar_button"),
                        ) {
                            Text(stringResource(R.string.calendar_action_open_calendar))
                        }
                    } else {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenAppSettings()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("calendar_permission_settings_button"),
                        ) {
                            Text(stringResource(R.string.calendar_action_settings))
                        }
                    }
                },
                dismissButton = {
                    if (dialogState.allowOpenInCalendar) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenAppSettings()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("calendar_permission_settings_button"),
                        ) {
                            Text(stringResource(R.string.calendar_action_settings))
                        }
                    } else {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.dialog_ok))
                        }
                    }
                },
            )
        }

        is AppDialogState.CalendarOperationFailed -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.calendar_operation_failed_title)) },
                text = {
                    Text(
                        stringResource(
                            if (dialogState.isDelete) {
                                R.string.calendar_delete_failed_message
                            } else {
                                R.string.calendar_operation_failed_message
                            },
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }
    }
}
