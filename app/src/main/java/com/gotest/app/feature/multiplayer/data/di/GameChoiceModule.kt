package com.gotest.app.feature.multiplayer.data.di

import android.content.Context
import com.gotest.app.core.session.SharedPreferencesStore
import com.gotest.app.feature.multiplayer.data.GameChoiceStore
import com.gotest.app.feature.multiplayer.domain.FamilySpaces
import com.gotest.app.feature.multiplayer.domain.GameChoicePreferences
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.RuangRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GameChoiceModule {
    /** `gotest_main_bareng`: only the last category and subtest of "Buat permainan", per space, on this phone. */
    @Provides
    @Singleton
    fun provideGameChoicePreferences(
        @ApplicationContext context: Context,
    ): GameChoicePreferences =
        GameChoiceStore(
            SharedPreferencesStore(context.getSharedPreferences("gotest_main_bareng", Context.MODE_PRIVATE)),
        )

    /** The kind of a space from the Mitra list of `GET /akun`. */
    @Provides
    fun provideFamilySpaces(ruang: RuangRepository): FamilySpaces =
        FamilySpaces { space ->
            val member = ruang.memberships().getOrNull()?.firstOrNull { it.code == space }
            member?.type == MitraMembership.TYPE_FAMILY
        }
}
