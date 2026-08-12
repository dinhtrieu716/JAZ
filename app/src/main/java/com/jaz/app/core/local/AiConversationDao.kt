package com.jaz.app.core.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AiConversationDao {

    @Query("SELECT * FROM ai_conversations_cache WHERE userId = :userId ORDER BY updatedAt DESC")
    fun observeByUser(userId: String): Flow<List<AiConversationEntity>>

    @Query("SELECT * FROM ai_conversations_cache WHERE userId = :userId ORDER BY updatedAt DESC")
    suspend fun getByUser(userId: String): List<AiConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AiConversationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AiConversationEntity>)

    @Query("UPDATE ai_conversations_cache SET isBookmarked = :bookmarked, updatedAt = :now WHERE id = :id")
    suspend fun setBookmark(id: String, bookmarked: Boolean, now: Long)

    @Query("UPDATE ai_conversations_cache SET followUpsJson = :followUpsJson, updatedAt = :now WHERE id = :id")
    suspend fun updateFollowUps(id: String, followUpsJson: String, now: Long)

    @Query("SELECT * FROM ai_conversations_cache WHERE pendingSync = 1 AND userId = :userId")
    suspend fun getPendingSyncs(userId: String): List<AiConversationEntity>

    @Query("UPDATE ai_conversations_cache SET pendingSync = 0, pendingImageBytes = NULL, imagePath = :imagePath WHERE id = :id")
    suspend fun markSynced(id: String, imagePath: String?)

    @Query("DELETE FROM ai_conversations_cache WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
