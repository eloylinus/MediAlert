package com.example.data.repository

import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmHistoryDao
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.DaysOfWeek
import com.example.data.local.MedicationAlarmDao
import com.example.data.local.MedicationAlarmEntity
import com.example.data.local.MedicationAlarmWithSchedules
import com.example.data.local.ScheduleTime
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.Locale

class MedicationAlarmRepository(
    private val dao: MedicationAlarmDao,
    private val historyDao: AlarmHistoryDao,
    private val scheduler: AlarmScheduler
) {
    val allAlarms: Flow<List<MedicationAlarmWithSchedules>> = dao.observeAllAlarms()
    val allHistory: Flow<List<AlarmHistoryEntity>> = historyDao.observeAllHistory()

    suspend fun saveAlarm(
        existingAlarmId: Long?,
        medicationName: String,
        notes: String,
        daysOfWeekMask: Int,
        times: List<ScheduleTime>,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        flashlightEnabled: Boolean
    ): MedicationAlarmWithSchedules {
        if (existingAlarmId != null && existingAlarmId > 0L) {
            val previousSchedules = dao.getSchedulesForAlarm(existingAlarmId)
            scheduler.cancelSchedules(previousSchedules)
        }

        val existing = existingAlarmId?.let { dao.getAlarmWithSchedules(it)?.alarm }
        val normalizedMask = if (daysOfWeekMask == 0) DaysOfWeek.ALL_DAYS_MASK else daysOfWeekMask
        val entity = MedicationAlarmEntity(
            id = existingAlarmId ?: 0L,
            medicationName = medicationName.trim(),
            notes = notes.trim(),
            daysOfWeekMask = normalizedMask,
            isEnabled = existing?.isEnabled ?: true,
            visualEnabled = true,
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            flashlightEnabled = flashlightEnabled,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        val saved = dao.saveAlarmWithSchedules(entity, times)
        if (saved.alarm.isEnabled) {
            scheduler.scheduleAlarm(saved)
        }
        return saved
    }

    suspend fun toggleAlarm(alarmId: Long, enabled: Boolean) {
        dao.setAlarmEnabled(alarmId, enabled)
        val updated = dao.getAlarmWithSchedules(alarmId) ?: return
        if (enabled) {
            scheduler.scheduleAlarm(updated)
        } else {
            scheduler.cancelSchedules(updated.schedules)
        }
    }

    suspend fun deleteAlarm(alarmId: Long) {
        val schedules = dao.getSchedulesForAlarm(alarmId)
        scheduler.cancelSchedules(schedules)
        dao.deleteAlarmById(alarmId)
    }

    suspend fun rescheduleAllEnabledAlarms() {
        val enabledAlarms = dao.getAllEnabledAlarms()
        enabledAlarms.forEach { item ->
            scheduler.scheduleAlarm(item)
        }
    }

    suspend fun recordHistoryEvent(
        alarmId: Long,
        medicationName: String,
        notes: String,
        scheduledTime: String,
        status: String
    ) {
        historyDao.insertEvent(
            AlarmHistoryEntity(
                alarmId = alarmId,
                medicationName = medicationName.trim().ifBlank { "Medicamento" },
                notes = notes.trim(),
                scheduledTime = scheduledTime.ifBlank { currentFormattedTime() },
                status = status,
                eventTimestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun confirmDoseManually(item: MedicationAlarmWithSchedules) {
        val now = Calendar.getInstance()
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val closestSchedule = item.sortedSchedules.minByOrNull { schedule ->
            val schedMinutes = schedule.hour * 60 + schedule.minute
            kotlin.math.abs(schedMinutes - nowMinutes)
        }
        recordHistoryEvent(
            alarmId = item.alarm.id,
            medicationName = item.alarm.medicationName,
            notes = item.alarm.notes,
            scheduledTime = closestSchedule?.formattedTime() ?: currentFormattedTime(),
            status = AlarmHistoryEntity.STATUS_TAKEN
        )
    }

    suspend fun clearHistory() {
        historyDao.clearAllHistory()
    }

    private fun currentFormattedTime(): String {
        val now = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%02d:%02d",
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE)
        )
    }
}
