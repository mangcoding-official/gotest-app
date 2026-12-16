package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ChildStrength
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.PlanBody
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.QuickGoal
import com.gotest.app.feature.mitra.domain.QuickPlanDraft
import com.gotest.app.feature.mitra.domain.QuickPlanResult
import com.gotest.app.feature.mitra.domain.TaskBody
import com.gotest.app.feature.mitra.domain.madePlan
import com.gotest.app.feature.mitra.domain.missingTasks
import com.gotest.app.feature.mitra.domain.quickPlanTasks
import com.gotest.app.feature.mitra.domain.quickPlanTopics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** "Mulai cepat": the sheet while [open], then [result] on its own page. */
@Immutable
data class QuickPlanState(
    val draft: QuickPlanDraft,
    val open: Boolean = false,
    val loading: Boolean = false,
    /** The children and exams; null while they load or when they could not. */
    val page: PlansPage? = null,
    val children: List<FamilyChild> = emptyList(),
    val busy: Boolean = false,
    /** The server's sentences per field; [FORM_ERROR] for one that names no field of the sheet. */
    val errors: Map<String, String> = emptyMap(),
    /** The last try did not reach the server. */
    val offline: Boolean = false,
    val result: QuickPlanResult? = null,
) {
    val child: FamilyChild? get() = children.firstOrNull { it.userId == draft.childId }

    companion object {
        const val FORM_ERROR = "_form"
    }
}

/**
 * Makes a plan of a keluarga from a few answers (T-071 D7), on Rencana Belajar and over a package of Temukan Soal. The
 * plan is made once: whatever fails after it is tried again on the same plan, and only what is still missing.
 */
