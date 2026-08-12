package com.jaz.app.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.appcompat.app.AppCompatDelegate
import com.jaz.app.core.network.GeminiClient
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import com.jaz.app.feature.chat.domain.model.AiConversationHistory
import com.jaz.app.feature.chat.domain.model.Subject
import com.jaz.app.feature.chat.domain.repository.AiHistoryRepository
import com.jaz.app.feature.quiz.domain.repository.QuizResultHistory
import com.jaz.app.feature.quiz.domain.repository.QuizResultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/** Độ chính xác quiz của 1 môn học trong tháng này so với tháng trước, dùng để phát hiện xu hướng cải thiện/giảm sút. */
data class SubjectAccuracyTrend(
    val thisMonthPercent: Int?,
    val lastMonthPercent: Int?
)

/** Số liệu tổng hợp cho bảng điều khiển (dashboard) học tập hiển thị ở Trang chủ. */
data class LibraryDashboardStats(
    val totalQuestions: Int,
    val topSubjects: List<Pair<Subject, Int>>,
    val totalQuizzesTaken: Int,
    val overallQuizAccuracyPercent: Int?,
    val subjectAccuracyTrend: Map<Subject, SubjectAccuracyTrend>
)

data class HomeUiState(
    val greeting: String = "Chào buổi sáng!",
    val userName: String = "",
    val dashboardStats: LibraryDashboardStats? = null,
    val insights: List<String> = emptyList(),
    val isLoadingInsights: Boolean = false,
    val insightsError: String? = null
)

