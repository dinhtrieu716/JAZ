package com.jaz.app.feature.notifications.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import com.jaz.app.feature.chat.data.AiSessionHolder
import com.jaz.app.feature.chat.domain.model.AiConversationHistory
import com.jaz.app.feature.chat.domain.model.AiQuestion
import com.jaz.app.feature.chat.domain.repository.AiHistoryRepository
import com.jaz.app.feature.gamification.domain.model.GamificationStats
import com.jaz.app.feature.gamification.domain.repository.GamificationRepository
import com.jaz.app.feature.notifications.domain.model.NotificationItem
import com.jaz.app.feature.notifications.domain.model.NotificationType
import com.jaz.app.feature.quiz.domain.repository.QuizResultHistory
import com.jaz.app.feature.quiz.domain.repository.QuizResultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Số lần đánh dấu gần nhất tối đa hiển thị nhắc nhở, tránh làm ngập màn hình. */
private const val MAX_BOOKMARK_REMINDERS = 10

/** Số câu trả lời sai (trong cùng môn học + chủ đề) từ đó bắt đầu cảnh báo lỗi lặp lại. */
private const val MISTAKE_WARNING_THRESHOLD = 3

data class NotificationsUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val bookmarkReminders: List<NotificationItem> = emptyList(),
    val mistakeWarnings: List<NotificationItem> = emptyList(),
    val motivationalMessages: List<NotificationItem> = emptyList(),
    val navigateToAnswer: Boolean = false
) {
    val isEmpty: Boolean
        get() = bookmarkReminders.isEmpty() && mistakeWarnings.isEmpty() && motivationalMessages.isEmpty()
}

