package com.gotest.app.feature.mitra.data.di

import com.gotest.app.feature.mitra.data.ApiMitraDiscoverRepository
import com.gotest.app.feature.mitra.data.ApiMitraPracticeRepository
import com.gotest.app.feature.mitra.data.ApiMitraSessionsRepository
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.MitraSessionsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Try Out sekolah, Latihan sekolah, and Temukan Soal: release builds always talk to the API (T-058 A4-3). */
@Module
@InstallIn(SingletonComponent::class)
interface MitraContentDataModule {
    @Binds fun bindMitraSessionsRepository(impl: ApiMitraSessionsRepository): MitraSessionsRepository

    @Binds fun bindMitraPracticeRepository(impl: ApiMitraPracticeRepository): MitraPracticeRepository

    @Binds fun bindMitraDiscoverRepository(impl: ApiMitraDiscoverRepository): MitraDiscoverRepository
}
