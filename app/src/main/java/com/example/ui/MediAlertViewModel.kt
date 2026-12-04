package com.example.ui

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmPlaybackService
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.DaysOfWeek
import com.example.data.local.MedicationAlarmWithSchedules
import com.example.data.local.ScheduleTime
import com.example.data.repository.MedicationAlarmRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

enum class MediAlertTab {
    ALARMS,
    HISTORY
}

enum class HistoryFilter {
    ALL,
    TAKEN,
    ALARMS
}

data class AlarmEditorState(
    val editingAlarmId: Long? = null,
    val medicationName: String = "",
    val notes: String = "",
    val daysOfWeekMask: Int = DaysOfWeek.ALL_DAYS_MASK,
    val selectedTimes: List<ScheduleTime> = emptyList(),
    val visualEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val flashlightEnabled: Boolean = false,
    val showNameError: Boolean = false,
    val showDaysError: Boolean = false,
    val showTimesError: Boolean = false,
    val duplicateTimeNotice: Boolean = false
)

data class MediAlertUiState(
    val selectedTab: MediAlertTab = MediAlertTab.ALARMS,
    val alarms: List<MedicationAlarmWithSchedules> = emptyList(),
    val history: List<AlarmHistoryEntity> = emptyList(),
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val isLoading: Boolean = true,
    val isEditorOpen: Boolean = false,
    val editor: AlarmEditorState = AlarmEditorState(),
    val alarmPendingDeletion: MedicationAlarmWithSchedules? = null,
    val showClearHistoryDialog: Boolean = false
) {
    val activeAlarmCount: Int
        get() = alarms.count { it.alarm.isEnabled }

    val activeScheduleProcessCount: Int
        get() = alarms.filter { it.alarm.isEnabled }.sumOf { it.schedules.size }

    val confirmedDosesCount: Int
        get() = history.count { it.status == AlarmHistoryEntity.STATUS_TAKEN }

    val triggeredAlarmsCount: Int
        get() = history.count { it.status == AlarmHistoryEntity.STATUS_TRIGGERED }

    val filteredHistory: List<AlarmHistoryEntity>
        get() = when (historyFilter) {
            HistoryFilter.ALL -> history
            HistoryFilter.TAKEN -> history.filter { it.status == AlarmHistoryEntity.STATUS_TAKEN }
            HistoryFilter.ALARMS -> history.filter { it.status != AlarmHistoryEntity.STATUS_TAKEN }
        }
}

private data class ScreenControlsState(
    val selectedTab: MediAlertTab = MediAlertTab.ALARMS,
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val isEditorOpen: Boolean = false,
    val editor: AlarmEditorState = AlarmEditorState(),
    val alarmPendingDeletion: MedicationAlarmWithSchedules? = null,
    val showClearHistoryDialog: Boolean = false
)

