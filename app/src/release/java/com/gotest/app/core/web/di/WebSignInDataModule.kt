package com.gotest.app.core.web.di

import com.gotest.app.core.web.ApiWebSignInRepository
import com.gotest.app.core.web.WebSignInRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Release builds always talk to the API; debug builds bind the fake in src/debug. */
@Module
@InstallIn(SingletonComponent::class)
interface WebSignInDataModule {
    @Binds fun bindWebSignInRepository(impl: ApiWebSignInRepository): WebSignInRepository
}
