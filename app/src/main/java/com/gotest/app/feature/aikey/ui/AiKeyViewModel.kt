package com.gotest.app.feature.aikey.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.aikey.domain.AiKeyBalance
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.aikey.domain.AiKeyReply
import com.gotest.app.feature.aikey.domain.AiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyRow
import com.gotest.app.feature.aikey.domain.AiKeyScope
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Hapus kunci asks first. */
sealed interface AiKeyDialog {
    data class Delete(
        val key: AiKeyRow,
    ) : AiKeyDialog
}

/** Cek saldo of one key. [Failed.message] is the server's sentence, or null offline. */
sealed interface AiKeyBalanceState {
    data object Loading : AiKeyBalanceState

    data class Shown(
        val balance: AiKeyBalance,
    ) : AiKeyBalanceState

    data class Failed(
        val message: String?,
    ) : AiKeyBalanceState
}

/**
 * Tambah kunci. [secret] lives only here, never in saved state, and is emptied the moment it is sent; [saving] is
 * true while the server tests it with the provider. [testing] is the key of Uji ulang on its way.
 */
@Immutable
data class AiKeyForm(
    val provider: String? = null,
    val secret: String = "",
    val saving: Boolean = false,
    val testing: Long? = null,
) {
    /** The chosen provider, or the first one the card offers. */
    fun providerOf(card: AiKeyCard): String? =
        provider?.takeIf { code -> card.providers.any { it.code == code } } ?: card.providers.firstOrNull()?.code
}

/**
 * Kunci AI of the account or of a Mitra (Ardy, 12 Desember 2026): the saved keys with Uji ulang, Cek saldo, and Hapus,
 * and Tambah kunci. The key typed in is sent once and forgotten; the server shows only its last characters.
 */
@HiltViewModel
class AiKeyViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: AiKeyRepository,
    ) : PortalPageViewModel<AiKeyCard, AiKeyDialog>() {
        val scope: AiKeyScope = AiKeyScope.of(savedStateHandle[ARG_CODE])

        private val formState = MutableStateFlow(AiKeyForm())
        val form: StateFlow<AiKeyForm> = formState.asStateFlow()

        private val balanceState = MutableStateFlow<Map<Long, AiKeyBalanceState>>(emptyMap())
        val balances: StateFlow<Map<Long, AiKeyBalanceState>> = balanceState.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<AiKeyCard> = repository.card(scope)

        fun chooseProvider(code: String) {
            formState.update { it.copy(provider = code) }
            updateState { it.copy(errors = emptyMap()) }
        }

        fun editSecret(value: String) {
            formState.update { it.copy(secret = value) }
            if (state.value.errors.isNotEmpty()) updateState { it.copy(errors = emptyMap()) }
        }

        /** Simpan: the key goes to the server, which tests it with the provider; the field empties at once. */
        fun save() {
            val provider = state.value.page?.let(formState.value::providerOf) ?: return
            val secret = formState.value.secret.trim()
            if (secret.isEmpty() || state.value.busy) return
            formState.update { it.copy(secret = "", saving = true) }
            write(SAVE_FIELDS, {
                repository.save(scope, provider, secret).also { formState.update { it.copy(saving = false) } }
            })
        }

        /** Uji ulang: the server tests the saved key again and says how it went. */
        fun test(id: Long) {
            if (state.value.busy) return
            formState.update { it.copy(testing = id) }
            write(call = { repository.test(scope, id).also { formState.update { it.copy(testing = null) } } })
        }

        /** Cek saldo, only for a key whose provider tells it. */
        fun checkBalance(id: Long) {
            val key =
                state.value.page
                    ?.keys
                    ?.firstOrNull { it.id == id } ?: return
            if (!key.hasBalance || balanceState.value[id] == AiKeyBalanceState.Loading) return
            balanceState.update { it + (id to AiKeyBalanceState.Loading) }
            viewModelScope.launch {
                val shown =
                    repository.balance(scope, id).fold(
                        onSuccess = { AiKeyBalanceState.Shown(it) },
                        onFailure = { AiKeyBalanceState.Failed((it as? ApiError)?.message) },
                    )
                balanceState.update { it + (id to shown) }
            }
        }

        /** Hapus after the confirmation of [AiKeyDialog.Delete]. */
        fun confirmDelete() {
            val key = (state.value.dialog as? AiKeyDialog.Delete)?.key ?: return
            write(call = {
                repository.delete(scope, key.id).map {
                    balanceState.update { it - key.id }
                    AiKeyReply()
                }
            })
        }

        companion object {
            const val ARG_CODE = "code"
            val SAVE_FIELDS = setOf("provider", "secret")
        }
    }
