package com.jaz.app.feature.gamification.domain.repository

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.gamification.domain.model.GamificationStats
import com.jaz.app.feature.gamification.domain.model.LeaderboardResult

interface GamificationRepository {
    /** Lấy số liệu trò chơi hóa (XP, số câu hỏi, số quiz,...) của 1 người dùng. */
    suspend fun getStats(userId: String): Resource<GamificationStats>

    /** Cộng XP + tăng số câu hỏi đã đặt (gọi sau khi đặt câu hỏi cho AI thành công). */
    suspend fun awardQuestionAsked(userId: String): Resource<GamificationStats>

    /**
     * Cộng XP + tăng số quiz đã hoàn thành (gọi sau khi hoàn thành 1 bài quiz).
     * [correctCount]/[totalQuestions] dùng để tính XP thưởng theo điểm và phát hiện điểm tuyệt đối.
     */
    suspend fun awardQuizCompleted(
        userId: String,
        correctCount: Int,
        totalQuestions: Int
    ): Resource<GamificationStats>

    /** Lấy top [limit] người dùng có XP cao nhất (toàn thời gian) kèm vị trí của [currentUserId]. */
    suspend fun getLeaderboard(currentUserId: String, limit: Int = 20): Resource<LeaderboardResult>
}
