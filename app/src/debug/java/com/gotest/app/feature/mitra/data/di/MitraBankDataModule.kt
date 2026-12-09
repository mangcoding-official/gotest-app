package com.gotest.app.feature.mitra.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.mitra.data.ApiMitraAiHistoryRepository
import com.gotest.app.feature.mitra.data.ApiMitraAiRepository
import com.gotest.app.feature.mitra.data.ApiMitraBankLibraryRepository
import com.gotest.app.feature.mitra.data.ApiMitraBankRepository
import com.gotest.app.feature.mitra.data.ApiMitraPackagesRepository
import com.gotest.app.feature.mitra.data.FakeMitraAiHistoryRepository
import com.gotest.app.feature.mitra.data.FakeMitraAiRepository
import com.gotest.app.feature.mitra.data.FakeMitraBankLibraryRepository
import com.gotest.app.feature.mitra.data.FakeMitraBankRepository
import com.gotest.app.feature.mitra.data.FakeMitraPackagesRepository
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import com.gotest.app.feature.mitra.domain.MitraAiRepository
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/**
 * Bank Soal Mitra, Buat dengan AI, and Susun paket in debug builds: the fakes in src/debug, or the API with
 * `gotest.useApi=true`. Release builds bind the API in src/release.
 */
@Module
@InstallIn(SingletonComponent::class)
object MitraBankDataModule {
    @Provides
    fun provideMitraBankRepository(
        fake: Provider<FakeMitraBankRepository>,
        api: Provider<ApiMitraBankRepository>,
    ): MitraBankRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraBankLibraryRepository(
        fake: Provider<FakeMitraBankLibraryRepository>,
        api: Provider<ApiMitraBankLibraryRepository>,
    ): MitraBankLibraryRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraAiRepository(
        fake: Provider<FakeMitraAiRepository>,
        api: Provider<ApiMitraAiRepository>,
    ): MitraAiRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraAiHistoryRepository(
        fake: Provider<FakeMitraAiHistoryRepository>,
        api: Provider<ApiMitraAiHistoryRepository>,
    ): MitraAiHistoryRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraPackagesRepository(
        fake: Provider<FakeMitraPackagesRepository>,
        api: Provider<ApiMitraPackagesRepository>,
    ): MitraPackagesRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
