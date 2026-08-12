package com.jaz.app.feature.chat.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.jaz.app.core.local.AiConversationDao
import com.jaz.app.core.local.AiConversationEntity
import com.jaz.app.core.network.NetworkMonitor
import com.jaz.app.core.security.CryptoManager
import com.jaz.app.core.security.EncryptionKeyHolder
import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.data.dto.AiConversationDto
import com.jaz.app.feature.chat.data.dto.AiFollowUpDto
import com.jaz.app.feature.chat.data.dto.AiStepDto
import com.jaz.app.feature.chat.data.worker.SyncWorker
import com.jaz.app.feature.chat.domain.model.AiAnswerStep
import com.jaz.app.feature.chat.domain.model.AiConversationHistory
import com.jaz.app.feature.chat.domain.model.AiQuestion
import com.jaz.app.feature.chat.domain.model.ParsedAiAnswer
import com.jaz.app.feature.chat.domain.model.Subject
import com.jaz.app.feature.chat.domain.repository.AiHistoryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first: mỗi thao tác ghi vào Room ngay lập tức.
 * Nếu có mạng → đồng bộ lên Supabase ngay.
 * Nếu offline → đánh dấu pendingSync=true, lên lịch SyncWorker để đẩy khi có mạng.
 *
 * subject và topic KHÔNG mã hóa; các trường nội dung được mã hóa AES-GCM (giống như trước).
 */