/** ViewModel cho Trang chủ: lời chào và bảng điều khiển thống kê học tập (kèm insight do AI viết). */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val aiHistoryRepository: AiHistoryRepository,
    private val quizResultRepository: QuizResultRepository,
    private val geminiClient: GeminiClient
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    /**
     * Tải lại lịch sử câu hỏi + lịch sử làm quiz, tính lại số liệu bảng điều khiển
     * và sinh insight bằng AI (nếu số liệu có thay đổi). Gọi khi màn hình được quay lại
     * (VD: sau khi làm xong 1 bài quiz).
     */
    fun refresh() {
        viewModelScope.launch {
            val userId = authRepository.getCurrentUser().first()?.id ?: return@launch

            val historyResult = aiHistoryRepository.getHistory(userId)
            val quizResultsResource = quizResultRepository.getResults(userId)

            val items = (historyResult as? Resource.Success)?.data ?: emptyList()
            val quizResults = (quizResultsResource as? Resource.Success)?.data ?: emptyList()
            val dashboardStats = computeDashboardStats(items, quizResults)
            val previousStats = _uiState.value.dashboardStats
            val hasExistingInsights = _uiState.value.insights.isNotEmpty()

            _uiState.update { it.copy(dashboardStats = dashboardStats) }

            // Chỉ gọi AI sinh lại insight khi số liệu thực sự thay đổi (hoặc chưa có insight nào),
            // tránh gọi API không cần thiết mỗi khi màn hình được quay lại.
            if (dashboardStats != previousStats || !hasExistingInsights) {
                generateInsights(dashboardStats, items)
            }
        }
    }

    /** Tính các số liệu tổng hợp cho bảng điều khiển: tổng câu hỏi, môn học hay hỏi nhất, tỷ lệ đúng quiz, xu hướng theo tháng. */
    private fun computeDashboardStats(
        items: List<AiConversationHistory>,
        quizResults: List<QuizResultHistory>
    ): LibraryDashboardStats {
        val topSubjects = items.groupingBy { it.subject }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key to it.value }

        val totalAnswered = quizResults.sumOf { it.totalQuestions }
        val totalCorrect = quizResults.sumOf { it.correctCount }
        val overallAccuracy = if (totalAnswered > 0) (totalCorrect * 100 / totalAnswered) else null

        fun monthKeyOf(timestamp: Long): Pair<Int, Int> {
            val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
            return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
        }

        val nowCal = Calendar.getInstance()
        val thisMonthKey = nowCal.get(Calendar.YEAR) to nowCal.get(Calendar.MONTH)
        val lastMonthCal = (nowCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val lastMonthKey = lastMonthCal.get(Calendar.YEAR) to lastMonthCal.get(Calendar.MONTH)

        fun accuracyPercent(results: List<QuizResultHistory>): Int? {
            if (results.isEmpty()) return null
            val correct = results.sumOf { it.correctCount }
            val total = results.sumOf { it.totalQuestions }
            return if (total > 0) correct * 100 / total else null
        }

        val trendMap = quizResults.groupBy { it.subject }
            .mapValues { (_, results) ->
                val thisMonthResults = results.filter { monthKeyOf(it.createdAt) == thisMonthKey }
                val lastMonthResults = results.filter { monthKeyOf(it.createdAt) == lastMonthKey }
                SubjectAccuracyTrend(
                    thisMonthPercent = accuracyPercent(thisMonthResults),
                    lastMonthPercent = accuracyPercent(lastMonthResults)
                )
            }

        return LibraryDashboardStats(
            totalQuestions = items.size,
            topSubjects = topSubjects,
            totalQuizzesTaken = quizResults.size,
            overallQuizAccuracyPercent = overallAccuracy,
            subjectAccuracyTrend = trendMap
        )
    }

    /** Gọi AI sinh ra vài câu nhận xét ngắn (insight) dựa trên số liệu thống kê thực tế của học sinh. */
    private fun generateInsights(stats: LibraryDashboardStats, items: List<AiConversationHistory>) {
        if (stats.totalQuestions == 0 && stats.totalQuizzesTaken == 0) {
            _uiState.update { it.copy(insights = emptyList(), isLoadingInsights = false, insightsError = null) }
            return
        }

        val locales = AppCompatDelegate.getApplicationLocales()
        val isEnglish = !locales.isEmpty && locales[0]?.language == "en"

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingInsights = true, insightsError = null) }
            try {
                val topTopics = items
                    .map { it.topic.trim() }
                    .filter { it.isNotBlank() }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .map { it.key }

                val trendLines = stats.subjectAccuracyTrend.entries.mapNotNull { (subject, trend) ->
                    if (trend.thisMonthPercent != null && trend.lastMonthPercent != null) {
                        if (isEnglish)
                            "${subject.label}: this month ${trend.thisMonthPercent}%, last month ${trend.lastMonthPercent}%"
                        else
                            "${subject.label}: tháng này ${trend.thisMonthPercent}%, tháng trước ${trend.lastMonthPercent}%"
                    } else null
                }

                val prompt = if (isEnglish) buildString {
                    append("You are an AI that analyzes learning habits. Based on the following real statistics about a student, ")
                    append("write 2-3 short, natural insights in English.\n\n")
                    append("Statistics:\n")
                    append("- Total questions asked: ${stats.totalQuestions}\n")
                    if (stats.topSubjects.isNotEmpty()) {
                        append("- Most asked subjects: ")
                        append(stats.topSubjects.joinToString(", ") { "${it.first.label} (${it.second} questions)" })
                        append("\n")
                    }
                    if (topTopics.isNotEmpty()) {
                        append("- Most asked topics: ${topTopics.joinToString(", ")}\n")
                    }
                    append("- Total quizzes taken: ${stats.totalQuizzesTaken}\n")
                    stats.overallQuizAccuracyPercent?.let { append("- Overall quiz accuracy: $it%\n") }
                    if (trendLines.isNotEmpty()) {
                        append("- Monthly accuracy trend by subject: ${trendLines.joinToString("; ")}\n")
                    }
                    append("\nExample: \"You frequently ask questions about algebraic equations.\", ")
                    append("\"Your accuracy in Physics has improved this month.\"\n\n")
                    append("List only the insights, one per line, no numbering, no markdown, no greetings or extra explanation. Only comment on the data provided above.")
                } else buildString {
                    append("Bạn là AI phân tích thói quen học tập. Dựa trên số liệu thống kê thực tế sau đây về 1 học sinh, ")
                    append("hãy viết 2-3 câu nhận xét (insight) ngắn gọn, tự nhiên, bằng tiếng Việt.\n\n")
                    append("Số liệu:\n")
                    append("- Tổng số câu hỏi đã đặt: ${stats.totalQuestions}\n")
                    if (stats.topSubjects.isNotEmpty()) {
                        append("- Môn học được hỏi nhiều nhất: ")
                        append(stats.topSubjects.joinToString(", ") { "${it.first.label} (${it.second} câu)" })
                        append("\n")
                    }
                    if (topTopics.isNotEmpty()) {
                        append("- Các chủ đề được hỏi nhiều: ${topTopics.joinToString(", ")}\n")
                    }
                    append("- Tổng số lượt làm quiz ôn tập: ${stats.totalQuizzesTaken}\n")
                    stats.overallQuizAccuracyPercent?.let { append("- Tỷ lệ trả lời đúng chung khi làm quiz: $it%\n") }
                    if (trendLines.isNotEmpty()) {
                        append("- Xu hướng tỷ lệ đúng theo tháng của từng môn: ${trendLines.joinToString("; ")}\n")
                    }
                    append("\nVí dụ cách viết câu nhận xét: \"Bạn thường xuyên đặt câu hỏi về các phương trình đại số.\", ")
                    append("\"Tỷ lệ chính xác của bạn trong các câu hỏi Vật lý đã được cải thiện trong tháng này.\"\n\n")
                    append("Chỉ liệt kê các câu nhận xét, mỗi câu 1 dòng, không đánh số, không dùng markdown, ")
                    append("không thêm lời chào hay giải thích nào khác. Chỉ nhận xét dựa trên số liệu có thật ở trên, không suy diễn thêm dữ kiện không có.")
                }

                val raw = geminiClient.sendRawPrompt(prompt)
                val insightLines = raw.lines()
                    .map { line ->
                        line.trim()
                            .replace(Regex("^[-*•]\\s*"), "")
                            .replace(Regex("^\\d+[.)]\\s*"), "")
                            .trim()
                    }
                    .filter { it.isNotBlank() }
                    .take(4)

                if (insightLines.isEmpty()) {
                    _uiState.update {
                        it.copy(isLoadingInsights = false, insightsError = "Không thể tạo nhận xét, vui lòng thử lại.")
                    }
                } else {
                    _uiState.update { it.copy(isLoadingInsights = false, insights = insightLines) }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoadingInsights = false, insightsError = e.message ?: "Không thể tạo nhận xét, vui lòng thử lại.")
                }
            }
        }
    }
}
