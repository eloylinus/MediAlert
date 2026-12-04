package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.R
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.MediAlertDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ActiveAlertPayload(
    val alarmId: Long,
    val medicationName: String,
    val notes: String = "",
    val scheduledTime: String,
    val visualEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val flashlightEnabled: Boolean = false
)

object ActiveAlertBus {
    private val _activeAlert = MutableStateFlow<ActiveAlertPayload?>(null)
    val activeAlert: StateFlow<ActiveAlertPayload?> = _activeAlert.asStateFlow()

    fun publish(payload: ActiveAlertPayload) {
        _activeAlert.value = payload
    }

    fun clear() {
        _activeAlert.value = null
    }
}

class AlarmPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var flashlightJob: Job? = null
    private var torchCameraId: String? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var currentPayload: ActiveAlertPayload? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            val outcomeStatus = intent.getStringExtra(EXTRA_OUTCOME_STATUS)
            val payloadToLog = currentPayload ?: ActiveAlertBus.activeAlert.value
            if (!outcomeStatus.isNullOrBlank() && payloadToLog != null) {
                logHistoryEventAsync(payloadToLog, outcomeStatus)
            }
            stopEverythingAndFinish()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
        val medicationName = intent?.getStringExtra(AlarmScheduler.EXTRA_MEDICATION_NAME)
            ?.takeIf { it.isNotBlank() } ?: "Medicamento"
        val notes = intent?.getStringExtra(AlarmScheduler.EXTRA_NOTES).orEmpty()
        val scheduledTime = intent?.getStringExtra(AlarmScheduler.EXTRA_SCHEDULED_TIME).orEmpty()
        val soundEnabled = intent?.getBooleanExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, true) ?: true
        val vibrationEnabled = intent?.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, true) ?: true
        val flashlightEnabled = intent?.getBooleanExtra(AlarmScheduler.EXTRA_FLASHLIGHT_ENABLED, false) ?: false

        val payload = ActiveAlertPayload(
            alarmId = alarmId,
            medicationName = medicationName,
            notes = notes,
            scheduledTime = scheduledTime,
            visualEnabled = true,
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            flashlightEnabled = flashlightEnabled
        )

        stopSensoryOutputsOnly()
        ensureNotificationChannel(this)
        acquireWakeLock()
        currentPayload = payload
        ActiveAlertBus.publish(payload)

        // Log triggered alarm event in local SQLite history
        logHistoryEventAsync(payload, AlarmHistoryEntity.STATUS_TRIGGERED)

        val notification = buildFullScreenNotification(payload)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (soundEnabled) {
            startAlarmSound()
        }
        if (vibrationEnabled) {
            startAlarmVibration()
        }
        if (flashlightEnabled) {
            startFlashlightBlink()
        }

        launchAlertActivity(payload)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopSensoryOutputsOnly()
        releaseWakeLock()
        currentPayload = null
        ActiveAlertBus.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun logHistoryEventAsync(payload: ActiveAlertPayload, status: String) {
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                MediAlertDatabase.getInstance(appContext)
                    .alarmHistoryDao()
                    .insertEvent(
                        AlarmHistoryEntity(
                            alarmId = payload.alarmId,
                            medicationName = payload.medicationName,
                            notes = payload.notes,
                            scheduledTime = payload.scheduledTime.ifBlank { "--:--" },
                            status = status,
                            eventTimestamp = System.currentTimeMillis()
                        )
                    )
            } catch (_: Exception) {
                // Keep alarm execution resilient even if DB write fails
            }
        }
    }

    private fun stopEverythingAndFinish() {
        stopSensoryOutputsOnly()
        releaseWakeLock()
        currentPayload = null
        ActiveAlertBus.clear()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopSensoryOutputsOnly() {
        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.reset()
                player.release()
            }
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            mediaPlayer = null
        }

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            vibrator = null
        }

        flashlightJob?.cancel()
        flashlightJob = null
        turnTorchOffSafely()
    }

    private fun startAlarmSound() {
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, soundUri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
        } catch (_: Exception) {
            // Device may lack a default alarm sound URI
        }
    }

    @Suppress("DEPRECATION")
    private fun startAlarmVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vib.hasVibrator()) return
        vibrator = vib

        val pattern = longArrayOf(0L, 600L, 350L, 600L, 350L, 900L, 700L)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vib.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                vib.vibrate(effect, attrs)
            } else {
                vib.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
            // Safe fallback on emulators or restricted devices
        }
    }

    private fun startFlashlightBlink() {
        val cameraManager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val cameraId = findFlashCameraId(cameraManager) ?: return
        torchCameraId = cameraId

        flashlightJob = serviceScope.launch {
            var torchOn = false
            try {
                while (isActive) {
                    torchOn = !torchOn
                    try {
                        cameraManager.setTorchMode(cameraId, torchOn)
                    } catch (_: Exception) {
                        break
                    }
                    delay(if (torchOn) 300L else 240L)
                }
            } finally {
                turnTorchOffSafely()
            }
        }
    }

    private fun findFlashCameraId(cameraManager: CameraManager): String? {
        return try {
            val ids = cameraManager.cameraIdList
            ids.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: ids.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun turnTorchOffSafely() {
        val cameraId = torchCameraId ?: return
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            cameraManager?.setTorchMode(cameraId, false)
        } catch (_: Exception) {
            // Ignore when device has no torch or camera is unavailable
        }
    }

    private fun acquireWakeLock() {
        releaseWakeLock()
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "MediAlert::ActiveAlarmWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(5 * 60 * 1000L)
            }
        } catch (_: Exception) {
            // Ignore if wakelock acquisition fails
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { lock ->
                if (lock.isHeld) {
                    lock.release()
                }
            }
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            wakeLock = null
        }
    }

    private fun buildFullScreenNotification(payload: ActiveAlertPayload): Notification {
        val alertActivityIntent = AlarmAlertActivity.createIntent(this, payload)
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            FULL_SCREEN_REQUEST_CODE,
            alertActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopServicePendingIntent = PendingIntent.getService(
            this,
            STOP_ACTION_REQUEST_CODE,
            createStopIntent(this, AlarmHistoryEntity.STATUS_DISMISSED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = getString(R.string.alert_notification_title, payload.medicationName)
        val body = if (payload.notes.isNotBlank()) {
            "${payload.scheduledTime.ifBlank { "--:--" }} · ${payload.notes}"
        } else {
            getString(
                R.string.alert_notification_body,
                payload.scheduledTime.ifBlank { "--:--" }
            )
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(
                R.drawable.ic_notification_pill,
                getString(R.string.alert_notification_stop_action),
                stopServicePendingIntent
            )
            .build()
    }

    private fun launchAlertActivity(payload: ActiveAlertPayload) {
        try {
            val activityIntent = AlarmAlertActivity.createIntent(this, payload)
            startActivity(activityIntent)
        } catch (_: Exception) {
            // FullScreenIntent notification handles display when direct background start is restricted
        }
    }

    companion object {
        const val CHANNEL_ID = "medialert_alarm_channel_v1"
        private const val NOTIFICATION_ID = 42001
        private const val FULL_SCREEN_REQUEST_CODE = 42002
        private const val STOP_ACTION_REQUEST_CODE = 42003
        private const val ACTION_START = "com.example.medialert.ACTION_START_ALERT"
        private const val ACTION_STOP = "com.example.medialert.ACTION_STOP_ALERT"
        private const val EXTRA_OUTCOME_STATUS = "extra_outcome_status"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) != null) return

                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.alert_notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.alert_notification_channel_desc)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                    enableLights(true)
                    enableVibration(false)
                    setSound(null, null)
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun createStartIntent(
            context: Context,
            alarmId: Long,
            medicationName: String,
            notes: String = "",
            scheduledTime: String,
            soundEnabled: Boolean,
            vibrationEnabled: Boolean,
            flashlightEnabled: Boolean
        ): Intent {
            return Intent(context, AlarmPlaybackService::class.java).apply {
                action = ACTION_START
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmScheduler.EXTRA_MEDICATION_NAME, medicationName)
                putExtra(AlarmScheduler.EXTRA_NOTES, notes)
                putExtra(AlarmScheduler.EXTRA_SCHEDULED_TIME, scheduledTime)
                putExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, soundEnabled)
                putExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, vibrationEnabled)
                putExtra(AlarmScheduler.EXTRA_FLASHLIGHT_ENABLED, flashlightEnabled)
            }
        }

        fun createStopIntent(context: Context, outcomeStatus: String? = null): Intent {
            return Intent(context, AlarmPlaybackService::class.java).apply {
                action = ACTION_STOP
                if (!outcomeStatus.isNullOrBlank()) {
                    putExtra(EXTRA_OUTCOME_STATUS, outcomeStatus)
                }
            }
        }

        fun stopAlert(context: Context, outcomeStatus: String? = null) {
            context.startService(createStopIntent(context, outcomeStatus))
        }
    }
}
