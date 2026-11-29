package com.example

import com.example.data.db.FocusSessionDao
import com.example.data.db.FocusSessionEntity
import com.example.data.repository.FocusSessionRepository
import com.example.domain.PomodoroSettings
import com.example.domain.TimeFormatting
import com.example.domain.TimerPhase
import com.example.service.TimerController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun formatCountdown_usesCeilingSecondsWithoutJitter() {
        assertEquals("00:00", TimeFormatting.formatCountdown(0L))
        assertEquals("00:00", TimeFormatting.formatCountdown(-500L))
        assertEquals("00:01", TimeFormatting.formatCountdown(1L))
        assertEquals("00:01", TimeFormatting.formatCountdown(999L))
        assertEquals("00:01", TimeFormatting.formatCountdown(1000L))
        assertEquals("00:02", TimeFormatting.formatCountdown(1001L))
        assertEquals("25:00", TimeFormatting.formatCountdown(25 * 60_000L))
        assertEquals("1:05:00", TimeFormatting.formatCountdown(65 * 60_000L))
    }

    @Test
    fun formatDurationSummary_formatsHoursAndMinutesCleanly() {
        assertEquals("0m", TimeFormatting.formatDurationSummary(0L))
        assertEquals("<1m", TimeFormatting.formatDurationSummary(30L))
        assertEquals("25m", TimeFormatting.formatDurationSummary(1500L))
        assertEquals("1h", TimeFormatting.formatDurationSummary(3600L))
        assertEquals("1h 40m", TimeFormatting.formatDurationSummary(6000L))
    }

    @Test
    fun computeNextPhase_followsStandardAndReducedCycleTargets() {
        assertEquals(
            TimerPhase.SHORT_BREAK to 1,
            TimerController.computeNextPhase(TimerPhase.FOCUS, 0, 4, countFocusAsCompleted = true)
        )
        assertEquals(
            TimerPhase.LONG_BREAK to 4,
            TimerController.computeNextPhase(TimerPhase.FOCUS, 3, 4, countFocusAsCompleted = true)
        )
        // Lowering sessionsBeforeLongBreak mid-cycle still triggers LONG_BREAK without skipping it
        assertEquals(
            TimerPhase.LONG_BREAK to 4,
            TimerController.computeNextPhase(TimerPhase.FOCUS, 3, 2, countFocusAsCompleted = true)
        )
        assertEquals(
            TimerPhase.FOCUS to 0,
            TimerController.computeNextPhase(TimerPhase.LONG_BREAK, 4, 4, countFocusAsCompleted = true)
        )
        // Skipping an incomplete focus session should not increment completed count
        assertEquals(
            TimerPhase.SHORT_BREAK to 2,
            TimerController.computeNextPhase(TimerPhase.FOCUS, 2, 4, countFocusAsCompleted = false)
        )
    }

    @Test
    fun pomodoroSettings_clampsOutOfRangeDurations() {
        val extremeLow = PomodoroSettings(focusMinutes = 0, shortBreakMinutes = 0, longBreakMinutes = 1)
        assertEquals(5 * 60_000L, extremeLow.durationMsFor(TimerPhase.FOCUS))
        assertEquals(1 * 60_000L, extremeLow.durationMsFor(TimerPhase.SHORT_BREAK))
        assertEquals(5 * 60_000L, extremeLow.durationMsFor(TimerPhase.LONG_BREAK))

        val extremeHigh = PomodoroSettings(focusMinutes = 999, shortBreakMinutes = 999, longBreakMinutes = 999)
        assertEquals(120 * 60_000L, extremeHigh.durationMsFor(TimerPhase.FOCUS))
        assertEquals(30 * 60_000L, extremeHigh.durationMsFor(TimerPhase.SHORT_BREAK))
        assertEquals(60 * 60_000L, extremeHigh.durationMsFor(TimerPhase.LONG_BREAK))
    }

    @Test
    fun calculateStreak_countsConsecutiveDaysEndingTodayOrYesterday() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 29, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val active = setOf("2026-11-29", "2026-11-28", "2026-11-27", "2026-11-25")
        assertEquals(3, TimeFormatting.calculateCurrentStreakDays(active, now))

        val yesterdayOnly = setOf("2026-11-28", "2026-11-27")
        assertEquals(2, TimeFormatting.calculateCurrentStreakDays(yesterdayOnly, now))

        val stale = setOf("2026-11-26")
        assertEquals(0, TimeFormatting.calculateCurrentStreakDays(stale, now))
    }

    @Test
    fun repositoryComputeSummary_aggregatesTodayWeekAllTimeAndStreakAccurately() {
        val dummyDao = object : FocusSessionDao {
            override fun observeAllSessions(): Flow<List<FocusSessionEntity>> = flowOf(emptyList())
            override suspend fun insertSession(session: FocusSessionEntity): Long = 1L
            override suspend fun deleteSessionById(id: Long) = Unit
            override suspend fun clearAllSessions() = Unit
        }
        val repo = FocusSessionRepository(dummyDao)

        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 29, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val entities = listOf(
            FocusSessionEntity(id = 1, startedAtEpochMs = now - 1500_000L, completedAtEpochMs = now, durationSeconds = 1500L, dateKey = "2026-11-29"),
            FocusSessionEntity(id = 2, startedAtEpochMs = now - 3600_000L, completedAtEpochMs = now - 2100_000L, durationSeconds = 1500L, dateKey = "2026-11-29"),
            FocusSessionEntity(id = 3, startedAtEpochMs = now - 86_400_000L, completedAtEpochMs = now - 84_900_000L, durationSeconds = 3000L, dateKey = "2026-11-28"),
            FocusSessionEntity(id = 4, startedAtEpochMs = now - 864_000_000L, completedAtEpochMs = now - 862_500_000L, durationSeconds = 1800L, dateKey = "2026-11-19")
        )

        val summary = repo.computeSummary(entities, now)
        assertEquals(3000L, summary.todaySeconds)
        assertEquals(2, summary.todaySessions)
        assertEquals(6000L, summary.weekSeconds)
        assertEquals(3, summary.weekSessions)
        assertEquals(7800L, summary.allTimeSeconds)
        assertEquals(4, summary.allTimeSessions)
        assertEquals(1950L, summary.averageSessionSeconds)
        assertEquals(2, summary.currentStreakDays)
        assertEquals(7, summary.last7Days.size)
        assertEquals("2026-11-29", summary.last7Days.last().dateKey)
    }
}
