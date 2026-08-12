package com.jaz.app.feature.gamification.di

import com.jaz.app.feature.gamification.data.repository.GamificationRepositoryImpl
import com.jaz.app.feature.gamification.domain.repository.GamificationRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class GamificationModule {

    @Binds
    @Singleton
    abstract fun bindGamificationRepository(impl: GamificationRepositoryImpl): GamificationRepository
}
