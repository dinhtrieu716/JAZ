package com.jaz.app.feature.chat.domain.repository

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.domain.model.AiConversationHistory
import com.jaz.app.feature.chat.domain.model.AiQuestion
import com.jaz.app.feature.chat.domain.model.ParsedAiAnswer

interface AiHistoryRepository {
    /**
     * Lưu một câu hỏi + câu trả lời mới, trả về id cuộc hội thoại.
     * [imageBytes] (nếu có, VD ảnh JPEG đã nén) sẽ được mã hóa và lưu lên Supabase Storage.
     */
    suspend fun saveConversation(
        userId: String,
        question: AiQuestion,
        answer: ParsedAiAnswer,
        imageBytes: ByteArray? = null
    ): Resource<String>

    /** Cập nhật danh sách câu hỏi tiếp theo (follow-up) của một cuộc hội thoại. */
    suspend fun appendFollowUp(conversationId: String, followUps: List<Pair<String, String>>): Resource<Unit>

    /** Lấy toàn bộ lịch sử Ask AI của người dùng, mới nhất trước. */
    suspend fun getHistory(userId: String): Resource<List<AiConversationHistory>>

    /** Đánh dấu / bỏ đánh dấu một cuộc hội thoại quan trọng. */
    suspend fun setBookmark(conversationId: String, bookmarked: Boolean): Resource<Unit>

    /** Tải và giải mã ảnh đính kèm từ Supabase Storage theo [imagePath]. */
    suspend fun downloadImage(imagePath: String): Resource<ByteArray>
}
