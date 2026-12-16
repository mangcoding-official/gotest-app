package com.gotest.app.feature.mitra.ui.plans

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.PlanDraft
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** What opens over the plan list: Buat Rencana, or the confirmation of Arsipkan or Hapus for one plan. */
sealed interface PlansDialog {
    data class Create(
        val draft: PlanDraft,
    ) : PlansDialog

    data class Archive(
        val plan: StudyPlanRow,
    ) : PlansDialog

    /** A plan already worked on cannot be deleted: the refusal (`plan`) offers Arsipkan instead, as on the web. */
    data class Delete(
        val plan: StudyPlanRow,
    ) : PlansDialog
}

/** Rencana Belajar of the portal (web Mitra/Plans/Index, T-058 A4-5): the plans this member may open. */
@HiltViewModel
class PlansViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val plans: MitraPlansRepository,
    ) : PortalPageViewModel<PlansPage, PlansDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        init {
            start()
        }

        override suspend fun fetch(): Result<PlansPage> = plans.plans(code)

        /** The full form; in a keluarga for [studentId], or for the only child (T-071 D7). */
        fun openCreate(studentId: Long? = null) {
            val students =
                state.value.page
                    ?.students
                    .orEmpty()
            val child = (students.firstOrNull { it.userId == studentId } ?: students.singleOrNull()).takeIf { family }
            val empty = PlanDraft.of(null, today())
            open(PlansDialog.Create(child?.let { empty.toggleStudent(it.userId, it, creating = true) } ?: empty))
        }

        /** A change in Buat Rencana; its errors stay until it is sent again. */
        fun editDraft(change: (PlanDraft) -> PlanDraft) =
            updateState { state ->
                val dialog = state.dialog as? PlansDialog.Create ?: return@updateState state
                state.copy(dialog = dialog.copy(draft = change(dialog.draft)))
            }

        /** Sends the open dialog: the new plan opens with the server's sentence, as the web redirects to it. */
        fun submit() {
            when (val dialog = state.value.dialog) {
                is PlansDialog.Create -> {
                    write(PLAN_FIELDS, { plans.createPlan(code, dialog.draft.body()) }, announce = false) { reply ->
                        emit(PortalEffect.OpenPlan(reply.id, reply.message))
                        null
                    }
                }

                is PlansDialog.Archive -> {
                    write(call = { plans.archivePlan(code, dialog.plan.id) })
                }

                is PlansDialog.Delete -> {
                    write(setOf(FIELD_PLAN), { plans.deletePlan(code, dialog.plan.id) })
                }

                null -> {
                    Unit
                }
            }
        }

        /** Buka arsip: no confirmation, as on the web. */
        fun unarchive(plan: StudyPlanRow) = write(call = { plans.unarchivePlan(code, plan.id) })

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val FIELD_PLAN = "plan"
            val PLAN_FIELDS =
                setOf(
                    "title",
                    "exam_target",
                    "category_id",
                    "starts_on",
                    "exam_date",
                    "days_per_week",
                    "student_ids",
                    "class_ids",
                    FIELD_PLAN,
                )

            /** Today in WIB (Aturan 10.5), as plan dates are counted. */
            fun today(): String = LocalDate.now(ZoneId.of("Asia/Jakarta")).toString()
        }
    }
