package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.DaysOfWeek
import com.example.data.local.MedicationAlarmWithSchedules
import com.example.data.local.ScheduleTime
import com.example.ui.components.AlarmEditorSheet
import com.example.ui.components.HistorySection

@Composable
fun MediAlertScreen(
    uiState: MediAlertUiState,
    needsNotificationPermission: Boolean,
    needsExactAlarmPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onSelectTab: (MediAlertTab) -> Unit,
    onSelectHistoryFilter: (HistoryFilter) -> Unit,
    onRequestClearHistory: () -> Unit,
    onConfirmClearHistory: () -> Unit,
    onCancelClearHistory: () -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (MedicationAlarmWithSchedules) -> Unit,
    onToggleAlarm: (Long, Boolean) -> Unit,
    onDeleteRequest: (MedicationAlarmWithSchedules) -> Unit,
    onTestAlarm: (MedicationAlarmWithSchedules) -> Unit,
    onConfirmDose: (MedicationAlarmWithSchedules) -> Unit,
    onDismissEditor: () -> Unit,
    onEditorNameChange: (String) -> Unit,
    onEditorNotesChange: (String) -> Unit,
    onEditorToggleDay: (Int) -> Unit,
    onEditorSelectAllDays: () -> Unit,
    onEditorAddTime: (Int, Int) -> Unit,
    onEditorRemoveTime: (ScheduleTime) -> Unit,
    onEditorToggleSound: (Boolean) -> Unit,
    onEditorToggleVibration: (Boolean) -> Unit,
    onEditorToggleFlashlight: (Boolean) -> Unit,
    onEditorSave: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (uiState.selectedTab == MediAlertTab.ALARMS) {
                FloatingActionButton(
                    onClick = onAddClick,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .size(64.dp)
                        .testTag("add_alarm_fab"),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add_alarm_cd),
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                MediAlertHeader(
                    activeAlarms = uiState.activeAlarmCount,
                    activeSchedules = uiState.activeScheduleProcessCount,
                    selectedTab = uiState.selectedTab,
                    historyCount = uiState.history.size,
                    onSelectTab = onSelectTab
                )

                if (uiState.selectedTab == MediAlertTab.ALARMS) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 18.dp,
                            bottom = 112.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (needsNotificationPermission) {
                            item(key = "perm_notifications") {
                                PermissionNoticeCard(
                                    title = stringResource(R.string.permission_notifications_title),
                                    description = stringResource(R.string.permission_notifications_desc),
                                    actionLabel = stringResource(R.string.permission_grant_button),
                                    onActionClick = onRequestNotificationPermission,
                                    testTag = "grant_notifications_button"
                                )
                            }
                        }

                        if (needsExactAlarmPermission) {
                            item(key = "perm_exact_alarm") {
                                PermissionNoticeCard(
                                    title = stringResource(R.string.permission_exact_alarm_title),
                                    description = stringResource(R.string.permission_exact_alarm_desc),
                                    actionLabel = stringResource(R.string.permission_open_settings),
                                    onActionClick = onOpenExactAlarmSettings,
                                    testTag = "open_exact_alarm_settings_button"
                                )
                            }
                        }

                        if (!uiState.isLoading && uiState.alarms.isEmpty()) {
                            item(key = "empty_state") {
                                EmptyAlarmsState(onAddClick = onAddClick)
                            }
                        } else {
                            items(
                                items = uiState.alarms,
                                key = { it.alarm.id }
                            ) { item ->
                                MedicationAlarmCard(
                                    item = item,
                                    onEdit = { onEditClick(item) },
                                    onToggle = { enabled -> onToggleAlarm(item.alarm.id, enabled) },
                                    onDelete = { onDeleteRequest(item) },
                                    onTest = { onTestAlarm(item) },
                                    onConfirmDose = { onConfirmDose(item) }
                                )
                            }
                        }
                    }
                } else {
                    HistorySection(
                        allCount = uiState.history.size,
                        confirmedDosesCount = uiState.confirmedDosesCount,
                        triggeredAlarmsCount = uiState.triggeredAlarmsCount,
                        selectedFilter = uiState.historyFilter,
                        items = uiState.filteredHistory,
                        onSelectFilter = onSelectHistoryFilter,
                        onRequestClearHistory = onRequestClearHistory
                    )
                }
            }
        }
    }

    if (uiState.isEditorOpen) {
        AlarmEditorSheet(
            state = uiState.editor,
            onDismiss = onDismissEditor,
            onNameChange = onEditorNameChange,
            onNotesChange = onEditorNotesChange,
            onToggleDay = onEditorToggleDay,
            onSelectAllDays = onEditorSelectAllDays,
            onAddTime = onEditorAddTime,
            onRemoveTime = onEditorRemoveTime,
            onToggleSound = onEditorToggleSound,
            onToggleVibration = onEditorToggleVibration,
            onToggleFlashlight = onEditorToggleFlashlight,
            onSave = onEditorSave
        )
    }

    uiState.alarmPendingDeletion?.let { target ->
        AlertDialog(
            onDismissRequest = onCancelDelete,
            title = {
                Text(
                    text = stringResource(R.string.delete_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.delete_dialog_message, target.alarm.medicationName),
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(stringResource(R.string.delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDelete) {
                    Text(stringResource(R.string.cancel_button))
                }
            }
        )
    }

    if (uiState.showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = onCancelClearHistory,
            title = {
                Text(
                    text = stringResource(R.string.history_clear_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.history_clear_dialog_message),
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmClearHistory,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(stringResource(R.string.history_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelClearHistory) {
                    Text(stringResource(R.string.cancel_button))
                }
            }
        )
    }
}

@Composable
private fun MediAlertHeader(
    activeAlarms: Int,
    activeSchedules: Int,
    selectedTab: MediAlertTab,
    historyCount: Int,
    onSelectTab: (MediAlertTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Medication,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (activeSchedules > 0) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.5f)
                                },
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = if (activeSchedules > 0) {
                            stringResource(R.string.active_alarms_summary, activeAlarms, activeSchedules)
                        } else {
                            stringResource(R.string.no_active_alarms_summary)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            // Segmented switcher: Alarmas | Historial
            Surface(
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HeaderTabButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Alarm,
                        label = stringResource(R.string.tab_alarms),
                        selected = selectedTab == MediAlertTab.ALARMS,
                        onClick = { onSelectTab(MediAlertTab.ALARMS) },
                        testTag = "tab_alarms"
                    )
                    HeaderTabButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.History,
                        label = if (historyCount > 0) {
                            "${stringResource(R.string.tab_history)} ($historyCount)"
                        } else {
                            stringResource(R.string.tab_history)
                        },
                        selected = selectedTab == MediAlertTab.HISTORY,
                        onClick = { onSelectTab(MediAlertTab.HISTORY) },
                        testTag = "tab_history"
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderTabButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        Color.Transparent
    }
    val fgColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
    }

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicationAlarmCard(
    item: MedicationAlarmWithSchedules,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
    onConfirmDose: () -> Unit
) {
    val isEnabled = item.alarm.isEnabled
    val nextSummary = if (isEnabled) {
        AlarmScheduler.formatNextTriggerSummary(
            schedules = item.sortedSchedules,
            daysOfWeekMask = item.alarm.daysOfWeekMask
        )
    } else {
        null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onEdit)
            .testTag("alarm_card_${item.alarm.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isEnabled) 2.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Medication title & active switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = item.alarm.medicationName,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    color = if (isEnabled) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = if (nextSummary != null) {
                                stringResource(R.string.next_trigger_label, nextSummary)
                            } else {
                                stringResource(R.string.status_paused)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isEnabled) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("alarm_toggle_${item.alarm.id}")
                )
            }

            // Medication notes (when provided)
            if (item.alarm.notes.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = item.alarm.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Days of the week summary row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = if (isEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = DaysOfWeek.formatSummary(item.alarm.daysOfWeekMask),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Scheduled times in 24h monospace pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item.sortedSchedules.forEach { schedule ->
                    Surface(
                        color = if (isEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (isEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = schedule.formattedTime(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            // Active alert modality chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AlertTypeMiniChip(
                    icon = Icons.Rounded.Visibility,
                    label = stringResource(R.string.badge_visual),
                    active = isEnabled
                )
                if (item.alarm.soundEnabled) {
                    AlertTypeMiniChip(
                        icon = Icons.Rounded.VolumeUp,
                        label = stringResource(R.string.badge_sound),
                        active = isEnabled
                    )
                }
                if (item.alarm.vibrationEnabled) {
                    AlertTypeMiniChip(
                        icon = Icons.Rounded.Vibration,
                        label = stringResource(R.string.badge_vibration),
                        active = isEnabled
                    )
                }
                if (item.alarm.flashlightEnabled) {
                    AlertTypeMiniChip(
                        icon = Icons.Rounded.FlashlightOn,
                        label = stringResource(R.string.badge_flashlight),
                        active = isEnabled
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Card footer actions: confirm dose, test alert & delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = onConfirmDose,
                        modifier = Modifier.testTag("confirm_dose_${item.alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.confirm_dose_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    TextButton(
                        onClick = onTest,
                        modifier = Modifier.testTag("test_alarm_${item.alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(2.dp))
                        Text(
                            text = stringResource(R.string.test_alarm_button),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_alarm_${item.alarm.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_alarm_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertTypeMiniChip(
    icon: ImageVector,
    label: String,
    active: Boolean
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (active) 0.75f else 0.4f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionNoticeCard(
    title: String,
    description: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    testTag: String
) {
    AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
                TextButton(
                    onClick = onActionClick,
                    modifier = Modifier.testTag(testTag)
                ) {
                    Text(
                        text = actionLabel,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAlarmsState(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 56.dp, bottom = 32.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Alarm,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
        }
        Text(
            text = stringResource(R.string.empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.empty_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = onAddClick,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("empty_add_alarm_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(text = stringResource(R.string.sheet_title_new))
        }
    }
}
