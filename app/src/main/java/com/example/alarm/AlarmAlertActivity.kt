package com.example.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AlarmHistoryEntity
import com.example.ui.theme.AlertAmberGlow
import com.example.ui.theme.AlertCrimsonPulse
import com.example.ui.theme.AlertFlashWhite
import com.example.ui.theme.AlertNightBase
import com.example.ui.theme.MediAlertTheme

class AlarmAlertActivity : ComponentActivity() {

    private lateinit var fallbackPayload: ActiveAlertPayload

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()
        fallbackPayload = extractPayload(intent)

        setContent {
            MediAlertTheme(darkTheme = true) {
                val livePayload by ActiveAlertBus.activeAlert.collectAsStateWithLifecycle()

                LaunchedEffect(livePayload) {
                    if (livePayload == null && !isChangingConfigurations) {
                        finish()
                    }
                }

                val payload = livePayload ?: fallbackPayload

                BackHandler {
                    // Prevent accidental silent dismissal via system back gesture
                }

                AlarmAlertScreen(
                    payload = payload,
                    onStopAlarm = {
                        AlarmPlaybackService.stopAlert(
                            context = this,
                            outcomeStatus = AlarmHistoryEntity.STATUS_TAKEN
                        )
                        Toast.makeText(
                            this,
                            getString(R.string.dose_confirmed_toast),
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    },
                    onSnoozeAlarm = {
                        AlarmPlaybackService.stopAlert(
                            context = this,
                            outcomeStatus = AlarmHistoryEntity.STATUS_SNOOZED
                        )
                        AlarmScheduler(this).scheduleSnooze(
                            alarmId = payload.alarmId,
                            medicationName = payload.medicationName,
                            notes = payload.notes,
                            soundEnabled = payload.soundEnabled,
                            vibrationEnabled = payload.vibrationEnabled,
                            flashlightEnabled = payload.flashlightEnabled,
                            delayMinutes = 5
                        )
                        Toast.makeText(
                            this,
                            getString(R.string.alert_snooze_scheduled),
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        fallbackPayload = extractPayload(intent)
    }

    @Suppress("DEPRECATION")
    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun extractPayload(intent: Intent): ActiveAlertPayload {
        return ActiveAlertPayload(
            alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L),
            medicationName = intent.getStringExtra(AlarmScheduler.EXTRA_MEDICATION_NAME)
                ?.takeIf { it.isNotBlank() } ?: "Medicamento",
            notes = intent.getStringExtra(AlarmScheduler.EXTRA_NOTES).orEmpty(),
            scheduledTime = intent.getStringExtra(AlarmScheduler.EXTRA_SCHEDULED_TIME)
                ?.takeIf { it.isNotBlank() } ?: "--:--",
            visualEnabled = true,
            soundEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, true),
            vibrationEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, true),
            flashlightEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_FLASHLIGHT_ENABLED, false)
        )
    }

    companion object {
        fun createIntent(context: Context, payload: ActiveAlertPayload): Intent {
            return Intent(context, AlarmAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, payload.alarmId)
                putExtra(AlarmScheduler.EXTRA_MEDICATION_NAME, payload.medicationName)
                putExtra(AlarmScheduler.EXTRA_NOTES, payload.notes)
                putExtra(AlarmScheduler.EXTRA_SCHEDULED_TIME, payload.scheduledTime)
                putExtra(AlarmScheduler.EXTRA_VISUAL_ENABLED, true)
                putExtra(AlarmScheduler.EXTRA_SOUND_ENABLED, payload.soundEnabled)
                putExtra(AlarmScheduler.EXTRA_VIBRATION_ENABLED, payload.vibrationEnabled)
                putExtra(AlarmScheduler.EXTRA_FLASHLIGHT_ENABLED, payload.flashlightEnabled)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmAlertScreen(
    payload: ActiveAlertPayload,
    onStopAlarm: () -> Unit,
    onSnoozeAlarm: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "visual_alert_pulse")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val ringExpansion by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_expansion"
    )

    val backgroundAccent by infiniteTransition.animateColor(
        initialValue = AlertCrimsonPulse.copy(alpha = 0.55f),
        targetValue = AlertAmberGlow.copy(alpha = 0.35f),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_pulse_color"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        backgroundAccent,
                        AlertNightBase,
                        AlertNightBase
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.30f)
            val maxRadius = size.minDimension * 0.62f

            drawCircle(
                color = AlertCrimsonPulse.copy(alpha = (1f - ringExpansion) * 0.38f),
                radius = maxRadius * ringExpansion,
                center = center
            )
            drawCircle(
                color = AlertAmberGlow.copy(alpha = (1f - ringExpansion) * 0.24f),
                radius = maxRadius * (ringExpansion * 0.72f),
                center = center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = AlertCrimsonPulse.copy(alpha = 0.28f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = 1.dp,
                    color = AlertCrimsonPulse.copy(alpha = 0.7f)
                )
            ) {
                Text(
                    text = stringResource(R.string.alert_screen_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = AlertFlashWhite,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .scale(pulseScale)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(AlertCrimsonPulse, Color(0xFF9F1C14))
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Medication,
                        contentDescription = stringResource(R.string.app_name),
                        tint = AlertFlashWhite,
                        modifier = Modifier.size(56.dp)
                    )
                }

                Text(
                    text = payload.scheduledTime,
                    style = MaterialTheme.typography.displayLarge,
                    color = AlertFlashWhite,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = payload.medicationName,
                    style = MaterialTheme.typography.headlineLarge,
                    color = AlertFlashWhite,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )

                if (payload.notes.isNotBlank()) {
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = AlertAmberGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = payload.notes,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AlertFlashWhite.copy(alpha = 0.94f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActiveAlertBadge(
                        icon = Icons.Rounded.Visibility,
                        label = stringResource(R.string.badge_visual),
                        accent = AlertAmberGlow
                    )
                    if (payload.soundEnabled) {
                        ActiveAlertBadge(
                            icon = Icons.Rounded.VolumeUp,
                            label = stringResource(R.string.badge_sound),
                            accent = Color(0xFF6CD2E2)
                        )
                    }
                    if (payload.vibrationEnabled) {
                        ActiveAlertBadge(
                            icon = Icons.Rounded.Vibration,
                            label = stringResource(R.string.badge_vibration),
                            accent = Color(0xFF8BE28B)
                        )
                    }
                    if (payload.flashlightEnabled) {
                        ActiveAlertBadge(
                            icon = Icons.Rounded.FlashlightOn,
                            label = stringResource(R.string.alert_flashlight_active_label),
                            accent = Color(0xFFFFE066)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStopAlarm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("stop_alarm_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertFlashWhite,
                        contentColor = AlertNightBase
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.alert_screen_stop_button),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onSnoozeAlarm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("snooze_alarm_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AlertFlashWhite
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = AlertFlashWhite.copy(alpha = 0.4f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Snooze,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.alert_screen_snooze_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveAlertBadge(
    icon: ImageVector,
    label: String,
    accent: Color
) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AlertFlashWhite
            )
        }
    }
}
