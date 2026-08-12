package com.jaz.app.feature.chat.domain.usecase

import com.jaz.app.feature.chat.domain.model.Message
import com.jaz.app.feature.chat.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class SendMessageUseCase @Inject constructor(
    private val repository: ChatRepository
) {
    operator fun invoke(
        conversationId: String,
        userMessage: String,
        history: List<Message>
    ): Flow<String> {
        if (userMessage.isBlank()) return kotlinx.coroutines.flow.flowOf("")
        return repository.sendMessageStream(conversationId, userMessage.trim(), history)
    }
}
