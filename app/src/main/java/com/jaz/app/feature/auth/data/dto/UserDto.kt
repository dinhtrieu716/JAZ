package com.jaz.app.feature.auth.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** DTO cho thông tin người dùng từ Supabase. */
@Serializable
data class UserDto(
    @SerialName("id") val id: String,
    @SerialName("email") val email: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
    @SerialName("education_level") val educationLevel: String? = null,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis(),
    // Salt (Base64) dùng để dẫn xuất khóa mã hóa AES từ mật khẩu tài khoản (PBKDF2).
    // Không cần giữ bí mật, chỉ dùng để khóa dẫn xuất ra giống nhau trên mọi thiết bị.
    @SerialName("encryption_salt") val encryptionSalt: String? = null
)
