package com.jaz.app.feature.learning.domain.model

/** Loại nội dung học tập. */
enum class ContentType { LESSON, QUIZ, FLASHCARD, VIDEO }

/** Domain model cho một nội dung học tập. */
data class LearningContent(
    val id: String,
    val title: String,
    val description: String = "",
    val type: ContentType = ContentType.LESSON,
    val subject: String = "",
    val content: String = "",
    val thumbnailUrl: String = "",
    val durationMinutes: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
