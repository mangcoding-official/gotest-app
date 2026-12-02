package com.gotest.app.feature.account.ui.sessions

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.account.domain.ProfilePagesRepository
import com.gotest.app.feature.account.domain.ProfileSession
import com.gotest.app.feature.account.ui.components.fieldMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** "Keluar dari perangkat lain?" with the current password. */
@Immutable
data class RevokeSessionsForm(
    val password: String = "",
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
)

@Immutable
data class ActiveSessionsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val sessions: List<ProfileSession> = emptyList(),
    val revoke: RevokeSessionsForm? = null,
) {
    val otherCount: Int get() = sessions.count { !it.current }
}

sealed interface ActiveSessionsUiEvent {
    data object Retry : ActiveSessionsUiEvent

    data object OpenRevoke : ActiveSessionsUiEvent

    data object DismissRevoke : ActiveSessionsUiEvent

    data class PasswordChanged(
        val value: String,
    ) : ActiveSessionsUiEvent

    data object ConfirmRevoke : ActiveSessionsUiEvent
}

/** "Sesi Aktif" on Profil (web: Components/Student/Profile/ActiveSessionsPanel.tsx, DEC-102, API-K5). */
@HiltViewModel
class ActiveSessionsViewModel
    @Inject
    constructor(
        private val profilePages: ProfilePagesRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ActiveSessionsUiState())
        val uiState: StateFlow<ActiveSessionsUiState> = _uiState.asStateFlow()

        init {
            load()
        }

        fun onEvent(event: ActiveSessionsUiEvent) {
            when (event) {
                ActiveSessionsUiEvent.Retry -> {
                    load()
                }

                ActiveSessionsUiEvent.OpenRevoke -> {
                    _uiState.update { it.copy(revoke = RevokeSessionsForm()) }
                }

                ActiveSessionsUiEvent.DismissRevoke -> {
                    _uiState.update { it.copy(revoke = null) }
                }

                is ActiveSessionsUiEvent.PasswordChanged -> {
                    _uiState.update { it.copy(revoke = it.revoke?.copy(password = event.value, errorMessage = null)) }
                }

                ActiveSessionsUiEvent.ConfirmRevoke -> {
                    confirmRevoke()
                }
            }
        }

        private fun load() {
            // The list read before shows at once; the new one replaces it (or a failure keeps it).
            val known = profilePages.lastPage
            _uiState.update {
                if (known == null) {
                    it.copy(isLoading = true, loadFailed = false)
                } else {
                    it.copy(isLoading = false, loadFailed = false, sessions = known.sessions)
                }
            }
            viewModelScope.launch {
                profilePages
                    .page()
                    .onSuccess { page -> _uiState.update { it.copy(isLoading = false, sessions = page.sessions) } }
                    .onFailure { _uiState.update { it.copy(isLoading = false, loadFailed = known == null) } }
            }
        }

        private fun confirmRevoke() {
            val form = _uiState.value.revoke ?: return
            if (form.isSubmitting) return
            _uiState.update { it.copy(revoke = form.copy(isSubmitting = true, errorMessage = null)) }
            viewModelScope.launch {
                profilePages
                    .signOutOtherDevices(form.password)
                    .onSuccess {
                        _uiState.update { it.copy(revoke = null) }
                        load()
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                revoke =
                                    it.revoke?.copy(
                                        isSubmitting = false,
                                        password = "",
                                        errorMessage = error.fieldMessage("current_password"),
                                    ),
                            )
                        }
                    }
            }
        }
    }
