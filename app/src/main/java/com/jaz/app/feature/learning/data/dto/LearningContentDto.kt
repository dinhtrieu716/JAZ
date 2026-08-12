package com.jaz.app.feature.learning.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LearningContentDto(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String = "",
    @SerialName("type") val type: String = "LESSON",
    @SerialName("subject") val subject: String = "",
    @SerialName("content") val content: String = "",
    @SerialName("thumbnail_url") val thumbnailUrl: String = "",
    @SerialName("duration_minutes") val durationMinutes: Int = 0,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)
