package com.stickbridge.converter.di

import com.stickbridge.converter.MediaConverterImpl
import com.stickbridge.domain.converter.MediaConverter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ConverterBindingsModule {
    @Binds
    @Singleton
    abstract fun bindMediaConverter(impl: MediaConverterImpl): MediaConverter
}
