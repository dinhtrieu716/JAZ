package com.jaz.app.feature.quiz.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Một câu hỏi + câu trả lời đã lưu lại trong lịch sử làm quiz (bảng quiz_results, cột details). */
@Serializable
data class QuizRecapEntryDto(
    @SerialName("question_text") val questionText: String,
    val type: String,
    val options: List<String> = emptyList(),
    @SerialName("correct_answer") val correctAnswer: String,
    @SerialName("user_answer") val userAnswer: String,
    @SerialName("is_correct") val isCorrect: Boolean,
    val explanation: String = ""
)

/** DTO cho một lượt làm quiz ôn tập lưu trên Supabase (bảng quiz_results). */
@Serializable
data class QuizResultDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val subject: String,
    val topic: String = "",
    @SerialName("total_questions") val totalQuestions: Int,
    @SerialName("correct_count") val correctCount: Int,
    @SerialName("question_types") val questionTypes: List<String> = emptyList(),
    val details: List<QuizRecapEntryDto> = emptyList(),
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)
