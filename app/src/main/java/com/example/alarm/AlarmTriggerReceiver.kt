package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.local.MediAlertDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmTriggerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
                val scheduleId = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULE_ID, -1L)
                val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
                var medicationName = intent.getStringExtra(AlarmScheduler.EXTRA_MEDICATION_NAME).orEmpty()
                var notes = intent.getStringExtra(AlarmScheduler.EXTRA_NOTES).orEmpty()
                var scheduledTime = intent.getStringExtra(AlarmScheduler.EXTRA_SCHEDULED_TIME).orEmpty()
                var soundEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, true)
                var vibrationEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, true)
                var flashlightEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_FLASHLIGHT_ENABLED, false)

                if (!isSnooze && alarmId > 0L) {
                    val dao = MediAlertDatabase.getInstance(appContext).medicationAlarmDao()
                    val alarmWithSchedules = dao.getAlarmWithSchedules(alarmId)
                    if (alarmWithSchedules == null || !alarmWithSchedules.alarm.isEnabled) {
                        return@launch
                    }

                    medicationName = alarmWithSchedules.alarm.medicationName
                    notes = alarmWithSchedules.alarm.notes
                    soundEnabled = alarmWithSchedules.alarm.soundEnabled
                    vibrationEnabled = alarmWithSchedules.alarm.vibrationEnabled
                    flashlightEnabled = alarmWithSchedules.alarm.flashlightEnabled

                    val schedule = alarmWithSchedules.schedules.firstOrNull { it.scheduleId == scheduleId }
                    if (schedule != null) {
                        scheduledTime = schedule.formattedTime()
                        AlarmScheduler(appContext).scheduleSingleTrigger(
                            alarm = alarmWithSchedules.alarm,
                            schedule = schedule,
                            forceNextOccurrence = true
                        )
                    }
                }

                if (medicationName.isBlank()) {
                    medicationName = "Medicamento"
                }

                val serviceIntent = AlarmPlaybackService.createStartIntent(
                    context = appContext,
                    alarmId = alarmId,
                    medicationName = medicationName,
                    notes = notes,
                    scheduledTime = scheduledTime,
                    soundEnabled = soundEnabled,
                    vibrationEnabled = vibrationEnabled,
                    flashlightEnabled = flashlightEnabled
                )
                ContextCompat.startForegroundService(appContext, serviceIntent)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
