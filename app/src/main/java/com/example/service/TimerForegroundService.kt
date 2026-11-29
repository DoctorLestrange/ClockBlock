package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.ClockBlockApplication
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class TimerForegroundService : Service() {

    companion object {
        const val ACTION_SYNC = "com.example.action.TIMER_SYNC"
        const val ACTION_PAUSE = "com.example.action.TIMER_PAUSE"
        const val ACTION_RESUME = "com.example.action.TIMER_RESUME"
        const val ACTION_SKIP = "com.example.action.TIMER_SKIP"
        const val ACTION_RESET = "com.example.action.TIMER_RESET"
        const val ACTION_STOP_SERVICE = "com.example.action.TIMER_STOP_SERVICE"

        fun sync(context: Context) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                action = ACTION_SYNC
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // On Android 12+, background start restrictions may block FGS start;
                // TimerController still persists exact timestamps for seamless recovery.
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, TimerForegroundService::class.java))
            } catch (_: Exception) {
                // Service not running; ignore safely.
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var isInForeground = false

    private val container get() = (application as ClockBlockApplication).container

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        container.notificationHelper.ensureChannels()
        observeTimerState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Immediately promote to foreground to satisfy Android 8+ 5-second startForeground contract.
        promoteOrUpdateNotification(
            state = container.timerController.state.value,
            sessionsBeforeLongBreak = container.timerController.settings.value.sessionsBeforeLongBreak
        )

        when (intent?.action) {
            ACTION_PAUSE -> container.timerController.pause()
            ACTION_RESUME -> container.timerController.startOrResume()
            ACTION_SKIP -> container.timerController.skipPhase()
            ACTION_RESET -> container.timerController.reset()
            ACTION_STOP_SERVICE -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                serviceScope.launch {
                    container.timerController.reconcileNow()
                    val current = container.timerController.state.value
                    if (current.isHydrated && current.status == TimerStatus.IDLE) {
                        stopForegroundAndSelf()
                    }
                }
            }
        }

        return START_STICKY
    }

    private fun observeTimerState() {
        observerJob?.cancel()
        observerJob = serviceScope.launch {
            combine(
                container.timerController.state,
                container.timerController.settings.map { it.sessionsBeforeLongBreak }.distinctUntilChanged()
            ) { state, sessionsBeforeLong -> state to sessionsBeforeLong }
                .distinctUntilChanged { (old, oldCycles), (new, newCycles) ->
                    oldCycles == newCycles &&
                        old.isHydrated == new.isHydrated &&
                        old.status == new.status &&
                        old.phase == new.phase &&
                        old.completedFocusInCycle == new.completedFocusInCycle &&
                        old.endTimeEpochMs == new.endTimeEpochMs &&
                        (old.status == TimerStatus.RUNNING ||
                            (old.remainingMs / 1000L) == (new.remainingMs / 1000L))
                }
                .collect { (state, sessionsBeforeLong) ->
                    if (!state.isHydrated) return@collect
                    when (state.status) {
                        TimerStatus.RUNNING, TimerStatus.PAUSED -> {
                            promoteOrUpdateNotification(state, sessionsBeforeLong)
                        }
                        TimerStatus.IDLE -> {
                            stopForegroundAndSelf()
                        }
                    }
                }
        }
    }

    private fun promoteOrUpdateNotification(state: TimerState, sessionsBeforeLongBreak: Int) {
        val notification = container.notificationHelper.buildOngoingNotification(
            state = state,
            sessionsBeforeLongBreak = sessionsBeforeLongBreak
        )
        if (!isInForeground) {
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            try {
                ServiceCompat.startForeground(
                    this,
                    TimerNotificationHelper.ONGOING_NOTIFICATION_ID,
                    notification,
                    fgType
                )
                isInForeground = true
            } catch (_: Exception) {
                stopSelf()
            }
        } else if (container.notificationHelper.canPostNotifications()) {
            try {
                NotificationManagerCompat.from(this).notify(
                    TimerNotificationHelper.ONGOING_NOTIFICATION_ID,
                    notification
                )
            } catch (_: SecurityException) {
                // Ignore if permission revoked.
            }
        }
    }

    private fun stopForegroundAndSelf() {
        if (isInForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isInForeground = false
        }
        stopSelf()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
