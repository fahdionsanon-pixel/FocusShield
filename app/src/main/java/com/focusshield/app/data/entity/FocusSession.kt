package com.focusshield.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_sessions")
data class FocusSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val startTime: Long,
    val targetDurationMin: Int,
    val actualDurationMin: Int,
    val completed: Boolean
)
