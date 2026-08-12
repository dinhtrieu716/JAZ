package com.jaz.app.feature.chat.presentation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.network.GeminiClient
import com.jaz.app.core.security.AbuseGuard
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import com.jaz.app.feature.chat.data.AiSessionHolder
import com.jaz.app.feature.chat.domain.model.*
import com.jaz.app.feature.chat.domain.repository.AiHistoryRepository
import com.jaz.app.feature.gamification.domain.repository.GamificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AskAiFormState(
    val questionText: String = "",
    val subject: Subject = Subject.MATHEMATICS,
    val educationLevel: EducationLevel = EducationLevel.HIGH_SCHOOL,
    val explanationStyle: ExplanationStyle = ExplanationStyle.DETAILED,
    val imageUri: Uri? = null,
    val isSubmitting: Boolean = false,
    val navigateToAnswer: Boolean = false,
    val abuseError: String? = null
)

@HiltViewModel
class AskAiViewModel @Inject constructor(
    private val geminiClient: GeminiClient,
    private val sessionHolder: AiSessionHolder,
    private val aiHistoryRepository: AiHistoryRepository,
    private val authRepository: AuthRepository,
    private val gamificationRepository: GamificationRepository,
    private val abuseGuard: AbuseGuard
) : ViewModel() {

    private val _form = MutableStateFlow(AskAiFormState())
    val form: StateFlow<AskAiFormState> = _form.asStateFlow()

    fun onQuestionChange(text: String) = _form.update { it.copy(questionText = text) }
    fun onSubjectChange(s: Subject) = _form.update { it.copy(subject = s) }
    fun onEducationLevelChange(l: EducationLevel) = _form.update { it.copy(educationLevel = l) }
    fun onStyleChange(s: ExplanationStyle) = _form.update { it.copy(explanationStyle = s) }
    fun onImageSelected(uri: Uri?) = _form.update { it.copy(imageUri = uri) }
    fun clearImage() = _form.update { it.copy(imageUri = null) }
    fun onNavigated() = _form.update { it.copy(navigateToAnswer = false) }
    fun clearAbuseError() = _form.update { it.copy(abuseError = null) }

    fun askQuestion(context: Context) {
        val state = _form.value
        if (state.questionText.isBlank() || state.isSubmitting) return

        val abuseMessage = abuseGuard.checkQuestion(state.questionText)
        if (abuseMessage != null) {
            _form.update { it.copy(abuseError = abuseMessage) }
            return
        }

        val question = AiQuestion(
            text = state.questionText,
            imageUri = state.imageUri,
            subject = state.subject,
            educationLevel = state.educationLevel,
            explanationStyle = state.explanationStyle
        )

        sessionHolder.update { it.copy(question = question, isLoading = true, error = null, answer = null) }
        _form.update { it.copy(isSubmitting = true, navigateToAnswer = true) }

        viewModelScope.launch {
            try {
                val bitmap = state.imageUri?.let { loadBitmapFromUri(context, it) }
                val raw = geminiClient.sendStructuredQuestion(question, bitmap)
                val answer = parseAiResponse(raw)
                sessionHolder.update { it.copy(isLoading = false, answer = answer) }
                saveToHistory(question, answer, bitmap?.toJpegBytes())
            } catch (e: Exception) {
                sessionHolder.update { it.copy(isLoading = false, error = e.message ?: "Không thể kết nối AI") }
            } finally {
                _form.update { it.copy(isSubmitting = false) }
            }
        }
    }

    /** Tự động lưu câu hỏi + câu trả lời vào lịch sử (hiển thị trong Thư viện cá nhân). */
    private suspend fun saveToHistory(question: AiQuestion, answer: ParsedAiAnswer, imageBytes: ByteArray?) {
        val userId = authRepository.getCurrentUser().first()?.id ?: return
        when (val result = aiHistoryRepository.saveConversation(userId, question, answer, imageBytes)) {
            is Resource.Success -> {
                val conversationId = result.data
                sessionHolder.update { it.copy(conversationId = conversationId) }
                gamificationRepository.awardQuestionAsked(userId)
            }
            else -> Unit
        }
    }

    /** Nén bitmap thành JPEG để lưu (mã hóa) lên Supabase Storage. */
    private fun Bitmap.toJpegBytes(quality: Int = 85): ByteArray =
        java.io.ByteArrayOutputStream().use { stream ->
            compress(Bitmap.CompressFormat.JPEG, quality, stream)
            stream.toByteArray()
        }

    private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()
}
