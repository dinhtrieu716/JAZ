package com.jaz.app.core.di

import com.jaz.app.BuildConfig
import com.jaz.app.core.network.GeminiClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GeminiModule {

    @Provides
    @Singleton
    @Named("geminiHttpClient")
    fun provideGeminiHttpClient(): HttpClient = HttpClient(Android) {
        engine {
            connectTimeout = 30_000
            socketTimeout = 60_000
        }
    }

    @Provides
    @Named("supabaseUrl")
    fun provideSupabaseUrl(): String = BuildConfig.SUPABASE_URL

    @Provides
    @Named("supabaseAnonKey")
    fun provideSupabaseAnonKey(): String = BuildConfig.SUPABASE_ANON_KEY

    @Provides
    @Singleton
    fun provideGeminiClient(
        @Named("geminiHttpClient") httpClient: HttpClient,
        @Named("supabaseUrl") supabaseUrl: String,
        @Named("supabaseAnonKey") supabaseAnonKey: String
    ): GeminiClient = GeminiClient(httpClient, supabaseUrl, supabaseAnonKey)
}