class MediAlertViewModel(
    private val repository: MedicationAlarmRepository
) : ViewModel() {

    private val _controls = MutableStateFlow(ScreenControlsState())

    val uiState: StateFlow<MediAlertUiState> = combine(
        repository.allAlarms,
        repository.allHistory,
        _controls
    ) { alarms, history, controls ->
        MediAlertUiState(
            selectedTab = controls.selectedTab,
            alarms = alarms,
            history = history,
            historyFilter = controls.historyFilter,
            isLoading = false,
            isEditorOpen = controls.isEditorOpen,
            editor = controls.editor,
            alarmPendingDeletion = controls.alarmPendingDeletion,
            showClearHistoryDialog = controls.showClearHistoryDialog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MediAlertUiState(isLoading = true)
    )

    fun selectTab(tab: MediAlertTab) {
        _controls.update { it.copy(selectedTab = tab) }
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        _controls.update { it.copy(historyFilter = filter) }
    }

    fun openNewAlarmEditor() {
        val now = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
        }
        val defaultTime = ScheduleTime(
            hour = now.get(Calendar.HOUR_OF_DAY),
            minute = now.get(Calendar.MINUTE)
        )
        _controls.update {
            it.copy(
                isEditorOpen = true,
                editor = AlarmEditorState(
                    editingAlarmId = null,
                    medicationName = "",
                    notes = "",
                    daysOfWeekMask = DaysOfWeek.ALL_DAYS_MASK,
                    selectedTimes = listOf(defaultTime),
                    visualEnabled = true,
                    soundEnabled = true,
                    vibrationEnabled = true,
                    flashlightEnabled = false
                )
            )
        }
    }

    fun openEditAlarmEditor(item: MedicationAlarmWithSchedules) {
        _controls.update {
            it.copy(
                isEditorOpen = true,
                editor = AlarmEditorState(
                    editingAlarmId = item.alarm.id,
                    medicationName = item.alarm.medicationName,
                    notes = item.alarm.notes,
                    daysOfWeekMask = item.alarm.daysOfWeekMask.let { mask ->
                        if (mask == 0) DaysOfWeek.ALL_DAYS_MASK else mask
                    },
                    selectedTimes = item.sortedSchedules.map { s -> ScheduleTime(s.hour, s.minute) },
                    visualEnabled = true,
                    soundEnabled = item.alarm.soundEnabled,
                    vibrationEnabled = item.alarm.vibrationEnabled,
                    flashlightEnabled = item.alarm.flashlightEnabled
                )
            )
        }
    }

    fun closeEditor() {
        _controls.update { it.copy(isEditorOpen = false) }
    }

    fun updateMedicationName(value: String) {
        _controls.update { state ->
            state.copy(
                editor = state.editor.copy(
                    medicationName = value,
                    showNameError = false
                )
            )
        }
    }

    fun updateNotes(value: String) {
        _controls.update { state ->
            state.copy(editor = state.editor.copy(notes = value))
        }
    }

    fun toggleDayOfWeek(dayBit: Int) {
        _controls.update { state ->
            val updatedMask = DaysOfWeek.toggle(state.editor.daysOfWeekMask, dayBit)
            state.copy(
                editor = state.editor.copy(
                    daysOfWeekMask = updatedMask,
                    showDaysError = updatedMask == 0
                )
            )
        }
    }

    fun selectAllDays() {
        _controls.update { state ->
            state.copy(
                editor = state.editor.copy(
                    daysOfWeekMask = DaysOfWeek.ALL_DAYS_MASK,
                    showDaysError = false
                )
            )
        }
    }

    fun addScheduleTime(hour: Int, minute: Int) {
        val newTime = ScheduleTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        _controls.update { state ->
            val ed = state.editor
            val updatedEditor = if (ed.selectedTimes.contains(newTime)) {
                ed.copy(duplicateTimeNotice = true)
            } else {
                ed.copy(
                    selectedTimes = (ed.selectedTimes + newTime).sorted(),
                    showTimesError = false,
                    duplicateTimeNotice = false
                )
            }
            state.copy(editor = updatedEditor)
        }
    }

    fun removeScheduleTime(time: ScheduleTime) {
        _controls.update { state ->
            state.copy(
                editor = state.editor.copy(
                    selectedTimes = state.editor.selectedTimes.filterNot { it == time },
                    duplicateTimeNotice = false
                )
            )
        }
    }

    fun toggleSound(enabled: Boolean) {
        _controls.update { state ->
            state.copy(editor = state.editor.copy(soundEnabled = enabled))
        }
    }

    fun toggleVibration(enabled: Boolean) {
        _controls.update { state ->
            state.copy(editor = state.editor.copy(vibrationEnabled = enabled))
        }
    }

    fun toggleFlashlight(enabled: Boolean) {
        _controls.update { state ->
            state.copy(editor = state.editor.copy(flashlightEnabled = enabled))
        }
    }

    fun saveAlarm() {
        val state = _controls.value.editor
        val nameValid = state.medicationName.trim().isNotEmpty()
        val daysValid = state.daysOfWeekMask != 0
        val timesValid = state.selectedTimes.isNotEmpty()

        if (!nameValid || !daysValid || !timesValid) {
            _controls.update { current ->
                current.copy(
                    editor = current.editor.copy(
                        showNameError = !nameValid,
                        showDaysError = !daysValid,
                        showTimesError = !timesValid
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            repository.saveAlarm(
                existingAlarmId = state.editingAlarmId,
                medicationName = state.medicationName,
                notes = state.notes,
                daysOfWeekMask = state.daysOfWeekMask,
                times = state.selectedTimes,
                soundEnabled = state.soundEnabled,
                vibrationEnabled = state.vibrationEnabled,
                flashlightEnabled = state.flashlightEnabled
            )
            _controls.update { it.copy(isEditorOpen = false) }
        }
    }

    fun toggleAlarmEnabled(alarmId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAlarm(alarmId, enabled)
        }
    }

    fun requestDeleteAlarm(item: MedicationAlarmWithSchedules) {
        _controls.update { it.copy(alarmPendingDeletion = item) }
    }

    fun cancelDeleteAlarm() {
        _controls.update { it.copy(alarmPendingDeletion = null) }
    }

    fun confirmDeleteAlarm() {
        val target = _controls.value.alarmPendingDeletion ?: return
        _controls.update { it.copy(alarmPendingDeletion = null) }
        viewModelScope.launch {
            repository.deleteAlarm(target.alarm.id)
        }
    }

    fun confirmDoseManually(item: MedicationAlarmWithSchedules) {
        viewModelScope.launch {
            repository.confirmDoseManually(item)
        }
    }

    fun requestClearHistory() {
        _controls.update { it.copy(showClearHistoryDialog = true) }
    }

    fun cancelClearHistory() {
        _controls.update { it.copy(showClearHistoryDialog = false) }
    }

    fun confirmClearHistory() {
        _controls.update { it.copy(showClearHistoryDialog = false) }
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun triggerTestAlert(context: Context, item: MedicationAlarmWithSchedules) {
        val now = Calendar.getInstance()
        val currentTime = String.format(
            Locale.US,
            "%02d:%02d",
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE)
        )
        val serviceIntent = AlarmPlaybackService.createStartIntent(
            context = context,
            alarmId = item.alarm.id,
            medicationName = item.alarm.medicationName,
            notes = item.alarm.notes,
            scheduledTime = item.sortedSchedules.firstOrNull()?.formattedTime() ?: currentTime,
            soundEnabled = item.alarm.soundEnabled,
            vibrationEnabled = item.alarm.vibrationEnabled,
            flashlightEnabled = item.alarm.flashlightEnabled
        )
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    class Factory(
        private val repository: MedicationAlarmRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MediAlertViewModel(repository) as T
        }
    }
}
