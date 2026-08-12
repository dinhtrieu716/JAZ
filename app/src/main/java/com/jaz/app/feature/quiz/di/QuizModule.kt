package com.jaz.app.feature.quiz.di

import com.jaz.app.feature.quiz.data.repository.QuizResultRepositoryImpl
import com.jaz.app.feature.quiz.domain.repository.QuizResultRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class QuizModule {

    @Binds
    @Singleton
    abstract fun bindQuizResultRepository(impl: QuizResultRepositoryImpl): QuizResultRepository
}
