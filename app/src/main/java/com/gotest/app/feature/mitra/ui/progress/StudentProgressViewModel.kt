package com.gotest.app.feature.mitra.ui.progress

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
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
        savedStateHandle: SavedStateHandle,
        private val repository: MitraProgressRepository,
    ) : PortalPageViewModel<StudentProgressPage, StudentProgressDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val studentId: Long = checkNotNull(savedStateHandle[ARG_STUDENT])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The plan shown (`rencana`); null for the main plan. */
        private var planId: Long? = savedStateHandle[ARG_PLAN]

        init {
            start()
        }

        override suspend fun fetch(): Result<StudentProgressPage> = repository.studentProgress(code, studentId, planId)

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
         * the plan's task form is on gotest.id, so this page opens there, where the same button opens it filled in.
         */
        fun addSuggestion() {
            val progress = state.value.page?.planProgress ?: return
            val suggestion = progress.suggestion ?: return
            write(call = { repository.suggest(code, studentId, suggestion.topicKey, progress.plan.id) }) { reply ->
                if (reply.studyTaskForm != null) {
                    emit(PortalEffect.OpenWeb("perkembangan/$studentId?rencana=${progress.plan.id}"))
                }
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
