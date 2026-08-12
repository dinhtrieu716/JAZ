package com.jaz.app.feature.learning.data.repository

import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.learning.data.dto.LearningContentDto
import com.jaz.app.feature.learning.domain.model.ContentType
import com.jaz.app.feature.learning.domain.model.LearningContent
import com.jaz.app.feature.learning.domain.model.Progress
import com.jaz.app.feature.learning.domain.repository.LearningRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LearningRepositoryImpl @Inject constructor(
    private val supabase: SupabaseClient
) : LearningRepository {

    override suspend fun getLearningContents(subject: String?): Resource<List<LearningContent>> {
        return try {
            val dtos = supabase.from(Constants.TABLE_LEARNING_CONTENT)
                .select {
                    if (subject != null) {
                        filter { eq("subject", subject) }
                    }
                    order("created_at", Order.ASCENDING)
                }
                .decodeList<LearningContentDto>()
            Resource.Success(dtos.map { it.toDomain() })
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải nội dung học tập")
        }
    }

    override suspend fun getLearningContentById(id: String): Resource<LearningContent> {
        return try {
            val dto = supabase.from(Constants.TABLE_LEARNING_CONTENT)
                .select { filter { eq("id", id) } }
                .decodeSingle<LearningContentDto>()
            Resource.Success(dto.toDomain())
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không tìm thấy nội dung")
        }
    }

    override suspend fun getUserProgress(userId: String): Resource<List<Progress>> {
        return try {
            val list = supabase.from(Constants.TABLE_PROGRESS)
                .select { filter { eq("user_id", userId) } }
                .decodeList<Map<String, String>>()
            Resource.Success(list.map { it.toProgress() })
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải tiến độ học tập")
        }
    }

    override suspend fun saveProgress(progress: Progress): Resource<Progress> {
        return try {
            supabase.from(Constants.TABLE_PROGRESS).upsert(
                mapOf(
                    "id" to (progress.id.ifBlank { UUID.randomUUID().toString() }),
                    "user_id" to progress.userId,
                    "content_id" to progress.contentId,
                    "completed_percent" to progress.completedPercent.toString(),
                    "is_completed" to progress.isCompleted.toString(),
                    "last_accessed_at" to progress.lastAccessedAt.toString()
                )
            )
            Resource.Success(progress)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể lưu tiến độ")
        }
    }

    private fun LearningContentDto.toDomain() = LearningContent(
        id = id,
        title = title,
        description = description,
        type = runCatching { ContentType.valueOf(type) }.getOrDefault(ContentType.LESSON),
        subject = subject,
        content = content,
        thumbnailUrl = thumbnailUrl,
        durationMinutes = durationMinutes,
        createdAt = createdAt
    )

    private fun Map<String, String>.toProgress() = Progress(
        id = get("id") ?: "",
        userId = get("user_id") ?: "",
        contentId = get("content_id") ?: "",
        completedPercent = get("completed_percent")?.toIntOrNull() ?: 0,
        isCompleted = get("is_completed")?.toBooleanStrictOrNull() ?: false,
        lastAccessedAt = get("last_accessed_at")?.toLongOrNull() ?: 0L
    )
}
