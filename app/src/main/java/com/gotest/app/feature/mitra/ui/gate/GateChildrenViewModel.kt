package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateSteps
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
import com.gotest.app.feature.mitra.domain.MitraStudentsRepository
import com.gotest.app.feature.mitra.domain.StudentSeats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A child added in this step: the name and the API level code. */
@Immutable
data class AddedChild(
    val name: String,
    val level: String,
)

@Immutable
data class GateChildrenUiState(
    val code: String = "",
    val name: String = "",
    val level: String = "",
    val added: List<AddedChild> = emptyList(),
    val problem: GateProblem = GateProblem(),
    val isSubmitting: Boolean = false,
    /** How the children added on this visit sign in, in the order added; the PINs live only here (T-071 D8). */
    val logins: List<ChildLogin> = emptyList(),
    /** The Akun step counts in "Langkah 4 dari 4" (a guest). */
    val guest: Boolean = false,
    /** The Anak page's seats and family code, when it could be read (Butir 4 daftar Mitra). */
    val seats: StudentSeats? = null,
    val familyCode: String? = null,
) {
    val steps: GateSteps get() = GateSteps.of(GateKind.FAMILY, guest)

    /** "1 dari 2 kursi anak terpakai"; null without a seat limit to count against. */
    val seatsUsed: Pair<Int, Int>? get() = seats?.limit?.let { limit -> (seats.used + seats.pending) to limit }

    /** The children whose PIN is no longer known here (the app was closed in between). */
    val withoutPin: List<AddedChild> get() = added.dropLast(logins.size)

    val canSubmit: Boolean get() = !isSubmitting && name.isNotBlank() && level.isNotEmpty()
}

/**
 * Gerbang Mitra, langkah Tambah anak (web Mitra/Onboarding/Children): name and level of each child, sent to the
 * portal's own Tambah anak (`POST /mitra/{code}/anak`). Each child's code and PIN stay on the page until it is left.
 */
@HiltViewModel
class GateChildrenViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val children: MitraChildrenRepository,
        private val students: MitraStudentsRepository,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                GateChildrenUiState(
                    code = savedState[ARG_CODE] ?: "",
                    name = savedState[KEY_NAME] ?: "",
                    level = savedState[KEY_LEVEL] ?: "",
                    added = savedState.get<ArrayList<String>>(KEY_ADDED).orEmpty().mapNotNull(::addedFrom),
                    guest = savedState[ARG_GUEST] ?: false,
                ),
            )
        val uiState: StateFlow<GateChildrenUiState> = _uiState.asStateFlow()

        init {
            loadSeats()
        }

        /** Seats and the family code from the Anak page; nothing shows when it cannot be read. */
        private fun loadSeats() {
            viewModelScope.launch {
                students.students(_uiState.value.code).onSuccess { page ->
                    _uiState.update { it.copy(seats = page.seats, familyCode = page.familyCode) }
                }
            }
        }

        fun onName(value: String) {
            savedState[KEY_NAME] = value
            _uiState.update { it.copy(name = value, problem = GateProblem()) }
        }

        fun onLevel(value: String) {
            savedState[KEY_LEVEL] = value
            _uiState.update { it.copy(level = value, problem = GateProblem()) }
        }

        fun submit() {
            val state = _uiState.value
            if (!state.canSubmit) return
            _uiState.update { it.copy(isSubmitting = true, problem = GateProblem()) }
            viewModelScope.launch {
                children
                    .addChild(state.code, ChildForm(name = state.name.trim(), educationLevel = state.level))
                    .onSuccess { reply ->
                        val added = state.added + AddedChild(reply.childLogin.name, state.level)
                        savedState[KEY_ADDED] = ArrayList(added.map { "${it.level}$SEPARATOR${it.name}" })
                        savedState[KEY_NAME] = ""
                        savedState[KEY_LEVEL] = ""
                        _uiState.update {
                            it.copy(name = "", level = "", added = added, logins = it.logins + reply.childLogin)
                        }
                        loadSeats()
                    }.onFailure { error -> _uiState.update { it.copy(problem = error.gateProblem(GENERAL)) } }
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_GUEST = "guest"
            private const val KEY_NAME = "gate_child_name"
            private const val KEY_LEVEL = "gate_child_level"
            private const val KEY_ADDED = "gate_children"
            private const val SEPARATOR = '|'

            /** `child` is why no child can be added now (seats, plan), shown above the button. */
            private val GENERAL = setOf("child")

            private fun addedFrom(saved: String): AddedChild? {
                val level = saved.substringBefore(SEPARATOR, "")
                val name = saved.substringAfter(SEPARATOR, "")
                return if (name.isEmpty()) null else AddedChild(name, level)
            }
        }
    }
