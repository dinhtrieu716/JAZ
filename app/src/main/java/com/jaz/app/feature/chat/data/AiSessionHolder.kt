package com.jaz.app.feature.chat.data

import com.jaz.app.feature.chat.domain.model.AiQuestion
import com.jaz.app.feature.chat.domain.model.ParsedAiAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class AiAnswerSession(
    val question: AiQuestion = AiQuestion(text = ""),
    val answer: ParsedAiAnswer? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val followUpHistory: List<Pair<String, String>> = emptyList(),
    val conversationId: String? = null,
    val isBookmarked: Boolean = false,
    // Đường dẫn ảnh trong Supabase Storage khi mở lại từ lịch sử (question.imageUri chỉ
    // hợp lệ ngay sau khi hỏi, không tồn tại khi mở lại từ 1 session khác).
    val imagePath: String? = null,
    val decryptedImageBytes: ByteArray? = null,
    val isLoadingImage: Boolean = false
)

@Singleton
class AiSessionHolder @Inject constructor() {
    private val _session = MutableStateFlow(AiAnswerSession())
    val session: StateFlow<AiAnswerSession> = _session.asStateFlow()

    fun update(block: (AiAnswerSession) -> AiAnswerSession) = _session.update(block)
    fun reset() { _session.value = AiAnswerSession() }
}
