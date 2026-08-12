package com.jaz.app.feature.quiz.domain.repository

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.domain.model.Subject
import com.jaz.app.feature.quiz.domain.model.QuizQuestionType
import com.jaz.app.feature.quiz.domain.model.QuizRecapEntry

/** Lịch sử một lần làm quiz ôn tập đã lưu. */
data class QuizResultHistory(
    val id: String,
    val subject: Subject,
    val topic: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val questionTypes: List<QuizQuestionType>,
    val entries: List<QuizRecapEntry> = emptyList(),
    val createdAt: Long
)

interface QuizResultRepository {
    /** Lưu kết quả một lượt làm quiz ôn tập, kèm toàn bộ câu hỏi/câu trả lời để xem lại chi tiết. */
    suspend fun saveResult(
        userId: String,
        subject: Subject,
        topic: String,
        totalQuestions: Int,
        correctCount: Int,
        types: List<QuizQuestionType>,
        entries: List<QuizRecapEntry>
    ): Resource<Unit>

    /** Lấy lịch sử làm quiz của người dùng, mới nhất trước. */
    suspend fun getResults(userId: String): Resource<List<QuizResultHistory>>
}
