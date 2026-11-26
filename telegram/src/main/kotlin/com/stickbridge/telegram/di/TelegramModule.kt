package com.stickbridge.telegram.di

import com.stickbridge.domain.telegram.FormatDetector
import com.stickbridge.domain.telegram.TelegramImporter
import com.stickbridge.telegram.FormatDetectorImpl
import com.stickbridge.telegram.TelegramImporterImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TelegramNetworkModule {
    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }
            )
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TelegramBindingsModule {
    @Binds
    @Singleton
    abstract fun bindTelegramImporter(impl: TelegramImporterImpl): TelegramImporter

    @Binds
    @Singleton
    abstract fun bindFormatDetector(impl: FormatDetectorImpl): FormatDetector
}
