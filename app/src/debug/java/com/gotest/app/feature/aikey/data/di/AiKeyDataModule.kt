package com.gotest.app.feature.aikey.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.aikey.data.ApiAiKeyRepository
import com.gotest.app.feature.aikey.data.FakeAiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/** Debug builds: the fake keys in src/debug, or the API with `gotest.useApi=true`. Release binds the API. */
@Module
@InstallIn(SingletonComponent::class)
object AiKeyDataModule {
    @Provides
    fun provideAiKeyRepository(
        fake: Provider<FakeAiKeyRepository>,
        api: Provider<ApiAiKeyRepository>,
    ): AiKeyRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
