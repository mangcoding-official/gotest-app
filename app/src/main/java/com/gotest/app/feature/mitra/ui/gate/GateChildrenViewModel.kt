package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.MitraChildrenRepository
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
    /** How the child just added signs in; the PIN lives only here until the dialog closes. */
    val login: ChildLogin? = null,
) {
    val canSubmit: Boolean get() = !isSubmitting && name.isNotBlank() && level.isNotEmpty()
}

/**
 * Gerbang Mitra, langkah Tambah anak (web Mitra/Onboarding/Children): name and level of each child, sent to the
 * portal's own Tambah anak (`POST /mitra/{code}/anak`), with the same once-only PIN dialog as the Anak page.
 */
@HiltViewModel
class GateChildrenViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val children: MitraChildrenRepository,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                GateChildrenUiState(
                    code = savedState[ARG_CODE] ?: "",
                    name = savedState[KEY_NAME] ?: "",
                    level = savedState[KEY_LEVEL] ?: "",
                    added = savedState.get<ArrayList<String>>(KEY_ADDED).orEmpty().mapNotNull(::addedFrom),
                ),
            )
        val uiState: StateFlow<GateChildrenUiState> = _uiState.asStateFlow()

        fun onName(value: String) {
            savedState[KEY_NAME] = value
            _uiState.update { it.copy(name = value, problem = GateProblem()) }
        }

        fun onLevel(value: String) {
            savedState[KEY_LEVEL] = value
            _uiState.update { it.copy(level = value, problem = GateProblem()) }
        }

        fun closeLogin() = _uiState.update { it.copy(login = null) }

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
                        _uiState.update { it.copy(name = "", level = "", added = added, login = reply.childLogin) }
                    }.onFailure { error -> _uiState.update { it.copy(problem = error.gateProblem(GENERAL)) } }
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }

        companion object {
            const val ARG_CODE = "code"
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
