package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.TimeFormatting
import com.example.domain.TimerPhase
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import java.util.Locale

class TimerNotificationHelper(private val context: Context) {

    companion object {
        const val ONGOING_CHANNEL_ID = "clockblock_ongoing_timer"
        const val ALERT_CHANNEL_ID = "clockblock_session_alerts_v2"
        const val ONGOING_NOTIFICATION_ID = 1001
        const val ALERT_NOTIFICATION_ID = 1002
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val ongoingChannel = NotificationChannel(
            ONGOING_CHANNEL_ID,
            context.getString(R.string.notif_channel_ongoing_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_ongoing_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        // High-importance heads-up visual channel with channel sound/vibration disabled
        // so user sound & haptic toggles are honored accurately without double-chime/double-vibrate.
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            context.getString(R.string.notif_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_alert_desc)
            setShowBadge(true)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(ongoingChannel)
        manager.createNotificationChannel(alertChannel)
    }

    fun buildOngoingNotification(state: TimerState, sessionsBeforeLongBreak: Int): Notification {
        ensureChannels()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            10,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val phaseLabel = phaseLabel(state.phase)
        val cycleTarget = sessionsBeforeLongBreak.coerceAtLeast(1)
        val cycleNumber = (state.completedFocusInCycle.coerceAtLeast(0) % cycleTarget) + 1
        val title = if (state.phase == TimerPhase.FOCUS) {
            "$phaseLabel · $cycleNumber/$cycleTarget"
        } else {
            phaseLabel
        }

        val builder = NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(title)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        when (state.status) {
            TimerStatus.RUNNING -> {
                val now = System.currentTimeMillis()
                if (state.endTimeEpochMs > now) {
                    builder
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                        .setWhen(state.endTimeEpochMs)
                        .setShowWhen(true)
                        .setContentText(context.getString(R.string.background_active_hint))
                } else {
                    builder
                        .setUsesChronometer(false)
                        .setShowWhen(false)
                        .setContentText(TimeFormatting.formatCountdown(state.remainingMs))
                }
                builder.addAction(
                    0,
                    context.getString(R.string.action_pause),
                    serviceActionPendingIntent(TimerForegroundService.ACTION_PAUSE, 21)
                )
            }
            TimerStatus.PAUSED, TimerStatus.IDLE -> {
                val formatted = TimeFormatting.formatCountdown(state.remainingMs)
                builder
                    .setUsesChronometer(false)
                    .setShowWhen(false)
                    .setContentText("$formatted · ${context.getString(R.string.status_paused)}")
                    .addAction(
                        0,
                        context.getString(R.string.action_resume),
                        serviceActionPendingIntent(TimerForegroundService.ACTION_RESUME, 22)
                    )
            }
        }

        builder.addAction(
            0,
            context.getString(R.string.action_skip),
            serviceActionPendingIntent(TimerForegroundService.ACTION_SKIP, 23)
        )
        builder.addAction(
            0,
            context.getString(R.string.action_reset),
            serviceActionPendingIntent(TimerForegroundService.ACTION_RESET, 24)
        )

        return builder.build()
    }

    fun postCompletionAlert(
        completedPhase: TimerPhase,
        nextPhase: TimerPhase,
        soundEnabled: Boolean,
        hapticEnabled: Boolean
    ) {
        ensureChannels()

        if (soundEnabled) {
            playGentleChime()
        }
        if (hapticEnabled) {
            triggerCompletionHaptic()
        }

        if (!canPostNotifications()) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            30,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title: String
        val body: String
        if (completedPhase == TimerPhase.FOCUS) {
            title = context.getString(R.string.notif_focus_complete_title)
            body = context.getString(
                R.string.notif_focus_complete_body,
                phaseLabel(nextPhase).lowercase(Locale.getDefault())
            )
        } else {
            title = context.getString(R.string.notif_break_complete_title)
            body = context.getString(R.string.notif_break_complete_body)
        }

        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSilent(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(ALERT_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; ignore safely.
        }
    }

    fun cancelCompletionAlert() {
        try {
            NotificationManagerCompat.from(context).cancel(ALERT_NOTIFICATION_ID)
        } catch (_: Exception) {
            // Ignore safely.
        }
    }

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, TimerForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun phaseLabel(phase: TimerPhase): String = when (phase) {
        TimerPhase.FOCUS -> context.getString(R.string.phase_focus)
        TimerPhase.SHORT_BREAK -> context.getString(R.string.phase_short_break)
        TimerPhase.LONG_BREAK -> context.getString(R.string.phase_long_break)
    }

    private fun playGentleChime() {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
            val ringtone = RingtoneManager.getRingtone(context, uri)
            ringtone?.play()
        } catch (_: Exception) {
            // Audio unavailable in restricted environment; fail silently.
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerCompletionHaptic() {
        try {
            val pattern = longArrayOf(0L, 120L, 100L, 160L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    vibrator?.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {
            // Ignore devices without vibration hardware.
        }
    }
}
