package com.jaz.app.feature.chat.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jaz.app.core.local.AiConversationDao
import com.jaz.app.core.security.CryptoManager
import com.jaz.app.core.security.EncryptionKeyHolder
import com.jaz.app.core.utils.Constants
import com.jaz.app.feature.chat.data.dto.AiConversationDto
import com.jaz.app.feature.chat.data.dto.AiFollowUpDto
import com.jaz.app.feature.chat.data.dto.AiStepDto
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.json.Json

class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SyncWorkerEntryPoint {
        fun dao(): AiConversationDao
        fun encryptionKeyHolder(): EncryptionKeyHolder
        fun supabaseClient(): SupabaseClient
        fun cryptoManager(): CryptoManager
    }

    override suspend fun doWork(): Result {
        val userId = inputData.getString(KEY_USER_ID) ?: return Result.success()
        val ep = EntryPoints.get(applicationContext, SyncWorkerEntryPoint::class.java)
        val key = ep.encryptionKeyHolder().key ?: return Result.success()
        val dao = ep.dao()
        val supabase = ep.supabaseClient()
        val json = Json { ignoreUnknownKeys = true }

        return try {
            val pending = dao.getPendingSyncs(userId)
            for (entity in pending) {
                val uploadedPath = entity.pendingImageBytes?.let { bytes ->
                    val path = entity.imagePath ?: "$userId/${entity.id}.enc"
                    supabase.storage.from(Constants.BUCKET_QUESTION_IMAGES).upload(path, bytes)
                    path
                }
                val dto = AiConversationDto(
                    id = entity.id, userId = entity.userId,
                    subject = entity.subject, topic = entity.topic,
                    questionText = entity.questionText, summary = entity.summary,
                    steps = json.decodeFromString<List<AiStepDto>>(entity.stepsJson),
                    finalAnswer = entity.finalAnswer,
                    followUps = json.decodeFromString<List<AiFollowUpDto>>(entity.followUpsJson),
                    isBookmarked = entity.isBookmarked,
                    createdAt = entity.createdAt, updatedAt = entity.updatedAt,
                    imagePath = uploadedPath
                )
                supabase.from(Constants.TABLE_AI_CONVERSATIONS).insert(dto)
                dao.markSynced(entity.id, uploadedPath)
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val WORK_NAME = "jaz_sync_worker"
        const val KEY_USER_ID = "user_id"
    }
}
