package com.jaz.app.feature.learning.domain.model

/** Tiến độ học tập của người dùng. */
data class Progress(
    val id: String,
    val userId: String,
    val contentId: String,
    val completedPercent: Int = 0,   // 0–100
    val isCompleted: Boolean = false,
    val lastAccessedAt: Long = System.currentTimeMillis()
)
