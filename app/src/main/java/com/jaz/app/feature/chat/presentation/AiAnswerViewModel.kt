package com.jaz.app.feature.chat.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.network.GeminiClient
import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.data.AiAnswerSession
import com.jaz.app.feature.chat.data.AiSessionHolder
import com.jaz.app.feature.chat.domain.repository.AiHistoryRepository
import com.jaz.app.feature.quiz.data.QuizSessionHolder
import com.jaz.app.feature.quiz.domain.model.QuizQuestionType
import com.jaz.app.feature.quiz.domain.model.parseQuizResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FollowUpState(
    val inputText: String = "",
    val isLoading: Boolean = false
)

/** Trạng thái tạo quiz thực hành từ 1 câu hỏi/trả lời AI vừa hỏi. */
data class QuizGenerationState(
    val showQuizDialog: Boolean = false,
    val isGeneratingQuiz: Boolean = false,
    val quizError: String? = null,
    val navigateToQuiz: Boolean = false
)

@HiltViewModel
class AiAnswerViewModel @Inject constructor(
    private val geminiClient: GeminiClient,
    private val sessionHolder: AiSessionHolder,
    private val aiHistoryRepository: AiHistoryRepository,
    private val quizSessionHolder: QuizSessionHolder
) : ViewModel() {

    val session: StateFlow<AiAnswerSession> = sessionHolder.session

    private val _followUp = MutableStateFlow(FollowUpState())
    val followUp: StateFlow<FollowUpState> = _followUp.asStateFlow()

    private val _quizState = MutableStateFlow(QuizGenerationState())
    val quizState: StateFlow<QuizGenerationState> = _quizState.asStateFlow()

    init {
        val session = sessionHolder.session.value
        if (session.imagePath != null && session.decryptedImageBytes == null) {
            loadImage(session.imagePath)
        }
    }

    /** Tải và giải mã ảnh đính kèm từ Supabase Storage khi mở lại từ lịch sử. */
    private fun loadImage(imagePath: String) {
        viewModelScope.launch {
            sessionHolder.update { it.copy(isLoadingImage = true) }
            when (val result = aiHistoryRepository.downloadImage(imagePath)) {
                is Resource.Success -> sessionHolder.update {
                    it.copy(isLoadingImage = false, decryptedImageBytes = result.data)
                }
                else -> sessionHolder.update { it.copy(isLoadingImage = false) }
            }
        }
    }

    fun onFollowUpChange(text: String) = _followUp.update { it.copy(inputText = text) }

    fun onToggleBookmark() {
        val session = sessionHolder.session.value
        val conversationId = session.conversationId ?: return
        val newState = !session.isBookmarked
        sessionHolder.update { it.copy(isBookmarked = newState) }
        viewModelScope.launch { aiHistoryRepository.setBookmark(conversationId, newState) }
    }

    fun sendFollowUp() {
        val text = _followUp.value.inputText.trim()
        val session = sessionHolder.session.value
        if (text.isBlank() || _followUp.value.isLoading) return

        _followUp.update { it.copy(inputText = "", isLoading = true) }

        viewModelScope.launch {
            try {
                val rawAnswer = session.answer?.let {
                    "Summary: ${it.summary}\nSteps: ${it.steps.joinToString("\n") { s -> "${s.title}: ${s.content}" }}\nAnswer: ${it.finalAnswer}"
                } ?: ""

                val response = geminiClient.sendFollowUp(
                    originalQuestion = session.question,
                    previousAnswer = rawAnswer,
                    followUpText = text,
                    history = session.followUpHistory
                )

                val updatedHistory = session.followUpHistory + (text to response)
                sessionHolder.update { s -> s.copy(followUpHistory = updatedHistory) }
                session.conversationId?.let { id ->
                    aiHistoryRepository.appendFollowUp(id, updatedHistory)
                }
            } catch (e: Exception) {
                sessionHolder.update { s ->
                    s.copy(followUpHistory = s.followUpHistory + (text to "Lỗi: ${e.message ?: "Không thể kết nối AI"}"))
                }
            } finally {
                _followUp.update { it.copy(isLoading = false) }
            }
        }
    }

    fun onOpenQuizDialog() = _quizState.update { it.copy(showQuizDialog = true, quizError = null) }
    fun onDismissQuizDialog() = _quizState.update { it.copy(showQuizDialog = false) }
    fun onQuizNavigated() = _quizState.update { it.copy(navigateToQuiz = false) }

    /** Sinh quiz thực hành bằng AI dựa trên câu hỏi + câu trả lời vừa hỏi AI. */
    fun onGenerateQuiz(questionTypes: Set<QuizQuestionType>, questionCount: Int = 5) {
        if (questionTypes.isEmpty()) return
        val session = sessionHolder.session.value
        val answer = session.answer ?: return
        val subject = session.question.subject
        val topic = answer.topic.ifBlank { session.question.text.take(60) }

        viewModelScope.launch {
            _quizState.update { it.copy(isGeneratingQuiz = true, quizError = null) }
            try {
                val typesText = questionTypes.joinToString(", ") { it.label }
                val answerText = buildString {
                    append("Tóm tắt: ${answer.summary}\n")
                    answer.steps.forEach { step -> append("${step.title}: ${step.content}\n") }
                    append("Đáp án cuối cùng: ${answer.finalAnswer}")
                }
                val prompt = buildString {
                    append("Môn học: ${subject.label}\n")
                    append("Câu hỏi: ${session.question.text}\n")
                    append("Câu trả lời: $answerText\n")
                    append("Số lượng câu hỏi: $questionCount\n")
                    append("Loại câu hỏi cần tạo: $typesText")
                    append(Constants.QUIZ_FORMAT_INSTRUCTION)
                }
                val raw = geminiClient.sendRawPrompt(prompt)
                val quiz = parseQuizResponse(raw, subject, topic)
                    .let { q -> q.copy(questions = q.questions.filter { it.type in questionTypes }) }

                if (quiz.questions.isEmpty()) {
                    _quizState.update {
                        it.copy(isGeneratingQuiz = false, quizError = "Không thể tạo quiz, vui lòng thử lại.")
                    }
                    return@launch
                }

                quizSessionHolder.set(quiz)
                _quizState.update {
                    it.copy(isGeneratingQuiz = false, showQuizDialog = false, navigateToQuiz = true)
                }
            } catch (e: Exception) {
                _quizState.update {
                    it.copy(isGeneratingQuiz = false, quizError = e.message ?: "Không thể tạo quiz, vui lòng thử lại.")
                }
            }
        }
    }
}
