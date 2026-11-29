package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppThemeMode
import com.example.domain.PomodoroSettings
import com.example.domain.TimerPhase
import com.example.domain.TimerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.clockBlockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clockblock_timer_store",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class PersistedTimerSnapshot(
    val hasSavedState: Boolean,
    val phase: TimerPhase,
    val status: TimerStatus,
    val remainingMs: Long,
    val totalDurationMs: Long,
    val endTimeEpochMs: Long,
    val endElapsedRealtimeMs: Long,
    val savedAtElapsedRealtimeMs: Long,
    val savedBootCount: Int,
    val completedFocusInCycle: Int,
    val sessionStartedEpochMs: Long
)

class TimerPreferencesStore(private val context: Context) {

    private object Keys {
        // Settings
        val FOCUS_MINUTES = intPreferencesKey("settings_focus_minutes")
        val SHORT_BREAK_MINUTES = intPreferencesKey("settings_short_break_minutes")
        val LONG_BREAK_MINUTES = intPreferencesKey("settings_long_break_minutes")
        val SESSIONS_BEFORE_LONG_BREAK = intPreferencesKey("settings_sessions_before_long_break")
        val AUTO_START_BREAKS = booleanPreferencesKey("settings_auto_start_breaks")
        val AUTO_START_FOCUS = booleanPreferencesKey("settings_auto_start_focus")
        val KEEP_SCREEN_ON = booleanPreferencesKey("settings_keep_screen_on")
        val SOUND_ENABLED = booleanPreferencesKey("settings_sound_enabled")
        val HAPTIC_ENABLED = booleanPreferencesKey("settings_haptic_enabled")
        val THEME_MODE = stringPreferencesKey("settings_theme_mode")

        // Timer state snapshot
        val HAS_SAVED_STATE = booleanPreferencesKey("timer_has_saved_state")
        val PHASE = stringPreferencesKey("timer_phase")
        val STATUS = stringPreferencesKey("timer_status")
        val REMAINING_MS = longPreferencesKey("timer_remaining_ms")
        val TOTAL_DURATION_MS = longPreferencesKey("timer_total_duration_ms")
        val END_TIME_EPOCH_MS = longPreferencesKey("timer_end_time_epoch_ms")
        val END_ELAPSED_REALTIME_MS = longPreferencesKey("timer_end_elapsed_realtime_ms")
        val SAVED_AT_ELAPSED_MS = longPreferencesKey("timer_saved_at_elapsed_ms")
        val SAVED_BOOT_COUNT = intPreferencesKey("timer_saved_boot_count")
        val COMPLETED_IN_CYCLE = intPreferencesKey("timer_completed_in_cycle")
        val SESSION_STARTED_EPOCH_MS = longPreferencesKey("timer_session_started_epoch_ms")
    }

    private val safePreferencesFlow: Flow<Preferences> = context.clockBlockDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val settingsFlow: Flow<PomodoroSettings> = safePreferencesFlow.map { prefs ->
        parseSettings(prefs)
    }

    suspend fun readInitialData(): Pair<PomodoroSettings, PersistedTimerSnapshot> {
        val prefs = safePreferencesFlow.first()
        val settings = parseSettings(prefs)
        val defaultDurationMs = settings.durationMsFor(TimerPhase.FOCUS)
        val snapshot = PersistedTimerSnapshot(
            hasSavedState = prefs[Keys.HAS_SAVED_STATE] ?: false,
            phase = TimerPhase.fromNameOrDefault(prefs[Keys.PHASE]),
            status = TimerStatus.fromNameOrDefault(prefs[Keys.STATUS]),
            remainingMs = prefs[Keys.REMAINING_MS] ?: defaultDurationMs,
            totalDurationMs = prefs[Keys.TOTAL_DURATION_MS] ?: defaultDurationMs,
            endTimeEpochMs = prefs[Keys.END_TIME_EPOCH_MS] ?: 0L,
            endElapsedRealtimeMs = prefs[Keys.END_ELAPSED_REALTIME_MS] ?: 0L,
            savedAtElapsedRealtimeMs = prefs[Keys.SAVED_AT_ELAPSED_MS] ?: 0L,
            savedBootCount = prefs[Keys.SAVED_BOOT_COUNT] ?: -1,
            completedFocusInCycle = (prefs[Keys.COMPLETED_IN_CYCLE] ?: 0).coerceAtLeast(0),
            sessionStartedEpochMs = prefs[Keys.SESSION_STARTED_EPOCH_MS] ?: 0L
        )
        return settings to snapshot
    }

