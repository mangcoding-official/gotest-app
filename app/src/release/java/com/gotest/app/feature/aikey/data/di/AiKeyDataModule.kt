package com.gotest.app.feature.aikey.data.di

import com.gotest.app.feature.aikey.data.ApiAiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Release builds always talk to the API; debug builds bind the fake in src/debug. */
@Module
@InstallIn(SingletonComponent::class)
interface AiKeyDataModule {
    @Binds fun bindAiKeyRepository(impl: ApiAiKeyRepository): AiKeyRepository
}
