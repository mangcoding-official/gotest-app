package com.gotest.app.feature.mitra.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.mitra.data.ApiMitraPortalRepository
import com.gotest.app.feature.mitra.data.FakeMitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/**
 * Debug builds: the fake portal Beranda in src/debug, or the API with `gotest.useApi=true` to try a debug build
 * against staging. Release builds bind the API in src/release.
 */
@Module
@InstallIn(SingletonComponent::class)
object MitraPortalDataModule {
    @Provides
    fun provideMitraPortalRepository(
        fake: Provider<FakeMitraPortalRepository>,
        api: Provider<ApiMitraPortalRepository>,
    ): MitraPortalRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
