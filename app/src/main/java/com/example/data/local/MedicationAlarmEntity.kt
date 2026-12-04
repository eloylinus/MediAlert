package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.Locale

@Entity(tableName = "medication_alarms")
data class MedicationAlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationName: String,
    val notes: String = "",
    val daysOfWeekMask: Int = DaysOfWeek.ALL_DAYS_MASK,
    val isEnabled: Boolean = true,
    val visualEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val flashlightEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "alarm_schedules",
    foreignKeys = [
        ForeignKey(
            entity = MedicationAlarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["alarmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["alarmId"])]
)
data class AlarmScheduleEntity(
    @PrimaryKey(autoGenerate = true) val scheduleId: Long = 0,
    val alarmId: Long,
    val hour: Int,
    val minute: Int
) {
    fun formattedTime(): String = String.format(Locale.US, "%02d:%02d", hour, minute)
}

data class MedicationAlarmWithSchedules(
    @Embedded val alarm: MedicationAlarmEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "alarmId"
    )
    val schedules: List<AlarmScheduleEntity>
) {
    val sortedSchedules: List<AlarmScheduleEntity>
        get() = schedules.sortedWith(compareBy<AlarmScheduleEntity> { it.hour }.thenBy { it.minute })
}

data class ScheduleTime(
    val hour: Int,
    val minute: Int
) : Comparable<ScheduleTime> {
    override fun compareTo(other: ScheduleTime): Int {
        return if (hour != other.hour) hour - other.hour else minute - other.minute
    }

    fun formatted(): String = String.format(Locale.US, "%02d:%02d", hour, minute)
}
