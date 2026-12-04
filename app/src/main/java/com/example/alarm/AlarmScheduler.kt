package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.AlarmScheduleEntity
import com.example.data.local.DaysOfWeek
import com.example.data.local.MedicationAlarmEntity
import com.example.data.local.MedicationAlarmWithSchedules
import java.util.Calendar
import java.util.Locale

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleAlarm(item: MedicationAlarmWithSchedules) {
        if (!item.alarm.isEnabled) {
            cancelSchedules(item.schedules)
            return
        }
        item.schedules.forEach { schedule ->
            scheduleSingleTrigger(
                alarm = item.alarm,
                schedule = schedule,
                forceNextOccurrence = false
            )
        }
    }

    fun scheduleSingleTrigger(
        alarm: MedicationAlarmEntity,
        schedule: AlarmScheduleEntity,
        forceNextOccurrence: Boolean = false
    ) {
        val triggerAtMillis = computeNextTriggerMillis(
            hour = schedule.hour,
            minute = schedule.minute,
            daysOfWeekMask = alarm.daysOfWeekMask,
            forceNextOccurrence = forceNextOccurrence
        )
        val pendingIntent = buildTriggerPendingIntent(
            requestCode = schedule.scheduleId.toInt(),
            alarm = alarm,
            scheduleId = schedule.scheduleId,
            formattedTime = schedule.formattedTime(),
            isSnooze = false
        )
        scheduleExactAt(triggerAtMillis, pendingIntent)
    }

    fun scheduleSnooze(
        alarmId: Long,
        medicationName: String,
        notes: String,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        flashlightEnabled: Boolean,
        delayMinutes: Int = 5
    ) {
        val triggerAtMillis = System.currentTimeMillis() + delayMinutes * 60_000L
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        val formattedTime = String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        val snoozeRequestCode = SNOOZE_REQUEST_OFFSET + (alarmId.toInt() and 0x0FFF)
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = "$ACTION_PREFIX_SNOOZE$snoozeRequestCode"
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SCHEDULE_ID, -1L)
            putExtra(EXTRA_MEDICATION_NAME, medicationName)
            putExtra(EXTRA_NOTES, notes)
            putExtra(EXTRA_SCHEDULED_TIME, formattedTime)
            putExtra(EXTRA_VISUAL_ENABLED, true)
            putExtra(EXTRA_SOUND_ENABLED, soundEnabled)
            putExtra(EXTRA_VIBRATION_ENABLED, vibrationEnabled)
            putExtra(EXTRA_FLASHLIGHT_ENABLED, flashlightEnabled)
            putExtra(EXTRA_IS_SNOOZE, true)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            snoozeRequestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactAt(triggerAtMillis, pendingIntent)
    }

    fun cancelSchedules(schedules: List<AlarmScheduleEntity>) {
        schedules.forEach { schedule ->
            cancelSingleSchedule(schedule.scheduleId)
        }
    }

    fun cancelSingleSchedule(scheduleId: Long) {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = "$ACTION_PREFIX_ALARM$scheduleId"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun scheduleExactAt(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val showIntent = PendingIntent.getActivity(
            context,
            SHOW_INTENT_REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExactAlarms()) {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun buildTriggerPendingIntent(
        requestCode: Int,
        alarm: MedicationAlarmEntity,
        scheduleId: Long,
        formattedTime: String,
        isSnooze: Boolean
    ): PendingIntent {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = "$ACTION_PREFIX_ALARM$scheduleId"
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(EXTRA_MEDICATION_NAME, alarm.medicationName)
            putExtra(EXTRA_NOTES, alarm.notes)
            putExtra(EXTRA_SCHEDULED_TIME, formattedTime)
            putExtra(EXTRA_VISUAL_ENABLED, true)
            putExtra(EXTRA_SOUND_ENABLED, alarm.soundEnabled)
            putExtra(EXTRA_VIBRATION_ENABLED, alarm.vibrationEnabled)
            putExtra(EXTRA_FLASHLIGHT_ENABLED, alarm.flashlightEnabled)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_PREFIX_ALARM = "com.example.medialert.ALARM_TRIGGER_"
        const val ACTION_PREFIX_SNOOZE = "com.example.medialert.SNOOZE_TRIGGER_"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        const val EXTRA_MEDICATION_NAME = "extra_medication_name"
        const val EXTRA_NOTES = "extra_notes"
        const val EXTRA_SCHEDULED_TIME = "extra_scheduled_time"
        const val EXTRA_VISUAL_ENABLED = "extra_visual_enabled"
        const val EXTRA_SOUND_ENABLED = "extra_sound_enabled"
        const val EXTRA_VIBRATION_ENABLED = "extra_vibration_enabled"
        const val EXTRA_FLASHLIGHT_ENABLED = "extra_flashlight_enabled"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"

        private const val SHOW_INTENT_REQUEST_CODE = 70001
        private const val SNOOZE_REQUEST_OFFSET = 900_000

        fun computeNextTriggerMillis(
            hour: Int,
            minute: Int,
            daysOfWeekMask: Int = DaysOfWeek.ALL_DAYS_MASK,
            forceNextOccurrence: Boolean = false,
            nowMillis: Long = System.currentTimeMillis()
        ): Long {
            val effectiveMask = if (daysOfWeekMask == 0) DaysOfWeek.ALL_DAYS_MASK else daysOfWeekMask
            val startOffset = if (forceNextOccurrence) 1 else 0

            for (dayOffset in startOffset..8) {
                val candidate = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val isFuture = candidate.timeInMillis > nowMillis + 1_000L
                val matchesDay = DaysOfWeek.isCalendarDayEnabled(
                    effectiveMask,
                    candidate.get(Calendar.DAY_OF_WEEK)
                )
                if (isFuture && matchesDay) {
                    return candidate.timeInMillis
                }
            }

            // Fallback: next day at requested hour/minute
            return Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun formatNextTriggerSummary(
            schedules: List<AlarmScheduleEntity>,
            daysOfWeekMask: Int = DaysOfWeek.ALL_DAYS_MASK,
            nowMillis: Long = System.currentTimeMillis()
        ): String? {
            if (schedules.isEmpty()) return null
            val nextPair = schedules
                .map { schedule ->
                    schedule to computeNextTriggerMillis(
                        hour = schedule.hour,
                        minute = schedule.minute,
                        daysOfWeekMask = daysOfWeekMask,
                        forceNextOccurrence = false,
                        nowMillis = nowMillis
                    )
                }
                .minByOrNull { it.second } ?: return null

            val targetCal = Calendar.getInstance().apply { timeInMillis = nextPair.second }
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val isSameDay = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

            val diffMinutes = ((nextPair.second - nowMillis) / 60_000L).coerceAtLeast(1L)
            val days = diffMinutes / (60 * 24)
            val hours = (diffMinutes % (60 * 24)) / 60
            val minutes = diffMinutes % 60

            val relative = when {
                days > 0 && hours > 0 -> "en ${days}d ${hours}h"
                days > 0 -> "en ${days}d"
                hours > 0 && minutes > 0 -> "en ${hours}h ${minutes}m"
                hours > 0 -> "en ${hours}h"
                else -> "en ${minutes}m"
            }

            val dayPrefix = if (isSameDay) {
                ""
            } else {
                "${DaysOfWeek.shortNameForCalendarDay(targetCal.get(Calendar.DAY_OF_WEEK))} "
            }
            return "$dayPrefix${nextPair.first.formattedTime()} ($relative)"
        }
    }
}
