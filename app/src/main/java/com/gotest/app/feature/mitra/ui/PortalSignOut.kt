package com.gotest.app.feature.mitra.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestDialog
import com.gotest.app.core.designsystem.component.GotestIconBadgeColors
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PortalSignOutState(
    val showDialog: Boolean = false,
    val inProgress: Boolean = false,
)

/**
 * Keluar from the portal menu (uji ruang keluarga 13 Des, T1): a family phone is shared with the child, so the parent
 * signs out here, with the same question as Profil.
 */
@HiltViewModel
class PortalSignOutViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow(PortalSignOutState())
        val state: StateFlow<PortalSignOutState> = _state.asStateFlow()

        private val _signedOut = Channel<Unit>(Channel.BUFFERED)
        val signedOut: Flow<Unit> = _signedOut.receiveAsFlow()

        fun ask() {
            if (!_state.value.inProgress) _state.value = PortalSignOutState(showDialog = true)
        }

        fun dismiss() {
            if (!_state.value.inProgress) _state.value = PortalSignOutState()
        }

        fun confirm() {
            if (_state.value.inProgress) return
            _state.value = PortalSignOutState(showDialog = false, inProgress = true)
            viewModelScope.launch {
                authRepository.signOut()
                _signedOut.send(Unit)
            }
        }
    }

/** The Keluar question of Profil; in a keluarga the parent reads what they come back for (T-071 D11). */
@Composable
internal fun PortalSignOutDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    family: Boolean = false,
) {
    GotestDialog(
        title = stringResource(R.string.account_sign_out_title),
        message = stringResource(if (family) R.string.portal_sign_out_family else R.string.portal_sign_out_message),
        confirmText = stringResource(R.string.account_sign_out_confirm),
        onConfirm = onConfirm,
        onDismissRequest = onDismiss,
        icon = GotestIcons.Linear.Logout,
        iconColors =
            GotestIconBadgeColors(
                container = GotestTheme.colors.statusDangerSoft,
                content = GotestTheme.colors.statusDanger,
            ),
        dismissText = stringResource(R.string.account_cancel),
    )
}
