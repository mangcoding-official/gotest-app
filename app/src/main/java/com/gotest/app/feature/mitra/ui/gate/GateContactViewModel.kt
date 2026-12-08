package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.GateRegistry
import com.gotest.app.feature.mitra.domain.MitraGateRepository
import com.gotest.app.feature.mitra.domain.TeamContactForm
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A field of Hubungi tim, by the name the server gives its message. */
enum class ContactField(
    val key: String,
) {
    Organization("organization_name"),
    Registry("registry"),
    Contact("contact_name"),
    WhatsApp("whatsapp"),
    Email("email"),
    Students("student_estimate"),
    Message("message"),
}

@Immutable
data class GateContactUiState(
    val type: String = "",
    val teamWhatsapp: String? = null,
    val values: Map<ContactField, String> = emptyMap(),
    val problem: GateProblem = GateProblem(),
    val isSubmitting: Boolean = false,
    /** The server's thanks once sent. */
    val sent: String? = null,
    /** NPSN or NIB of this kind from `GET /daftar-mitra/pilihan`; null until read, or for a kind without one. */
    val registry: GateRegistry? = null,
) {
    fun value(field: ContactField): String = values[field].orEmpty()

    /** The server reads the number under `npsn` or `nib`, as the web shows it under its one field. */
    fun error(field: ContactField): String? =
        problem.fields[field.key] ?: if (field == ContactField.Registry) {
            problem.fields["npsn"] ?: problem.fields["nib"]
        } else {
            null
        }
}

/** Hubungi tim Gotest (web Mitra/Onboarding/Contact) for a kind registered through the team. */
@HiltViewModel
class GateContactViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val repository: MitraGateRepository,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                GateContactUiState(
                    type = savedState[ARG_TYPE] ?: "",
                    teamWhatsapp = savedState.get<String>(ARG_WHATSAPP)?.takeIf { it.isNotBlank() },
                    values = ContactField.entries.associateWith { savedState[KEY_PREFIX + it.key] ?: "" },
                    sent = savedState[KEY_SENT],
                ),
            )
        val uiState: StateFlow<GateContactUiState> = _uiState.asStateFlow()

        init {
            // The kind's NPSN or NIB and the team's WhatsApp come from the server's list of kinds.
            viewModelScope.launch {
                repository.options().onSuccess { options ->
                    val kind = options.kinds.firstOrNull { it.value == _uiState.value.type }
                    _uiState.update {
                        it.copy(registry = kind?.registry, teamWhatsapp = it.teamWhatsapp ?: options.teamWhatsapp)
                    }
                }
            }
        }

        fun onChange(
            field: ContactField,
            value: String,
        ) {
            savedState[KEY_PREFIX + field.key] = value
            _uiState.update { it.copy(values = it.values + (field to value), problem = GateProblem()) }
        }

        fun submit() {
            val state = _uiState.value
            if (state.isSubmitting) return
            _uiState.update { it.copy(isSubmitting = true, problem = GateProblem()) }
            viewModelScope.launch {
                repository
                    .contactTeam(state.form())
                    .onSuccess { thanks ->
                        savedState[KEY_SENT] = thanks
                        _uiState.update { it.copy(sent = thanks) }
                    }.onFailure { error -> _uiState.update { it.copy(problem = error.gateProblem(GENERAL)) } }
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }

        private fun GateContactUiState.form(): TeamContactForm =
            TeamContactForm(
                organizationName = value(ContactField.Organization),
                type = type,
                registry = if (registry != null) value(ContactField.Registry) else "",
                contactName = value(ContactField.Contact),
                whatsapp = value(ContactField.WhatsApp),
                email = value(ContactField.Email),
                studentEstimate = value(ContactField.Students),
                message = value(ContactField.Message),
            )

        companion object {
            const val ARG_TYPE = "type"
            const val ARG_WHATSAPP = "teamWhatsapp"
            private const val KEY_PREFIX = "gate_contact_"
            private const val KEY_SENT = "gate_contact_sent"

            /** `type` is the kind picked on Jenis; `form` is the web's general message. */
            private val GENERAL = setOf("type", "form")
        }
    }
