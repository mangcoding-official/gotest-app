package com.gotest.app.feature.appupdate.data.di

import com.gotest.app.feature.appupdate.data.ApiLatestAppRepository
import com.gotest.app.feature.appupdate.domain.LatestAppRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The newest build: release builds always read `/referensi`. */
@Module
@InstallIn(SingletonComponent::class)
interface AppUpdateDataModule {
    @Binds fun bindLatestAppRepository(impl: ApiLatestAppRepository): LatestAppRepository
}
