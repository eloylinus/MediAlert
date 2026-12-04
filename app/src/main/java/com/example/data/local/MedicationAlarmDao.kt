package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationAlarmDao {

    @Transaction
    @Query("SELECT * FROM medication_alarms ORDER BY createdAt DESC")
    fun observeAllAlarms(): Flow<List<MedicationAlarmWithSchedules>>

    @Transaction
    @Query("SELECT * FROM medication_alarms WHERE isEnabled = 1")
    suspend fun getAllEnabledAlarms(): List<MedicationAlarmWithSchedules>

    @Transaction
    @Query("SELECT * FROM medication_alarms WHERE id = :alarmId LIMIT 1")
    suspend fun getAlarmWithSchedules(alarmId: Long): MedicationAlarmWithSchedules?

    @Query("SELECT * FROM alarm_schedules WHERE scheduleId = :scheduleId LIMIT 1")
    suspend fun getScheduleById(scheduleId: Long): AlarmScheduleEntity?

    @Query("SELECT * FROM alarm_schedules WHERE alarmId = :alarmId")
    suspend fun getSchedulesForAlarm(alarmId: Long): List<AlarmScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: MedicationAlarmEntity): Long

    @Update
    suspend fun updateAlarm(alarm: MedicationAlarmEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedules(schedules: List<AlarmScheduleEntity>): List<Long>

    @Query("DELETE FROM alarm_schedules WHERE alarmId = :alarmId")
    suspend fun deleteSchedulesForAlarm(alarmId: Long)

    @Query("UPDATE medication_alarms SET isEnabled = :enabled WHERE id = :alarmId")
    suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean)

    @Query("DELETE FROM medication_alarms WHERE id = :alarmId")
    suspend fun deleteAlarmById(alarmId: Long)

    @Transaction
    suspend fun saveAlarmWithSchedules(
        alarm: MedicationAlarmEntity,
        times: List<ScheduleTime>
    ): MedicationAlarmWithSchedules {
        val alarmId = if (alarm.id == 0L) {
            insertAlarm(alarm.copy(visualEnabled = true))
        } else {
            updateAlarm(alarm.copy(visualEnabled = true))
            deleteSchedulesForAlarm(alarm.id)
            alarm.id
        }

        val uniqueSortedTimes = times.distinct().sorted()
        val entities = uniqueSortedTimes.map { time ->
            AlarmScheduleEntity(
                alarmId = alarmId,
                hour = time.hour.coerceIn(0, 23),
                minute = time.minute.coerceIn(0, 59)
            )
        }
        val insertedIds = insertSchedules(entities)
        val savedSchedules = entities.zip(insertedIds) { entity, id ->
            entity.copy(scheduleId = id)
        }
        return MedicationAlarmWithSchedules(
            alarm = alarm.copy(id = alarmId, visualEnabled = true),
            schedules = savedSchedules
        )
    }
}
