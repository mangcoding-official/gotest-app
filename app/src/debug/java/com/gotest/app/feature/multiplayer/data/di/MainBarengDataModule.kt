package com.gotest.app.feature.multiplayer.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.multiplayer.data.ApiMainBarengRepository
import com.gotest.app.feature.multiplayer.data.FakeMainBarengRepository
import com.gotest.app.feature.multiplayer.domain.MainBarengRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/**
 * Debug builds: the fake in src/debug, or the API with `gotest.useApi=true` (T-026 criterion 8; the staging phone
 * test found Main Bareng on the fake while every other screen read staging). Release builds bind the API in
 * src/release.
 */
@Module
@InstallIn(SingletonComponent::class)
object MainBarengDataModule {
    @Provides
    fun provideMainBarengRepository(
        fake: Provider<FakeMainBarengRepository>,
        api: Provider<ApiMainBarengRepository>,
    ): MainBarengRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
