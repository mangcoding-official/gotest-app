package com.gotest.app.feature.mitra.data.di

import com.gotest.app.feature.mitra.data.ApiMitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Release builds always talk to the API; debug builds bind the fake in src/debug. */
@Module
@InstallIn(SingletonComponent::class)
interface MitraPortalDataModule {
    @Binds fun bindMitraPortalRepository(impl: ApiMitraPortalRepository): MitraPortalRepository
}
