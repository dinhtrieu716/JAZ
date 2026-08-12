package com.jaz.app.feature.chat.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AiStepDto(
    @SerialName("step_number") val stepNumber: Int,
    val title: String,
    val content: String
)

@Serializable
data class AiFollowUpDto(
    val question: String,
    val answer: String
)

/** DTO cho một cuộc hội thoại Ask AI lưu trên Supabase (bảng ai_conversations). */
@Serializable
data class AiConversationDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val subject: String,
    val topic: String = "",
    @SerialName("question_text") val questionText: String,
    val summary: String = "",
    val steps: List<AiStepDto> = emptyList(),
    @SerialName("final_answer") val finalAnswer: String = "",
    @SerialName("follow_ups") val followUps: List<AiFollowUpDto> = emptyList(),
    @SerialName("is_bookmarked") val isBookmarked: Boolean = false,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis(),
    @SerialName("updated_at") val updatedAt: Long = System.currentTimeMillis(),
    // Đường dẫn ảnh (nếu câu hỏi có đính kèm) trong bucket "question-images", nội dung
    // ảnh đã được mã hóa AES-GCM trước khi upload. Null nếu câu hỏi không có ảnh.
    @SerialName("image_path") val imagePath: String? = null
)
