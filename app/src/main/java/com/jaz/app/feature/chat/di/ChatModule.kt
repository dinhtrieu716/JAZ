package com.jaz.app.feature.chat.di

import com.jaz.app.feature.chat.data.repository.AiHistoryRepositoryImpl
import com.jaz.app.feature.chat.data.repository.ChatRepositoryImpl
import com.jaz.app.feature.chat.domain.repository.AiHistoryRepository
import com.jaz.app.feature.chat.domain.repository.ChatRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ChatModule {

    @Binds
    @Singleton
    abstract fun bindChatRepository(impl: ChatRepositoryImpl): ChatRepository

    @Binds
    @Singleton
    abstract fun bindAiHistoryRepository(impl: AiHistoryRepositoryImpl): AiHistoryRepository
}
