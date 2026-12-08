package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AnswerItem
import com.gotest.app.feature.mitra.domain.AttemptAction
import com.gotest.app.feature.mitra.domain.AttemptInfo
import com.gotest.app.feature.mitra.domain.AttemptSchedule
import com.gotest.app.feature.mitra.domain.CorrectionBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamAttemptPage
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamPaperBody
import com.gotest.app.feature.mitra.domain.ExamPaperInfo
import com.gotest.app.feature.mitra.domain.ExamPaperRow
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.ExamRecapPage
import com.gotest.app.feature.mitra.domain.ExamScheduleBody
import com.gotest.app.feature.mitra.domain.ExamScheduleRow
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ExamScheduling
import com.gotest.app.feature.mitra.domain.ExamsPage
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.PickStudent
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.mitra.domain.QuizPaper
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.RecapSchedule
import com.gotest.app.feature.mitra.domain.RecapStudent
import com.gotest.app.feature.mitra.domain.ReorderBody
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import com.gotest.app.feature.mitra.ui.exams.AnswersDialog
import com.gotest.app.feature.mitra.ui.exams.ExamAnswersViewModel
import com.gotest.app.feature.mitra.ui.exams.ExamConfirm
import com.gotest.app.feature.mitra.ui.exams.ExamPaperDialog
import com.gotest.app.feature.mitra.ui.exams.ExamPaperViewModel
import com.gotest.app.feature.mitra.ui.exams.ExamRecapViewModel
import com.gotest.app.feature.mitra.ui.exams.ExamsDialog
import com.gotest.app.feature.mitra.ui.exams.ExamsViewModel
import com.gotest.app.feature.mitra.ui.exams.PaperDraft
import com.gotest.app.feature.mitra.ui.exams.RecapConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.ruang.domain.ExamItemType
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Instant

