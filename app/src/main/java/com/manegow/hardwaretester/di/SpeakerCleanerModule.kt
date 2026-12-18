package com.manegow.hardwaretester.di

import com.manegow.hardwaretester.feature.cleaner.SpeakerCleanerController
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.scopes.ViewModelScoped

@Module
@InstallIn(ViewModelComponent::class)
object SpeakerCleanerModule {

    @Provides
    @ViewModelScoped
    fun provideSpeakerCleanerController(): SpeakerCleanerController {
        return SpeakerCleanerController()
    }
}