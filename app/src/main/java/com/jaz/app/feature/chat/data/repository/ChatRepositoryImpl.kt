package com.jaz.app.feature.chat.data.repository

import com.jaz.app.core.network.GeminiClient
import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.data.dto.MessageDto
import com.jaz.app.feature.chat.domain.model.Conversation
import com.jaz.app.feature.chat.domain.model.Message
import com.jaz.app.feature.chat.domain.model.MessageRole
import com.jaz.app.feature.chat.domain.repository.ChatRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val supabase: SupabaseClient,
    private val geminiClient: GeminiClient
) : ChatRepository {

    override fun sendMessageStream(
        conversationId: String,
        userMessage: String,
        history: List<Message>
    ): Flow<String> {
        // Chuyển lịch sử thành danh sách (userMsg, aiMsg) để GeminiClient hiểu
        val geminiHistory = buildGeminiHistory(history)
        return geminiClient.sendMessageStream(geminiHistory, userMessage)
    }

    override suspend fun getChatHistory(conversationId: String): Resource<List<Message>> {
        return try {
            val dtos = supabase.from(Constants.TABLE_MESSAGES)
                .select {
                    filter { eq("conversation_id", conversationId) }
                    order("timestamp", Order.ASCENDING)
                }
                .decodeList<MessageDto>()
            Resource.Success(dtos.map { it.toDomain() })
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải lịch sử chat")
        }
    }

    override suspend fun saveMessage(message: Message): Resource<Message> {
        return try {
            val dto = message.toDto()
            supabase.from(Constants.TABLE_MESSAGES).insert(dto)
            Resource.Success(message)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể lưu tin nhắn")
        }
    }

    override suspend fun createConversation(
        userId: String,
        topicId: String,
        title: String
    ): Resource<String> {
        return try {
            val id = UUID.randomUUID().toString()
            supabase.from(Constants.TABLE_CONVERSATIONS).insert(
                mapOf(
                    "id" to id,
                    "user_id" to userId,
                    "topic_id" to topicId,
                    "title" to title,
                    "created_at" to System.currentTimeMillis()
                )
            )
            Resource.Success(id)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tạo cuộc hội thoại")
        }
    }

    // Xây dựng lịch sử hội thoại cho Gemini (pair of user/ai messages)
    private fun buildGeminiHistory(history: List<Message>): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var i = 0
        while (i < history.size - 1) {
            val msg = history[i]
            val next = history[i + 1]
            if (msg.role == MessageRole.USER && next.role == MessageRole.AI) {
                result.add(Pair(msg.content, next.content))
                i += 2
            } else {
                i++
            }
        }
        return result
    }

    private fun MessageDto.toDomain() = Message(
        id = id,
        conversationId = conversationId,
        role = if (role == "user") MessageRole.USER else MessageRole.AI,
        content = content,
        timestamp = timestamp
    )

    private fun Message.toDto() = MessageDto(
        id = id.ifBlank { UUID.randomUUID().toString() },
        conversationId = conversationId,
        role = if (role == MessageRole.USER) "user" else "ai",
        content = content,
        timestamp = timestamp
    )
}