@Singleton
class AiHistoryRepositoryImpl @Inject constructor(
    private val supabase: SupabaseClient,
    private val cryptoManager: CryptoManager,
    private val encryptionKeyHolder: EncryptionKeyHolder,
    private val dao: AiConversationDao,
    private val networkMonitor: NetworkMonitor,
    @ApplicationContext private val context: Context
) : AiHistoryRepository {

    private val json = Json { ignoreUnknownKeys = true }

    private fun requireKey(): SecretKey =
        encryptionKeyHolder.key ?: error("Chưa có khóa mã hóa, vui lòng đăng nhập lại")

    override suspend fun saveConversation(
        userId: String,
        question: AiQuestion,
        answer: ParsedAiAnswer,
        imageBytes: ByteArray?
    ): Resource<String> {
        return try {
            val key = requireKey()
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val isOnline = networkMonitor.isCurrentlyOnline()

            val encryptedImageBytes = imageBytes?.let { cryptoManager.encryptBytes(it, key) }
            val localImagePath = encryptedImageBytes?.let { "$userId/$id.enc" }

            val entity = AiConversationEntity(
                id = id,
                userId = userId,
                subject = question.subject.name,
                topic = answer.topic,
                questionText = cryptoManager.encrypt(question.text, key),
                summary = cryptoManager.encrypt(answer.summary, key),
                stepsJson = json.encodeToString(answer.steps.map {
                    AiStepDto(
                        it.stepNumber,
                        cryptoManager.encrypt(it.title, key),
                        cryptoManager.encrypt(it.content, key)
                    )
                }),
                finalAnswer = cryptoManager.encrypt(answer.finalAnswer, key),
                followUpsJson = "[]",
                isBookmarked = false,
                createdAt = now,
                updatedAt = now,
                imagePath = localImagePath,
                pendingSync = !isOnline,
                pendingImageBytes = if (!isOnline) encryptedImageBytes else null
            )
            dao.upsert(entity)

            if (isOnline) {
                val uploadedPath = encryptedImageBytes?.let { bytes ->
                    supabase.storage.from(Constants.BUCKET_QUESTION_IMAGES).upload(localImagePath!!, bytes)
                    localImagePath
                }
                supabase.from(Constants.TABLE_AI_CONVERSATIONS).insert(entity.toDto(json).copy(imagePath = uploadedPath))
                dao.markSynced(id, uploadedPath)
            } else {
                scheduleSyncWorker(userId)
            }

            Resource.Success(id)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể lưu lịch sử")
        }
    }

    override suspend fun getHistory(userId: String): Resource<List<AiConversationHistory>> {
        return try {
            val key = requireKey()

            if (networkMonitor.isCurrentlyOnline()) {
                try {
                    syncPending(userId, key)
                    val dtos = supabase.from(Constants.TABLE_AI_CONVERSATIONS)
                        .select {
                            filter { eq("user_id", userId) }
                            order("updated_at", Order.DESCENDING)
                        }
                        .decodeList<AiConversationDto>()
                    dao.upsertAll(dtos.map { it.toEntity(json) })
                } catch (_: Exception) {
                    // keep cached data on sync failure
                }
            }

            Resource.Success(dao.getByUser(userId).map { it.toDomain(cryptoManager, key, json) })
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải lịch sử")
        }
    }

    override suspend fun appendFollowUp(
        conversationId: String,
        followUps: List<Pair<String, String>>
    ): Resource<Unit> {
        return try {
            val key = requireKey()
            val now = System.currentTimeMillis()
            val encryptedFollowUps = followUps.map {
                AiFollowUpDto(
                    cryptoManager.encrypt(it.first, key),
                    cryptoManager.encrypt(it.second, key)
                )
            }
            dao.updateFollowUps(conversationId, json.encodeToString(encryptedFollowUps), now)

            if (networkMonitor.isCurrentlyOnline()) {
                supabase.from(Constants.TABLE_AI_CONVERSATIONS).update({
                    set("follow_ups", encryptedFollowUps)
                    set("updated_at", now)
                }) { filter { eq("id", conversationId) } }
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể lưu câu hỏi tiếp theo")
        }
    }

    override suspend fun setBookmark(conversationId: String, bookmarked: Boolean): Resource<Unit> {
        return try {
            dao.setBookmark(conversationId, bookmarked, System.currentTimeMillis())
            if (networkMonitor.isCurrentlyOnline()) {
                supabase.from(Constants.TABLE_AI_CONVERSATIONS)
                    .update({ set("is_bookmarked", bookmarked) }) {
                        filter { eq("id", conversationId) }
                    }
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể đánh dấu")
        }
    }

    override suspend fun downloadImage(imagePath: String): Resource<ByteArray> {
        return try {
            val key = requireKey()
            val encryptedBytes = supabase.storage
                .from(Constants.BUCKET_QUESTION_IMAGES)
                .downloadAuthenticated(imagePath)
            Resource.Success(cryptoManager.decryptBytes(encryptedBytes, key))
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải ảnh")
        }
    }

    // --- pending sync ---

    private suspend fun syncPending(userId: String, key: SecretKey) {
        val pending = dao.getPendingSyncs(userId)
        for (entity in pending) {
            val uploadedPath = entity.pendingImageBytes?.let { bytes ->
                val path = entity.imagePath ?: "$userId/${entity.id}.enc"
                supabase.storage.from(Constants.BUCKET_QUESTION_IMAGES).upload(path, bytes)
                path
            }
            supabase.from(Constants.TABLE_AI_CONVERSATIONS)
                .insert(entity.toDto(json).copy(imagePath = uploadedPath))
            dao.markSynced(entity.id, uploadedPath)
        }
    }

    private fun scheduleSyncWorker(userId: String) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(workDataOf(SyncWorker.KEY_USER_ID to userId))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(SyncWorker.WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    // --- mapping helpers ---

    private fun AiConversationEntity.toDto(json: Json) = AiConversationDto(
        id = id, userId = userId, subject = subject, topic = topic,
        questionText = questionText, summary = summary,
        steps = json.decodeFromString(stepsJson),
        finalAnswer = finalAnswer,
        followUps = json.decodeFromString(followUpsJson),
        isBookmarked = isBookmarked, createdAt = createdAt, updatedAt = updatedAt,
        imagePath = imagePath
    )

    private fun AiConversationDto.toEntity(json: Json) = AiConversationEntity(
        id = id, userId = userId, subject = subject, topic = topic,
        questionText = questionText, summary = summary,
        stepsJson = json.encodeToString(steps),
        finalAnswer = finalAnswer,
        followUpsJson = json.encodeToString(followUps),
        isBookmarked = isBookmarked, createdAt = createdAt, updatedAt = updatedAt,
        imagePath = imagePath,
        pendingSync = false
    )

    private fun AiConversationEntity.toDomain(
        crypto: CryptoManager,
        key: SecretKey,
        json: Json
    ): AiConversationHistory {
        val steps = json.decodeFromString<List<AiStepDto>>(stepsJson)
        val followUps = json.decodeFromString<List<AiFollowUpDto>>(followUpsJson)
        return AiConversationHistory(
            id = id,
            subject = runCatching { Subject.valueOf(subject) }.getOrDefault(Subject.MATHEMATICS),
            topic = topic,
            questionText = crypto.decrypt(questionText, key),
            answer = ParsedAiAnswer(
                topic = topic,
                summary = crypto.decrypt(summary, key),
                steps = steps.map {
                    AiAnswerStep(it.stepNumber, crypto.decrypt(it.title, key), crypto.decrypt(it.content, key))
                },
                finalAnswer = crypto.decrypt(finalAnswer, key)
            ),
            followUpHistory = followUps.map {
                crypto.decrypt(it.question, key) to crypto.decrypt(it.answer, key)
            },
            isBookmarked = isBookmarked,
            createdAt = createdAt,
            updatedAt = updatedAt,
            imagePath = imagePath
        )
    }
}
