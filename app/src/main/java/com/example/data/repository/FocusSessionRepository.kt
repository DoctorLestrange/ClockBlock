package com.example.data.repository

import com.example.data.db.FocusSessionDao
import com.example.data.db.FocusSessionEntity
import com.example.domain.DailyFocusStat
import com.example.domain.FocusSessionRecord
import com.example.domain.FocusStatsSummary
import com.example.domain.TimeFormatting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class FocusSessionRepository(
    private val dao: FocusSessionDao
) {
    fun observeStatsSummary(clockEpochFlow: Flow<Long>): Flow<FocusStatsSummary> =
        combine(dao.observeAllSessions(), clockEpochFlow) { entities, nowEpochMs ->
            computeSummary(entities, nowEpochMs)
        }

    suspend fun recordCompletedFocusSession(
        startedAtEpochMs: Long,
        completedAtEpochMs: Long,
        durationSeconds: Long
    ) {
        if (durationSeconds <= 0L) return
        val safeCompleted = completedAtEpochMs.coerceAtLeast(startedAtEpochMs)
        val dateKey = TimeFormatting.dateKeyForEpoch(safeCompleted)
        dao.insertSession(
            FocusSessionEntity(
                startedAtEpochMs = startedAtEpochMs,
                completedAtEpochMs = safeCompleted,
                durationSeconds = durationSeconds,
                dateKey = dateKey
            )
        )
    }

    suspend fun restoreSession(record: FocusSessionRecord) {
        dao.insertSession(
            FocusSessionEntity(
                id = record.id,
                startedAtEpochMs = record.startedAtEpochMs,
                completedAtEpochMs = record.completedAtEpochMs,
                durationSeconds = record.durationSeconds,
                dateKey = record.dateKey
            )
        )
    }

    suspend fun deleteSession(id: Long) {
        dao.deleteSessionById(id)
    }

    suspend fun clearAllSessions() {
        dao.clearAllSessions()
    }

    internal fun computeSummary(
        entities: List<FocusSessionEntity>,
        nowEpochMs: Long
    ): FocusStatsSummary {
        val buckets = TimeFormatting.buildLast7Days(nowEpochMs)
        val todayKey = TimeFormatting.dateKeyForEpoch(nowEpochMs)
        val byDate = entities.groupBy { it.dateKey }

        val dailyStats = buckets.map { bucket ->
            val daySessions = byDate[bucket.dateKey].orEmpty()
            DailyFocusStat(
                dateKey = bucket.dateKey,
                shortDayLabel = bucket.shortDayLabel,
                fullDateLabel = bucket.fullDateLabel,
                totalSeconds = daySessions.sumOf { it.durationSeconds },
                sessionCount = daySessions.size,
                isToday = bucket.isToday
            )
        }

        val todayEntities = byDate[todayKey].orEmpty()
        val todaySeconds = todayEntities.sumOf { it.durationSeconds }
        val weekSeconds = dailyStats.sumOf { it.totalSeconds }
        val weekSessions = dailyStats.sumOf { it.sessionCount }
        val allTimeSeconds = entities.sumOf { it.durationSeconds }
        val allTimeSessions = entities.size
        val averageSeconds = if (allTimeSessions > 0) allTimeSeconds / allTimeSessions else 0L
        val streak = TimeFormatting.calculateCurrentStreakDays(
            activeDateKeys = byDate.keys,
            nowEpochMs = nowEpochMs
        )

        val recent = entities.take(50).map { entity ->
            FocusSessionRecord(
                id = entity.id,
                startedAtEpochMs = entity.startedAtEpochMs,
                completedAtEpochMs = entity.completedAtEpochMs,
                durationSeconds = entity.durationSeconds,
                dateKey = entity.dateKey
            )
        }

        return FocusStatsSummary(
            todaySeconds = todaySeconds,
            todaySessions = todayEntities.size,
            weekSeconds = weekSeconds,
            weekSessions = weekSessions,
            allTimeSeconds = allTimeSeconds,
            allTimeSessions = allTimeSessions,
            averageSessionSeconds = averageSeconds,
            currentStreakDays = streak,
            last7Days = dailyStats,
            recentSessions = recent
        )
    }
}
