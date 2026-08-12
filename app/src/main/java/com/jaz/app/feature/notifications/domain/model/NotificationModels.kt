package com.jaz.app.feature.notifications.domain.model

import com.jaz.app.feature.chat.domain.model.AiConversationHistory

/** Loại thông báo hiển thị trong màn "Thông báo". */
enum class NotificationType { BOOKMARK_REMINDER, MISTAKE_WARNING, MOTIVATION }

/**
 * Một thông báo được tính toán trực tiếp từ dữ liệu hiện có (không lưu trong Supabase).
 * `bookmarkedItem` chỉ có giá trị với [NotificationType.BOOKMARK_REMINDER], dùng để mở lại
 * câu trả lời tương ứng khi người dùng nhấn vào thông báo.
 */
data class NotificationItem(
    val id: String,
    val type: NotificationType,
    val title: String,
    val message: String,
    val createdAt: Long,
    val bookmarkedItem: AiConversationHistory? = null
)
