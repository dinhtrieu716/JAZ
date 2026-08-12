package com.jaz.app.core.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity lưu cache local của ai_conversations.
 * Tất cả các trường nội dung (questionText, summary, steps, finalAnswer, followUps)
 * được lưu dưới dạng ciphertext AES-GCM — giống hệt cấu trúc Supabase.
 * subject và topic KHÔNG mã hóa (dùng để tìm kiếm/gợi ý ôn tập trong bộ nhớ).
 *
 * pendingSync = true: hàng này chưa được đẩy lên Supabase (tạo lúc offline).
 * pendingImageBytes: encrypted image bytes chờ upload khi có internet.
 */
@Entity(tableName = "ai_conversations_cache")
data class AiConversationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val topic: String,
    val questionText: String,
    val summary: String,
    val stepsJson: String,
    val finalAnswer: String,
    val followUpsJson: String,
    val isBookmarked: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val imagePath: String?,
    val pendingSync: Boolean = false,
    val pendingImageBytes: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AiConversationEntity) return false
        return id == other.id && updatedAt == other.updatedAt
    }

    override fun hashCode(): Int = id.hashCode()
}
