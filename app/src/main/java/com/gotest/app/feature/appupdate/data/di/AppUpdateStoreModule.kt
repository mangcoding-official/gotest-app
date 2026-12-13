package com.gotest.app.feature.appupdate.data.di

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import com.gotest.app.feature.appupdate.data.DataStoreUpdateSnoozeStore
import com.gotest.app.feature.appupdate.domain.UpdateSnoozeStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Where "Nanti" on the new-version box is kept, in every build type (DEC-198). */
@Module
@InstallIn(SingletonComponent::class)
object AppUpdateStoreModule {
    @Provides
    @Singleton
    fun provideUpdateSnoozeStore(
        @ApplicationContext context: Context,
    ): UpdateSnoozeStore =
        DataStoreUpdateSnoozeStore(
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("gotest_app_update") },
        )
}
