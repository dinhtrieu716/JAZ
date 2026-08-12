package com.jaz.app.feature.chat.domain.repository

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.domain.model.Message
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    /**
     * Gửi tin nhắn tới Gemini AI và nhận phản hồi dạng stream.
     * Emit từng phần của câu trả lời khi nhận được.
     */
    fun sendMessageStream(
        conversationId: String,
        userMessage: String,
        history: List<Message>
    ): Flow<String>

    /** Lấy lịch sử chat của một conversation từ Supabase. */
    suspend fun getChatHistory(conversationId: String): Resource<List<Message>>

    /** Lưu tin nhắn vào Supabase. */
    suspend fun saveMessage(message: Message): Resource<Message>

    /** Tạo conversation mới. */
    suspend fun createConversation(userId: String, topicId: String, title: String): Resource<String>
}
