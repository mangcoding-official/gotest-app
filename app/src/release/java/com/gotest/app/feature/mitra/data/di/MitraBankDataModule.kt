package com.gotest.app.feature.mitra.data.di

import com.gotest.app.feature.mitra.data.ApiMitraAiHistoryRepository
import com.gotest.app.feature.mitra.data.ApiMitraAiRepository
import com.gotest.app.feature.mitra.data.ApiMitraBankLibraryRepository
import com.gotest.app.feature.mitra.data.ApiMitraBankRepository
import com.gotest.app.feature.mitra.data.ApiMitraPackagesRepository
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import com.gotest.app.feature.mitra.domain.MitraAiRepository
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Bank Soal Mitra, Buat dengan AI, and Susun paket: release builds always talk to the API (T-059). */
@Module
@InstallIn(SingletonComponent::class)
interface MitraBankDataModule {
    @Binds fun bindMitraBankRepository(impl: ApiMitraBankRepository): MitraBankRepository

    @Binds fun bindMitraBankLibraryRepository(impl: ApiMitraBankLibraryRepository): MitraBankLibraryRepository

    @Binds fun bindMitraAiRepository(impl: ApiMitraAiRepository): MitraAiRepository

    @Binds fun bindMitraAiHistoryRepository(impl: ApiMitraAiHistoryRepository): MitraAiHistoryRepository

    @Binds fun bindMitraPackagesRepository(impl: ApiMitraPackagesRepository): MitraPackagesRepository
}
