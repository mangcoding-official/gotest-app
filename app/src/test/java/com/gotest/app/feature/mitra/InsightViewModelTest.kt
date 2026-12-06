package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.ProgressPlanOption
import com.gotest.app.feature.mitra.domain.ProgressStudent
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.StudyTaskForm
import com.gotest.app.feature.mitra.domain.SuggestionReply
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.progress.StudentProgressViewModel
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PlanCompletion
import com.gotest.app.feature.ruang.domain.PlanProgress
import com.gotest.app.feature.ruang.domain.PlanProgressPlan
import com.gotest.app.feature.ruang.domain.PlanSuggestion
import com.gotest.app.feature.ruang.domain.PlanWeekProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Perkembangan (T-058 A4-2b): the plan shown, Jadikan rencana utama, and the suggestion. */
@OptIn(ExperimentalCoroutinesApi::class)
class InsightViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun progressVm(repo: ProgressDouble) =
        StudentProgressViewModel(
            SavedStateHandle(
                mapOf(
                    StudentProgressViewModel.ARG_CODE to CODE,
                    StudentProgressViewModel.ARG_STUDENT to STUDENT,
                    StudentProgressViewModel.ARG_FAMILY to false,
                ),
            ),
            repo,
        )

    @Test
    fun choosingAPlanLoadsItsProgress() =
        runTest(dispatcher) {
            val repo = ProgressDouble()
            val vm = progressVm(repo)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf<Long?>(null), repo.asked)

            vm.choosePlan(OTHER_PLAN)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf(null, OTHER_PLAN), repo.asked)
            assertEquals(
                OTHER_PLAN,
                vm.state.value.page
                    ?.planProgress
                    ?.plan
                    ?.id,
            )

            // The plan already shown is not asked for again.
            vm.choosePlan(OTHER_PLAN)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(2, repo.asked.size)
        }

    @Test
    fun makingAPlanTheMainOneShowsTheServersSentenceAndReloads() =
        runTest(dispatcher) {
            val repo = ProgressDouble()
            val vm = progressVm(repo)
            dispatcher.scheduler.advanceUntilIdle()
            vm.choosePlan(OTHER_PLAN)
            dispatcher.scheduler.advanceUntilIdle()

            vm.makePrimary()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf(OTHER_PLAN), repo.primary)
            assertEquals(PortalEffect.Message("Rencana utama siswa disimpan."), vm.effects.first())
            assertEquals(3, repo.asked.size)
        }

    @Test
    fun aSuggestionWithoutGotestQuestionsOpensThePlanWithTheFilledInTaskForm() =
        runTest(dispatcher) {
            val form = StudyTaskForm(planId = MAIN_PLAN, title = "Latihan Puisi", workOn = "2026-12-14")
            val repo = ProgressDouble(suggestion = SuggestionReply(studyTaskForm = form))
            val vm = progressVm(repo)
            dispatcher.scheduler.advanceUntilIdle()

            vm.addSuggestion()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf("t:12" to MAIN_PLAN), repo.suggested)
            assertEquals(PortalEffect.OpenPlan(MAIN_PLAN, taskForm = form), vm.effects.first())
        }

    @Test
    fun aRefusedSuggestionSaysWhyAndReloads() =
        runTest(dispatcher) {
            val refusal = ApiError(422, "Rencana ini sudah lewat tanggal ujian.", "validation")
            val repo = ProgressDouble(suggestion = null, refusal = refusal)
            val vm = progressVm(repo)
            dispatcher.scheduler.advanceUntilIdle()

            vm.addSuggestion()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.Message("Rencana ini sudah lewat tanggal ujian."), vm.effects.first())
            assertNull(vm.state.value.dialog)
            assertEquals(2, repo.asked.size)
        }

    private class ProgressDouble(
        private val suggestion: SuggestionReply? = SuggestionReply("Latihan Gotest Trigonometri ditambahkan."),
        private val refusal: ApiError? = null,
    ) : MitraProgressRepository {
        val asked = mutableListOf<Long?>()
        val primary = mutableListOf<Long>()
        val suggested = mutableListOf<Pair<String, Long>>()

        override suspend fun studentProgress(
            code: String,
            studentId: Long,
            planId: Long?,
        ): Result<StudentProgressPage> {
            asked += planId
            return Result.success(page(planId ?: MAIN_PLAN))
        }

        override suspend fun progressList(code: String): Result<ProgressListPage> =
            Result.success(ProgressListPage(MitraRef("SMA Nusantara", CODE)))

        override suspend fun setPrimaryPlan(
            code: String,
            studentId: Long,
            planId: Long,
        ): Result<ActionReply> {
            primary += planId
            return Result.success(ActionReply("Rencana utama siswa disimpan."))
        }

        override suspend fun suggest(
            code: String,
            studentId: Long,
            topicKey: String,
            planId: Long,
        ): Result<SuggestionReply> {
            suggested += topicKey to planId
            return suggestion?.let { Result.success(it) } ?: Result.failure(checkNotNull(refusal))
        }
    }

    private companion object {
        const val CODE = "SMANUS"
        const val STUDENT = 1102L
        const val MAIN_PLAN = 31L
        const val OTHER_PLAN = 32L

        fun page(planId: Long) =
            StudentProgressPage(
                organization = MitraRef("SMA Nusantara", CODE),
                student = ProgressStudent(STUDENT, "Budi"),
                plans = listOf(ProgressPlanOption(MAIN_PLAN, "PTS", true), ProgressPlanOption(OTHER_PLAN, "UTBK")),
                planProgress =
                    PlanProgress(
                        plan = PlanProgressPlan(planId, "Rencana", "2026-11-02", "2027-04-20", "running"),
                        completion = PlanCompletion(),
                        week = PlanWeekProgress(status = "on_track"),
                        suggestion =
                            PlanSuggestion(
                                "t:12",
                                "Trigonometri",
                                "Tambah",
                                "gotest",
                                "2026-12-07",
                                "2026-12-13",
                            ),
                    ),
            )
    }
}
