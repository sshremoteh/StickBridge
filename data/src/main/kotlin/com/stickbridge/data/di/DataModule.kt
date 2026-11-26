package com.stickbridge.data.di

import android.content.Context
import androidx.room.Room
import com.stickbridge.data.local.ConversionDao
import com.stickbridge.data.local.StickBridgeDatabase
import com.stickbridge.data.local.StickerDao
import com.stickbridge.data.local.StickerPackDao
import com.stickbridge.data.repository.SettingsRepositoryImpl
import com.stickbridge.data.repository.StickerPackRepositoryImpl
import com.stickbridge.domain.repository.SettingsRepository
import com.stickbridge.domain.repository.StickerPackRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StickBridgeDatabase =
        Room.databaseBuilder(
            context,
            StickBridgeDatabase::class.java,
            "stickbridge.db"
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideStickerPackDao(db: StickBridgeDatabase): StickerPackDao = db.stickerPackDao()

    @Provides
    fun provideStickerDao(db: StickBridgeDatabase): StickerDao = db.stickerDao()

    @Provides
    fun provideConversionDao(db: StickBridgeDatabase): ConversionDao = db.conversionDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindingsModule {
    @Binds
    @Singleton
    abstract fun bindStickerPackRepository(impl: StickerPackRepositoryImpl): StickerPackRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
