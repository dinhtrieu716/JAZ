package com.jaz.app.feature.auth.domain.model

/** Domain model đại diện cho người dùng đã đăng nhập. */
data class User(
    val id: String,
    val email: String,
    val displayName: String = "",
    val avatarUrl: String = "",
    val educationLevel: EducationLevel? = null,
    val createdAt: Long = System.currentTimeMillis()
)
