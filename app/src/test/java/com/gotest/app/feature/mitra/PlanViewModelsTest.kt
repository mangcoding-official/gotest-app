package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CopyBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.PlanBody
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlanWeek
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.QuizTask
import com.gotest.app.feature.mitra.domain.RecordBody
import com.gotest.app.feature.mitra.domain.RecordDraft
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.domain.StudyTaskForm
import com.gotest.app.feature.mitra.domain.SuggestionReply
import com.gotest.app.feature.mitra.domain.TaskBody
import com.gotest.app.feature.mitra.domain.TaskChild
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.plans.PlanDetailViewModel
import com.gotest.app.feature.mitra.ui.plans.PlanDialog
import com.gotest.app.feature.mitra.ui.plans.PlansDialog
import com.gotest.app.feature.mitra.ui.plans.PlansViewModel
import com.gotest.app.feature.mitra.ui.plans.QuizViewModel
import com.gotest.app.feature.ruang.domain.MitraRef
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Rencana Belajar of the portal (T-058 A4-5): load, write and load again, 422 per field, 403 refusals. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun listVm(repo: PlansDouble) =
        PlansViewModel(SavedStateHandle(mapOf(PlansViewModel.ARG_CODE to CODE)), repo)

    private fun detailVm(
        plans: PlansDouble = PlansDouble(),
        tasks: TasksDouble = TasksDouble(),
        form: StudyTaskForm? = null,
        notice: String? = null,
    ) = PlanDetailViewModel(
        SavedStateHandle(
            mapOf(
                PlanDetailViewModel.ARG_CODE to CODE,
                PlanDetailViewModel.ARG_PLAN to PLAN,
                PlanDetailViewModel.ARG_TASK_FORM to form?.toArgument(),
                PlanDetailViewModel.ARG_NOTICE to notice,
            ),
        ),
        plans,
        tasks,
        ProgressDouble(),
    )

    @Test
    fun theListLoadsAndAFeatureOutsideThePlanShowsTheServersSentence() =
        runTest(dispatcher) {
            val vm = listVm(PlansDouble())
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(
                "PTS",
                vm.state.value.page
                    ?.plans
                    ?.single()
                    ?.title,
            )

            val refused = listVm(PlansDouble(list = Result.failure(FEATURE)))
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(refused.state.value.page)
            assertEquals("Tidak termasuk paketmu.", refused.state.value.unavailable)
        }

    @Test
    fun buatRencanaOpensTheNewPlanWithItsSentenceAndKeepsFieldErrors() =
        runTest(dispatcher) {
            val repo = PlansDouble(create = Result.failure(refused("exam_date", "Tulis tanggal ujian siswa.")))
            val vm = listVm(repo)
            dispatcher.scheduler.advanceUntilIdle()

            vm.openCreate()
            vm.editDraft { it.copy(title = "PTS") }
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(vm.state.value.dialog is PlansDialog.Create)
            assertEquals("Tulis tanggal ujian siswa.", vm.state.value.error("exam_date"))
            assertEquals("PTS", repo.created.single().title)

            repo.create = Result.success(CreatedReply("Rencana dibuat. Tambahkan tugas di minggu mana pun.", 44))
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(vm.state.value.dialog)
            // The sentence goes with the plan that opens, not to this list.
            assertEquals(
                PortalEffect.OpenPlan(44, "Rencana dibuat. Tambahkan tugas di minggu mana pun."),
                vm.effects.first(),
            )
        }

    @Test
    fun aPlanAlreadyWorkedOnKeepsHapusOpenWithItsRefusalAndArchivingReloads() =
        runTest(dispatcher) {
            val sentence = "Rencana ini sudah dikerjakan siswa. Arsipkan saja supaya hasilnya tetap tersimpan."
            val repo = PlansDouble(delete = Result.failure(refused("plan", sentence)))
            val vm = listVm(repo)
            dispatcher.scheduler.advanceUntilIdle()
            val plan = checkNotNull(vm.state.value.page).plans.single()

            vm.open(PlansDialog.Delete(plan))
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PlansDialog.Delete(plan), vm.state.value.dialog)
            assertEquals(sentence, vm.state.value.error(PlansViewModel.FIELD_PLAN))

            vm.open(PlansDialog.Archive(plan))
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(
                PortalEffect.Message("Rencana diarsipkan. Hasil yang sudah ada tetap tersimpan."),
                vm.effects.first(),
            )
            assertEquals(2, repo.loads)
        }

    @Test
    fun aSuggestionsFormOpensTheTaskFormOnceThePlanIsLoaded() =
        runTest(dispatcher) {
            val form = StudyTaskForm(planId = PLAN, title = "Latihan Puisi", topicText = "Puisi", workOn = "2026-12-14")
            val vm = detailVm(form = form, notice = "Rencana disalin.")
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(PortalEffect.Message("Rencana disalin."), vm.effects.first())
            val dialog = vm.state.value.dialog as PlanDialog.TaskForm
            assertEquals(form, dialog.flash)
            assertEquals("Latihan Puisi", dialog.draft.title)
            assertTrue(dialog.draft.forcedFallback)
        }

    @Test
    fun aTaskIsAddedThenThePlanLoadsAgain() =
        runTest(dispatcher) {
            val plans = PlansDouble()
            val tasks = TasksDouble()
            val vm = detailVm(plans, tasks)
            dispatcher.scheduler.advanceUntilIdle()
            val week = checkNotNull(vm.state.value.page).weeks.first()

            vm.openTaskForm(week, null)
            val open = vm.state.value.dialog as PlanDialog.TaskForm
            vm.update(open.copy(draft = open.draft.copy(type = PlanTask.TYPE_EXTERNAL, title = "LKS Bab 3")))
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals("LKS Bab 3", tasks.added.single().title)
            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.Message("Tugas ditambahkan."), vm.effects.first())
            assertEquals(2, plans.loads)
        }

    @Test
    fun aWrongScoreStaysUnderItsFieldAndAReadOnlyPlanSaysWhy() =
        runTest(dispatcher) {
            val tasks = TasksDouble(record = Result.failure(refused("score", "Isi nilai 0 sampai 100.")))
            val plans =
                PlansDouble(update = Result.failure(ApiError(403, "Anda hanya bisa membaca rencana ini.", "forbidden")))
            val vm = detailVm(plans, tasks)
            dispatcher.scheduler.advanceUntilIdle()
            val task =
                checkNotNull(vm.state.value.page)
                    .weeks
                    .first()
                    .tasks
                    .first()
            val child = task.children.first()

            vm.open(PlanDialog.Record(task, child, RecordDraft(score = "120")))
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(vm.state.value.dialog is PlanDialog.Record)
            assertEquals("Isi nilai 0 sampai 100.", vm.state.value.error("score"))

            vm.editPlan()
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.Message("Anda hanya bisa membaca rencana ini."), vm.effects.first())
        }

    @Test
    fun movingTheDatesInwardAsksFirstAndACopyOpensTheNewPlan() =
        runTest(dispatcher) {
            val plans = PlansDouble()
            val vm = detailVm(plans)
            dispatcher.scheduler.advanceUntilIdle()

            vm.editPlan()
            val edit = vm.state.value.dialog as PlanDialog.EditPlan
            vm.update(edit.copy(draft = edit.draft.copy(examDate = "2026-12-09")))
            vm.submit()
            assertEquals(1, (vm.state.value.dialog as PlanDialog.ConfirmDates).count)
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("2026-12-09", plans.updated.single().examDate)

            vm.open(PlanDialog.Copy())
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            // The update's sentence first, then the copy opens with its own.
            assertEquals(PortalEffect.Message("Rencana disimpan."), vm.effects.first())
            assertEquals(PortalEffect.OpenPlan(45, "Rencana disalin."), vm.effects.first())
        }

    @Test
    fun theQuizSendsItsQuestionsToTheFollowingWeeks() =
        runTest(dispatcher) {
            val tasks = TasksDouble()
            val vm =
                QuizViewModel(
                    SavedStateHandle(
                        mapOf(
                            QuizViewModel.ARG_CODE to CODE,
                            QuizViewModel.ARG_PLAN to PLAN,
                            QuizViewModel.ARG_TASK to 503L,
                        ),
                    ),
                    tasks,
                    PaperExamsDouble(Result.failure(java.io.IOException())),
                    EditorDouble(),
                )
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("rencana/$PLAN/tugas/503/kuis", vm.webPath)

            vm.sendFollowing()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.Message("Soal kuis ini dipakai juga di 2 minggu berikutnya."), vm.effects.first())
            assertEquals(2, tasks.quizLoads)
        }

    private class PlansDouble(
        var list: Result<PlansPage> = Result.success(PlansPage(ORG, listOf(ROW), canCreate = true)),
        var create: Result<CreatedReply> = Result.failure(IOException()),
        var delete: Result<ActionReply> = Result.failure(IOException()),
        var update: Result<ActionReply> = Result.success(ActionReply("Rencana disimpan.")),
    ) : MitraPlansRepository {
        var loads = 0
        val created = mutableListOf<PlanBody>()
        val updated = mutableListOf<PlanBody>()

        override suspend fun plans(code: String): Result<PlansPage> {
            loads++
            return list
        }

        override suspend fun createPlan(
            code: String,
            body: PlanBody,
        ): Result<CreatedReply> {
            created += body
            return create
        }

        override suspend fun plan(
            code: String,
            planId: Long,
        ): Result<PlanDetailPage> {
            loads++
            return Result.success(DETAIL)
        }

        override suspend fun updatePlan(
            code: String,
            planId: Long,
            body: PlanBody,
        ): Result<ActionReply> {
            updated += body
            return update
        }

        override suspend fun deletePlan(
            code: String,
            planId: Long,
        ) = delete

        override suspend fun copyPlan(
            code: String,
            planId: Long,
            body: CopyBody,
        ): Result<CreatedReply> = Result.success(CreatedReply("Rencana disalin.", 45))

        override suspend fun archivePlan(
            code: String,
            planId: Long,
        ) = Result.success(ActionReply("Rencana diarsipkan. Hasil yang sudah ada tetap tersimpan."))

        override suspend fun unarchivePlan(
            code: String,
            planId: Long,
        ) = Result.success(ActionReply("Arsip rencana dibuka."))
    }

    private class TasksDouble(
        var record: Result<ActionReply> = Result.success(ActionReply("Catatan tugas disimpan.")),
    ) : MitraPlanTasksRepository {
        val added = mutableListOf<TaskBody>()
        var quizLoads = 0

        override suspend fun addTask(
            code: String,
            planId: Long,
            body: TaskBody,
        ): Result<CreatedReply> {
            added += body
            return Result.success(CreatedReply("Tugas ditambahkan.", 601))
        }

        override suspend fun updateTask(
            code: String,
            planId: Long,
            taskId: Long,
            body: TaskBody,
        ) = Result.success(ActionReply("Tugas disimpan."))

        override suspend fun deleteTask(
            code: String,
            planId: Long,
            taskId: Long,
            scope: String?,
        ) = Result.success(ActionReply("Tugas dihapus dari rencana."))

        override suspend fun record(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
            body: RecordBody,
        ) = record

        override suspend fun unrecord(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
        ) = Result.success(ActionReply("Catatan tugas dihapus."))

        override suspend fun quiz(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPage> {
            quizLoads++
            return Result.success(
                QuizPage(task = QuizTask(503, "Kuis Peluang", "2026-12-08", true, 2), canManage = true),
            )
        }

        override suspend fun quizPreview(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPreviewPage> = Result.failure(IOException())

        override suspend fun quizFollowing(
            code: String,
            planId: Long,
            taskId: Long,
        ) = Result.success(ActionReply("Soal kuis ini dipakai juga di 2 minggu berikutnya."))
    }

    private class ProgressDouble : MitraProgressRepository {
        override suspend fun studentProgress(
            code: String,
            studentId: Long,
            planId: Long?,
        ): Result<StudentProgressPage> = Result.failure(IOException())

        override suspend fun progressList(code: String): Result<ProgressListPage> = Result.failure(IOException())

        override suspend fun setPrimaryPlan(
            code: String,
            studentId: Long,
            planId: Long,
        ) = Result.success(ActionReply("Rencana utama siswa disimpan."))

        override suspend fun suggest(
            code: String,
            studentId: Long,
            topicKey: String,
            planId: Long,
        ): Result<SuggestionReply> = Result.failure(IOException())
    }

    private companion object {
        const val CODE = "SMANUS"
        const val PLAN = 31L
        val ORG = MitraRef("SMA Nusantara", CODE)
        val FEATURE = ApiError(403, "Tidak termasuk paketmu.", "feature_not_in_plan")
        val ROW =
            StudyPlanRow(
                id = PLAN,
                title = "PTS",
                examDate = "2027-01-15",
                startsOn = "2026-12-07",
                weekCount = 6,
                state = StudyPlanRow.STATE_RUNNING,
                canManage = true,
            )
        val DETAIL =
            PlanDetailPage(
                organization = ORG,
                plan = ROW,
                weeks =
                    listOf(
                        PlanWeek(
                            number = 1,
                            startsOn = "2026-12-07",
                            endsOn = "2026-12-13",
                            isCurrent = true,
                            tasks =
                                listOf(
                                    PlanTask(
                                        id = 502,
                                        type = PlanTask.TYPE_EXTERNAL,
                                        title = "LKS Bab 2",
                                        workOn = "2026-12-10",
                                        dueOn = "2026-12-13",
                                        children = listOf(TaskChild(1101, "Budi", "not_started", canRecord = true)),
                                    ),
                                ),
                        ),
                    ),
                canManage = true,
                canCreate = true,
            )
    }
}
