package com.jaz.app.feature.quiz.data.repository

import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.domain.model.Subject
import com.jaz.app.feature.quiz.data.dto.QuizRecapEntryDto
import com.jaz.app.feature.quiz.data.dto.QuizResultDto
import com.jaz.app.feature.quiz.domain.model.QuizQuestionType
import com.jaz.app.feature.quiz.domain.model.QuizRecapEntry
import com.jaz.app.feature.quiz.domain.repository.QuizResultHistory
import com.jaz.app.feature.quiz.domain.repository.QuizResultRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuizResultRepositoryImpl @Inject constructor(
    private val supabase: SupabaseClient
) : QuizResultRepository {

    override suspend fun saveResult(
        userId: String,
        subject: Subject,
        topic: String,
        totalQuestions: Int,
        correctCount: Int,
        types: List<QuizQuestionType>,
        entries: List<QuizRecapEntry>
    ): Resource<Unit> {
        return try {
            val dto = QuizResultDto(
                id = UUID.randomUUID().toString(),
                userId = userId,
                subject = subject.name,
                topic = topic,
                totalQuestions = totalQuestions,
                correctCount = correctCount,
                questionTypes = types.map { it.name },
                details = entries.map { it.toDto() },
                createdAt = System.currentTimeMillis()
            )
            supabase.from(Constants.TABLE_QUIZ_RESULTS).insert(dto)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể lưu kết quả quiz")
        }
    }

    override suspend fun getResults(userId: String): Resource<List<QuizResultHistory>> {
        return try {
            val dtos = supabase.from(Constants.TABLE_QUIZ_RESULTS)
                .select {
                    filter { eq("user_id", userId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<QuizResultDto>()
            Resource.Success(dtos.map { it.toDomain() })
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải lịch sử quiz")
        }
    }

    private fun QuizRecapEntry.toDto() = QuizRecapEntryDto(
        questionText = questionText,
        type = type.name,
        options = options,
        correctAnswer = correctAnswer,
        userAnswer = userAnswer,
        isCorrect = isCorrect,
        explanation = explanation
    )

    private fun QuizRecapEntryDto.toDomain() = QuizRecapEntry(
        questionText = questionText,
        type = runCatching { QuizQuestionType.valueOf(type) }.getOrDefault(QuizQuestionType.SHORT_ANSWER),
        options = options,
        correctAnswer = correctAnswer,
        userAnswer = userAnswer,
        isCorrect = isCorrect,
        explanation = explanation
    )

    private fun QuizResultDto.toDomain() = QuizResultHistory(
        id = id,
        subject = runCatching { Subject.valueOf(subject) }.getOrDefault(Subject.MATHEMATICS),
        topic = topic,
        totalQuestions = totalQuestions,
        correctCount = correctCount,
        questionTypes = questionTypes.mapNotNull { t -> runCatching { QuizQuestionType.valueOf(t) }.getOrNull() },
        entries = details.map { it.toDomain() },
        createdAt = createdAt
    )
}
