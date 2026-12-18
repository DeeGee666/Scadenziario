package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppDialogState
import com.example.ui.ScadenzeViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.MainScreen
import com.example.ui.screens.ScadenzaFormScreen
import com.example.ui.theme.ScadenzeDiCasaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScadenzeDiCasaTheme {
                ScadenzeDiCasaApp()
            }
        }
    }
}

@Composable
fun ScadenzeDiCasaApp(
    viewModel: ScadenzeViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val dialogState by viewModel.dialogState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                UiEvent.ShowSavedSnackbar -> context.getString(R.string.snackbar_saved)
                UiEvent.ShowDeletedSnackbar -> context.getString(R.string.snackbar_deleted)
                is UiEvent.ShowExportSuccess -> context.getString(R.string.export_success, event.count)
            }
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportToUri(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importFromUri(uri)
        }
    }

    AnimatedContent(
        targetState = formState != null,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screen_transition",
    ) { isFormOpen ->
        val currentForm = formState
        if (isFormOpen && currentForm != null) {
            ScadenzaFormScreen(
                formState = currentForm,
                onNameChange = viewModel::onFormNameChange,
                onCategoryChange = viewModel::onFormCategoryChange,
                onDateChange = viewModel::onFormDateChange,
                onSaveClick = viewModel::saveForm,
                onAttemptExit = viewModel::onFormAttemptExit,
            )
        } else {
            MainScreen(
                uiState = uiState,
                snackbarHostState = snackbarHostState,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onCategoryFilterChange = viewModel::onCategoryFilterChange,
                onAddClick = viewModel::openAddForm,
                onEditClick = viewModel::openEditForm,
                onDeleteRequest = viewModel::requestDelete,
                onExportClick = {
                    exportLauncher.launch(viewModel.suggestedExportFilename())
                },
                onImportClick = {
                    importLauncher.launch(
                        arrayOf("application/json", "text/plain", "application/octet-stream"),
                    )
                },
            )
        }
    }

    AppDialogs(
        dialogState = dialogState,
        onDismiss = viewModel::dismissDialog,
        onConfirmDelete = viewModel::confirmDelete,
        onConfirmDiscardChanges = viewModel::confirmDiscardFormChanges,
    )
}

@Composable
private fun AppDialogs(
    dialogState: AppDialogState?,
    onDismiss: () -> Unit,
    onConfirmDelete: (com.example.domain.Scadenza) -> Unit,
    onConfirmDiscardChanges: () -> Unit,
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
                    Text(text = stringResource(R.string.delete_confirm_message))
                },
                confirmButton = {
                    TextButton(
                        onClick = { onConfirmDelete(dialogState.scadenza) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier.testTag("confirm_delete_button"),
                    ) {
                        Text(stringResource(R.string.delete_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("cancel_delete_button"),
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
                        modifier = Modifier.testTag("confirm_discard_button"),
                    ) {
                        Text(stringResource(R.string.unsaved_changes_discard))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("cancel_discard_button"),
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
                        modifier = Modifier.testTag("import_summary_ok_button"),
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
                    TextButton(onClick = onDismiss) {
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
                    TextButton(onClick = onDismiss) {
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
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.dialog_ok))
                    }
                },
            )
        }
    }
}
