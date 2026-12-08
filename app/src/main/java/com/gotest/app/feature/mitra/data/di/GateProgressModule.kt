package com.gotest.app.feature.mitra.data.di

import android.content.Context
import com.gotest.app.core.session.SharedPreferencesStore
import com.gotest.app.feature.mitra.data.GateProgressPrefs
import com.gotest.app.feature.mitra.domain.GateProgressStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GateProgressModule {
    /** `gotest_gate`: only the Mitra gate step a person left half-way on this phone. */
    @Provides
    @Singleton
    fun provideGateProgressStore(
        @ApplicationContext context: Context,
    ): GateProgressStore =
        GateProgressPrefs(SharedPreferencesStore(context.getSharedPreferences("gotest_gate", Context.MODE_PRIVATE)))
}
