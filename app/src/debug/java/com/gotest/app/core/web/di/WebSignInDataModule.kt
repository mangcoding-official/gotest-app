package com.gotest.app.core.web.di

import com.gotest.app.BuildConfig
import com.gotest.app.core.web.ApiWebSignInRepository
import com.gotest.app.core.web.FakeWebSignInRepository
import com.gotest.app.core.web.WebSignInRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider

/** Opening the web signed in, in debug builds: the fake in src/debug, or the API with `gotest.useApi=true`. */
@Module
@InstallIn(SingletonComponent::class)
object WebSignInDataModule {
    @Provides
    fun provideWebSignInRepository(
        fake: Provider<FakeWebSignInRepository>,
        api: Provider<ApiWebSignInRepository>,
    ): WebSignInRepository = if (BuildConfig.USE_API) api.get() else fake.get()
}
