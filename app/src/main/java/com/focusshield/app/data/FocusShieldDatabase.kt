package com.focusshield.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.focusshield.app.data.dao.FocusSessionDao
import com.focusshield.app.data.dao.InterceptionEventDao
import com.focusshield.app.data.entity.FocusSession
import com.focusshield.app.data.entity.InterceptionEvent

@Database(
    entities = [InterceptionEvent::class, FocusSession::class],
    version = 1,
    exportSchema = false
)
abstract class FocusShieldDatabase : RoomDatabase() {

    abstract fun interceptionEventDao(): InterceptionEventDao
    abstract fun focusSessionDao(): FocusSessionDao

    companion object {
        @Volatile
        private var INSTANCE: FocusShieldDatabase? = null

        fun getInstance(context: Context): FocusShieldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusShieldDatabase::class.java,
                    "focus_shield.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
