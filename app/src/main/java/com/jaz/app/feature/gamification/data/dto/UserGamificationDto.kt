package com.jaz.app.feature.gamification.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** DTO cho bảng `user_gamification`: 1 dòng/người dùng, cập nhật tại chỗ mỗi khi có hoạt động mới. */
@Serializable
data class UserGamificationDto(
    @SerialName("user_id") val userId: String,
    @SerialName("total_xp") val totalXp: Int = 0,
    @SerialName("questions_asked") val questionsAsked: Int = 0,
    @SerialName("quizzes_completed") val quizzesCompleted: Int = 0,
    @SerialName("perfect_quiz_count") val perfectQuizCount: Int = 0,
    @SerialName("updated_at") val updatedAt: Long = System.currentTimeMillis()
)

/** DTO tối giản chỉ để đọc tên hiển thị/email từ bảng `users` khi ghép vào bảng xếp hạng. */
@Serializable
data class LeaderboardUserDto(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("email") val email: String = ""
)
