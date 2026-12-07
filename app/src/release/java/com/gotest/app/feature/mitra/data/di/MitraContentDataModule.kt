package com.gotest.app.feature.mitra.data.di

import com.gotest.app.feature.mitra.data.ApiMitraDiscoverRepository
import com.gotest.app.feature.mitra.data.ApiMitraExamEditorRepository
import com.gotest.app.feature.mitra.data.ApiMitraExamSchedulesRepository
import com.gotest.app.feature.mitra.data.ApiMitraExamsRepository
import com.gotest.app.feature.mitra.data.ApiMitraPracticeRepository
import com.gotest.app.feature.mitra.data.ApiMitraSessionsRepository
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.MitraSessionsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Try Out sekolah, Latihan sekolah, Temukan Soal, and Ujian: release builds always talk to the API (T-058 A4-3). */
@Module
@InstallIn(SingletonComponent::class)
interface MitraContentDataModule {
    @Binds fun bindMitraSessionsRepository(impl: ApiMitraSessionsRepository): MitraSessionsRepository

    @Binds fun bindMitraPracticeRepository(impl: ApiMitraPracticeRepository): MitraPracticeRepository

    @Binds fun bindMitraDiscoverRepository(impl: ApiMitraDiscoverRepository): MitraDiscoverRepository

    @Binds fun bindMitraExamsRepository(impl: ApiMitraExamsRepository): MitraExamsRepository

    @Binds fun bindMitraExamSchedulesRepository(impl: ApiMitraExamSchedulesRepository): MitraExamSchedulesRepository

    @Binds fun bindMitraExamEditorRepository(impl: ApiMitraExamEditorRepository): MitraExamEditorRepository
}
