package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "focus_sessions",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["completedAtEpochMs"])
    ]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAtEpochMs: Long,
    val completedAtEpochMs: Long,
    val durationSeconds: Long,
    val dateKey: String
)
