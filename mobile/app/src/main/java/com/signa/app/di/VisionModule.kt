package com.signa.app.di

import com.signa.app.domain.vision.PhotoProcessor
import com.signa.app.vision.photo.PhotoProcessorImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class VisionModule {
    @Binds
    abstract fun bindPhotoProcessor(processor: PhotoProcessorImpl): PhotoProcessor
}
