package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.GateDetails
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.mitra.domain.GateProgressStore
import com.gotest.app.feature.mitra.domain.GateRegistration
import com.gotest.app.feature.mitra.domain.GateSteps
import com.gotest.app.feature.mitra.domain.MitraGateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class GateDetailsUiState(
    val type: String = GateKind.FAMILY,
    val guest: Boolean = false,
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    /** 422 `lewat_tim`: this kind registers through the team; the server's sentence. */
    val viaTeam: String? = null,
    val details: GateDetails? = null,
    val name: String = "",
    val registry: String = "",
    val planId: Long? = null,
    val problem: GateProblem = GateProblem(),
    val isSubmitting: Boolean = false,
) {
    val steps: GateSteps get() = GateSteps.of(type, guest)

    /** As the web: with plans to choose, Buat Mitra waits for one. */
    val canSubmit: Boolean get() = !isSubmitting && (details?.plans.isNullOrEmpty() || planId != null)
}

sealed interface GateDetailsEvent {
    data class NameChanged(
        val value: String,
    ) : GateDetailsEvent

    data class RegistryChanged(
        val value: String,
    ) : GateDetailsEvent

    data class PlanPicked(
        val id: Long,
    ) : GateDetailsEvent

    data object Submit : GateDetailsEvent

    data object Retry : GateDetailsEvent
}

/**
 * The Mitra is made: Tambah anak for a keluarga ([addsChildren], the server's `next`), else the portal; [guest] keeps
 * the step count of Tambah anak.
 */
data class GateCreatedEffect(
    val code: String,
    val addsChildren: Boolean,
    val guest: Boolean = false,
)

/** Gerbang Mitra, langkah Data dan paket (web Mitra/Onboarding/Details), over `GET`/`POST /mitra/daftar`. */
@HiltViewModel
class GateDetailsViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val repository: MitraGateRepository,
        private val progress: GateProgressStore,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                GateDetailsUiState(
                    type = savedState[ARG_TYPE] ?: GateKind.FAMILY,
                    guest = savedState[ARG_GUEST] ?: false,
                    registry = savedState[KEY_REGISTRY] ?: "",
                    planId = savedState[KEY_PLAN],
                ),
            )
        val uiState: StateFlow<GateDetailsUiState> = _uiState.asStateFlow()

        private val _effects = Channel<GateCreatedEffect>(Channel.BUFFERED)
        val effects: Flow<GateCreatedEffect> = _effects.receiveAsFlow()

        init {
            // Kept until the Mitra is made or Batal, so the step survives closing the app (Beranda offers it again).
            val state = _uiState.value
            progress.save(GateProgress(state.type, progress.saved()?.label.orEmpty(), state.guest))
            load()
        }

        fun onEvent(event: GateDetailsEvent) {
            when (event) {
                is GateDetailsEvent.NameChanged -> edit(KEY_NAME, event.value) { copy(name = event.value) }
                is GateDetailsEvent.RegistryChanged -> edit(KEY_REGISTRY, event.value) { copy(registry = event.value) }
                is GateDetailsEvent.PlanPicked -> edit(KEY_PLAN, event.id) { copy(planId = event.id) }
                GateDetailsEvent.Submit -> submit()
                GateDetailsEvent.Retry -> load()
            }
        }

        private fun edit(
            key: String,
            value: Any,
            change: GateDetailsUiState.() -> GateDetailsUiState,
        ) {
            savedState[key] = value
            _uiState.update { it.change().copy(problem = GateProblem()) }
        }

        private fun load() {
            _uiState.update { it.copy(isLoading = true, failed = false, viaTeam = null) }
            viewModelScope.launch {
                repository
                    .details(_uiState.value.type)
                    .onSuccess { details -> _uiState.update { it.loaded(details) } }
                    .onFailure { error ->
                        val team = (error as? ApiError)?.takeIf { it.code == LEWAT_TIM }?.message
                        _uiState.update { it.copy(isLoading = false, failed = team == null, viaTeam = team) }
                    }
            }
        }

        /** The name the person typed stays; else the server's; one plan is chosen by itself, as on the web. */
        private fun GateDetailsUiState.loaded(details: GateDetails): GateDetailsUiState {
            val single = details.plans.singleOrNull()?.id
            val kept = planId?.takeIf { id -> details.plans.any { it.id == id } }
            return copy(
                isLoading = false,
                details = details,
                name = savedState[KEY_NAME] ?: details.defaultName,
                planId = single ?: kept,
            )
        }

        private fun submit() {
            val state = _uiState.value
            val details = state.details ?: return
            if (!state.canSubmit || details.refusal != null) return
            _uiState.update { it.copy(isSubmitting = true, problem = GateProblem()) }
            viewModelScope.launch {
                repository
                    .register(GateRegistration(state.type, state.name, details.registry, state.registry, state.planId))
                    .onSuccess {
                        progress.clear()
                        _effects.send(GateCreatedEffect(it.organization.code, it.addsChildren, state.guest))
                    }.onFailure { error -> _uiState.update { it.copy(problem = error.gateProblem(GENERAL)) } }
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }

        companion object {
            const val ARG_TYPE = "type"
            const val ARG_GUEST = "guest"
            private const val KEY_NAME = "gate_name"
            private const val KEY_REGISTRY = "gate_registry"
            private const val KEY_PLAN = "gate_plan"
            private const val LEWAT_TIM = "lewat_tim"

            /** The web shows these above Buat Mitra, not under a field. */
            private val GENERAL = setOf("type", "registration")
        }
    }
