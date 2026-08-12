package com.jaz.app.core.security

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AbuseGuard @Inject constructor() {

    private val timestamps = ArrayDeque<Long>()
    private val MAX_REQUESTS = 10
    private val WINDOW_MS = 5 * 60 * 1000L

    private val blocklist = setOf(
        "đụ", "địt", "lồn", "cặc", "buồi", "đái", "ỉa", "chó", "mẹ kiếp",
        "đéo", "vãi", "clgt", "vcl", "đmm", "đm", "cc", "dm", "vl",
        "fuck", "shit", "bitch", "asshole", "porn", "sex", "nude",
        "giết", "chết đi", "tự tử", "spam", "hack", "virus", "malware"
    )

    @Synchronized
    fun checkQuestion(text: String): String? {
        val lower = text.lowercase()
        val blocked = blocklist.any { lower.contains(it) }
        if (blocked) return "Nội dung không phù hợp. Vui lòng đặt câu hỏi học thuật."

        val now = System.currentTimeMillis()
        while (timestamps.isNotEmpty() && now - timestamps.first() > WINDOW_MS) {
            timestamps.removeFirst()
        }
        if (timestamps.size >= MAX_REQUESTS) {
            return "Bạn đã gửi quá nhiều câu hỏi. Vui lòng đợi vài phút rồi thử lại."
        }
        timestamps.addLast(now)
        return null
    }
}
