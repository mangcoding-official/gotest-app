package com.gotest.app.feature.appupdate.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.gotest.app.feature.appupdate.domain.UpdateSnooze
import com.gotest.app.feature.appupdate.domain.UpdateSnoozeStore
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** "Nanti" kept in the app's DataStore `gotest_app_update`: the version put off and the day (ISO date). */
class DataStoreUpdateSnoozeStore(
    private val store: DataStore<Preferences>,
) : UpdateSnoozeStore {
    override suspend fun snoozed(): UpdateSnooze? {
        val prefs =
            try {
                store.data.first()
            } catch (_: IOException) {
                emptyPreferences()
            }
        val code = prefs[VERSION]
        val day = prefs[DAY]?.let(::parseDay)
        return if (code != null && day != null) UpdateSnooze(code, day) else null
    }

    override suspend fun snooze(snooze: UpdateSnooze) {
        try {
            store.edit {
                it[VERSION] = snooze.versionCode
                it[DAY] = snooze.day.toString()
            }
        } catch (_: IOException) {
            // Not saved: the box shows again at the next start, which is harmless.
        }
    }

    private fun parseDay(text: String): LocalDate? =
        try {
            LocalDate.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }

    private companion object {
        val VERSION = intPreferencesKey("snoozed_version")
        val DAY = stringPreferencesKey("snoozed_day")
    }
}
