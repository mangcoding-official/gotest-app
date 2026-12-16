package com.gotest.app.feature.practice.ui.result

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.practice.domain.AnswerValue
import com.gotest.app.feature.practice.domain.PracticeRepository
import com.gotest.app.feature.practice.domain.PracticeResult
import com.gotest.app.feature.ruang.domain.RuangRepository
import com.gotest.app.feature.ruang.ui.components.isChildOfFamily
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class PracticeResultUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val result: PracticeResult? = null,
    /** An empty question answered here to open its pembahasan; it never changes the result (ReviewCard). */
    val tries: Map<Long, AnswerValue> = emptyMap(),
    val revealed: Set<Long> = emptySet(),
    /**
     * A Latihan the child's keluarga gave: "Lihat Pembahasan" in place of "Paket lain" (T-071 D12). Null while a child
     * of a keluarga waits for the answer; false for everyone else.
     */
    val fromFamily: Boolean? = false,
)

/** The pembahasan of a finished Latihan (web Practice/Result with PembahasanPage, `requireResponseForEmpty`). */
@HiltViewModel
class PracticeResultViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: PracticeRepository,
        private val ruang: RuangRepository,
    ) : ViewModel() {
        val attemptId: Long = checkNotNull(savedStateHandle[ARG_ATTEMPT])

        private val _uiState = MutableStateFlow(PracticeResultUiState())
        val uiState: StateFlow<PracticeResultUiState> = _uiState.asStateFlow()

        init {
            load()
            viewModelScope.launch { readOrigin() }
        }

        fun load() {
            _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            viewModelScope.launch {
                repository
                    .result(attemptId)
                    .onSuccess { result -> _uiState.update { it.copy(isLoading = false, result = result) } }
                    .onFailure { _uiState.update { it.copy(isLoading = false, loadFailed = true) } }
            }
        }

        /** The result does not say whose Latihan it is; the attempts listed in the ruang keluarga do. */
        private suspend fun readOrigin() {
            val families =
                ruang
                    .memberships()
                    .getOrNull()
                    .orEmpty()
                    .filter { it.isChildOfFamily }
            if (families.isEmpty()) return
            _uiState.update { it.copy(fromFamily = null) }
            val given =
                families.any { family ->
                    val attempts =
                        ruang
                            .ruang(family.code)
                            .getOrNull()
                            ?.progress
                            ?.attempts
                    attempts.orEmpty().any { it.id == attemptId }
                }
            _uiState.update { it.copy(fromFamily = given) }
        }

        fun onTry(
            itemId: Long,
            value: AnswerValue,
        ) = _uiState.update { it.copy(tries = it.tries + (itemId to value)) }

        fun reveal(itemId: Long) = _uiState.update { it.copy(revealed = it.revealed + itemId) }

        companion object {
            const val ARG_ATTEMPT = "attemptId"
        }
    }
