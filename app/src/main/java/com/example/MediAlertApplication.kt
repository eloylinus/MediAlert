package com.example

import android.app.Application
import com.example.alarm.AlarmPlaybackService
import com.example.alarm.AlarmScheduler
import com.example.data.local.MediAlertDatabase
import com.example.data.repository.MedicationAlarmRepository

class MediAlertApplication : Application() {

    val database: MediAlertDatabase by lazy {
        MediAlertDatabase.getInstance(this)
    }

    val alarmScheduler: AlarmScheduler by lazy {
        AlarmScheduler(this)
    }

    val repository: MedicationAlarmRepository by lazy {
        MedicationAlarmRepository(
            dao = database.medicationAlarmDao(),
            historyDao = database.alarmHistoryDao(),
            scheduler = alarmScheduler
        )
    }

    override fun onCreate() {
        super.onCreate()
        AlarmPlaybackService.ensureNotificationChannel(this)
    }
}
