package com.jaz.app.core.network

import android.graphics.Bitmap
import com.jaz.app.core.utils.Constants
import com.jaz.app.feature.chat.domain.model.AiQuestion
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Serializable
private data class EdgeFunctionRequest(
    val type: String,
    val prompt: String,
    val image_base64: String? = null,
    val history: List<HistoryEntry> = emptyList()
)

@Serializable
private data class HistoryEntry(
    val user: String,
    val ai: String
)

@Serializable
private data class EdgeFunctionResponse(
    val text: String? = null,
    val error: String? = null
)

@Singleton
class GeminiClient @Inject constructor(
    private val httpClient: HttpClient,
    @Named("supabaseUrl") private val supabaseUrl: String,
    @Named("supabaseAnonKey") private val supabaseAnonKey: String
) {
    private val edgeFunctionUrl get() = "$supabaseUrl/functions/v1/ask-ai"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun sendMessage(
        history: List<Pair<String, String>> = emptyList(),
        userMessage: String
    ): String {
        return callEdgeFunction(
            type = "chat",
            prompt = userMessage,
            history = history
        )
    }

    fun sendMessageStream(
        history: List<Pair<String, String>> = emptyList(),
        userMessage: String
    ): Flow<String> = flow {
        emit(sendMessage(history, userMessage))
    }

    suspend fun sendStructuredQuestion(
        question: AiQuestion,
        bitmap: Bitmap? = null
    ): String {
        val prompt = buildStructuredPrompt(question)
        val imageBase64 = bitmap?.toBase64()
        return callEdgeFunction(
            type = "structured_question",
            prompt = prompt,
            imageBase64 = imageBase64
        )
    }

    suspend fun sendFollowUp(
        originalQuestion: AiQuestion,
        previousAnswer: String,
        followUpText: String,
        history: List<Pair<String, String>>
    ): String {
        val originalPrompt = buildStructuredPrompt(originalQuestion)
        val fullHistory = buildList {
            add(Pair(originalPrompt, previousAnswer))
            addAll(history)
        }
        val promptWithInstruction = "$followUpText\n\nHãy trả lời bằng văn xuôi tự nhiên, không dùng các marker như ##STEP##, ##FINAL_ANSWER##, hay bất kỳ định dạng có dấu ## nào. Chỉ dùng markdown thông thường nếu cần (in đậm, danh sách, công thức toán)."
        return callEdgeFunction(
            type = "follow_up",
            prompt = promptWithInstruction,
            history = fullHistory
        )
    }

    /** Gửi một prompt tuỳ ý (không theo cấu trúc câu hỏi/đáp án) và nhận về text thô từ AI. */
    suspend fun sendRawPrompt(prompt: String): String {
        return callEdgeFunction(
            type = "structured_question",
            prompt = prompt
        )
    }

    private suspend fun callEdgeFunction(
        type: String,
        prompt: String,
        imageBase64: String? = null,
        history: List<Pair<String, String>> = emptyList()
    ): String {
        val request = EdgeFunctionRequest(
            type = type,
            prompt = prompt,
            image_base64 = imageBase64,
            history = history.map { (user, ai) -> HistoryEntry(user, ai) }
        )

        val response = httpClient.post(edgeFunctionUrl) {
            header("Authorization", "Bearer $supabaseAnonKey")
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(request))
        }

        val responseText = response.bodyAsText()
        val edgeResponse = json.decodeFromString<EdgeFunctionResponse>(responseText)

        if (edgeResponse.error != null) {
            throw Exception(edgeResponse.error)
        }

        return edgeResponse.text ?: ""
    }

    private fun buildStructuredPrompt(question: AiQuestion): String =
        "Môn học: ${question.subject.label}\n" +
        "Trình độ: ${question.educationLevel.label}\n" +
        "Phong cách giải thích: ${question.explanationStyle.label}\n\n" +
        "Câu hỏi: ${question.text}" +
        Constants.STRUCTURED_FORMAT_INSTRUCTION

    private fun Bitmap.toBase64(): String {
        val baos = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, 80, baos)
        return android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
    }
}
