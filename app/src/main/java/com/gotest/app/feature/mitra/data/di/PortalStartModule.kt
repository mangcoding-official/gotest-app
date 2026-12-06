package com.gotest.app.feature.mitra.data.di

import android.content.Context
import com.gotest.app.core.session.SharedPreferencesStore
import com.gotest.app.feature.mitra.data.PortalStartStore
import com.gotest.app.feature.mitra.domain.PortalStartPreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PortalStartModule {
    /** `gotest_portal`: only whether "Mulai dari sini" is hidden, per Mitra, on this phone. */
    @Provides
    @Singleton
    fun providePortalStartPreferences(
        @ApplicationContext context: Context,
    ): PortalStartPreferences =
        PortalStartStore(SharedPreferencesStore(context.getSharedPreferences("gotest_portal", Context.MODE_PRIVATE)))
}
