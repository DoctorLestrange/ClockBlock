package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import com.example.data.prefs.PersistedTimerSnapshot
import com.example.data.prefs.TimerPreferencesStore
import com.example.data.repository.FocusSessionRepository
import com.example.domain.PomodoroSettings
import com.example.domain.TimerPhase
import com.example.domain.TimerState
import com.example.domain.TimerStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TimerController(
    private val context: Context,
    private val preferencesStore: TimerPreferencesStore,
    private val sessionRepository: FocusSessionRepository,
    private val notificationHelper: TimerNotificationHelper
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val hydratedDeferred = CompletableDeferred<Unit>()

    private val _settings = MutableStateFlow(PomodoroSettings())
    val settings: StateFlow<PomodoroSettings> = _settings.asStateFlow()

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var savedBootCount: Int = -1

    init {
        scope.launch {
            hydrateFromDisk()
        }
    }

    suspend fun awaitHydration() {
        hydratedDeferred.await()
    }

    private suspend fun hydrateFromDisk() {
        try {
            val (loadedSettings, snapshot) = preferencesStore.readInitialData()
            mutex.withLock {
                _settings.value = loadedSettings
                savedBootCount = snapshot.savedBootCount

                if (!snapshot.hasSavedState) {
                    val durationMs = loadedSettings.durationMsFor(TimerPhase.FOCUS)
                    _state.value = TimerState(
                        phase = TimerPhase.FOCUS,
                        status = TimerStatus.IDLE,
                        remainingMs = durationMs,
                        totalDurationMs = durationMs,
                        isHydrated = true
                    )
                    return@withLock
                }

                val nowEpoch = System.currentTimeMillis()
                val nowElapsed = SystemClock.elapsedRealtime()
                val restored = TimerState(
                    phase = snapshot.phase,
                    status = snapshot.status,
                    remainingMs = snapshot.remainingMs.coerceAtLeast(0L),
                    totalDurationMs = snapshot.totalDurationMs.coerceAtLeast(1000L),
                    endTimeEpochMs = snapshot.endTimeEpochMs,
                    endElapsedRealtimeMs = snapshot.endElapsedRealtimeMs,
                    savedAtElapsedRealtimeMs = snapshot.savedAtElapsedRealtimeMs,
                    completedFocusInCycle = snapshot.completedFocusInCycle,
                    sessionStartedEpochMs = snapshot.sessionStartedEpochMs,
                    isHydrated = true
                )

                if (restored.status == TimerStatus.RUNNING) {
                    val liveRemaining = computeLiveRemainingMsLocked(restored, nowEpoch, nowElapsed)
                    if (liveRemaining <= 0L) {
                        val completedAt = restored.endTimeEpochMs.takeIf { it > 0L } ?: nowEpoch
                        val overdueMs = (nowEpoch - completedAt).coerceAtLeast(0L)
                        // Emit completion alert if woke right around completion (e.g. via Doze alarm);
                        // suppress noisy chime if device was powered off for hours.
                        val shouldNotify = overdueMs <= RECENT_COMPLETION_ALERT_WINDOW_MS
                        _state.value = restored.copy(remainingMs = 0L)
                        completeCurrentPhaseLocked(
                            completedAtEpochMs = completedAt,
                            emitNotification = shouldNotify,
                            allowForegroundServiceStart = false
                        )
                    } else {
                        val reanchored = restored.copy(
                            remainingMs = liveRemaining,
                            endTimeEpochMs = nowEpoch + liveRemaining,
                            endElapsedRealtimeMs = nowElapsed + liveRemaining,
                            savedAtElapsedRealtimeMs = nowElapsed
                        )
                        savedBootCount = currentBootCount()
                        _state.value = reanchored
                        persistSnapshotLocked(reanchored)
                        startTickerLocked()
                        scheduleCompletionAlarm(reanchored.endElapsedRealtimeMs)
                        TimerForegroundService.sync(context)
                    }
                } else {
                    _state.value = restored
                    if (restored.status == TimerStatus.PAUSED) {
                        TimerForegroundService.sync(context)
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            mutex.withLock {
                val fallbackSettings = _settings.value
                val durationMs = fallbackSettings.durationMsFor(TimerPhase.FOCUS)
                _state.value = TimerState(
                    phase = TimerPhase.FOCUS,
                    status = TimerStatus.IDLE,
                    remainingMs = durationMs,
                    totalDurationMs = durationMs,
                    isHydrated = true
                )
            }
        } finally {
            hydratedDeferred.complete(Unit)
        }
    }

    fun startOrResume() {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                startOrResumeLocked()
            }
        }
    }

    fun pause() {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                pauseLocked()
            }
        }
    }

    fun toggleStartPause() {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                if (_state.value.status == TimerStatus.RUNNING) {
                    pauseLocked()
                } else {
                    startOrResumeLocked()
                }
            }
        }
    }

    private suspend fun startOrResumeLocked() {
        val current = _state.value
        if (current.status == TimerStatus.RUNNING) return

        notificationHelper.cancelCompletionAlert()

        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val duration = if (current.remainingMs > 0L) {
            current.remainingMs
        } else {
            _settings.value.durationMsFor(current.phase)
        }
        val total = if (current.status == TimerStatus.IDLE || current.totalDurationMs < duration) {
            duration
        } else {
            current.totalDurationMs
        }
        val sessionStarted = if (current.status == TimerStatus.IDLE || current.sessionStartedEpochMs <= 0L) {
            nowEpoch
        } else {
            current.sessionStartedEpochMs
        }

        val updated = current.copy(
            status = TimerStatus.RUNNING,
            remainingMs = duration,
            totalDurationMs = total,
            endTimeEpochMs = nowEpoch + duration,
            endElapsedRealtimeMs = nowElapsed + duration,
            savedAtElapsedRealtimeMs = nowElapsed,
            sessionStartedEpochMs = sessionStarted,
            isHydrated = true
        )
        savedBootCount = currentBootCount()
        _state.value = updated
        persistSnapshotLocked(updated)
        startTickerLocked()
        scheduleCompletionAlarm(updated.endElapsedRealtimeMs)
        TimerForegroundService.sync(context)
    }

    private suspend fun pauseLocked() {
        val current = _state.value
        if (current.status != TimerStatus.RUNNING) return

        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val liveRemaining = computeLiveRemainingMsLocked(current, nowEpoch, nowElapsed)

        if (liveRemaining <= 0L) {
            completeCurrentPhaseLocked(
                completedAtEpochMs = nowEpoch,
                emitNotification = true,
                allowForegroundServiceStart = true
            )
            return
        }

        stopTickerLocked()
        cancelCompletionAlarm()

        val updated = current.copy(
            status = TimerStatus.PAUSED,
            remainingMs = liveRemaining,
            endTimeEpochMs = 0L,
            endElapsedRealtimeMs = 0L,
            savedAtElapsedRealtimeMs = nowElapsed,
            isHydrated = true
        )
        _state.value = updated
        persistSnapshotLocked(updated)
        TimerForegroundService.sync(context)
    }

    fun reset() {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                stopTickerLocked()
                cancelCompletionAlarm()
                notificationHelper.cancelCompletionAlert()

                val current = _state.value
                val fullDuration = _settings.value.durationMsFor(current.phase)
                val updated = current.copy(
                    status = TimerStatus.IDLE,
                    remainingMs = fullDuration,
                    totalDurationMs = fullDuration,
                    endTimeEpochMs = 0L,
                    endElapsedRealtimeMs = 0L,
                    savedAtElapsedRealtimeMs = 0L,
                    sessionStartedEpochMs = 0L,
                    isHydrated = true
                )
                _state.value = updated
                persistSnapshotLocked(updated)
                TimerForegroundService.stop(context)
            }
        }
    }

    fun skipPhase() {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                stopTickerLocked()
                cancelCompletionAlarm()
                notificationHelper.cancelCompletionAlert()

                val current = _state.value
                val cfg = _settings.value
                val (nextPhase, nextCycleCount) = computeNextPhase(
                    currentPhase = current.phase,
                    completedFocusInCycle = current.completedFocusInCycle,
                    sessionsBeforeLongBreak = cfg.sessionsBeforeLongBreak,
                    countFocusAsCompleted = false
                )
                val nextDuration = cfg.durationMsFor(nextPhase)
                val updated = TimerState(
                    phase = nextPhase,
                    status = TimerStatus.IDLE,
                    remainingMs = nextDuration,
                    totalDurationMs = nextDuration,
                    completedFocusInCycle = nextCycleCount,
                    isHydrated = true
                )
                _state.value = updated
                persistSnapshotLocked(updated)
                TimerForegroundService.stop(context)
            }
        }
    }

    fun selectPhase(phase: TimerPhase) {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                val current = _state.value
                if (current.status == TimerStatus.RUNNING) return@withLock
                if (current.phase == phase && current.status == TimerStatus.IDLE) return@withLock
                stopTickerLocked()
                cancelCompletionAlarm()
                notificationHelper.cancelCompletionAlert()

                val duration = _settings.value.durationMsFor(phase)
                val updated = current.copy(
                    phase = phase,
                    status = TimerStatus.IDLE,
                    remainingMs = duration,
                    totalDurationMs = duration,
                    endTimeEpochMs = 0L,
                    endElapsedRealtimeMs = 0L,
                    savedAtElapsedRealtimeMs = 0L,
                    sessionStartedEpochMs = 0L,
                    isHydrated = true
                )
                _state.value = updated
                persistSnapshotLocked(updated)
                TimerForegroundService.stop(context)
            }
        }
    }

    fun adjustIdleFocusMinutes(deltaMinutes: Int) {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                val current = _state.value
                if (current.status != TimerStatus.IDLE) return@withLock

                val oldSettings = _settings.value
                val newSettings = when (current.phase) {
                    TimerPhase.FOCUS -> oldSettings.copy(
                        focusMinutes = (oldSettings.focusMinutes + deltaMinutes).coerceIn(
                            PomodoroSettings.MIN_FOCUS_MINUTES,
                            PomodoroSettings.MAX_FOCUS_MINUTES
                        )
                    )
                    TimerPhase.SHORT_BREAK -> oldSettings.copy(
                        shortBreakMinutes = (oldSettings.shortBreakMinutes + deltaMinutes).coerceIn(
                            PomodoroSettings.MIN_SHORT_BREAK_MINUTES,
                            PomodoroSettings.MAX_SHORT_BREAK_MINUTES
                        )
                    )
                    TimerPhase.LONG_BREAK -> oldSettings.copy(
                        longBreakMinutes = (oldSettings.longBreakMinutes + deltaMinutes).coerceIn(
                            PomodoroSettings.MIN_LONG_BREAK_MINUTES,
                            PomodoroSettings.MAX_LONG_BREAK_MINUTES
                        )
                    )
                }

                if (newSettings == oldSettings) return@withLock
                _settings.value = newSettings
                preferencesStore.saveSettings(newSettings)

                val newDuration = newSettings.durationMsFor(current.phase)
                val updated = current.copy(
                    remainingMs = newDuration,
                    totalDurationMs = newDuration
                )
                _state.value = updated
                persistSnapshotLocked(updated)
            }
        }
    }

    fun updateSettings(transform: (PomodoroSettings) -> PomodoroSettings) {
        scope.launch {
            awaitHydration()
            mutex.withLock {
                val oldSettings = _settings.value
                val updatedSettings = transform(oldSettings)
                if (updatedSettings == oldSettings) return@withLock

                _settings.value = updatedSettings
                preferencesStore.saveSettings(updatedSettings)

                val current = _state.value
                if (current.status == TimerStatus.IDLE) {
                    val newDuration = updatedSettings.durationMsFor(current.phase)
                    if (newDuration != current.totalDurationMs || newDuration != current.remainingMs) {
                        val updatedState = current.copy(
                            remainingMs = newDuration,
                            totalDurationMs = newDuration
                        )
                        _state.value = updatedState
                        persistSnapshotLocked(updatedState)
                    }
                }
            }
        }
    }

    suspend fun reconcileNow(fromBackgroundAlarm: Boolean = false) {
        awaitHydration()
        mutex.withLock {
            val current = _state.value
            if (current.status != TimerStatus.RUNNING) return@withLock

            val nowEpoch = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val remaining = computeLiveRemainingMsLocked(current, nowEpoch, nowElapsed)
            if (remaining <= 0L) {
                completeCurrentPhaseLocked(
                    completedAtEpochMs = nowEpoch,
                    emitNotification = true,
                    allowForegroundServiceStart = !fromBackgroundAlarm
                )
            } else {
                _state.value = current.copy(remainingMs = remaining)
            }
        }
    }

    private fun startTickerLocked() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(200L)
                var finished = false
                mutex.withLock {
                    val current = _state.value
                    if (current.status != TimerStatus.RUNNING) {
                        finished = true
                        return@withLock
                    }
                    val nowEpoch = System.currentTimeMillis()
                    val nowElapsed = SystemClock.elapsedRealtime()
                    val remaining = computeLiveRemainingMsLocked(current, nowEpoch, nowElapsed)
                    if (remaining <= 0L) {
                        completeCurrentPhaseLocked(
                            completedAtEpochMs = nowEpoch,
                            emitNotification = true,
                            allowForegroundServiceStart = true
                        )
                        finished = _state.value.status != TimerStatus.RUNNING
                    } else if (remaining != current.remainingMs) {
                        _state.value = current.copy(remainingMs = remaining)
                    }
                }
                if (finished) break
            }
        }
    }

    private fun stopTickerLocked() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private suspend fun completeCurrentPhaseLocked(
        completedAtEpochMs: Long,
        emitNotification: Boolean,
        allowForegroundServiceStart: Boolean
    ) {
        val current = _state.value
        val cfg = _settings.value
        stopTickerLocked()
        cancelCompletionAlarm()

        if (current.phase == TimerPhase.FOCUS) {
            val durationSeconds = (current.totalDurationMs / 1000L).coerceAtLeast(1L)
            val startedEpoch = current.sessionStartedEpochMs.takeIf { it > 0L }
                ?: (completedAtEpochMs - current.totalDurationMs).coerceAtLeast(0L)
            sessionRepository.recordCompletedFocusSession(
                startedAtEpochMs = startedEpoch,
                completedAtEpochMs = completedAtEpochMs,
                durationSeconds = durationSeconds
            )
        }

        val (nextPhase, nextCycleCount) = computeNextPhase(
            currentPhase = current.phase,
            completedFocusInCycle = current.completedFocusInCycle,
            sessionsBeforeLongBreak = cfg.sessionsBeforeLongBreak,
            countFocusAsCompleted = true
        )

        val shouldAutoStart = when (nextPhase) {
            TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> cfg.autoStartBreaks
            TimerPhase.FOCUS -> cfg.autoStartFocus
        }

        val nextDuration = cfg.durationMsFor(nextPhase)
        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()

        val nextState = if (shouldAutoStart) {
            savedBootCount = currentBootCount()
            TimerState(
                phase = nextPhase,
                status = TimerStatus.RUNNING,
                remainingMs = nextDuration,
                totalDurationMs = nextDuration,
                endTimeEpochMs = nowEpoch + nextDuration,
                endElapsedRealtimeMs = nowElapsed + nextDuration,
                savedAtElapsedRealtimeMs = nowElapsed,
                completedFocusInCycle = nextCycleCount,
                sessionStartedEpochMs = nowEpoch,
                isHydrated = true
            )
        } else {
            TimerState(
                phase = nextPhase,
                status = TimerStatus.IDLE,
                remainingMs = nextDuration,
                totalDurationMs = nextDuration,
                completedFocusInCycle = nextCycleCount,
                isHydrated = true
            )
        }

        _state.value = nextState
        persistSnapshotLocked(nextState)

        if (emitNotification) {
            notificationHelper.postCompletionAlert(
                completedPhase = current.phase,
                nextPhase = nextPhase,
                soundEnabled = cfg.soundEnabled,
                hapticEnabled = cfg.hapticEnabled
            )
        }

        if (nextState.status == TimerStatus.RUNNING) {
            startTickerLocked()
            scheduleCompletionAlarm(nextState.endElapsedRealtimeMs)
            if (allowForegroundServiceStart) {
                TimerForegroundService.sync(context)
            }
        } else {
            TimerForegroundService.stop(context)
        }
    }

    private fun computeLiveRemainingMsLocked(
        current: TimerState,
        nowEpoch: Long,
        nowElapsed: Long
    ): Long {
        if (current.status != TimerStatus.RUNNING) {
            return current.remainingMs.coerceAtLeast(0L)
        }
        val currentBoot = currentBootCount()
        val sameBoot = savedBootCount >= 0 &&
            currentBoot == savedBootCount &&
            current.savedAtElapsedRealtimeMs > 0L &&
            nowElapsed >= current.savedAtElapsedRealtimeMs

        val raw = if (sameBoot) {
            current.endElapsedRealtimeMs - nowElapsed
        } else {
            current.endTimeEpochMs - nowEpoch
        }
        return raw.coerceIn(0L, current.totalDurationMs.coerceAtLeast(0L))
    }

    private suspend fun persistSnapshotLocked(state: TimerState) {
        preferencesStore.saveTimerSnapshot(
            PersistedTimerSnapshot(
                hasSavedState = true,
                phase = state.phase,
                status = state.status,
                remainingMs = state.remainingMs,
                totalDurationMs = state.totalDurationMs,
                endTimeEpochMs = state.endTimeEpochMs,
                endElapsedRealtimeMs = state.endElapsedRealtimeMs,
                savedAtElapsedRealtimeMs = state.savedAtElapsedRealtimeMs,
                savedBootCount = savedBootCount,
                completedFocusInCycle = state.completedFocusInCycle,
                sessionStartedEpochMs = state.sessionStartedEpochMs
            )
        )
    }

    private fun scheduleCompletionAlarm(triggerAtElapsedRealtimeMs: Long) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsedRealtimeMs,
                completionAlarmPendingIntent()
            )
        } catch (_: Exception) {
            // Safe fallback: foreground ticker and next app resume still reconcile accurately.
        }
    }

    private fun cancelCompletionAlarm() {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(completionAlarmPendingIntent())
        } catch (_: Exception) {
            // Ignore safely.
        }
    }

    private fun completionAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = TimerAlarmReceiver.ACTION_TIMER_COMPLETE
        }
        return PendingIntent.getBroadcast(
            context,
            40,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun currentBootCount(): Int {
        return try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: Exception) {
            -1
        }
    }

    companion object {
        private const val RECENT_COMPLETION_ALERT_WINDOW_MS = 120_000L

        internal fun computeNextPhase(
            currentPhase: TimerPhase,
            completedFocusInCycle: Int,
            sessionsBeforeLongBreak: Int,
            countFocusAsCompleted: Boolean
        ): Pair<TimerPhase, Int> {
            val cycleTarget = sessionsBeforeLongBreak.coerceAtLeast(1)
            return when (currentPhase) {
                TimerPhase.FOCUS -> {
                    if (countFocusAsCompleted) {
                        val updatedCount = completedFocusInCycle.coerceAtLeast(0) + 1
                        if (updatedCount >= cycleTarget) {
                            TimerPhase.LONG_BREAK to updatedCount
                        } else {
                            TimerPhase.SHORT_BREAK to updatedCount
                        }
                    } else {
                        TimerPhase.SHORT_BREAK to completedFocusInCycle.coerceAtLeast(0)
                    }
                }
                TimerPhase.SHORT_BREAK -> TimerPhase.FOCUS to completedFocusInCycle.coerceAtLeast(0)
                TimerPhase.LONG_BREAK -> TimerPhase.FOCUS to 0
            }
        }
    }
}
