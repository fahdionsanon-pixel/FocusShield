package com.focusshield.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.focusshield.app.data.entity.InterceptionEvent
import kotlinx.coroutines.flow.Flow

@Dao
interface InterceptionEventDao {

    @Insert
    suspend fun insert(event: InterceptionEvent): Long

    @Query(
        "SELECT COUNT(*) FROM interception_events " +
            "WHERE actionTaken = :action AND timestamp >= :startOfDayMillis"
    )
    fun observeCountByActionSince(action: String, startOfDayMillis: Long): Flow<Int>

    @Query(
        "SELECT * FROM interception_events " +
            "WHERE timestamp >= :startOfDayMillis ORDER BY timestamp DESC"
    )
    fun observeEventsSince(startOfDayMillis: Long): Flow<List<InterceptionEvent>>
}
