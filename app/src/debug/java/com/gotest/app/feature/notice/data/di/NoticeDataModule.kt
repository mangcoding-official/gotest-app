package com.gotest.app.feature.notice.data.di

import com.gotest.app.BuildConfig
import com.gotest.app.feature.notice.data.ApiNoticeRepository
import com.gotest.app.feature.notice.data.FakeNoticeRepository
import com.gotest.app.feature.notice.domain.NoticeRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/** Pemberitahuan in debug builds: the fake in src/debug, or the API with `gotest.useApi=true`. */
@Module
@InstallIn(SingletonComponent::class)
object NoticeDataModule {
    @Provides
    fun provideNoticeRepository(
        fake: Provider<FakeNoticeRepository>,
        api: Provider<ApiNoticeRepository>,
    ): NoticeRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
