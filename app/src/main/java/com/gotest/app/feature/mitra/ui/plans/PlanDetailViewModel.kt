package com.gotest.app.feature.mitra.ui.plans

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.CopyDraft
import com.gotest.app.feature.mitra.domain.GotestSuggestion
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanDraft
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlanWeek
import com.gotest.app.feature.mitra.domain.RecordDraft
import com.gotest.app.feature.mitra.domain.StudyTaskForm
import com.gotest.app.feature.mitra.domain.TaskChild
import com.gotest.app.feature.mitra.domain.TaskDraft
import com.gotest.app.feature.mitra.domain.TaskFormRules
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** What opens over a plan (web Mitra/Plans/Show and its dialogs), with the form it holds. */
sealed interface PlanDialog {
    data class EditPlan(
        val draft: PlanDraft,
    ) : PlanDialog

    /** Moving the dates inward removes [count] tasks without results (7.11): asked before saving. */
    data class ConfirmDates(
        val draft: PlanDraft,
        val count: Int,
    ) : PlanDialog

    data class Copy(
        val draft: CopyDraft = CopyDraft(),
    ) : PlanDialog

    data object Archive : PlanDialog

    /** Tambah Tugas in [week] or for a suggestion's [flash] form, or Ubah Tugas for [task]. */
    data class TaskForm(
        val draft: TaskDraft,
        val week: PlanWeek? = null,
        val task: PlanTask? = null,
        val flash: StudyTaskForm? = null,
    ) : PlanDialog

    data class DeleteTask(
        val task: PlanTask,
        val scope: String = TaskDraft.SCOPE_THIS,
    ) : PlanDialog

    data class Record(
        val task: PlanTask,
        val child: TaskChild,
        val draft: RecordDraft,
    ) : PlanDialog

    data class Unrecord(
        val task: PlanTask,
        val child: TaskChild,
    ) : PlanDialog
}

/**
 * One Rencana Belajar of the portal (web Mitra/Plans/Show, T-058 A4-5): the weeks and their tasks with the status per
 * child, and every action of the page. A plan this member only reads, and an archived plan, offer no change (TF5).
 */
