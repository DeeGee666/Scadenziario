package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.DeviceCalendarRepository
import com.example.domain.ItalianDateFormatting
import com.example.ui.AppDialogState
import com.example.ui.ScadenzeViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AppDialogs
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
    val listState = rememberLazyListState()
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onNotificationPermissionResult(granted)
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.READ_CALENDAR] == true &&
            permissions[Manifest.permission.WRITE_CALENDAR] == true
        viewModel.onCalendarPermissionsResult(granted)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
        viewModel.refreshNotificationPermission()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                UiEvent.ShowSavedSnackbar -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.snackbar_saved),
                        duration = SnackbarDuration.Short,
                    )
                }
                UiEvent.ShowDeletedSnackbar -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.snackbar_deleted),
                        duration = SnackbarDuration.Short,
                    )
                }
                is UiEvent.ShowExportSuccess -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.export_success, event.count),
                        duration = SnackbarDuration.Short,
                    )
                }
                is UiEvent.ShowRenewedSnackbar -> {
                    val formattedNewDate = ItalianDateFormatting.formatNumericDate(event.newDate)
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.snackbar_renewed, formattedNewDate),
                        actionLabel = context.getString(R.string.snackbar_undo),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoRenewal(event.previous)
                    }
                }
                UiEvent.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                UiEvent.RequestCalendarPermissions -> {
                    calendarPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_CALENDAR,
                            Manifest.permission.WRITE_CALENDAR,
                        ),
                    )
                }
                UiEvent.ShowNoCalendarAppError -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.calendar_no_app_error),
                        duration = SnackbarDuration.Short,
                    )
                }
            }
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
        targetState = formState,
        contentKey = { it != null },
        transitionSpec = {
            val animatorScale = try {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                )
            } catch (_: Exception) {
                1f
            }
            if (animatorScale == 0f) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val animSpec = tween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = 200,
                    easing = FastOutSlowInEasing,
                )
                if (targetState != null) {
                    (slideInHorizontally(animationSpec = animSpec) { fullWidth -> fullWidth }
                        togetherWith slideOutHorizontally(animationSpec = animSpec) { 0 })
                        .apply { targetContentZIndex = 1f }
                } else {
                    (slideInHorizontally(animationSpec = animSpec) { 0 }
                        togetherWith slideOutHorizontally(animationSpec = animSpec) { fullWidth -> fullWidth })
                        .apply { targetContentZIndex = -1f }
                }
            }
        },
        label = "screen_transition",
    ) { currentForm ->
        if (currentForm != null) {
            ScadenzaFormScreen(
                formState = currentForm,
                onNameChange = viewModel::onFormNameChange,
                onCategoryChange = viewModel::onFormCategoryChange,
                onDateChange = viewModel::onFormDateChange,
                onNoteChange = viewModel::onFormNoteChange,
                onRicorrenzaChange = viewModel::onFormRicorrenzaChange,
                onReminderToggle = viewModel::onFormReminderToggle,
                onCalendarToggle = viewModel::onFormCalendarToggle,
                onChangeCalendarClick = viewModel::onChangeCalendarInFormClick,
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
                onMarkRenewed = viewModel::markAsRenewed,
                onDeleteRequest = viewModel::requestDelete,
                onExportClick = {
                    exportLauncher.launch(viewModel.suggestedExportFilename())
                },
                onImportClick = {
                    importLauncher.launch(
                        arrayOf("application/json", "text/plain", "application/octet-stream"),
                    )
                },
                onDefaultCalendarClick = viewModel::onOpenDefaultCalendarMenu,
                onOpenNotificationSettings = { openAppNotificationSettings(context) },
                onDismissNotificationBanner = viewModel::dismissNotificationBanner,
                listState = listState,
            )
        }
    }

    AppDialogs(
        dialogState = dialogState,
        onDismiss = viewModel::dismissDialog,
        onToggleDeleteCalendarCheckbox = viewModel::onToggleDeleteCalendarCheckbox,
        onConfirmDelete = viewModel::confirmDelete,
        onConfirmDiscardChanges = viewModel::confirmDiscardFormChanges,
        onCalendarSelected = viewModel::onCalendarSelected,
        onDismissCalendarPicker = viewModel::onDismissCalendarPicker,
        onConfirmCalendarSyncNotice = viewModel::onConfirmCalendarSyncNotice,
        onCancelCalendarSyncNotice = viewModel::onCancelCalendarSyncNotice,
        onConfirmUnlinkCalendar = viewModel::onConfirmUnlinkCalendar,
        onOpenInCalendar = { denied ->
            viewModel.dismissDialog()
            openExternalCalendarInsert(
                context = context,
                denied = denied,
                onMissingApp = viewModel::notifyNoCalendarAppFound,
            )
        },
        onOpenAppSettings = { openAppDetailsSettings(context) },
    )
}

private fun openExternalCalendarInsert(
    context: Context,
    denied: AppDialogState.CalendarPermissionDenied,
    onMissingApp: () -> Unit,
) {
    val categoryLabel = context.getString(denied.category.labelRes)
    val intent = DeviceCalendarRepository.buildActionInsertIntent(
        rawName = denied.rawName,
        date = denied.date,
        categoryLabel = categoryLabel,
        rawNote = denied.rawNote,
        ricorrenza = denied.ricorrenza,
    )
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onMissingApp()
    }
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        // Ignore if settings cannot be opened on restricted device.
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppDetailsSettings(context)
    }
}
