package com.gotest.app.feature.mitra.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.mitra.data.ApiMitraGateRepository
import com.gotest.app.feature.mitra.data.FakeMitraGateRepository
import com.gotest.app.feature.mitra.domain.MitraGateRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/** The Mitra gate in debug builds: the fake in src/debug, or the API with `gotest.useApi=true`. */
@Module
@InstallIn(SingletonComponent::class)
object MitraGateDataModule {
    @Provides
    fun provideMitraGateRepository(
        fake: Provider<FakeMitraGateRepository>,
        api: Provider<ApiMitraGateRepository>,
    ): MitraGateRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
