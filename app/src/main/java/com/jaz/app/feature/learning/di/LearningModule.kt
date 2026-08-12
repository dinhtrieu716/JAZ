package com.jaz.app.feature.learning.di

import com.jaz.app.feature.learning.data.repository.LearningRepositoryImpl
import com.jaz.app.feature.learning.domain.repository.LearningRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LearningModule {

    @Binds
    @Singleton
    abstract fun bindLearningRepository(impl: LearningRepositoryImpl): LearningRepository
}
