package com.jaz.app.feature.gamification.domain.model

/** Số XP thưởng cho từng hành động học tập. */
object XpRewards {
    /** Đặt 1 câu hỏi cho AI. */
    const val QUESTION_ASKED = 5

    /** XP cố định khi hoàn thành 1 bài quiz ôn tập, bất kể đúng sai bao nhiêu câu. */
    const val QUIZ_COMPLETION_BASE = 10

    /** XP thưởng thêm cho mỗi câu trả lời đúng trong bài quiz. */
    const val QUIZ_CORRECT_ANSWER_BONUS = 2
}

/** Số XP cần để lên 1 cấp (mốc cố định, đơn giản). */
const val XP_PER_LEVEL = 100

/** Thông tin cấp độ (level) suy ra từ tổng XP hiện có. */
data class LevelInfo(
    val level: Int,
    /** XP đã tích lũy trong cấp hiện tại (0 đến [XP_PER_LEVEL] - 1). */
    val currentLevelXp: Int,
    /** Tổng XP cần để lên cấp tiếp theo (luôn bằng [XP_PER_LEVEL]). */
    val xpNeededForNextLevel: Int = XP_PER_LEVEL
)

/** Tính thông tin cấp độ từ tổng XP: mỗi [XP_PER_LEVEL] XP lên 1 cấp, bắt đầu từ cấp 1. */
fun levelInfoFromTotalXp(totalXp: Int): LevelInfo {
    val safeXp = totalXp.coerceAtLeast(0)
    return LevelInfo(
        level = safeXp / XP_PER_LEVEL + 1,
        currentLevelXp = safeXp % XP_PER_LEVEL
    )
}

/** Huy hiệu thành tích học sinh có thể đạt được dựa trên hoạt động học tập. */
enum class Badge(@androidx.annotation.StringRes val titleRes: Int, @androidx.annotation.StringRes val descriptionRes: Int) {
    FIRST_QUESTION(com.jaz.app.R.string.badge_first_question_title, com.jaz.app.R.string.badge_first_question_desc),
    CURIOUS_LEARNER(com.jaz.app.R.string.badge_curious_learner_title, com.jaz.app.R.string.badge_curious_learner_desc),
    FIRST_QUIZ(com.jaz.app.R.string.badge_first_quiz_title, com.jaz.app.R.string.badge_first_quiz_desc),
    QUIZ_EXPERT(com.jaz.app.R.string.badge_quiz_expert_title, com.jaz.app.R.string.badge_quiz_expert_desc),
    PERFECT_SCORE(com.jaz.app.R.string.badge_perfect_score_title, com.jaz.app.R.string.badge_perfect_score_desc),
    LEVEL_5(com.jaz.app.R.string.badge_level_5_title, com.jaz.app.R.string.badge_level_5_desc)
}

/** Số liệu trò chơi hóa (gamification) đầy đủ của 1 học sinh. */
data class GamificationStats(
    val totalXp: Int,
    val questionsAsked: Int,
    val quizzesCompleted: Int,
    val perfectQuizCount: Int
) {
    val levelInfo: LevelInfo get() = levelInfoFromTotalXp(totalXp)

    /** Huy hiệu được tính trực tiếp từ số liệu hiện có, không cần lưu riêng. */
    val earnedBadges: Set<Badge>
        get() = buildSet {
            if (questionsAsked >= 1) add(Badge.FIRST_QUESTION)
            if (questionsAsked >= 50) add(Badge.CURIOUS_LEARNER)
            if (quizzesCompleted >= 1) add(Badge.FIRST_QUIZ)
            if (quizzesCompleted >= 20) add(Badge.QUIZ_EXPERT)
            if (perfectQuizCount >= 1) add(Badge.PERFECT_SCORE)
            if (levelInfo.level >= 5) add(Badge.LEVEL_5)
        }
}

/** 1 dòng trong bảng xếp hạng: thứ hạng, tên hiển thị, tổng XP và cấp độ tương ứng. */
data class LeaderboardEntry(
    val userId: String,
    val displayName: String,
    val totalXp: Int,
    val level: Int,
    val rank: Int
)

/** Kết quả bảng xếp hạng: top N người dùng + vị trí của người dùng hiện tại (có thể nằm ngoài top N). */
data class LeaderboardResult(
    val topEntries: List<LeaderboardEntry>,
    val currentUserEntry: LeaderboardEntry?
)
