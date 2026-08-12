package com.jaz.app.feature.chat.domain.usecase

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.chat.domain.model.Message
import com.jaz.app.feature.chat.domain.repository.ChatRepository
import javax.inject.Inject

class GetChatHistoryUseCase @Inject constructor(
    private val repository: ChatRepository
) {
    suspend operator fun invoke(conversationId: String): Resource<List<Message>> =
        repository.getChatHistory(conversationId)
}
