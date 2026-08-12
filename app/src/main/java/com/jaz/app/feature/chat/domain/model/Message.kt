package com.jaz.app.feature.chat.domain.model

/** Vai trò của người gửi trong cuộc hội thoại. */
enum class MessageRole { USER, AI }

/** Domain model cho một tin nhắn trong chat. */
data class Message(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false  // true khi AI đang phản hồi streaming
)