    suspend fun saveSettings(settings: PomodoroSettings) {
        context.clockBlockDataStore.edit { prefs ->
            prefs[Keys.FOCUS_MINUTES] = settings.focusMinutes.coerceIn(
                PomodoroSettings.MIN_FOCUS_MINUTES,
                PomodoroSettings.MAX_FOCUS_MINUTES
            )
            prefs[Keys.SHORT_BREAK_MINUTES] = settings.shortBreakMinutes.coerceIn(
                PomodoroSettings.MIN_SHORT_BREAK_MINUTES,
                PomodoroSettings.MAX_SHORT_BREAK_MINUTES
            )
            prefs[Keys.LONG_BREAK_MINUTES] = settings.longBreakMinutes.coerceIn(
                PomodoroSettings.MIN_LONG_BREAK_MINUTES,
                PomodoroSettings.MAX_LONG_BREAK_MINUTES
            )
            prefs[Keys.SESSIONS_BEFORE_LONG_BREAK] = settings.sessionsBeforeLongBreak.coerceIn(
                PomodoroSettings.MIN_SESSIONS_BEFORE_LONG_BREAK,
                PomodoroSettings.MAX_SESSIONS_BEFORE_LONG_BREAK
            )
            prefs[Keys.AUTO_START_BREAKS] = settings.autoStartBreaks
            prefs[Keys.AUTO_START_FOCUS] = settings.autoStartFocus
            prefs[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            prefs[Keys.SOUND_ENABLED] = settings.soundEnabled
            prefs[Keys.HAPTIC_ENABLED] = settings.hapticEnabled
            prefs[Keys.THEME_MODE] = settings.themeMode.name
        }
    }

    suspend fun saveTimerSnapshot(snapshot: PersistedTimerSnapshot) {
        context.clockBlockDataStore.edit { prefs ->
            prefs[Keys.HAS_SAVED_STATE] = true
            prefs[Keys.PHASE] = snapshot.phase.name
            prefs[Keys.STATUS] = snapshot.status.name
            prefs[Keys.REMAINING_MS] = snapshot.remainingMs.coerceAtLeast(0L)
            prefs[Keys.TOTAL_DURATION_MS] = snapshot.totalDurationMs.coerceAtLeast(1000L)
            prefs[Keys.END_TIME_EPOCH_MS] = snapshot.endTimeEpochMs
            prefs[Keys.END_ELAPSED_REALTIME_MS] = snapshot.endElapsedRealtimeMs
            prefs[Keys.SAVED_AT_ELAPSED_MS] = snapshot.savedAtElapsedRealtimeMs
            prefs[Keys.SAVED_BOOT_COUNT] = snapshot.savedBootCount
            prefs[Keys.COMPLETED_IN_CYCLE] = snapshot.completedFocusInCycle.coerceAtLeast(0)
            prefs[Keys.SESSION_STARTED_EPOCH_MS] = snapshot.sessionStartedEpochMs
        }
    }

    private fun parseSettings(prefs: Preferences): PomodoroSettings {
        return PomodoroSettings(
            focusMinutes = (prefs[Keys.FOCUS_MINUTES] ?: 25).coerceIn(
                PomodoroSettings.MIN_FOCUS_MINUTES,
                PomodoroSettings.MAX_FOCUS_MINUTES
            ),
            shortBreakMinutes = (prefs[Keys.SHORT_BREAK_MINUTES] ?: 5).coerceIn(
                PomodoroSettings.MIN_SHORT_BREAK_MINUTES,
                PomodoroSettings.MAX_SHORT_BREAK_MINUTES
            ),
            longBreakMinutes = (prefs[Keys.LONG_BREAK_MINUTES] ?: 15).coerceIn(
                PomodoroSettings.MIN_LONG_BREAK_MINUTES,
                PomodoroSettings.MAX_LONG_BREAK_MINUTES
            ),
            sessionsBeforeLongBreak = (prefs[Keys.SESSIONS_BEFORE_LONG_BREAK] ?: 4).coerceIn(
                PomodoroSettings.MIN_SESSIONS_BEFORE_LONG_BREAK,
                PomodoroSettings.MAX_SESSIONS_BEFORE_LONG_BREAK
            ),
            autoStartBreaks = prefs[Keys.AUTO_START_BREAKS] ?: false,
            autoStartFocus = prefs[Keys.AUTO_START_FOCUS] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
            themeMode = AppThemeMode.fromNameOrDefault(prefs[Keys.THEME_MODE])
        )
    }
}
