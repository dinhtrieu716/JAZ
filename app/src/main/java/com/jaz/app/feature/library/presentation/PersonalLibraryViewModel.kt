package com.jaz.app.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.network.GeminiClient
import com.jaz.app.core.network.NetworkMonitor
import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import com.jaz.app.feature.chat.data.AiSessionHolder
import com.jaz.app.feature.chat.domain.model.AiConversationHistory
import com.jaz.app.feature.chat.domain.model.AiQuestion
import com.jaz.app.feature.chat.domain.model.Subject
import com.jaz.app.feature.chat.domain.repository.AiHistoryRepository
import com.jaz.app.feature.quiz.data.QuizSessionHolder
import com.jaz.app.feature.quiz.domain.model.QuizQuestionType
import com.jaz.app.feature.quiz.domain.model.parseQuizResponse
import com.jaz.app.feature.quiz.domain.repository.QuizResultHistory
import com.jaz.app.feature.quiz.domain.repository.QuizResultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer
import javax.inject.Inject

enum class LibraryTab { QUESTIONS, QUIZZES }

data class LibraryUiState(
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val items: List<AiConversationHistory> = emptyList(),
    val quizResults: List<QuizResultHistory> = emptyList(),
    val selectedTab: LibraryTab = LibraryTab.QUESTIONS,
    val searchQuery: String = "",
    val subjectFilter: Subject? = null,
    val suggestedTopic: String? = null,
    val suggestedSubject: Subject? = null,
    val error: String? = null,
    val navigateToAnswer: Boolean = false,
    val showQuizDialog: Boolean = false,
    val isGeneratingQuiz: Boolean = false,
    val quizError: String? = null,
    val navigateToQuiz: Boolean = false,
    val selectedQuizResult: QuizResultHistory? = null
) {
    val filteredItems: List<AiConversationHistory>
        get() = items
            .filter { subjectFilter == null || it.subject == subjectFilter }
            .filter {
                searchQuery.isBlank() ||
                    it.questionText.contains(searchQuery, ignoreCase = true) ||
                    it.answer.summary.contains(searchQuery, ignoreCase = true) ||
                    it.topic.contains(searchQuery, ignoreCase = true)
            }
            // Câu hỏi đã đánh dấu (bookmark) luôn được xếp lên đầu danh sách.
            .sortedByDescending { it.isBookmarked }

    val filteredQuizResults: List<QuizResultHistory>
        get() = quizResults
            .filter { subjectFilter == null || it.subject == subjectFilter }
            .filter { searchQuery.isBlank() || it.topic.contains(searchQuery, ignoreCase = true) }
}

