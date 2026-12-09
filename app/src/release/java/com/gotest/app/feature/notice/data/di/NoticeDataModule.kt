package com.gotest.app.feature.notice.data.di

import com.gotest.app.feature.notice.data.ApiNoticeRepository
import com.gotest.app.feature.notice.domain.NoticeRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Pemberitahuan: release builds always talk to the API. */
@Module
@InstallIn(SingletonComponent::class)
interface NoticeDataModule {
    @Binds fun bindNoticeRepository(impl: ApiNoticeRepository): NoticeRepository
}
