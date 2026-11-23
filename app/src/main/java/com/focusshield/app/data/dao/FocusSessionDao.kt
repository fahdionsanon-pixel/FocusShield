package com.focusshield.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.focusshield.app.data.entity.FocusSession
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {

    @Insert
    suspend fun insert(session: FocusSession): Long

    @Query(
        "SELECT COALESCE(SUM(actualDurationMin), 0) FROM focus_sessions " +
            "WHERE startTime >= :startOfDayMillis"
    )
    fun observeFocusMinutesSince(startOfDayMillis: Long): Flow<Int>

    @Query("SELECT * FROM focus_sessions ORDER BY startTime DESC LIMIT 20")
    fun observeRecentSessions(): Flow<List<FocusSession>>
}
