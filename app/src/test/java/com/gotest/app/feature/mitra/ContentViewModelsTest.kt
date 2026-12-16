package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AddToPlanBody
import com.gotest.app.feature.mitra.domain.AddToPlanReply
import com.gotest.app.feature.mitra.domain.CopyRule
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.DiscoverCard
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.DiscoverPlan
import com.gotest.app.feature.mitra.domain.DiscoverPreview
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.MitraSessionsRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PickStudent
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.PracticeBody
import com.gotest.app.feature.mitra.domain.PracticeCategory
import com.gotest.app.feature.mitra.domain.PracticeChildLogin
import com.gotest.app.feature.mitra.domain.PracticeCopy
import com.gotest.app.feature.mitra.domain.PracticeDetail
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.PracticeRow
import com.gotest.app.feature.mitra.domain.PracticeSubject
import com.gotest.app.feature.mitra.domain.SessionBody
import com.gotest.app.feature.mitra.domain.SessionDetailPage
import com.gotest.app.feature.mitra.domain.SessionInfo
import com.gotest.app.feature.mitra.domain.SessionPackage
import com.gotest.app.feature.mitra.domain.SessionState
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.domain.SourceLabel
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.discover.DiscoverDialog
import com.gotest.app.feature.mitra.ui.discover.DiscoverViewModel
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.practice.PracticeDetailViewModel
import com.gotest.app.feature.mitra.ui.practice.PracticeDialog
import com.gotest.app.feature.mitra.ui.practice.PracticeViewModel
import com.gotest.app.feature.mitra.ui.sessions.SessionDetailViewModel
import com.gotest.app.feature.mitra.ui.sessions.SessionDialog
import com.gotest.app.feature.mitra.ui.sessions.SessionsDialog
import com.gotest.app.feature.mitra.ui.sessions.SessionsViewModel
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

