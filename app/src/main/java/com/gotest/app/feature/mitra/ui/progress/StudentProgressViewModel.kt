package com.gotest.app.feature.mitra.ui.progress

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Perkembangan has no sheet of its own; its writes are one tap each. */
enum class StudentProgressDialog

/**
 * Perkembangan of one student (web Mitra/Students/Progress, T-058 A4-2b): Try Out and Latihan of the Mitra, and the
 * Rencana Belajar progress of the chosen plan, with Jadikan rencana utama and the suggestion.
 */
@HiltViewModel
class StudentProgressViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val repository: MitraProgressRepository,
        private val familyChildren: FamilyChildren,
    ) : PortalPageViewModel<StudentProgressPage, StudentProgressDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])

        /** The child shown; [chooseChild] changes it. */
        var studentId: Long = checkNotNull(savedStateHandle[ARG_STUDENT])
            private set
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The plan shown (`rencana`); null for the main plan. */
        private var planId: Long? = savedStateHandle[ARG_PLAN]

        private val _children = MutableStateFlow<List<FamilyChild>>(emptyList())

        /** The children a parent may switch between; empty outside a keluarga or when they could not be read. */
        val children: StateFlow<List<FamilyChild>> = _children.asStateFlow()

        init {
            start()
        }

        /** A keluarga reads its children along with the first page, so the picker does not push the page down later. */
        override suspend fun fetch(): Result<StudentProgressPage> =
            coroutineScope {
                if (family && _children.value.isEmpty()) {
                    launch { familyChildren.of(code).onSuccess { _children.value = it } }
                }
                repository.studentProgress(code, studentId, planId)
            }

        /** Another child of the keluarga: this page from the start, for them and their main plan. */
        fun chooseChild(id: Long) {
            if (id == studentId || state.value.busy) return
            studentId = id
            planId = null
            savedStateHandle[ARG_STUDENT] = id
            savedStateHandle[ARG_PLAN] = null
            updateState { PortalPageState() }
            reload()
        }

        /** "Rencana yang ditampilkan": the page again with that plan, keeping what is on screen meanwhile. */
        fun choosePlan(id: Long) {
            if (state.value.page
                    ?.planProgress
                    ?.plan
                    ?.id == id
            ) {
                return
            }
            planId = id
            updateState { it.copy(isRefreshing = true) }
            reload()
        }

        fun makePrimary() {
            val plan =
                state.value.page
                    ?.planProgress
                    ?.plan ?: return
            write(call = { repository.setPrimaryPlan(code, studentId, plan.id) })
        }

        /**
         * One tap (7.6): a Gotest practice is added and the server says so; when Gotest has no questions for the topic,
         * the plan opens with its task form filled in (the web's `flash.studyTaskForm`).
         */
        fun addSuggestion() {
            val progress = state.value.page?.planProgress ?: return
            val suggestion = progress.suggestion ?: return
            write(call = { repository.suggest(code, studentId, suggestion.topicKey, progress.plan.id) }) { reply ->
                reply.studyTaskForm?.let { form -> emit(PortalEffect.OpenPlan(form.planId, taskForm = form)) }
                null
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_STUDENT = "studentId"
            const val ARG_FAMILY = "family"
            const val ARG_PLAN = "planId"
        }
    }
