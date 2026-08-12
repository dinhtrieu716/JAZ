package com.jaz.app.feature.quiz.data

import com.jaz.app.feature.quiz.domain.model.Quiz
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Giữ bài quiz đang làm để chuyển từ màn Thư viện cá nhân sang màn làm quiz. */
@Singleton
class QuizSessionHolder @Inject constructor() {
    private val _quiz = MutableStateFlow<Quiz?>(null)
    val quiz: StateFlow<Quiz?> = _quiz.asStateFlow()

    fun set(quiz: Quiz) {
        _quiz.value = quiz
    }

    fun clear() {
        _quiz.value = null
    }
}
