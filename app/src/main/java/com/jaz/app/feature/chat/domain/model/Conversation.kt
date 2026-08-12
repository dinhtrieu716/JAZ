package com.jaz.app.feature.chat.domain.model

/** Domain model cho một cuộc hội thoại. */
data class Conversation(
    val id: String,
    val userId: String,
    val topicId: String = "general",
    val title: String = "Cuộc trò chuyện mới",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