@HiltViewModel
class QuickPlanViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val plans: MitraPlansRepository,
        private val tasks: MitraPlanTasksRepository,
        private val progress: MitraProgressRepository,
        private val family: FamilyChildren,
    ) : ViewModel() {
        private val code: String = checkNotNull(savedStateHandle[PlansViewModel.ARG_CODE])
        private val mutableState = MutableStateFlow(QuickPlanState(QuickPlanDraft(PlansViewModel.today())))
        val state: StateFlow<QuickPlanState> = mutableState.asStateFlow()

        /** The last `POST rencana` got no answer: the plan may exist, so it is looked up before another is made. */
        private var unanswered = false
        private var strength = ChildStrength()

        init {
            val create = savedStateHandle.get<Boolean>(ARG_CREATE) == true
            val forFamily = savedStateHandle.get<Boolean>(PlansViewModel.ARG_FAMILY) == true
            // Opened once: Back to this page and a rotated screen do not open it again.
            savedStateHandle[ARG_CREATE] = false
            if (create && forFamily) open(savedStateHandle.get<Long>(ARG_STUDENT)?.takeIf { it > 0 })
        }

        /** Opens the sheet, for [studentId] when known; a single child is chosen already. */
        fun open(studentId: Long? = null) {
            if (mutableState.value.busy) return
            unanswered = false
            mutableState.value = QuickPlanState(QuickPlanDraft(PlansViewModel.today(), studentId), open = true)
            load()
        }

        fun retryLoad() = load()

        private fun load() {
            mutableState.update { it.copy(loading = true) }
            viewModelScope.launch {
                val (page, levels) =
                    coroutineScope {
                        val children = async { family.of(code).getOrNull().orEmpty() }
                        plans.plans(code) to children.await()
                    }
                mutableState.update { it.loaded(page.getOrNull(), levels) }
            }
        }

        private fun QuickPlanState.loaded(
            loaded: PlansPage?,
            levels: List<FamilyChild>,
        ): QuickPlanState {
            val students = loaded?.students.orEmpty()
            val chosen = students.firstOrNull { it.userId == draft.childId } ?: students.singleOrNull()
            return copy(
                loading = false,
                page = loaded,
                // The children a plan may be for; the Anak page adds their level.
                children =
                    students.map { student ->
                        levels.firstOrNull { it.userId == student.userId } ?: FamilyChild(student.userId, student.name)
                    },
                draft = chosen?.let { draft.choose(it, loaded?.categories.orEmpty()) } ?: draft.copy(childId = null),
            )
        }

        fun close() = mutableState.update { if (it.busy) it else it.copy(open = false) }

        fun choose(child: FamilyChild) =
            mutableState.update { state ->
                val exams = state.page?.categories.orEmpty()
                val student =
                    state.page
                        ?.students
                        .orEmpty()
                        .firstOrNull { it.userId == child.userId }
                if (student == null) state else state.copy(draft = state.draft.choose(student, exams))
            }

        fun edit(draft: QuickPlanDraft) = mutableState.update { if (it.busy) it else it.copy(draft = draft) }

        /** Buat rencana: the plan, then its practices. */
        fun submit() {
            val form = mutableState.value
            val child = form.child ?: return
            if (form.busy || !form.draft.complete) return
            val body = form.draft.body(child.name)
            mutableState.update { it.copy(busy = true, errors = emptyMap(), offline = false) }
            viewModelScope.launch {
                make(body, form.page)
                    .onSuccess { id -> made(id, form.draft, body) }
                    .onFailure(::refused)
            }
        }

        /** Coba lagi: the same plan, and only the practices it still misses. */
        fun retry() {
            val state = mutableState.value
            val result = state.result ?: return
            if (state.busy) return
            mutableState.update { it.copy(busy = true) }
            viewModelScope.launch {
                val filled = fill(result, state.draft)
                mutableState.update { it.copy(busy = false, result = filled) }
            }
        }

        /** Leaves the result page. */
        fun finish() = mutableState.update { if (it.busy) it else it.copy(result = null) }

        private suspend fun make(
            body: PlanBody,
            before: PlansPage?,
        ): Result<Long> {
            val earlier: Result<Long?> =
                if (unanswered) {
                    val known =
                        before
                            ?.plans
                            .orEmpty()
                            .map { it.id }
                            .toSet()
                    plans.plans(code).map { page -> madePlan(page, known, body)?.id }
                } else {
                    Result.success(null)
                }
            return earlier.fold(
                onSuccess = { id ->
                    if (id != null) Result.success(id) else plans.createPlan(code, body).map { it.id }
                },
                onFailure = { Result.failure(it) },
            )
        }

        private suspend fun made(
            planId: Long,
            draft: QuickPlanDraft,
            body: PlanBody,
        ) {
            unanswered = false
            val exam = (draft.goal as? QuickGoal.Exam)?.category?.name
            val empty = QuickPlanResult(planId, body.title, exam)
            val result =
                if (exam == null) {
                    empty
                } else {
                    strength =
                        body.studentIds
                            .firstOrNull()
                            ?.let { progress.studentProgress(code, it, null).getOrNull() }
                            ?.let(ChildStrength::of) ?: ChildStrength()
                    fill(empty.copy(topicsRead = false), draft)
                }
            mutableState.update { it.copy(busy = false, open = false, result = result) }
        }

        /** Reads the plan and adds the practices it does not have; [result] as it was when the plan cannot be read. */
        private suspend fun fill(
            result: QuickPlanResult,
            draft: QuickPlanDraft,
        ): QuickPlanResult =
            plans.plan(code, result.planId).fold(
                onSuccess = { page ->
                    val wanted =
                        result.tasks.ifEmpty {
                            val days = draft.days()
                            quickPlanTasks(days, quickPlanTopics(page, strength, days.size))
                        }
                    val failed = send(result.planId, missingTasks(result.missing.ifEmpty { wanted }, page.tasks))
                    result.copy(tasks = wanted, missing = failed, topicsRead = true)
                },
                onFailure = { result },
            )

        /**
         * Sends the tasks one after another and answers the ones that did not go in. A refusal of one topic (422) goes
         * on with the next; offline, too many requests, or a closed plan stops.
         */
        private suspend fun send(
            planId: Long,
            bodies: List<TaskBody>,
        ): List<TaskBody> {
            var stopped = false
            return bodies.filter { body ->
                val error = if (stopped) null else tasks.addTask(code, planId, body).exceptionOrNull()
                val failed = stopped || error != null
                if (error != null && (error as? ApiError)?.status != UNPROCESSABLE) stopped = true
                failed
            }
        }

        private fun refused(error: Throwable) {
            val api = error as? ApiError
            unanswered = api == null || api.status >= SERVER_ERROR
            val named =
                api
                    ?.fieldErrors
                    .orEmpty()
                    .filterKeys { it in SHOWN_FIELDS }
                    .mapValues { it.value.first() }
            val errors = named.ifEmpty { api?.let { mapOf(QuickPlanState.FORM_ERROR to it.message) }.orEmpty() }
            mutableState.update { it.copy(busy = false, errors = errors, offline = api == null) }
        }

        companion object {
            const val ARG_CREATE = "create"
            const val ARG_STUDENT = "studentId"
            const val FIELD_CHILD = "student_ids"
            const val FIELD_GOAL = "category_id"
            const val FIELD_EXAM_DATE = "exam_date"
            const val FIELD_DAYS = "days_per_week"
            private val SHOWN_FIELDS = setOf(FIELD_CHILD, FIELD_GOAL, FIELD_EXAM_DATE, FIELD_DAYS)
            private const val UNPROCESSABLE = 422
            private const val SERVER_ERROR = 500
        }
    }
