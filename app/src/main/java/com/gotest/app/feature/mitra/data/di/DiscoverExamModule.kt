package com.gotest.app.feature.mitra.data.di

import android.content.Context
import com.gotest.app.core.session.SharedPreferencesStore
import com.gotest.app.feature.mitra.data.DiscoverExamPrefs
import com.gotest.app.feature.mitra.domain.DiscoverExamMemory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DiscoverExamModule {
    /** `gotest_portal`, as [PortalStartModule]: only the exam chosen last in Temukan Soal, per keluarga. */
    @Provides
    @Singleton
    fun provideDiscoverExamMemory(
        @ApplicationContext context: Context,
    ): DiscoverExamMemory =
        DiscoverExamPrefs(SharedPreferencesStore(context.getSharedPreferences("gotest_portal", Context.MODE_PRIVATE)))
}
