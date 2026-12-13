package com.gotest.app.feature.appupdate.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.BuildConfig
import com.gotest.app.feature.appupdate.domain.LatestApp
import com.gotest.app.feature.appupdate.domain.LatestAppRepository
import com.gotest.app.feature.appupdate.domain.UpdateSnooze
import com.gotest.app.feature.appupdate.domain.UpdateSnoozeStore
import com.gotest.app.feature.appupdate.domain.shouldOfferUpdate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * The new-version box when the app opens (DEC-198), signed in or not: checked once per shell, from the
 * `/referensi` read once per run. Unduh and closing the box hide it for this run; Nanti puts it off until
 * tomorrow, or until the server offers a still newer build.
 */
@HiltViewModel
class AppUpdateViewModel
    @Inject
    constructor(
        private val latestApp: LatestAppRepository,
        private val snoozes: UpdateSnoozeStore,
    ) : ViewModel() {
        private val _offer = MutableStateFlow<LatestApp?>(null)

        /** The build the box offers, or null while it is hidden. */
        val offer: StateFlow<LatestApp?> = _offer.asStateFlow()

        init {
            viewModelScope.launch {
                val latest = latestApp.latest()
                val offered = shouldOfferUpdate(latest, BuildConfig.VERSION_CODE, snoozes.snoozed(), LocalDate.now())
                if (offered) _offer.value = latest
            }
        }

        fun hide() {
            _offer.value = null
        }

        fun later() {
            val latest = _offer.value ?: return
            _offer.value = null
            viewModelScope.launch { snoozes.snooze(UpdateSnooze(latest.versionCode, LocalDate.now())) }
        }
    }
