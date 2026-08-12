package com.jaz.app.feature.chat.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.feature.chat.domain.model.Message
import com.jaz.app.feature.chat.domain.model.MessageRole
import com.jaz.app.feature.chat.domain.usecase.GetChatHistoryUseCase
import com.jaz.app.feature.chat.domain.usecase.SendMessageUseCase
import com.jaz.app.core.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class ChatUiState(
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val isAiTyping: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val sendMessageUseCase: SendMessageUseCase,
    private val getChatHistoryUseCase: GetChatHistoryUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    // ID cuộc hội thoại hiện tại (tạo mới mỗi session — thay bằng logic tạo/tải conversation thật)
    private var conversationId: String = UUID.randomUUID().toString()

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage() {
        val userText = _uiState.value.inputText.trim()
        if (userText.isBlank() || _uiState.value.isAiTyping) return

        // Thêm tin nhắn của user vào danh sách
        val userMessage = Message(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = MessageRole.USER,
            content = userText
        )
        _uiState.update { state ->
            state.copy(
                messages = state.messages + userMessage,
                inputText = "",
                isAiTyping = true
            )
        }

        viewModelScope.launch {
            val aiPlaceholderId = UUID.randomUUID().toString()
            val aiPlaceholder = Message(
                id = aiPlaceholderId,
                conversationId = conversationId,
                role = MessageRole.AI,
                content = "",
                isStreaming = true
            )
            _uiState.update { it.copy(messages = it.messages + aiPlaceholder) }

            try {
                var fullResponse = ""
                sendMessageUseCase(
                    conversationId = conversationId,
                    userMessage = userText,
                    history = _uiState.value.messages.dropLast(1)
                ).collect { chunk ->
                    fullResponse += chunk
                    _uiState.update { state ->
                        val updatedMessages = state.messages.map { msg ->
                            if (msg.id == aiPlaceholderId) msg.copy(content = fullResponse)
                            else msg
                        }
                        state.copy(messages = updatedMessages)
                    }
                }
                _uiState.update { state ->
                    val finalMessages = state.messages.map { msg ->
                        if (msg.id == aiPlaceholderId) msg.copy(isStreaming = false)
                        else msg
                    }
                    state.copy(messages = finalMessages, isAiTyping = false)
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.filter { it.id != aiPlaceholderId },
                        isAiTyping = false,
                        error = e.message ?: "Không thể kết nối AI, vui lòng thử lại"
                    )
                }
            }
        }
    }

    fun loadHistory(conversationId: String) {
        this.conversationId = conversationId
        viewModelScope.launch {
            when (val result = getChatHistoryUseCase(conversationId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(messages = result.data ?: emptyList()) }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(error = result.message) }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
