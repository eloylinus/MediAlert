package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alarm_history")
data class AlarmHistoryEntity(
    @PrimaryKey(autoGenerate = true) val historyId: Long = 0,
    val alarmId: Long,
    val medicationName: String,
    val notes: String = "",
    val scheduledTime: String,
    val status: String,
    val eventTimestamp: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_TRIGGERED = "TRIGGERED"
        const val STATUS_TAKEN = "TAKEN"
        const val STATUS_SNOOZED = "SNOOZED"
        const val STATUS_DISMISSED = "DISMISSED"
    }
}
