package com.jaz.app.feature.chat.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** DTO cho tin nhắn lưu trên Supabase. */
@Serializable
data class MessageDto(
    @SerialName("id") val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("role") val role: String,       // "user" | "ai"
    @SerialName("content") val content: String,
    @SerialName("timestamp") val timestamp: Long = System.currentTimeMillis()
)
