package com.jaz.app.feature.chat.domain.model

/** Một cuộc hội thoại Ask AI đã được lưu lại (câu hỏi + câu trả lời + các câu hỏi tiếp theo). */
data class AiConversationHistory(
    val id: String,
    val subject: Subject,
    val topic: String,
    val questionText: String,
    val answer: ParsedAiAnswer,
    val followUpHistory: List<Pair<String, String>> = emptyList(),
    val isBookmarked: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    // Đường dẫn ảnh đính kèm trong Supabase Storage (đã mã hóa), null nếu không có ảnh.
    val imagePath: String? = null
)
