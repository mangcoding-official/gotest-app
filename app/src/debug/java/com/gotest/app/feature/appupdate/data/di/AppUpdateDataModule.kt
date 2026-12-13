package com.gotest.app.feature.appupdate.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.appupdate.data.ApiLatestAppRepository
import com.gotest.app.feature.appupdate.data.FakeLatestAppRepository
import com.gotest.app.feature.appupdate.domain.LatestAppRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/** The newest build in debug builds: the fake in src/debug, or `/referensi` with `gotest.useApi=true`. */
@Module
@InstallIn(SingletonComponent::class)
object AppUpdateDataModule {
    @Provides
    fun provideLatestAppRepository(
        fake: Provider<FakeLatestAppRepository>,
        api: Provider<ApiLatestAppRepository>,
    ): LatestAppRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
