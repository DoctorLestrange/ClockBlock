package com.example.domain

enum class TimerPhase {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK;

    companion object {
        fun fromNameOrDefault(value: String?): TimerPhase =
            entries.firstOrNull { it.name == value } ?: FOCUS
    }
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED;

    companion object {
        fun fromNameOrDefault(value: String?): TimerStatus =
            entries.firstOrNull { it.name == value } ?: IDLE
    }
}

enum class AppThemeMode {
    DARK_GRAPHITE,
    LIGHT_PAPER;

    fun toggled(): AppThemeMode = when (this) {
        DARK_GRAPHITE -> LIGHT_PAPER
        LIGHT_PAPER -> DARK_GRAPHITE
    }

    companion object {
        fun fromNameOrDefault(value: String?): AppThemeMode =
            entries.firstOrNull { it.name == value } ?: DARK_GRAPHITE
    }
}

data class PomodoroSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
    val autoStartBreaks: Boolean = false,
    val autoStartFocus: Boolean = false,
    val keepScreenOn: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.DARK_GRAPHITE
) {
    fun durationMsFor(phase: TimerPhase): Long = when (phase) {
        TimerPhase.FOCUS -> focusMinutes.coerceIn(MIN_FOCUS_MINUTES, MAX_FOCUS_MINUTES) * 60_000L
        TimerPhase.SHORT_BREAK -> shortBreakMinutes.coerceIn(MIN_SHORT_BREAK_MINUTES, MAX_SHORT_BREAK_MINUTES) * 60_000L
        TimerPhase.LONG_BREAK -> longBreakMinutes.coerceIn(MIN_LONG_BREAK_MINUTES, MAX_LONG_BREAK_MINUTES) * 60_000L
    }

    companion object {
        const val MIN_FOCUS_MINUTES = 5
        const val MAX_FOCUS_MINUTES = 120
        const val MIN_SHORT_BREAK_MINUTES = 1
        const val MAX_SHORT_BREAK_MINUTES = 30
        const val MIN_LONG_BREAK_MINUTES = 5
        const val MAX_LONG_BREAK_MINUTES = 60
        const val MIN_SESSIONS_BEFORE_LONG_BREAK = 2
        const val MAX_SESSIONS_BEFORE_LONG_BREAK = 8
    }
}

data class TimerState(
    val phase: TimerPhase = TimerPhase.FOCUS,
    val status: TimerStatus = TimerStatus.IDLE,
    val remainingMs: Long = 25 * 60_000L,
    val totalDurationMs: Long = 25 * 60_000L,
    val endTimeEpochMs: Long = 0L,
    val endElapsedRealtimeMs: Long = 0L,
    val savedAtElapsedRealtimeMs: Long = 0L,
    val completedFocusInCycle: Int = 0,
    val sessionStartedEpochMs: Long = 0L,
    val isHydrated: Boolean = false
) {
    val progress: Float
        get() {
            if (totalDurationMs <= 0L) return 0f
            return (1f - (remainingMs.toFloat() / totalDurationMs.toFloat())).coerceIn(0f, 1f)
        }
}

data class DailyFocusStat(
    val dateKey: String,
    val shortDayLabel: String,
    val fullDateLabel: String,
    val totalSeconds: Long,
    val sessionCount: Int,
    val isToday: Boolean
)

data class FocusSessionRecord(
    val id: Long,
    val startedAtEpochMs: Long,
    val completedAtEpochMs: Long,
    val durationSeconds: Long,
    val dateKey: String
)

data class FocusStatsSummary(
    val todaySeconds: Long = 0L,
    val todaySessions: Int = 0,
    val weekSeconds: Long = 0L,
    val weekSessions: Int = 0,
    val allTimeSeconds: Long = 0L,
    val allTimeSessions: Int = 0,
    val averageSessionSeconds: Long = 0L,
    val currentStreakDays: Int = 0,
    val last7Days: List<DailyFocusStat> = emptyList(),
    val recentSessions: List<FocusSessionRecord> = emptyList()
)
