package com.gotest.app.feature.mitra.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.mitra.data.ApiMitraDiscoverRepository
import com.gotest.app.feature.mitra.data.ApiMitraExamEditorRepository
import com.gotest.app.feature.mitra.data.ApiMitraExamSchedulesRepository
import com.gotest.app.feature.mitra.data.ApiMitraExamsRepository
import com.gotest.app.feature.mitra.data.ApiMitraPracticeRepository
import com.gotest.app.feature.mitra.data.ApiMitraSessionsRepository
import com.gotest.app.feature.mitra.data.FakeMitraDiscoverRepository
import com.gotest.app.feature.mitra.data.FakeMitraExamEditorRepository
import com.gotest.app.feature.mitra.data.FakeMitraExamSchedulesRepository
import com.gotest.app.feature.mitra.data.FakeMitraExamsRepository
import com.gotest.app.feature.mitra.data.FakeMitraPracticeRepository
import com.gotest.app.feature.mitra.data.FakeMitraSessionsRepository
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.MitraSessionsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/**
 * Try Out sekolah, Latihan sekolah, Temukan Soal, and Ujian in debug builds: the fakes in src/debug, or the API with
 * `gotest.useApi=true`. Release builds bind the API in src/release.
 */
@Module
@InstallIn(SingletonComponent::class)
object MitraContentDataModule {
    @Provides
    fun provideMitraSessionsRepository(
        fake: Provider<FakeMitraSessionsRepository>,
        api: Provider<ApiMitraSessionsRepository>,
    ): MitraSessionsRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraPracticeRepository(
        fake: Provider<FakeMitraPracticeRepository>,
        api: Provider<ApiMitraPracticeRepository>,
    ): MitraPracticeRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraDiscoverRepository(
        fake: Provider<FakeMitraDiscoverRepository>,
        api: Provider<ApiMitraDiscoverRepository>,
    ): MitraDiscoverRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraExamsRepository(
        fake: Provider<FakeMitraExamsRepository>,
        api: Provider<ApiMitraExamsRepository>,
    ): MitraExamsRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraExamSchedulesRepository(
        fake: Provider<FakeMitraExamSchedulesRepository>,
        api: Provider<ApiMitraExamSchedulesRepository>,
    ): MitraExamSchedulesRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraExamEditorRepository(
        fake: Provider<FakeMitraExamEditorRepository>,
        api: Provider<ApiMitraExamEditorRepository>,
    ): MitraExamEditorRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
