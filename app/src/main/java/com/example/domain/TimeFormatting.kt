package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DayBucket(
    val dateKey: String,
    val shortDayLabel: String,
    val fullDateLabel: String,
    val isToday: Boolean
)

object TimeFormatting {

    /**
     * Formats countdown milliseconds using ceiling-to-second semantics while > 0 so that
     * e.g. 24:59.8 displays as 25:00 at start and 00:00.4 displays as 00:01 before reaching 00:00.
     */
    fun formatCountdown(remainingMs: Long): String {
        val clampedMs = remainingMs.coerceAtLeast(0L)
        val totalSeconds = if (clampedMs == 0L) 0L else (clampedMs + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationSummary(totalSeconds: Long): String {
        val safeSeconds = totalSeconds.coerceAtLeast(0L)
        val totalMinutes = safeSeconds / 60L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            totalMinutes > 0L -> "${totalMinutes}m"
            safeSeconds > 0L -> "<1m"
            else -> "0m"
        }
    }

    fun formatSessionTimestamp(epochMs: Long): String {
        val formatter = SimpleDateFormat("MMM d · HH:mm", Locale.getDefault())
        return formatter.format(Date(epochMs))
    }

    fun dateKeyForEpoch(epochMs: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date(epochMs))
    }

    fun buildLast7Days(nowEpochMs: Long = System.currentTimeMillis()): List<DayBucket> {
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val shortDayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val fullDateFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val todayKey = keyFormat.format(cal.time)
        val buckets = ArrayList<DayBucket>(7)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        repeat(7) {
            val date = cal.time
            val key = keyFormat.format(date)
            buckets.add(
                DayBucket(
                    dateKey = key,
                    shortDayLabel = shortDayFormat.format(date).take(3),
                    fullDateLabel = fullDateFormat.format(date),
                    isToday = key == todayKey
                )
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return buckets
    }

    fun calculateCurrentStreakDays(
        activeDateKeys: Set<String>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Int {
        if (activeDateKeys.isEmpty()) return 0
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val todayKey = keyFormat.format(cal.time)
        // If user hasn't focused today yet, still count streak ending yesterday so it doesn't prematurely zero out.
        if (todayKey !in activeDateKeys) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            if (keyFormat.format(cal.time) !in activeDateKeys) {
                return 0
            }
        }

        var streak = 0
        while (keyFormat.format(cal.time) in activeDateKeys) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
            if (streak > 3650) break
        }
        return streak
    }
}
