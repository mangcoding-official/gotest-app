package com.gotest.app.feature.ruang.ui.result

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.ruang.data.ExamLocalStore
import com.gotest.app.feature.ruang.domain.ExamRepository
import com.gotest.app.feature.ruang.domain.ExamResultPage
import com.gotest.app.feature.ruang.domain.RuangRepository
import com.gotest.app.feature.ruang.ui.components.isFamily
import com.gotest.app.navigation.UjianResultDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class ExamResultUiState(
    val isLoading: Boolean = true,
    val page: ExamResultPage? = null,
    /** The server's refusal (for example 409 "Ujian ini belum dikumpulkan."), or null for no connection. */
    val errorMessage: String? = null,
    /** A Mitra Keluarga: the parent or tutor checks the Ujian, not a teacher (T-071 K26). */
    val family: Boolean = false,
)

/** The result of one Ujian attempt or Rencana Belajar quiz (web: Ruang/Exams/Result). */
@HiltViewModel
class ExamResultViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val exams: ExamRepository,
        private val local: ExamLocalStore,
        private val ruang: RuangRepository,
    ) : ViewModel() {
        private val route = savedStateHandle.toRoute<UjianResultDestination>()
        val code: String = route.code

        /** A Rencana Belajar quiz result (T-031): grade, key, and pembahasan, then back to Tugas hari ini. */
        val quiz: Boolean = route.quiz

        private val _uiState = MutableStateFlow(ExamResultUiState())
        val uiState: StateFlow<ExamResultUiState> = _uiState.asStateFlow()

        init {
            load()
            // Only the words depend on it, so the result never waits for it. A quiz is graded at once: it names no one.
            if (!quiz) {
                viewModelScope.launch {
                    val family = ruang.isFamily(code)
                    _uiState.update { it.copy(family = family) }
                }
            }
        }

        fun load() {
            _uiState.update { ExamResultUiState(family = it.family) }
            viewModelScope.launch {
                (if (quiz) exams.quizResult(code, route.attemptId) else exams.result(code, route.attemptId))
                    .onSuccess { page ->
                        // A result means the attempt is over, also when it ended away from the work screen
                        // (time up while the app was closed): nothing of it stays on the phone.
                        local.forget(route.attemptId)
                        _uiState.update { ExamResultUiState(isLoading = false, page = page, family = it.family) }
                    }.onFailure { error ->
                        _uiState.update {
                            ExamResultUiState(
                                isLoading = false,
                                errorMessage = (error as? ApiError)?.message,
                                family = it.family,
                            )
                        }
                    }
            }
        }
    }
