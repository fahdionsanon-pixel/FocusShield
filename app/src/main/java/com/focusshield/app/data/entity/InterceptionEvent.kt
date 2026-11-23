package com.focusshield.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "interception_events")
data class InterceptionEvent(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val appPackage: String,
    val actionTaken: String
) {
    companion object {
        const val ACTION_REDIRECTED_READING = "REDIRECTED_READING"
        const val ACTION_CLOSED = "CLOSED"
        const val ACTION_BYPASSED = "BYPASSED"
    }
}