/**
 * Try Out sekolah, Latihan sekolah, and Temukan Soal (T-058 A4-3): load, write then load again, 422 under the fields,
 * 403 for a part the plan leaves out, and the Buat button closed by `canCreate`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ContentViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf("code" to CODE, *args))

    private fun practiceViewModel(
        repo: PracticeDouble,
        vararg args: Pair<String, Any?>,
    ) = PracticeViewModel(handle(*args), repo, FamilyChildren(StudentsDouble(Result.success(CHILDREN))))

    @Test
    fun theTryOutListLoadsAndAPartOutsideThePlanShowsTheServersSentence() =
        runTest(dispatcher) {
            val repo = SessionsDouble()
            val vm = SessionsViewModel(handle(), repo)
            idle()
            assertEquals(1, repo.loads)
            assertEquals(
                "Try Out UTBK",
                vm.state.value.page
                    ?.packages
                    ?.first()
                    ?.name,
            )

            val refused = SessionsViewModel(handle(), SessionsDouble(page = Result.failure(FEATURE)))
            idle()
            assertNull(refused.state.value.page)
            assertEquals("Tidak termasuk paketmu.", refused.state.value.unavailable)
        }

    @Test
    fun jadwalkanStaysClosedWhenThePlanDoesNotAllowIt() =
        runTest(dispatcher) {
            val closed = SessionsDouble(page = Result.success(SESSIONS.copy(canCreate = false)))
            val vm = SessionsViewModel(handle(), closed)
            idle()
            vm.openCreate()
            assertNull(vm.state.value.dialog)
        }

    @Test
    fun temukanSoalOpensJadwalkanOnceWithItsPackageAndEveryStudent() =
        runTest(dispatcher) {
            val vm = SessionsViewModel(handle(SessionsViewModel.ARG_SCHEDULE to 912L), SessionsDouble())
            idle()
            val draft = (vm.state.value.dialog as SessionsDialog.Create).draft
            assertEquals(912L, draft.packageId)
            assertEquals(setOf(1101L, 1102L), draft.participants)

            vm.open(null)
            vm.pullRefresh()
            idle()
            assertNull(vm.state.value.dialog)
        }

    @Test
    fun schedulingKeepsFieldErrorsListsEveryReasonThenOpensTheNewSession() =
        runTest(dispatcher) {
            val repo = SessionsDouble()
            repo.create = Result.failure(refused("start_time", START_ERROR))
            val vm = SessionsViewModel(handle(), repo)
            idle()
            vm.openCreate()
            vm.editDraft { it.copy(title = "TO XII", startTime = "2026-12-10 08:00", endTime = "2026-12-10 12:00") }
            vm.submit()
            idle()
            assertTrue(vm.state.value.dialog is SessionsDialog.Create)
            assertEquals(START_ERROR, vm.state.value.error("start_time"))
            assertEquals("2026-12-10 08:00", repo.created.single().startTime)

            repo.create =
                Result.failure(
                    ApiError(
                        422,
                        "Section A kurang soal. (and 1 more error)",
                        "validation",
                        mapOf(
                            "session" to listOf("Section A kurang soal."),
                            "session.1" to listOf("Section B kurang soal."),
                        ),
                    ),
                )
            vm.submit()
            idle()
            assertEquals("Section A kurang soal.\nSection B kurang soal.", vm.state.value.error("session"))

            repo.create = Result.success(CreatedReply(null, 777))
            vm.submit()
            idle()
            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.OpenItem(777), vm.effects.first())
        }

    @Test
    fun aTryOutChangesParticipantsCancelsAndLoadsAgain() =
        runTest(dispatcher) {
            val repo = SessionsDouble()
            val vm = SessionDetailViewModel(handle(SessionDetailViewModel.ARG_SESSION to 502L), repo, NoFiles)
            idle()
            vm.openParticipants()
            vm.pick(setOf(1101L))
            vm.saveParticipants()
            idle()
            assertEquals(listOf(1101L), repo.participants)
            assertNull(vm.state.value.dialog)
            assertEquals(2, repo.detailLoads)

            repo.cancel = Result.failure(refused("session", "Try Out yang sudah dimulai tidak bisa dibatalkan."))
            vm.open(SessionDialog.Cancel)
            vm.cancel()
            idle()
            // A confirmation names no field: it closes and the server's sentence shows.
            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.Message("Try Out yang sudah dimulai tidak bisa dibatalkan."), vm.effects.first())
        }

    @Test
    fun unduhHasilShowsTheServersRefusal() =
        runTest(dispatcher) {
            val repo = SessionsDouble()
            repo.export = Result.failure(ApiError(404, "Halaman tidak ditemukan.", "not_found"))
            val vm = SessionDetailViewModel(handle(SessionDetailViewModel.ARG_SESSION to 502L), repo, NoFiles)
            idle()
            vm.download()
            idle()
            assertEquals(PortalEffect.Message("Halaman tidak ditemukan."), vm.effects.first())
        }

    @Test
    fun buatSalinanOpensTheFilledFormOnceAndBuatLatihanKeepsRuleErrors() =
        runTest(dispatcher) {
            val repo = PracticeDouble()
            val vm = practiceViewModel(repo, PracticeViewModel.ARG_COPY to 701L)
            idle()
            assertEquals(listOf<Long?>(701L), repo.copies)
            val draft = (vm.state.value.dialog as PracticeDialog.Form).draft
            assertEquals("Salinan PU", draft.name)
            assertEquals(11L, draft.rules.single().subjectId)
            assertEquals(setOf(61L), draft.classIds)

            repo.create = Result.failure(refused("rules.0.subject_id", "Subtes atau topik ini tidak tersedia."))
            vm.submit()
            idle()
            assertEquals("Subtes atau topik ini tidak tersedia.", vm.state.value.error("rules.0.subject_id"))
            assertEquals(listOf(61L), repo.created.single().classIds)

            repo.create = Result.success(CreatedReply(null, 901))
            vm.submit()
            idle()
            assertEquals(PortalEffect.OpenItem(901), vm.effects.first())
            // The list loads again without ?salin=.
            assertEquals(null, repo.copies.last())
        }

    @Test
    fun buatLatihanIsClosedWithoutCanCreateAndDariSoalSayaOpensTheWeb() =
        runTest(dispatcher) {
            val closed = practiceViewModel(PracticeDouble(page = PRACTICE.copy(canCreate = false)))
            idle()
            closed.openCreate()
            assertNull(closed.state.value.dialog)

            val vm = practiceViewModel(PracticeDouble())
            idle()
            vm.openCreate()
            assertEquals(PracticeDialog.Choose, vm.state.value.dialog)
            vm.chooseBank()
            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.OpenWeb(PracticeViewModel.BUILD_PATH), vm.effects.first())
        }

    private fun PracticeDouble.keep(
        id: Long,
        body: PracticeBody,
    ) {
        val category = page.categories.first { it.id == body.categoryId }.name
        val row = PracticeRow(id, body.name, category, body.rules.sumOf { it.questionCount ?: 0 })
        page = page.copy(packages = listOf(row) + page.packages)
    }

    private fun beriLatihan(repo: PracticeDouble): PracticeViewModel {
        val create = PracticeViewModel.ARG_CREATE to true
        return practiceViewModel(repo, FAMILY, create, PracticeViewModel.ARG_SUBJECT to "pu")
    }

    @Test
    fun aLatihanWhoseAnswerGotLostIsFoundInTheListAndNotSentAgain() =
        runTest(dispatcher) {
            val repo = PracticeDouble()
            repo.onCreate = { repo.keep(77, it) }
            val vm = beriLatihan(repo)
            idle()
            vm.submit()
            idle()
            assertEquals(77L, (vm.state.value.dialog as PracticeDialog.Sent).id)
            assertEquals(1, repo.created.size)
        }

    @Test
    fun berikanAgainAsksTheListFirstAndSendsOnlyWhatDidNotArrive() =
        runTest(dispatcher) {
            val repo = PracticeDouble()
            val vm = beriLatihan(repo)
            idle()
            repo.listFails = true
            vm.submit()
            idle()
            assertTrue(vm.state.value.dialog is PracticeDialog.Form)

            // Still offline: nothing is sent without the list.
            vm.submit()
            idle()
            assertEquals(1, repo.created.size)

            // Back online, and the first one did arrive.
            repo.listFails = false
            repo.keep(78, repo.created.single())
            vm.submit()
            idle()
            assertEquals(78L, (vm.state.value.dialog as PracticeDialog.Sent).id)
            assertEquals(1, repo.created.size)

            // The same Latihan given again on purpose is a new one.
            vm.open(null)
            vm.chooseGotest()
            vm.editDraft { PracticeDraft.forFamily(repo.page, "pu") }
            repo.create = Result.success(CreatedReply(id = 79))
            vm.submit()
            idle()
            assertEquals(79L, (vm.state.value.dialog as PracticeDialog.Sent).id)
            assertEquals(2, repo.created.size)
        }

    @Test
    fun aLatihanThatDidNotArriveIsSentAgain() =
        runTest(dispatcher) {
            val repo = PracticeDouble()
            val vm = beriLatihan(repo)
            idle()
            vm.submit()
            idle()
            repo.create = Result.success(CreatedReply(id = 80))
            vm.submit()
            idle()
            assertEquals(80L, (vm.state.value.dialog as PracticeDialog.Sent).id)
            assertEquals(2, repo.created.size)
        }

    @Test
    fun beriLatihanOfTheRouteOpensOnceOnItsPelajaranAndGoesBackWhenClosed() =
        runTest(dispatcher) {
            val handle = handle(FAMILY, PracticeViewModel.ARG_CREATE to true, PracticeViewModel.ARG_SUBJECT to "pu")
            val students = StudentsDouble(Result.success(CHILDREN))
            val vm = PracticeViewModel(handle, PracticeDouble(), FamilyChildren(students))
            idle()
            val draft = (vm.state.value.dialog as PracticeDialog.Form).draft
            assertEquals(11L, draft.rules.single().subjectId)
            assertEquals(listOf(FamilyChild(1101, "Raka", "sd")), vm.children.value)
            vm.close()
            assertEquals(PortalEffect.Closed, vm.effects.first())

            // The same route again, as after a restart: the list only.
            val again = PracticeViewModel(handle, PracticeDouble(), FamilyChildren(students))
            idle()
            assertNull(again.state.value.dialog)

            // Opened on the list, closing stays there.
            again.openCreate()
            assertEquals(PracticeDialog.Choose, again.state.value.dialog)
            again.close()
            assertNull(again.state.value.dialog)
        }

    @Test
    fun beriLatihanWithoutAPelajaranAsksHowAndStaysClosedWithoutAPlan() =
        runTest(dispatcher) {
            val create = PracticeViewModel.ARG_CREATE to true
            val vm = practiceViewModel(PracticeDouble(), FAMILY, create)
            idle()
            assertEquals(PracticeDialog.Choose, vm.state.value.dialog)
            vm.chooseWay(PracticeViewModel.DISCOVER_PATH)
            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.OpenWeb("temukan-soal"), vm.effects.first())

            val ended = PRACTICE.copy(canCreate = false, planEnded = true)
            val closed = practiceViewModel(PracticeDouble(page = ended), FAMILY, create)
            idle()
            assertNull(closed.state.value.dialog)

            // Another kind of Mitra has no Beri Latihan.
            val school = practiceViewModel(PracticeDouble(), create)
            idle()
            assertNull(school.state.value.dialog)
        }

    @Test
    fun berikanNamesTheLatihanAndShowsWhatWasSentWithTheWayToSignIn() =
        runTest(dispatcher) {
            val repo = PracticeDouble()
            val login = PracticeChildLogin("https://contoh.test/masuk-anak", "CONTOH")
            repo.detail = PRACTICE_DETAIL.copy(childLogin = login)
            repo.create = Result.success(CreatedReply(null, 901))
            val vm = practiceViewModel(repo, FAMILY)
            idle()
            vm.openCreate()
            vm.chooseGotest()
            vm.editDraft { draft -> draft.withRule(0) { it.copy(subjectId = 11) } }
            vm.submit()
            idle()
            assertEquals("Latihan PU", repo.created.single().name)
            val sent = vm.state.value.dialog as PracticeDialog.Sent
            assertEquals(901L, sent.id)
            assertEquals("Latihan PU", sent.draft.name)
            assertEquals(login, sent.childLogin)
            vm.close()
            assertNull(vm.state.value.dialog)
        }

    @Test
    fun aLatihanSavesItsClassesAndArchivesThenLoadsAgain() =
        runTest(dispatcher) {
            val repo = PracticeDouble()
            val vm = PracticeDetailViewModel(handle(PracticeDetailViewModel.ARG_PACKAGE to 701L), repo)
            idle()
            assertEquals(setOf(61L), vm.targets.value)
            vm.toggleTarget(62)
            vm.toggleTarget(61)
            vm.saveTargets()
            idle()
            assertEquals(listOf(62L), repo.targets)

            repo.targetsReply = Result.failure(refused("class_ids", "Pilih minimal satu kelas Anda."))
            vm.saveTargets()
            idle()
            assertEquals("Pilih minimal satu kelas Anda.", vm.state.value.error("class_ids"))

            vm.archive()
            idle()
            assertEquals(1, repo.archived)
            assertTrue(repo.detailLoads >= 3)
        }

    @Test
    fun temukanSoalFiltersLoadsMoreAndAddsALatihanToItsPlan() =
        runTest(dispatcher) {
            val repo = DiscoverDouble()
            val vm = DiscoverViewModel(handle(), repo, ExamMemoryDouble(), noChildren())
            idle()
            vm.apply(DiscoverFilters(jenis = DiscoverFilters.KIND_PRACTICE, halaman = 3))
            idle()
            assertEquals(1, repo.queries.last().halaman)
            assertEquals(DiscoverFilters.KIND_PRACTICE, repo.queries.last().jenis)
            vm.loadMore()
            idle()
            assertEquals(2, repo.queries.last().halaman)

            vm.openPreview(CARD)
            idle()
            val preview = vm.state.value.dialog as DiscoverDialog.Preview
            assertEquals(31L, preview.planId)
            assertEquals(831L, preview.preview?.id)

            vm.openAdd()
            repo.add = Result.failure(refused("work_on", WORK_ERROR))
            vm.submitAdd()
            idle()
            assertEquals(WORK_ERROR, vm.state.value.error("work_on"))
            assertEquals("Latihan Aljabar", repo.bodies.single().title)

            repo.add = Result.success(AddToPlanReply("Tugas ditambahkan.", 5001, 31))
            vm.submitAdd()
            idle()
            assertEquals(PortalEffect.OpenPlan(31, "Tugas ditambahkan."), vm.effects.first())
        }

    @Test
    fun aPreviewThatCannotLoadSaysSo() =
        runTest(dispatcher) {
            val repo = DiscoverDouble(preview = Result.failure(IOException()))
            val vm = DiscoverViewModel(handle(), repo, ExamMemoryDouble(), noChildren())
            idle()
            vm.openPreview(CARD)
            idle()
            assertTrue((vm.state.value.dialog as DiscoverDialog.Preview).failed)
        }

    private class SessionsDouble(
        var page: Result<SessionsPage> = Result.success(SESSIONS),
    ) : MitraSessionsRepository {
        var loads = 0
        var detailLoads = 0
        var create: Result<CreatedReply> = Result.failure(IOException())
        var cancel: Result<ActionReply> = Result.success(ActionReply(null))
        var export: Result<PortalFile> = Result.failure(IOException())
        val created = mutableListOf<SessionBody>()
        var participants: List<Long> = emptyList()

        override suspend fun sessions(code: String): Result<SessionsPage> {
            loads++
            return page
        }

        override suspend fun session(
            code: String,
            sessionId: Long,
        ): Result<SessionDetailPage> {
            detailLoads++
            return Result.success(DETAIL)
        }

        override suspend fun createSession(
            code: String,
            body: SessionBody,
        ): Result<CreatedReply> {
            created += body
            return create
        }

        override suspend fun updateParticipants(
            code: String,
            sessionId: Long,
            participants: List<Long>,
        ): Result<ActionReply> {
            this.participants = participants
            return Result.success(ActionReply(null))
        }

        override suspend fun cancelSession(
            code: String,
            sessionId: Long,
        ) = cancel

        override suspend fun exportSession(
            code: String,
            sessionId: Long,
        ) = export
    }

    private class PracticeDouble(
        var page: PracticePage = PRACTICE,
    ) : MitraPracticeRepository {
        /** What the server does with a Latihan it gets, also when its answer is lost. */
        var onCreate: (PracticeBody) -> Unit = {}
        var listFails = false
        val copies = mutableListOf<Long?>()
        var create: Result<CreatedReply> = Result.failure(IOException())
        val created = mutableListOf<PracticeBody>()
        var targets: List<Long> = emptyList()
        var targetsReply: Result<ActionReply> = Result.success(ActionReply(null))
        var archived = 0
        var detailLoads = 0
        var detail = PRACTICE_DETAIL

        override suspend fun practice(
            code: String,
            copyFrom: Long?,
        ): Result<PracticePage> {
            copies += copyFrom
            if (listFails) return Result.failure(IOException())
            return Result.success(if (copyFrom == null) page.copy(copyFrom = null) else page)
        }

        override suspend fun practicePackage(
            code: String,
            packageId: Long,
        ): Result<PracticeDetailPage> {
            detailLoads++
            return Result.success(detail)
        }

        override suspend fun createPractice(
            code: String,
            body: PracticeBody,
        ): Result<CreatedReply> {
            created += body
            onCreate(body)
            return create
        }

        override suspend fun updateTargets(
            code: String,
            packageId: Long,
            classIds: List<Long>,
        ): Result<ActionReply> {
            targets = classIds
            return targetsReply
        }

        override suspend fun archivePractice(
            code: String,
            packageId: Long,
        ): Result<ActionReply> {
            archived++
            return Result.success(ActionReply(null))
        }
    }

    private class DiscoverDouble(
        val preview: Result<DiscoverPreview> = Result.success(DiscoverPreview(831)),
    ) : MitraDiscoverRepository {
        val queries = mutableListOf<DiscoverFilters>()
        var add: Result<AddToPlanReply> = Result.failure(IOException())
        val bodies = mutableListOf<AddToPlanBody>()

        override suspend fun discover(
            code: String,
            filters: DiscoverFilters,
        ): Result<DiscoverPage> {
            queries += filters
            return Result.success(
                DiscoverPage(
                    organization = ORG,
                    packages = listOf(CARD),
                    total = 1,
                    plans = listOf(DiscoverPlan(31, "Persiapan UTBK")),
                    canCreatePlan = true,
                ),
            )
        }

        override suspend fun preview(
            code: String,
            packageId: Long,
        ) = preview

        override suspend fun addToPlan(
            code: String,
            packageId: Long,
            body: AddToPlanBody,
        ): Result<AddToPlanReply> {
            bodies += body
            return add
        }
    }

    private companion object {
        const val CODE = "SMANUS"
        val FAMILY = PracticeViewModel.ARG_FAMILY to true
        const val START_ERROR = "Waktu mulai harus di masa depan."
        const val WORK_ERROR = "Pilih hari di antara tanggal mulai dan tanggal ujian rencana."
        val ORG = MitraRef("SMA Nusantara", CODE)
        val CHILDREN =
            StudentsPage(
                organization = ORG,
                students = listOf(PortalStudent(id = 1, userId = 1101, name = "Raka", educationLevel = "sd")),
            )
        val FEATURE = ApiError(403, "Tidak termasuk paketmu.", "feature_not_in_plan")
        val SESSIONS =
            SessionsPage(
                organization = ORG,
                packages =
                    listOf(
                        SessionPackage(911, "Try Out UTBK", 195, source = SourceLabel("Tim Ahli Gotest")),
                        SessionPackage(912, "Try Out TKA", 120, source = SourceLabel("Tim Ahli Gotest")),
                    ),
                students = listOf(PickStudent(1101, "Alya"), PickStudent(1102, "Bagas")),
                canCreate = true,
            )
        val DETAIL =
            SessionDetailPage(
                organization = ORG,
                session =
                    SessionInfo(
                        502,
                        "Try Out TKA",
                        "Try Out TKA",
                        SessionState.SCHEDULED,
                        "2026-12-10T01:00:00Z",
                        "2026-12-10T05:00:00Z",
                        canManage = true,
                    ),
                students = listOf(PickStudent(1101, "Alya"), PickStudent(1102, "Bagas")),
            )
        val PRACTICE =
            PracticePage(
                organization = ORG,
                categories = listOf(PracticeCategory(3, "UTBK-SNBT", listOf(PracticeSubject(11, "PU", 140)))),
                classes = listOf(NamedOption(61, "XI IPA 1"), NamedOption(62, "XI IPA 2")),
                copyFrom =
                    PracticeCopy(
                        id = 701,
                        name = "Salinan PU",
                        categoryId = 3,
                        rules = listOf(CopyRule(11, null, null, 10)),
                        classIds = listOf(61, 99),
                    ),
                canCreate = true,
            )
        val PRACTICE_DETAIL =
            PracticeDetailPage(
                organization = ORG,
                practice = PracticeDetail(701, "Latihan PU", canManage = true, targetIds = listOf(61)),
                classes = listOf(NamedOption(61, "XI IPA 1"), NamedOption(62, "XI IPA 2")),
                canCreate = true,
            )
        val CARD = DiscoverCard(831, "Latihan Aljabar", null, "practice", null, SourceLabel("Tim Ahli Gotest"))
    }
}