/**
 * ViewModel cho màn "Thông báo": tổng hợp 3 loại thông báo tính toán trực tiếp từ dữ liệu
 * hiện có (không lưu trạng thái đã đọc, luôn tính lại mỗi khi mở màn hình):
 * nhắc xem lại câu đã đánh dấu, cảnh báo lỗi lặp lại theo môn học + chủ đề,
 * và tin nhắn tạo động lực dựa trên hoạt động học tập.
 */
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val aiHistoryRepository: AiHistoryRepository,
    private val quizResultRepository: QuizResultRepository,
    private val gamificationRepository: GamificationRepository,
    private val sessionHolder: AiSessionHolder
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val userId = authRepository.getCurrentUser().first()?.id
            if (userId == null) {
                _state.update { it.copy(isLoading = false) }
                return@launch
            }

            val historyResult = aiHistoryRepository.getHistory(userId)
            val quizResultsResource = quizResultRepository.getResults(userId)
            val statsResult = gamificationRepository.getStats(userId)

            val items = (historyResult as? Resource.Success)?.data ?: emptyList()
            val quizResults = (quizResultsResource as? Resource.Success)?.data ?: emptyList()
            val stats = (statsResult as? Resource.Success)?.data

            val firstError = (historyResult as? Resource.Error)?.message
                ?: (quizResultsResource as? Resource.Error)?.message

            _state.update {
                it.copy(
                    isLoading = false,
                    error = firstError,
                    bookmarkReminders = buildBookmarkReminders(items),
                    mistakeWarnings = buildMistakeWarnings(quizResults),
                    motivationalMessages = buildMotivationalMessages(stats, quizResults)
                )
            }
        }
    }

    /** Mở lại câu trả lời đã đánh dấu tương ứng với thông báo được nhấn. */
    fun onOpenBookmarkedItem(item: AiConversationHistory) {
        sessionHolder.update {
            it.copy(
                question = AiQuestion(text = item.questionText, subject = item.subject),
                answer = item.answer,
                isLoading = false,
                error = null,
                followUpHistory = item.followUpHistory,
                conversationId = item.id,
                isBookmarked = item.isBookmarked
            )
        }
        _state.update { it.copy(navigateToAnswer = true) }
    }

    fun onNavigated() = _state.update { it.copy(navigateToAnswer = false) }
    fun clearError() = _state.update { it.copy(error = null) }

    private fun buildBookmarkReminders(items: List<AiConversationHistory>): List<NotificationItem> =
        items
            .filter { it.isBookmarked }
            .sortedByDescending { it.updatedAt }
            .take(MAX_BOOKMARK_REMINDERS)
            .map { item ->
                val subjectAndTopic = if (item.topic.isNotBlank()) {
                    "${item.subject.label} · ${item.topic}"
                } else {
                    item.subject.label
                }
                NotificationItem(
                    id = "bookmark_${item.id}",
                    type = NotificationType.BOOKMARK_REMINDER,
                    title = subjectAndTopic,
                    message = "Bạn đã đánh dấu câu hỏi \"${item.questionText}\", hãy xem lại nhé!",
                    createdAt = item.updatedAt,
                    bookmarkedItem = item
                )
            }

    private fun buildMistakeWarnings(quizResults: List<QuizResultHistory>): List<NotificationItem> =
        quizResults
            .filter { it.topic.isNotBlank() }
            .groupBy { it.subject to it.topic.trim() }
            .mapNotNull { (key, attempts) ->
                val (subject, topic) = key
                val wrongCount = attempts.sumOf { attempt -> attempt.entries.count { !it.isCorrect } }
                if (wrongCount < MISTAKE_WARNING_THRESHOLD) return@mapNotNull null
                NotificationItem(
                    id = "mistake_${subject.name}_$topic",
                    type = NotificationType.MISTAKE_WARNING,
                    title = "${subject.label} · $topic",
                    message = "Bạn đã trả lời sai $wrongCount câu về \"$topic\" qua ${attempts.size} lượt làm quiz. Nên ôn tập lại chủ đề này!",
                    createdAt = attempts.maxOf { it.createdAt }
                )
            }
            .sortedByDescending { it.createdAt }

    private fun buildMotivationalMessages(
        stats: GamificationStats?,
        quizResults: List<QuizResultHistory>
    ): List<NotificationItem> {
        if (stats == null) return emptyList()
        val now = System.currentTimeMillis()
        val messages = mutableListOf<NotificationItem>()

        if (stats.questionsAsked == 0 && stats.quizzesCompleted == 0) {
            messages += NotificationItem(
                id = "motivation_start",
                type = NotificationType.MOTIVATION,
                title = "Bắt đầu hành trình học tập!",
                message = "Hãy đặt câu hỏi đầu tiên cho AI để bắt đầu tích lũy XP và lên cấp.",
                createdAt = now
            )
        } else {
            val levelInfo = stats.levelInfo
            val remaining = levelInfo.xpNeededForNextLevel - levelInfo.currentLevelXp
            messages += NotificationItem(
                id = "motivation_level",
                type = NotificationType.MOTIVATION,
                title = "Cấp ${levelInfo.level} · ${stats.totalXp} XP",
                message = "Chỉ còn $remaining XP để lên cấp ${levelInfo.level + 1}. Tiếp tục đặt câu hỏi và làm quiz nhé!",
                createdAt = now
            )
        }

        val totalQuestions = quizResults.sumOf { it.totalQuestions }
        val totalCorrect = quizResults.sumOf { it.correctCount }
        if (totalQuestions > 0) {
            val accuracy = totalCorrect * 100 / totalQuestions
            if (accuracy >= 80) {
                messages += NotificationItem(
                    id = "motivation_accuracy_high",
                    type = NotificationType.MOTIVATION,
                    title = "Kết quả quiz xuất sắc!",
                    message = "Tỷ lệ trả lời đúng của bạn đạt $accuracy%. Cứ duy trì như vậy!",
                    createdAt = now
                )
            } else if (accuracy < 50) {
                messages += NotificationItem(
                    id = "motivation_accuracy_low",
                    type = NotificationType.MOTIVATION,
                    title = "Luyện tập thêm nhé!",
                    message = "Tỷ lệ trả lời đúng của bạn đang ở $accuracy%. Thử làm thêm vài bài quiz ôn tập để cải thiện.",
                    createdAt = now
                )
            }
        }

        if (stats.earnedBadges.isNotEmpty()) {
            messages += NotificationItem(
                id = "motivation_badges",
                type = NotificationType.MOTIVATION,
                title = "Huy hiệu thành tích",
                message = "Bạn đã đạt được ${stats.earnedBadges.size} huy hiệu. Xem chi tiết trong trang Cá nhân!",
                createdAt = now
            )
        }

        return messages.take(2)
    }
}
