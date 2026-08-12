package com.jaz.app.core.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Format Unix timestamp thành chuỗi thời gian hiển thị. */
fun Long.toFormattedTime(): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(this))
}

/** Format ngày đầy đủ. */
fun Long.toFormattedDate(): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    return sdf.format(Date(this))
}

/** Rút gọn chuỗi dài quá [maxLength] ký tự. */
fun String.truncate(maxLength: Int = 100): String =
    if (length <= maxLength) this else "${take(maxLength)}…"

/** Kiểm tra email hợp lệ đơn giản. */
fun String.isValidEmail(): Boolean =
    android.util.Patterns.EMAIL_ADDRESS.matcher(this).matches()

/** Mức độ mạnh của mật khẩu. */
enum class PasswordStrength { WEAK, MEDIUM, STRONG }

/**
 * Kiểm tra mật khẩu đủ mạnh: tối thiểu 8 ký tự, có ít nhất 1 chữ hoa,
 * 1 chữ thường và 1 chữ số.
 */
fun String.isValidPassword(): Boolean =
    length >= 8 &&
        any { it.isUpperCase() } &&
        any { it.isLowerCase() } &&
        any { it.isDigit() }

/** Đánh giá độ mạnh mật khẩu để hiển thị thanh đo trực quan trên UI. */
fun String.passwordStrength(): PasswordStrength {
    if (isBlank()) return PasswordStrength.WEAK
    var score = 0
    if (length >= 8) score++
    if (length >= 12) score++
    if (any { it.isUpperCase() }) score++
    if (any { it.isLowerCase() }) score++
    if (any { it.isDigit() }) score++
    if (any { !it.isLetterOrDigit() }) score++
    return when {
        score <= 2 -> PasswordStrength.WEAK
        score <= 4 -> PasswordStrength.MEDIUM
        else -> PasswordStrength.STRONG
    }
}
