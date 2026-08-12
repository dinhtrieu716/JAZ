package com.jaz.app.feature.quiz.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import com.jaz.app.feature.gamification.domain.repository.GamificationRepository
import com.jaz.app.feature.quiz.data.QuizSessionHolder
import com.jaz.app.feature.quiz.domain.model.Quiz
import com.jaz.app.feature.quiz.domain.model.QuizAnswerState
import com.jaz.app.feature.quiz.domain.model.toRecapEntries
import com.jaz.app.feature.quiz.domain.repository.QuizResultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizUiState(
    val quiz: Quiz? = null,
    val answers: List<QuizAnswerState> = emptyList(),
    val currentIndex: Int = 0,
    val isFinished: Boolean = false,
    val isSaving: Boolean = false
) {
    val correctCount: Int get() = answers.count { it.isSubmitted && it.isCorrect }
    val currentAnswer: QuizAnswerState? get() = answers.getOrNull(currentIndex)
}

/** ViewModel cho màn làm quiz ôn tập theo chủ đề (trắc nghiệm / trả lời ngắn / điền vào chỗ trống). */
@HiltViewModel
class QuizViewModel @Inject constructor(
    private val quizSessionHolder: QuizSessionHolder,
    private val quizResultRepository: QuizResultRepository,
    private val authRepository: AuthRepository,
    private val gamificationRepository: GamificationRepository
) : ViewModel() {

    private val _state = MutableStateFlow(QuizUiState())
    val state: StateFlow<QuizUiState> = _state.asStateFlow()

    init {
        val quiz = quizSessionHolder.quiz.value
        if (quiz != null) {
            _state.update {
                it.copy(quiz = quiz, answers = quiz.questions.map { q -> QuizAnswerState(q) })
            }
        }
    }

    fun onAnswerChange(text: String) {
        _state.update { s ->
            val idx = s.currentIndex
            if (idx !in s.answers.indices) return@update s
            val updated = s.answers.toMutableList()
            updated[idx] = updated[idx].copy(userAnswer = text)
            s.copy(answers = updated)
        }
    }

    fun onSubmitCurrent() {
        _state.update { s ->
            val idx = s.currentIndex
            if (idx !in s.answers.indices) return@update s
            val updated = s.answers.toMutableList()
            updated[idx] = updated[idx].copy(isSubmitted = true)
            s.copy(answers = updated)
        }
    }

    fun onNext() {
        val current = _state.value
        val nextIndex = current.currentIndex + 1
        if (nextIndex >= current.answers.size) {
            _state.update { it.copy(isFinished = true) }
            saveResult()
        } else {
            _state.update { it.copy(currentIndex = nextIndex) }
        }
    }

    private fun saveResult() {
        val quiz = _state.value.quiz ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }
            val userId = authRepository.getCurrentUser().first()?.id
            if (userId != null) {
                val totalQuestions = quiz.questions.size
                val correctCount = _state.value.correctCount
                quizResultRepository.saveResult(
                    userId = userId,
                    subject = quiz.subject,
                    topic = quiz.topic,
                    totalQuestions = totalQuestions,
                    correctCount = correctCount,
                    types = quiz.questions.map { it.type }.distinct(),
                    entries = _state.value.answers.toRecapEntries()
                )
                gamificationRepository.awardQuizCompleted(userId, correctCount, totalQuestions)
            }
            _state.update { it.copy(isSaving = false) }
        }
    }

    fun onFinishAndClear() {
        quizSessionHolder.clear()
    }
}
