package com.jaz.app.core.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AiConversationEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun aiConversationDao(): AiConversationDao
}
