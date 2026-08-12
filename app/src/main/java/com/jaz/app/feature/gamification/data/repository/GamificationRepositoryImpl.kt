package com.jaz.app.feature.gamification.data.repository

import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.gamification.data.dto.LeaderboardUserDto
import com.jaz.app.feature.gamification.data.dto.UserGamificationDto
import com.jaz.app.feature.gamification.domain.model.GamificationStats
import com.jaz.app.feature.gamification.domain.model.LeaderboardEntry
import com.jaz.app.feature.gamification.domain.model.LeaderboardResult
import com.jaz.app.feature.gamification.domain.model.XpRewards
import com.jaz.app.feature.gamification.domain.model.levelInfoFromTotalXp
import com.jaz.app.feature.gamification.domain.repository.GamificationRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GamificationRepositoryImpl @Inject constructor(
    private val supabase: SupabaseClient
) : GamificationRepository {

    override suspend fun getStats(userId: String): Resource<GamificationStats> {
        return try {
            val dto = fetchRow(userId) ?: UserGamificationDto(userId = userId)
            Resource.Success(dto.toDomain())
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải số liệu trò chơi hóa")
        }
    }

    override suspend fun awardQuestionAsked(userId: String): Resource<GamificationStats> {
        return try {
            val current = fetchRow(userId) ?: UserGamificationDto(userId = userId)
            val updated = current.copy(
                totalXp = current.totalXp + XpRewards.QUESTION_ASKED,
                questionsAsked = current.questionsAsked + 1,
                updatedAt = System.currentTimeMillis()
            )
            supabase.from(Constants.TABLE_USER_GAMIFICATION).upsert(updated)
            Resource.Success(updated.toDomain())
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể cộng XP")
        }
    }

    override suspend fun awardQuizCompleted(
        userId: String,
        correctCount: Int,
        totalQuestions: Int
    ): Resource<GamificationStats> {
        return try {
            val current = fetchRow(userId) ?: UserGamificationDto(userId = userId)
            val isPerfect = totalQuestions > 0 && correctCount == totalQuestions
            val earnedXp = XpRewards.QUIZ_COMPLETION_BASE + correctCount * XpRewards.QUIZ_CORRECT_ANSWER_BONUS
            val updated = current.copy(
                totalXp = current.totalXp + earnedXp,
                quizzesCompleted = current.quizzesCompleted + 1,
                perfectQuizCount = current.perfectQuizCount + if (isPerfect) 1 else 0,
                updatedAt = System.currentTimeMillis()
            )
            supabase.from(Constants.TABLE_USER_GAMIFICATION).upsert(updated)
            Resource.Success(updated.toDomain())
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể cộng XP")
        }
    }

    override suspend fun getLeaderboard(currentUserId: String, limit: Int): Resource<LeaderboardResult> {
        return try {
            val topRows = supabase.from(Constants.TABLE_USER_GAMIFICATION)
                .select {
                    order("total_xp", Order.DESCENDING)
                    limit(limit.toLong())
                }
                .decodeList<UserGamificationDto>()

            val currentUserRow = if (topRows.any { it.userId == currentUserId }) {
                null // đã có trong top rồi, không cần tính riêng
            } else {
                fetchRow(currentUserId)
            }

            val idsNeeded = (topRows.map { it.userId } + listOfNotNull(currentUserRow?.userId)).distinct()
            val namesById = if (idsNeeded.isEmpty()) {
                emptyMap()
            } else {
                supabase.from(Constants.TABLE_USERS)
                    .select(columns = Columns.list("id", "display_name", "email")) {
                        filter { isIn("id", idsNeeded) }
                    }
                    .decodeList<LeaderboardUserDto>()
                    .associateBy({ it.id }) { it.displayName.ifBlank { it.email } }
            }

            fun UserGamificationDto.toEntry(rank: Int) = LeaderboardEntry(
                userId = userId,
                displayName = namesById[userId]?.takeIf { it.isNotBlank() } ?: "Học sinh",
                totalXp = totalXp,
                level = levelInfoFromTotalXp(totalXp).level,
                rank = rank
            )

            val topEntries = topRows.mapIndexed { index, dto -> dto.toEntry(index + 1) }

            val currentUserEntry = topEntries.find { it.userId == currentUserId }
                ?: currentUserRow?.let { row ->
                    val higherCount = supabase.from(Constants.TABLE_USER_GAMIFICATION)
                        .select {
                            count(Count.EXACT)
                            filter { gt("total_xp", row.totalXp) }
                        }
                        .countOrNull() ?: 0L
                    row.toEntry((higherCount + 1).toInt())
                }

            Resource.Success(LeaderboardResult(topEntries = topEntries, currentUserEntry = currentUserEntry))
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải bảng xếp hạng")
        }
    }

    private suspend fun fetchRow(userId: String): UserGamificationDto? =
        supabase.from(Constants.TABLE_USER_GAMIFICATION)
            .select { filter { eq("user_id", userId) } }
            .decodeSingleOrNull<UserGamificationDto>()

    private fun UserGamificationDto.toDomain() = GamificationStats(
        totalXp = totalXp,
        questionsAsked = questionsAsked,
        quizzesCompleted = quizzesCompleted,
        perfectQuizCount = perfectQuizCount
    )
}