/**
 * Ujian of the portal (T-058 A4-4a): load, a write then the page again, 422 under the fields, 403 for a plan without
 * Ujian, and Jadwalkan closed by the server's `scheduleRefusal`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExamViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf("code" to CODE, *args))

    @Test
    fun theListLoadsAndAPlanWithoutUjianShowsTheServersSentence() =
        runTest(dispatcher) {
            val exams = ExamsDouble()
            val vm = ExamsViewModel(handle(), exams, SchedulesDouble())
            idle()
            assertEquals(1, exams.listLoads)
            assertEquals(
                "UH Peluang",
                vm.state.value.page
                    ?.assessments
                    ?.first()
                    ?.title,
            )

            val refused = ExamsViewModel(handle(), ExamsDouble(list = Result.failure(FEATURE)), SchedulesDouble())
            idle()
            assertNull(refused.state.value.page)
            assertEquals("Paket Mitra ini tidak termasuk Ujian.", refused.state.value.unavailable)
        }

    @Test
    fun buatNaskahIsClosedWithoutCanCreateKeepsFieldErrorsThenOpensTheNewPaper() =
        runTest(dispatcher) {
            val shut = ExamsDouble(list = Result.success(LIST.copy(canCreate = false)))
            val closed = ExamsViewModel(handle(), shut, SchedulesDouble())
            idle()
            closed.openCreate()
            assertNull(closed.state.value.dialog)

            val exams = ExamsDouble()
            exams.create = Result.failure(refused("title", "Isi judul Ujian."))
            val vm = ExamsViewModel(handle(), exams, SchedulesDouble())
            idle()
            vm.openCreate()
            vm.editPaper(PaperDraft(" UH Bab 4 ", "Kerjakan."))
            vm.submitPaper()
            idle()
            assertEquals("Isi judul Ujian.", vm.state.value.error("title"))
            assertEquals(ExamPaperBody("UH Bab 4", "<p>Kerjakan.</p>"), exams.created.single())

            exams.create = Result.success(CreatedReply(null, 901))
            vm.submitPaper()
            idle()
            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.OpenItem(901), vm.effects.first())
        }

    @Test
    fun buatJadwalSendsTheFormAndLoadsTheListAgainAndAPengajarPicksTargets() =
        runTest(dispatcher) {
            val exams = ExamsDouble()
            val schedules = SchedulesDouble()
            val vm = ExamsViewModel(handle(ExamsViewModel.ARG_MANAGER to false), exams, schedules)
            idle()
            val paper = LIST.assessments.first()
            vm.openSchedule(paper, now = Instant.parse("2026-12-10T00:31:00Z"))
            val draft = (vm.state.value.dialog as ExamsDialog.Schedule).draft
            assertFalse(draft.everyone)
            assertEquals("2026-12-10 07:35", draft.opensAt)

            schedules.create = Result.failure(refused("classIds", "Pilih minimal satu kelas atau satu siswa."))
            vm.submitSchedule()
            idle()
            assertEquals("Pilih minimal satu kelas atau satu siswa.", vm.state.value.error("classIds"))

            vm.editSchedule(draft.copy(classIds = setOf(61)))
            schedules.create = Result.success(CreatedReply(null, 8103))
            vm.submitSchedule()
            idle()
            assertNull(vm.state.value.dialog)
            assertEquals(listOf(61L), schedules.createdBodies.last().classIds)
            // The 422 kept the form; the saved schedule loads the list again.
            assertEquals(2, exams.listLoads)

            // Ubah Jadwal goes to the schedule's own address.
            vm.openSchedule(paper, paper.schedules.first())
            vm.submitSchedule()
            idle()
            assertEquals(ScheduleRef(801, 8101), schedules.updated.single())
        }

    @Test
    fun aTutorOfAMitraWithoutKelasStartsWithEveryoneAndSendsNoTargets() =
        runTest(dispatcher) {
            // `pages.classes` false (a keluarga): the tutor sees every child, like the pengelola (server `seesAll`).
            val closed = PortalPages(classes = false).closedFlags()
            val schedules = SchedulesDouble()
            val handle = handle(ExamsViewModel.ARG_MANAGER to false, "closed" to closed)
            val vm = ExamsViewModel(handle, ExamsDouble(), schedules)
            idle()
            vm.openSchedule(LIST.assessments.first(), now = Instant.parse("2026-12-10T00:31:00Z"))
            assertTrue((vm.state.value.dialog as ExamsDialog.Schedule).draft.everyone)

            schedules.create = Result.success(CreatedReply(null, 8103))
            vm.submitSchedule()
            idle()
            assertEquals(emptyList<Long>(), schedules.createdBodies.last().classIds)
            assertEquals(emptyList<Long>(), schedules.createdBodies.last().studentIds)
        }

    @Test
    fun aRefusedConfirmationClosesAndShowsTheServersSentence() =
        runTest(dispatcher) {
            val schedules = SchedulesDouble()
            schedules.action = Result.failure(refused("schedule", "Jadwal yang sudah dikerjakan tidak bisa dihapus."))
            val vm = ExamsViewModel(handle(), ExamsDouble(), schedules)
            idle()
            vm.ask(ExamConfirm.Schedule("UH", ScheduleRef(801, 8101), ScheduleAction.Delete))
            vm.confirm()
            idle()
            assertNull(vm.state.value.dialog)
            assertEquals(ScheduleAction.Delete, schedules.actions.single())
            assertEquals(PortalEffect.Message("Jadwal yang sudah dikerjakan tidak bisa dihapus."), vm.effects.first())
        }

    @Test
    fun jadwalkanOnThePaperWaitsForTheRefusalAndLoadsTheTargetsFirst() =
        runTest(dispatcher) {
            val closed = ExamsDouble(paper = Result.success(PAPER.copy(scheduleRefusal = "Paket berakhir.")))
            val blocked =
                ExamPaperViewModel(
                    handle(ExamPaperViewModel.ARG_PAPER to 801L),
                    closed,
                    SchedulesDouble(),
                    EditorDouble(),
                )
            idle()
            blocked.openSchedule()
            idle()
            assertNull(blocked.state.value.dialog)
            assertEquals(listOf(false), closed.paperRequests)

            val exams = ExamsDouble()
            val schedules = SchedulesDouble()
            val vm = ExamPaperViewModel(handle(ExamPaperViewModel.ARG_PAPER to 801L), exams, schedules, EditorDouble())
            idle()
            vm.openSchedule()
            idle()
            assertEquals(listOf(false, true), exams.paperRequests)
            val dialog = vm.state.value.dialog as ExamPaperDialog.Schedule
            assertEquals(
                1101L,
                dialog.scheduling.students
                    .single()
                    .id,
            )

            schedules.create = Result.success(CreatedReply(null, 8103))
            vm.submitSchedule()
            idle()
            val scheduled = vm.state.value.dialog as ExamPaperDialog.Scheduled
            assertEquals(dialog.draft.opensAt, scheduled.opensAt)
        }

    @Test
    fun naikTurunSendsEveryQuestionAndPassageInTheNewOrder() =
        runTest(dispatcher) {
            val exams = ExamsDouble()
            val vm =
                ExamPaperViewModel(
                    handle(ExamPaperViewModel.ARG_PAPER to 801L),
                    exams,
                    SchedulesDouble(),
                    EditorDouble(),
                )
            idle()
            // Entries: question 1, then passage 41 with questions 2 and 3.
            vm.move(0, 1)
            idle()
            assertEquals(ReorderBody(listOf(2, 3, 1), listOf(41)), exams.reordered.last())
            vm.moveInGroup(1, 0, 1)
            idle()
            assertEquals(ReorderBody(listOf(1, 3, 2), listOf(41)), exams.reordered.last())
        }

    @Test
    fun judulDanPetunjukKeepsFormattedInstructionsAsTheyAre() =
        runTest(dispatcher) {
            val formatted = PAPER.copy(assessment = ExamPaperInfo(801, "UH", "<p><strong>Penting</strong></p>"))
            val exams = ExamsDouble(paper = Result.success(formatted))
            val vm =
                ExamPaperViewModel(
                    handle(ExamPaperViewModel.ARG_PAPER to 801L),
                    exams,
                    SchedulesDouble(),
                    EditorDouble(),
                )
            idle()
            vm.openInfo()
            val dialog = vm.state.value.dialog as ExamPaperDialog.Info
            assertTrue(dialog.formatted)
            vm.editInfo(dialog.draft.copy(title = "UH Baru"))
            vm.saveInfo()
            idle()
            assertEquals(ExamPaperBody("UH Baru", "<p><strong>Penting</strong></p>"), exams.updated.single())
        }

    @Test
    fun theRekapRunsItsActionsAndTheCsvRefusalShowsAsAMessage() =
        runTest(dispatcher) {
            val schedules = SchedulesDouble()
            val vm = recap(schedules)
            idle()
            vm.ask(RecapConfirm.Attempt(RECAP.students.first(), AttemptAction.Submit))
            vm.confirm()
            idle()
            assertEquals(listOf(9001L to AttemptAction.Submit), schedules.attemptActions)
            assertEquals(2, schedules.recapLoads)

            vm.ask(RecapConfirm.Close)
            vm.confirm()
            idle()
            assertEquals(ScheduleAction.Close, schedules.actions.last())

            vm.openExtend()
            vm.editExtend("2026-12-10 11:00")
            schedules.extendReply = Result.failure(refused("closesAt", EXTEND_ERROR))
            vm.submitExtend()
            idle()
            assertEquals(EXTEND_ERROR, vm.state.value.error("closesAt"))
            assertEquals("2026-12-10 11:00", schedules.extended.single())

            vm.open(null)
            vm.download()
            idle()
            assertEquals(PortalEffect.Message("Rekap bisa diunduh setelah jadwal ditutup."), vm.effects.first())
        }

    @Test
    fun koreksiPoinKeepsTheErrorUnderTheFieldAndHapusKoreksiSendsNull() =
        runTest(dispatcher) {
            val schedules = SchedulesDouble()
            val vm =
                ExamAnswersViewModel(
                    handle(
                        ExamRecapViewModel.ARG_PAPER to 801L,
                        ExamRecapViewModel.ARG_SCHEDULE to 8101L,
                        ExamAnswersViewModel.ARG_ATTEMPT to 9001L,
                    ),
                    schedules,
                )
            idle()
            val item = ATTEMPT.items.single()
            vm.openCorrection(item)
            val draft = (vm.state.value.dialog as AnswersDialog.Correct).draft
            vm.editCorrection(draft.copy(points = "3"))
            schedules.correctReply = Result.failure(refused("points", "Poin paling besar 2, sesuai poin soal ini."))
            vm.saveCorrection()
            idle()
            assertEquals("Poin paling besar 2, sesuai poin soal ini.", vm.state.value.error("points"))

            schedules.correctReply = Result.success(ActionReply(null))
            vm.askClear(item)
            vm.clear()
            idle()
            assertNull(vm.state.value.dialog)
            assertEquals(JsonNull, schedules.corrections.last().points)
            assertEquals(2, schedules.attemptLoads)
        }

    private fun recap(schedules: SchedulesDouble) =
        ExamRecapViewModel(
            handle(ExamRecapViewModel.ARG_PAPER to 801L, ExamRecapViewModel.ARG_SCHEDULE to 8101L),
            schedules,
            NoFiles,
        )

    private companion object {
        const val CODE = "SMANUS"
        const val EXTEND_ERROR = "Jam tutup baru harus setelah jam tutup sekarang."
        val FEATURE = ApiError(403, "Paket Mitra ini tidak termasuk Ujian.", "feature_not_in_plan")
        val ORG = MitraRef("SMA Nusantara", CODE)
        val ROW =
            ExamScheduleRow(
                id = 8101,
                opensAt = "2026-12-10T00:30:00+00:00",
                closesAt = "2026-12-10T02:30:00+00:00",
                opensAtInput = "2026-12-10T07:30",
                closesAtInput = "2026-12-10T09:30",
                canManage = true,
                durationMinutes = 60,
                state = ExamScheduleState.SCHEDULED,
            )
        val LIST =
            ExamsPage(
                organization = ORG,
                assessments = listOf(ExamPaperRow(801, "UH Peluang", 3, 6.0, schedules = listOf(ROW))),
                canCreate = true,
            )
        val PAPER =
            ExamEditorPage(
                organization = ORG,
                assessment = ExamPaperInfo(801, "UH Peluang"),
                groups = listOf(QuizGroup(41, 1)),
                questions =
                    listOf(
                        ExamQuestion(1, null, 1, ExamItemType.SINGLE),
                        ExamQuestion(2, 41, 2, ExamItemType.SINGLE),
                        ExamQuestion(3, 41, 3, ExamItemType.SHORT),
                    ),
            )
        val RECAP =
            ExamRecapPage(
                organization = ORG,
                schedule =
                    RecapSchedule(8101, 801, "UH Peluang", ROW.opensAt, ROW.closesAt, 60, ExamScheduleState.RUNNING),
                students = listOf(RecapStudent(9001, 1101, "Alya", status = "in_progress")),
            )
        val ATTEMPT =
            ExamAttemptPage(
                organization = ORG,
                schedule = AttemptSchedule(8101, 801, "UH Peluang", ExamScheduleState.CLOSED),
                attempt = AttemptInfo(9001, "Alya", "submitted"),
                items =
                    listOf(
                        AnswerItem(55, 1, 1, ExamItemType.SINGLE, points = 2.0, autoPoints = 2.0, manualPoints = 1.0),
                    ),
            )

        fun <T> offline(): Result<T> = Result.failure(IOException())
    }

    /** The papers: a reply per call, recording what was sent. */
    private class ExamsDouble(
        var list: Result<ExamsPage> = Result.success(LIST),
        var paper: Result<ExamEditorPage> = Result.success(PAPER),
    ) : MitraExamsRepository {
        var listLoads = 0
        val paperRequests = mutableListOf<Boolean>()
        var create: Result<CreatedReply> = offline()
        val created = mutableListOf<ExamPaperBody>()
        val updated = mutableListOf<ExamPaperBody>()
        val reordered = mutableListOf<ReorderBody>()

        override suspend fun exams(code: String): Result<ExamsPage> {
            listLoads++
            return list
        }

        override suspend fun createPaper(
            code: String,
            body: ExamPaperBody,
        ): Result<CreatedReply> {
            created += body
            return create
        }

        override suspend fun paper(
            code: String,
            paperId: Long,
            scheduling: Boolean,
        ): Result<ExamEditorPage> {
            paperRequests += scheduling
            val students = listOf(PickStudent(1101, "Alya"))
            return if (scheduling) paper.map { it.copy(scheduling = ExamScheduling(students = students)) } else paper
        }

        override suspend fun updatePaper(
            code: String,
            paperId: Long,
            body: ExamPaperBody,
        ): Result<ActionReply> {
            updated += body
            return Result.success(ActionReply(null))
        }

        override suspend fun deletePaper(
            code: String,
            paperId: Long,
        ): Result<ActionReply> = Result.success(ActionReply(null))

        override suspend fun copyPaper(
            code: String,
            paperId: Long,
        ): Result<CreatedReply> = Result.success(CreatedReply(null, paperId + 1))

        override suspend fun preview(
            code: String,
            paperId: Long,
        ): Result<QuizPreviewPage> = Result.success(QuizPreviewPage(QuizPaper(paperId, "UH")))

        override suspend fun reorder(
            code: String,
            paperId: Long,
            body: ReorderBody,
        ): Result<ActionReply> {
            reordered += body
            return Result.success(ActionReply(null))
        }
    }

    /** The schedules: a reply per call, recording what was sent. */
    private class SchedulesDouble : MitraExamSchedulesRepository {
        var create: Result<CreatedReply> = offline()
        val createdBodies = mutableListOf<ExamScheduleBody>()
        val updated = mutableListOf<ScheduleRef>()
        var action: Result<ActionReply> = Result.success(ActionReply(null))
        val actions = mutableListOf<ScheduleAction>()
        var extendReply: Result<ActionReply> = Result.success(ActionReply(null))
        val extended = mutableListOf<String>()
        var recapLoads = 0
        var attemptLoads = 0
        val attemptActions = mutableListOf<Pair<Long, AttemptAction>>()
        var correctReply: Result<ActionReply> = Result.success(ActionReply(null))
        val corrections = mutableListOf<CorrectionBody>()

        override suspend fun createSchedule(
            code: String,
            paperId: Long,
            body: ExamScheduleBody,
        ): Result<CreatedReply> {
            createdBodies += body
            return create
        }

        override suspend fun updateSchedule(
            code: String,
            target: ScheduleRef,
            body: ExamScheduleBody,
        ): Result<ActionReply> {
            updated += target
            return Result.success(ActionReply(null))
        }

        override suspend fun scheduleAction(
            code: String,
            target: ScheduleRef,
            action: ScheduleAction,
        ): Result<ActionReply> {
            actions += action
            return this.action
        }

        override suspend fun extend(
            code: String,
            target: ScheduleRef,
            closesAt: String,
        ): Result<ActionReply> {
            extended += closesAt
            return extendReply
        }

        override suspend fun recap(
            code: String,
            target: ScheduleRef,
        ): Result<ExamRecapPage> {
            recapLoads++
            return Result.success(RECAP)
        }

        override suspend fun exportRecap(
            code: String,
            target: ScheduleRef,
        ): Result<PortalFile> = Result.failure(refused("schedule", "Rekap bisa diunduh setelah jadwal ditutup."))

        override suspend fun attempt(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
        ): Result<ExamAttemptPage> {
            attemptLoads++
            return Result.success(ATTEMPT)
        }

        override suspend fun attemptAction(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
            action: AttemptAction,
        ): Result<ActionReply> {
            attemptActions += attemptId to action
            return Result.success(ActionReply(null))
        }

        override suspend fun correct(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
            itemId: Long,
            body: CorrectionBody,
        ): Result<ActionReply> {
            corrections += body
            return correctReply
        }
    }
}
