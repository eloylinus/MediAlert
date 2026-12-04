package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MediAlertScreen
import com.example.ui.MediAlertViewModel
import com.example.ui.theme.MediAlertTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MediAlertViewModel by viewModels {
        val app = application as MediAlertApplication
        MediAlertViewModel.Factory(app.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MediAlertTheme {
                val app = application as MediAlertApplication
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                var hasNotificationPermission by remember {
                    mutableStateOf(checkNotificationPermission())
                }
                var hasExactAlarmPermission by remember {
                    mutableStateOf(app.alarmScheduler.canScheduleExactAlarms())
                }

                val notificationLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasNotificationPermission = granted || checkNotificationPermission()
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasNotificationPermission = checkNotificationPermission()
                            hasExactAlarmPermission = app.alarmScheduler.canScheduleExactAlarms()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                MediAlertScreen(
                    uiState = uiState,
                    needsNotificationPermission = !hasNotificationPermission,
                    needsExactAlarmPermission = !hasExactAlarmPermission,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenExactAlarmSettings = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val settingsIntent = Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:$packageName")
                            )
                            startActivity(settingsIntent)
                        }
                    },
                    onSelectTab = viewModel::selectTab,
                    onSelectHistoryFilter = viewModel::selectHistoryFilter,
                    onRequestClearHistory = viewModel::requestClearHistory,
                    onConfirmClearHistory = viewModel::confirmClearHistory,
                    onCancelClearHistory = viewModel::cancelClearHistory,
                    onAddClick = viewModel::openNewAlarmEditor,
                    onEditClick = viewModel::openEditAlarmEditor,
                    onToggleAlarm = viewModel::toggleAlarmEnabled,
                    onDeleteRequest = viewModel::requestDeleteAlarm,
                    onTestAlarm = { item -> viewModel.triggerTestAlert(this, item) },
                    onConfirmDose = { item ->
                        viewModel.confirmDoseManually(item)
                        Toast.makeText(
                            this,
                            getString(R.string.dose_confirmed_toast),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onDismissEditor = viewModel::closeEditor,
                    onEditorNameChange = viewModel::updateMedicationName,
                    onEditorNotesChange = viewModel::updateNotes,
                    onEditorToggleDay = viewModel::toggleDayOfWeek,
                    onEditorSelectAllDays = viewModel::selectAllDays,
                    onEditorAddTime = viewModel::addScheduleTime,
                    onEditorRemoveTime = viewModel::removeScheduleTime,
                    onEditorToggleSound = viewModel::toggleSound,
                    onEditorToggleVibration = viewModel::toggleVibration,
                    onEditorToggleFlashlight = viewModel::toggleFlashlight,
                    onEditorSave = viewModel::saveAlarm,
                    onConfirmDelete = viewModel::confirmDeleteAlarm,
                    onCancelDelete = viewModel::cancelDeleteAlarm
                )
            }
        }
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