/** ViewModel cho màn "Thư viện cá nhân": lịch sử câu hỏi Ask AI, tìm kiếm, đánh dấu, gợi ý ôn tập. */
@HiltViewModel
class PersonalLibraryViewModel @Inject constructor(
    private val sessionHolder: AiSessionHolder,
    private val aiHistoryRepository: AiHistoryRepository,
    private val authRepository: AuthRepository,
    private val geminiClient: GeminiClient,
    private val quizSessionHolder: QuizSessionHolder,
    private val quizResultRepository: QuizResultRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        networkMonitor.isOnline
            .onEach { online -> _state.update { it.copy(isOffline = !online) } }
            .launchIn(viewModelScope)
        refresh()
    }

    fun onSearchQueryChange(query: String) = _state.update { it.copy(searchQuery = query) }
    fun onSubjectFilterChange(subject: Subject?) = _state.update { it.copy(subjectFilter = subject) }
    fun onNavigated() = _state.update { it.copy(navigateToAnswer = false) }
    fun onTabSelected(tab: LibraryTab) = _state.update { it.copy(selectedTab = tab) }

    /**
     * Tải lại lịch sử câu hỏi + lịch sử làm quiz. Gọi khi màn hình được quay lại
     * (VD: sau khi làm xong 1 bài quiz).
     */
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

            val items = (historyResult as? Resource.Success)?.data ?: emptyList()
            val quizResults = (quizResultsResource as? Resource.Success)?.data ?: emptyList()
            val suggestion = computeSuggestedTopic(items)

            _state.update {
                it.copy(
                    isLoading = false,
                    items = items,
                    quizResults = quizResults,
                    suggestedTopic = suggestion?.topic,
                    suggestedSubject = suggestion?.subject,
                    error = (historyResult as? Resource.Error)?.message
                )
            }
        }
    }

    fun onOpenQuizDialog() = _state.update { it.copy(showQuizDialog = true, quizError = null) }
    fun onDismissQuizDialog() = _state.update { it.copy(showQuizDialog = false) }
    fun onQuizNavigated() = _state.update { it.copy(navigateToQuiz = false) }
    fun onSelectQuizResult(result: QuizResultHistory) = _state.update { it.copy(selectedQuizResult = result) }
    fun onDismissQuizResultDetail() = _state.update { it.copy(selectedQuizResult = null) }

    /** Sinh quiz ôn tập bằng AI cho chủ đề đang được gợi ý, theo các loại câu hỏi học sinh chọn. */
    fun onGenerateQuiz(questionTypes: Set<QuizQuestionType>, questionCount: Int = 5) {
        val topic = _state.value.suggestedTopic
        if (topic.isNullOrBlank() || questionTypes.isEmpty()) return
        val subject = _state.value.suggestedSubject ?: Subject.MATHEMATICS

        viewModelScope.launch {
            _state.update { it.copy(isGeneratingQuiz = true, quizError = null) }
            try {
                val typesText = questionTypes.joinToString(", ") { it.label }
                val prompt = buildString {
                    append("Môn học: ${subject.label}\n")
                    append("Chủ đề ôn tập: $topic\n")
                    append("Số lượng câu hỏi: $questionCount\n")
                    append("Loại câu hỏi cần tạo: $typesText")
                    append(Constants.QUIZ_FORMAT_INSTRUCTION)
                }
                val raw = geminiClient.sendRawPrompt(prompt)
                val quiz = parseQuizResponse(raw, subject, topic)
                    .let { q -> q.copy(questions = q.questions.filter { it.type in questionTypes }) }

                if (quiz.questions.isEmpty()) {
                    _state.update {
                        it.copy(isGeneratingQuiz = false, quizError = "Không thể tạo quiz, vui lòng thử lại.")
                    }
                    return@launch
                }

                quizSessionHolder.set(quiz)
                _state.update {
                    it.copy(isGeneratingQuiz = false, showQuizDialog = false, navigateToQuiz = true)
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isGeneratingQuiz = false, quizError = e.message ?: "Không thể tạo quiz, vui lòng thử lại.")
                }
            }
        }
    }

    fun onToggleBookmark(item: AiConversationHistory) {
        val newState = !item.isBookmarked
        _state.update { state ->
            state.copy(items = state.items.map { if (it.id == item.id) it.copy(isBookmarked = newState) else it })
        }
        viewModelScope.launch { aiHistoryRepository.setBookmark(item.id, newState) }
    }

    fun onSelectHistoryItem(item: AiConversationHistory) {
        sessionHolder.update {
            it.copy(
                question = AiQuestion(text = item.questionText, subject = item.subject),
                answer = item.answer,
                isLoading = false,
                error = null,
                followUpHistory = item.followUpHistory,
                conversationId = item.id,
                isBookmarked = item.isBookmarked,
                imagePath = item.imagePath,
                decryptedImageBytes = null
            )
        }
        _state.update { it.copy(navigateToAnswer = true) }
    }

    /**
     * Chuẩn hoá chuỗi topic: bỏ dấu tiếng Việt, chữ thường, bỏ ký tự đặc biệt,
     * để so khớp các topic AI sinh ra dù cách diễn đạt khác nhau (VD: "Định lý Pytago"
     * và "Định lý Pytago trong tam giác vuông" vẫn được coi là cùng 1 chủ đề).
     */
    private fun normalizeTopic(topic: String): String {
        val noAccent = Normalizer.normalize(topic, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return noAccent
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private val topicStopWords = setOf(
        "dinh", "ly", "bai", "toan", "ve", "cua", "trong", "va", "voi",
        "cho", "la", "mot", "cac", "nhung", "the", "hoc", "phan", "gi"
    )

    private fun significantWords(normalized: String): Set<String> =
        normalized.split(" ")
            .filter { it.length >= 2 && it !in topicStopWords }
            .toSet()

    /** Độ tương đồng giữa 2 topic đã chuẩn hoá: 1.0 nếu trùng/là một phần của nhau, ngược lại dùng Jaccard theo từ. */
    private fun topicSimilarity(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        if (a == b || a.contains(b) || b.contains(a)) return 1.0
        val wordsA = significantWords(a)
        val wordsB = significantWords(b)
        if (wordsA.isEmpty() || wordsB.isEmpty()) return 0.0
        val intersection = wordsA.intersect(wordsB).size
        val union = wordsA.union(wordsB).size
        return if (union == 0) 0.0 else intersection.toDouble() / union
    }

    private class TopicCluster(rawTopic: String, normalizedTopic: String, subject: Subject) {
        val rawTopics = mutableListOf(rawTopic)
        val normalizedTopics = mutableListOf(normalizedTopic)
        val subjects = mutableListOf(subject)
    }

    private data class SuggestedTopicResult(val topic: String, val subject: Subject)

    private fun computeSuggestedTopic(items: List<AiConversationHistory>): SuggestedTopicResult? {
        val entries = items.map { it.topic.trim() to it.subject }.filter { it.first.isNotBlank() }
        if (entries.isEmpty()) return null

        val clusters = mutableListOf<TopicCluster>()
        for ((raw, subject) in entries) {
            val normalized = normalizeTopic(raw)
            if (normalized.isBlank()) continue
            val matched = clusters.firstOrNull { cluster ->
                cluster.normalizedTopics.any { topicSimilarity(it, normalized) >= 0.5 }
            }
            if (matched != null) {
                matched.rawTopics.add(raw)
                matched.normalizedTopics.add(normalized)
                matched.subjects.add(subject)
            } else {
                clusters.add(TopicCluster(raw, normalized, subject))
            }
        }

        val best = clusters.maxByOrNull { it.rawTopics.size } ?: return null
        if (best.rawTopics.size < 2) return null

        val topic = best.rawTopics
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.length })
            .first()
            .key
        val subject = best.subjects
            .groupingBy { it }
            .eachCount()
            .entries
            .maxByOrNull { it.value }
            ?.key ?: Subject.MATHEMATICS

        return SuggestedTopicResult(topic, subject)
    }
}
