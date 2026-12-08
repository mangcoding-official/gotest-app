package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.session.SessionStore
import com.gotest.app.feature.mitra.domain.GateKind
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
data class GateTypesUiState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val kinds: List<GateKind> = emptyList(),
    val teamWhatsapp: String? = null,
    val picked: String? = null,
)

sealed interface GateTypesEffect {
    /** A kind registered through the team: Hubungi tim Gotest. */
    data class Contact(
        val type: String,
        val teamWhatsapp: String?,
    ) : GateTypesEffect

    /** A guest of a kind registered on its own: Daftar (or Masuk) first. */
    data class Account(
        val type: String,
        val label: String,
    ) : GateTypesEffect

    /** A signed-in account: Data Mitra dan paket. */
    data class Details(
        val type: String,
    ) : GateTypesEffect
}

/** Gerbang Mitra, langkah Jenis (web Mitra/Onboarding/Start): who will use Gotest. */
@HiltViewModel
class GateTypesViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val repository: MitraGateRepository,
        private val session: SessionStore,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(GateTypesUiState(picked = savedState[KEY_PICKED]))
        val uiState: StateFlow<GateTypesUiState> = _uiState.asStateFlow()

        private val _effects = Channel<GateTypesEffect>(Channel.BUFFERED)
        val effects: Flow<GateTypesEffect> = _effects.receiveAsFlow()

        init {
            load()
        }

        fun load() {
            _uiState.update { it.copy(isLoading = true, failed = false) }
            viewModelScope.launch {
                repository
                    .options()
                    .onSuccess { options ->
                        _uiState.update {
                            it.copy(isLoading = false, kinds = options.kinds, teamWhatsapp = options.teamWhatsapp)
                        }
                    }.onFailure { _uiState.update { it.copy(isLoading = false, failed = true) } }
            }
        }

        fun pick(type: String) {
            savedState[KEY_PICKED] = type
            _uiState.update { it.copy(picked = type) }
        }

        fun proceed() {
            val state = _uiState.value
            val kind = state.kinds.firstOrNull { it.value == state.picked } ?: return
            val effect =
                when {
                    kind.viaTeam -> GateTypesEffect.Contact(kind.value, state.teamWhatsapp)
                    session.isSignedIn.value -> GateTypesEffect.Details(kind.value)
                    else -> GateTypesEffect.Account(kind.value, kind.label)
                }
            viewModelScope.launch { _effects.send(effect) }
        }

        private companion object {
            const val KEY_PICKED = "gate_picked"
        }
    }
