package com.gotest.app.feature.mitra.data.di

import com.gotest.app.feature.mitra.data.ApiMitraChildrenRepository
import com.gotest.app.feature.mitra.data.ApiMitraInsightRepository
import com.gotest.app.feature.mitra.data.ApiMitraPlanTasksRepository
import com.gotest.app.feature.mitra.data.ApiMitraPlansRepository
import com.gotest.app.feature.mitra.data.ApiMitraPortalRepository
import com.gotest.app.feature.mitra.data.ApiMitraStaffRepository
import com.gotest.app.feature.mitra.data.ApiMitraStudentsRepository
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
import com.gotest.app.feature.mitra.domain.MitraClassesRepository
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.MitraTeachersRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Release builds always talk to the API; debug builds bind the fakes in src/debug. */
@Module
@InstallIn(SingletonComponent::class)
interface MitraPortalDataModule {
    @Binds fun bindMitraPortalRepository(impl: ApiMitraPortalRepository): MitraPortalRepository

    @Binds fun bindMitraStudentsRepository(impl: ApiMitraStudentsRepository): MitraStudentsRepository

    @Binds fun bindMitraChildrenRepository(impl: ApiMitraChildrenRepository): MitraChildrenRepository

    @Binds fun bindMitraTeachersRepository(impl: ApiMitraStaffRepository): MitraTeachersRepository

    @Binds fun bindMitraClassesRepository(impl: ApiMitraStaffRepository): MitraClassesRepository

    @Binds fun bindMitraProgressRepository(impl: ApiMitraInsightRepository): MitraProgressRepository

    @Binds fun bindMitraSettingsRepository(impl: ApiMitraInsightRepository): MitraSettingsRepository

    @Binds fun bindMitraPlansRepository(impl: ApiMitraPlansRepository): MitraPlansRepository

    @Binds fun bindMitraPlanTasksRepository(impl: ApiMitraPlanTasksRepository): MitraPlanTasksRepository
}