@HiltViewModel
class PlanDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val plans: MitraPlansRepository,
        private val tasks: MitraPlanTasksRepository,
        private val progress: MitraProgressRepository,
    ) : PortalPageViewModel<PlanDetailPage, PlanDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val planId: Long = checkNotNull(savedStateHandle[ARG_PLAN])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        /** The suggestion's form, opened once the plan is loaded (web `flash.studyTaskForm`). */
        private var pendingForm: StudyTaskForm? = StudyTaskForm.fromArgument(savedStateHandle[ARG_TASK_FORM])

        init {
            savedStateHandle.get<String>(ARG_NOTICE)?.let { emit(PortalEffect.Message(it)) }
            // Shown once: Back and a new screen do not show it again.
            savedStateHandle[ARG_NOTICE] = null
            savedStateHandle[ARG_TASK_FORM] = null
            start()
        }

        override suspend fun fetch(): Result<PlanDetailPage> =
            plans.plan(code, planId).onSuccess { page ->
                val form = pendingForm ?: return@onSuccess
                pendingForm = null
                if (form.planId == page.plan.id && page.canAdd) {
                    val draft = TaskDraft.create(page.plan, null, PlansViewModel.today(), form)
                    updateState { it.copy(dialog = PlanDialog.TaskForm(draft, flash = form)) }
                }
            }

        fun editPlan() {
            val plan = state.value.page?.plan ?: return
            open(PlanDialog.EditPlan(PlanDraft.of(plan, PlansViewModel.today())))
        }

        /** Tambah Tugas in [week], or Ubah Tugas for [task]. */
        fun openTaskForm(
            week: PlanWeek?,
            task: PlanTask?,
        ) {
            val plan = state.value.page?.plan ?: return
            val draft = task?.let(TaskDraft::edit) ?: TaskDraft.create(plan, week, PlansViewModel.today())
            open(PlanDialog.TaskForm(draft, week, task))
        }

        /**
         * A change in the open form; its errors stay until it is sent again. The task form drops a Gotest choice
         * that went away with its topic.
         */
        fun update(dialog: PlanDialog) {
            val page = state.value.page ?: return
            val settled =
                if (dialog is PlanDialog.TaskForm) {
                    dialog.copy(draft = TaskFormRules.of(dialog.draft, page, dialog.task).settle(dialog.draft))
                } else {
                    dialog
                }
            updateState { if (it.dialog == null) it else it.copy(dialog = settled) }
        }

        /** Sends the open form or confirmation. */
        fun submit() {
            val page = state.value.page ?: return
            when (val dialog = state.value.dialog) {
                is PlanDialog.EditPlan -> {
                    savePlan(dialog.draft, dialog.draft.tasksOutside(page.tasks))
                }

                is PlanDialog.ConfirmDates -> {
                    savePlan(dialog.draft, 0)
                }

                is PlanDialog.Copy -> {
                    copy(dialog.draft)
                }

                PlanDialog.Archive -> {
                    write(call = { plans.archivePlan(code, planId) })
                }

                is PlanDialog.TaskForm -> {
                    saveTask(dialog)
                }

                is PlanDialog.DeleteTask -> {
                    deleteTask(dialog)
                }

                is PlanDialog.Record -> {
                    record(dialog)
                }

                is PlanDialog.Unrecord -> {
                    write(
                        call = { tasks.unrecord(code, planId, dialog.task.id, dialog.child.userId) },
                    )
                }

                null -> {
                    Unit
                }
            }
        }

        fun unarchive() = write(call = { plans.unarchivePlan(code, planId) })

        /** Jadikan rencana utama for one child who receives the plan (K-RB6). */
        fun makePrimary(userId: Long) = write(call = { progress.setPrimaryPlan(code, userId, planId) })

        /** "Tambahkan": the suggestion's task as the server gave it. */
        fun addSuggestion(suggestion: GotestSuggestion) = write(call = { tasks.addTask(code, planId, suggestion.task) })

        private fun savePlan(
            draft: PlanDraft,
            outside: Int,
        ) {
            if (outside > 0) {
                updateState { it.copy(dialog = PlanDialog.ConfirmDates(draft, outside)) }
                return
            }
            // Errors of the fields show on the form again.
            updateState { it.copy(dialog = PlanDialog.EditPlan(draft)) }
            write(PlansViewModel.PLAN_FIELDS, { plans.updatePlan(code, planId, draft.body()) })
        }

        private fun copy(draft: CopyDraft) =
            write(COPY_FIELDS, { plans.copyPlan(code, planId, draft.body()) }, announce = false) { reply ->
                emit(PortalEffect.OpenPlan(reply.id, reply.message))
                null
            }

        private fun saveTask(dialog: PlanDialog.TaskForm) {
            val body = dialog.draft.body(dialog.task)
            val task = dialog.task
            if (task == null) {
                write(TASK_FIELDS, { tasks.addTask(code, planId, body) })
            } else {
                write(TASK_FIELDS, { tasks.updateTask(code, planId, task.id, body) })
            }
        }

        private fun deleteTask(dialog: PlanDialog.DeleteTask) {
            val scope = dialog.scope.takeIf { dialog.task.repeat }
            write(
                setOf(FIELD_SCOPE, PlansViewModel.FIELD_PLAN),
                { tasks.deleteTask(code, planId, dialog.task.id, scope) },
            )
        }

        private fun record(dialog: PlanDialog.Record) =
            write(
                RECORD_FIELDS,
                { tasks.record(code, planId, dialog.task.id, dialog.child.userId, dialog.draft.body()) },
            )

        companion object {
            const val ARG_CODE = "code"
            const val ARG_PLAN = "planId"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_NOTICE = "notice"
            const val ARG_TASK_FORM = "taskForm"
            const val FIELD_SCOPE = "scope"
            val COPY_FIELDS = setOf("student_ids", "exam_date")
            val TASK_FIELDS =
                setOf(
                    "type",
                    "title",
                    "subject_text",
                    "topic_id",
                    "topic_text",
                    "target_questions",
                    "min_score",
                    "work_on",
                    "due_on",
                    "repeat_weekly",
                    FIELD_SCOPE,
                    "package_id",
                    PlansViewModel.FIELD_PLAN,
                )
            val RECORD_FIELDS = setOf("score", "correct", "total", "note", PlansViewModel.FIELD_PLAN, "task")
        }
    }
