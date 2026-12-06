package com.gotest.app.feature.mitra.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.mitra.data.ApiMitraChildrenRepository
import com.gotest.app.feature.mitra.data.ApiMitraInsightRepository
import com.gotest.app.feature.mitra.data.ApiMitraPlanTasksRepository
import com.gotest.app.feature.mitra.data.ApiMitraPlansRepository
import com.gotest.app.feature.mitra.data.ApiMitraPortalRepository
import com.gotest.app.feature.mitra.data.ApiMitraStaffRepository
import com.gotest.app.feature.mitra.data.ApiMitraStudentsRepository
import com.gotest.app.feature.mitra.data.FakeMitraChildrenRepository
import com.gotest.app.feature.mitra.data.FakeMitraPlanTasksRepository
import com.gotest.app.feature.mitra.data.FakeMitraPlansRepository
import com.gotest.app.feature.mitra.data.FakeMitraPortalRepository
import com.gotest.app.feature.mitra.data.FakeMitraProgressRepository
import com.gotest.app.feature.mitra.data.FakeMitraSettingsRepository
import com.gotest.app.feature.mitra.data.FakeMitraStaffRepository
import com.gotest.app.feature.mitra.data.FakeMitraStudentsRepository
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
import com.gotest.app.feature.mitra.domain.MitraClassesRepository
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.MitraTeachersRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/**
 * Debug builds: the fake portal in src/debug, or the API with `gotest.useApi=true` to try a debug build against
 * staging. Release builds bind the API in src/release.
 */
@Module
@InstallIn(SingletonComponent::class)
object MitraPortalDataModule {
    @Provides
    fun provideMitraPortalRepository(
        fake: Provider<FakeMitraPortalRepository>,
        api: Provider<ApiMitraPortalRepository>,
    ): MitraPortalRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraStudentsRepository(
        fake: Provider<FakeMitraStudentsRepository>,
        api: Provider<ApiMitraStudentsRepository>,
    ): MitraStudentsRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraChildrenRepository(
        fake: Provider<FakeMitraChildrenRepository>,
        api: Provider<ApiMitraChildrenRepository>,
    ): MitraChildrenRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraTeachersRepository(
        fake: Provider<FakeMitraStaffRepository>,
        api: Provider<ApiMitraStaffRepository>,
    ): MitraTeachersRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraClassesRepository(
        fake: Provider<FakeMitraStaffRepository>,
        api: Provider<ApiMitraStaffRepository>,
    ): MitraClassesRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraProgressRepository(
        fake: Provider<FakeMitraProgressRepository>,
        api: Provider<ApiMitraInsightRepository>,
    ): MitraProgressRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraSettingsRepository(
        fake: Provider<FakeMitraSettingsRepository>,
        api: Provider<ApiMitraInsightRepository>,
    ): MitraSettingsRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraPlansRepository(
        fake: Provider<FakeMitraPlansRepository>,
        api: Provider<ApiMitraPlansRepository>,
    ): MitraPlansRepository = if (BuildConfig.USE_API) api.get() else fake.get()

    @Provides
    fun provideMitraPlanTasksRepository(
        fake: Provider<FakeMitraPlanTasksRepository>,
        api: Provider<ApiMitraPlanTasksRepository>,
    ): MitraPlanTasksRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
