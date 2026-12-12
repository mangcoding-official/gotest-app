package com.gotest.app.feature.mitra.ui.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.aikey.domain.AiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyScope
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.domain.SettingsPage
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ajukan paket, then "Pengajuan terkirim" (the web's PlanRequestModal). */
enum class SettingsDialog { RequestPlan, RequestSent }

/**
 * Pengaturan, the pengelola's (web Mitra/Settings, T-058 A4-2b): the Mitra's profile and NPSN or NIB, the managers,
 * and the plan with its history. A paid plan is asked for with Ajukan paket, a request to the team without prices
 * (API-K12 = A); seat and Premium orders and payment stay on gotest.id. Kunci AI shows when the Mitra's own keys
 * can be opened: the plan has AI (no 403 `feature_not_in_plan`) and the card is available.
 */
@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: MitraSettingsRepository,
        private val aiKeys: AiKeyRepository,
    ) : PortalPageViewModel<SettingsPage, SettingsDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** "Tersimpan." under the NPSN or NIB until it is changed again (web `recentlySuccessful`). */
        private val mutableRegistrySaved = MutableStateFlow(false)
        val registrySaved: StateFlow<Boolean> = mutableRegistrySaved.asStateFlow()

        private val mutableAiKeysOpen = MutableStateFlow(false)
        val aiKeysOpen: StateFlow<Boolean> = mutableAiKeysOpen.asStateFlow()

        init {
            start()
            viewModelScope.launch {
                mutableAiKeysOpen.value = aiKeys.card(AiKeyScope.Mitra(code)).getOrNull()?.available == true
            }
        }

        override suspend fun fetch(): Result<SettingsPage> = repository.settings(code)

        fun registryEdited() {
            mutableRegistrySaved.value = false
        }

        fun saveRegistry(value: String) {
            val registry = state.value.page?.registry ?: return
            mutableRegistrySaved.value = false
            write(setOf(registry.field), { repository.updateRegistry(code, registry.field, value) }) {
                mutableRegistrySaved.value = true
                null
            }
        }

        /** One request per Mitra at a time; the page shows it is being handled once it loads again. */
        fun requestPlan(
            planId: Long,
            note: String,
        ) = write(REQUEST_FIELDS, { repository.requestPlan(code, planId, note.trim()) }) { SettingsDialog.RequestSent }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            private val REQUEST_FIELDS = setOf("plan_id", "note")
        }
    }
