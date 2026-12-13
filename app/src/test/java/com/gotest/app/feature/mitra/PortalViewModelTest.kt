package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalStartStore
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ChildLastAttempt
import com.gotest.app.feature.mitra.domain.FamilyChildRow
import com.gotest.app.feature.mitra.domain.FamilyResults
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.PortalMenuItem
import com.gotest.app.feature.mitra.domain.PortalSeats
import com.gotest.app.feature.mitra.domain.PortalSubscription
import com.gotest.app.feature.mitra.domain.PortalTeachers
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.ProgressStudent
import com.gotest.app.feature.mitra.domain.ProgressStudentRow
import com.gotest.app.feature.mitra.domain.StartStepKey
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.SuggestionReply
import com.gotest.app.feature.mitra.ui.PortalViewModel
import com.gotest.app.feature.ruang.MemoryKeyValueStore
import com.gotest.app.feature.ruang.domain.InvitationPage
import com.gotest.app.feature.ruang.domain.JoinCodePage
import com.gotest.app.feature.ruang.domain.JoinedMitra
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.MitraProgress
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.domain.RuangPage
import com.gotest.app.feature.ruang.domain.RuangRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Beranda of the portal (T-058): the account's Mitra around it, a 404 with Kembali, and "Sembunyikan" kept. */
@OptIn(ExperimentalCoroutinesApi::class)
class PortalViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private class Members(
        var list: Result<List<MitraMembership>>,
    ) : RuangRepository {
        override suspend fun memberships(): Result<List<MitraMembership>> = list

        override suspend fun signInEndsAt(): Result<String?> = Result.success(null)

        override suspend fun ruang(code: String): Result<RuangPage> = Result.failure(IOException())

        override suspend fun lookupCode(typed: String): Result<String> = Result.failure(IOException())

        override suspend fun joinCode(code: String): Result<JoinCodePage> = Result.failure(IOException())

        override suspend fun join(code: String): Result<JoinedMitra> = Result.failure(IOException())

        override suspend fun invitation(token: String): Result<InvitationPage> = Result.failure(IOException())

        override suspend fun sendInvitationCode(token: String): Result<String?> = Result.failure(IOException())

        override suspend fun acceptInvitation(
            token: String,
            code: String?,
        ): Result<JoinedMitra> = Result.failure(IOException())
    }

    private class Portal(
        var reply: Result<MitraPortalPage>,
    ) : MitraPortalRepository {
        override suspend fun dashboard(code: String): Result<MitraPortalPage> = reply
    }

    /** Raka finished one Latihan, Nadia none; [list] null fails like offline. */
    private class Progress(
        val list: Result<ProgressListPage>? = null,
    ) : MitraProgressRepository {
        override suspend fun progressList(code: String): Result<ProgressListPage> =
            list ?: Result.failure(IOException())

        override suspend fun studentProgress(
            code: String,
            studentId: Long,
            planId: Long?,
        ): Result<StudentProgressPage> =
            Result.success(
                StudentProgressPage(
                    organization = MitraRef("Keluarga Ayu", code),
                    student = ProgressStudent(studentId, "anak"),
                    progress =
                        MitraProgress(
                            attempts =
                                if (studentId == RAKA) {
                                    listOf(
                                        ProgressAttempt(1, "latihan", "Latihan Lama", "2026-12-01T03:00:00+00:00"),
                                        ProgressAttempt(2, "latihan", "Latihan Baru", "2026-12-10T03:00:00+00:00"),
                                    )
                                } else {
                                    emptyList()
                                },
                        ),
                ),
            )

        override suspend fun setPrimaryPlan(
            code: String,
            studentId: Long,
            planId: Long,
        ): Result<ActionReply> = Result.failure(IOException())

        override suspend fun suggest(
            code: String,
            studentId: Long,
            topicKey: String,
            planId: Long,
        ): Result<SuggestionReply> = Result.failure(IOException())
    }

    @Test
    fun aParentSeesEachChildsLatestResultAndTheResultsStep() =
        runTest(dispatcher) {
            val family =
                MEMBERS.map { if (it.code == CODE) it.copy(type = MitraMembership.TYPE_FAMILY) else it }
            val list =
                ProgressListPage(
                    organization = MitraRef("Keluarga Ayu", CODE),
                    students = listOf(ProgressStudentRow(RAKA, "Raka"), ProgressStudentRow(NADIA, "Nadia")),
                )
            val vm =
                viewModel(
                    Portal(Result.success(PAGE)),
                    Result.success(family),
                    progress = Progress(Result.success(list)),
                )
            dispatcher.scheduler.advanceUntilIdle()

            val results = vm.uiState.value.familyResults as FamilyResults.Loaded
            assertEquals(
                "Latihan Baru",
                results.children
                    .first { it.userId == RAKA }
                    .lastAttempt
                    ?.practiceName,
            )
            assertNull(results.children.first { it.userId == NADIA }.lastAttempt)
            val step = checkNotNull(vm.uiState.value.beranda).checklist.steps.last()
            assertEquals(StartStepKey.Results, step.key)
            assertEquals(1, step.count)
        }

    @Test
    fun aParentsResultsFailWithCobaLagiAndOtherMitraHaveNone() =
        runTest(dispatcher) {
            val family =
                MEMBERS.map { if (it.code == CODE) it.copy(type = MitraMembership.TYPE_FAMILY) else it }
            val vm = viewModel(Portal(Result.success(PAGE)), Result.success(family))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(FamilyResults.Failed, vm.uiState.value.familyResults)

            val school = viewModel(Portal(Result.success(PAGE)))
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(school.uiState.value.familyResults)
        }

    @Test
    fun theChildrenOfThePageAreShownWithoutAskingProgres() =
        runTest(dispatcher) {
            val family =
                MEMBERS.map { if (it.code == CODE) it.copy(type = MitraMembership.TYPE_FAMILY) else it }
            val children =
                listOf(
                    FamilyChildRow(RAKA, "Raka", lastAttempt = ChildLastAttempt("Latihan Pecahan", 80.0)),
                    FamilyChildRow(NADIA, "Nadia"),
                )
            // Progres fails: with `children` on the page it is never asked.
            val vm = viewModel(Portal(Result.success(PAGE.copy(children = children))), Result.success(family))
            dispatcher.scheduler.advanceUntilIdle()

            val results = vm.uiState.value.familyResults as FamilyResults.Loaded
            assertEquals(children, results.children)
            val steps = checkNotNull(vm.uiState.value.beranda).checklist.steps
            val step = steps.last()
            assertEquals(StartStepKey.Results, step.key)
            assertEquals(1, step.count)
            // The child cards offer the first Latihan, so the step has no second button (T4).
            assertNull(steps.single { it.key == StartStepKey.Practice }.webPath)

            val none = viewModel(Portal(Result.success(PAGE.copy(children = emptyList()))), Result.success(family))
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(none.uiState.value.familyResults)
            val noneSteps = checkNotNull(none.uiState.value.beranda).checklist.steps
            assertEquals("latihan", noneSteps.single { it.key == StartStepKey.Practice }.webPath)
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        portal: Portal,
        members: Result<List<MitraMembership>> = Result.success(MEMBERS),
        store: PortalStartStore = PortalStartStore(MemoryKeyValueStore()),
        progress: MitraProgressRepository = Progress(),
    ) = PortalViewModel(
        SavedStateHandle(mapOf(PortalViewModel.ARG_CODE to CODE)),
        portal,
        Members(members),
        store,
        progress,
    )

    @Test
    fun berandaListsTheOtherMitraAndTheMenuOfThisOne() =
        runTest(dispatcher) {
            val vm = viewModel(Portal(Result.success(PAGE)))
            dispatcher.scheduler.advanceUntilIdle()

            val beranda = checkNotNull(vm.uiState.value.beranda)
            assertFalse(vm.uiState.value.isLoading)
            assertEquals(listOf("BIMPRES"), beranda.otherPortals.map { it.code })
            assertEquals(listOf("SMP1"), beranda.studentSpaces.map { it.code })
            // The plan leaves out Rencana Belajar, so Temukan Soal goes with it.
            val items = beranda.menu.flatMap { it.items }
            assertFalse(PortalMenuItem.Plans in items)
            assertFalse(PortalMenuItem.Discover in items)
            assertEquals(8, beranda.remainingSeats)
            assertTrue(beranda.startOpen)
        }

    @Test
    fun noLongerStaffShowsTheServerSentenceWithKembali() =
        runTest(dispatcher) {
            val gone = ApiError(status = 404, message = "Halaman tidak ditemukan.", code = "not_found")
            val vm = viewModel(Portal(Result.failure(gone)))
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals("Halaman tidak ditemukan.", vm.uiState.value.unavailable)
            assertNull(vm.uiState.value.beranda)
        }

    @Test
    fun withoutTheAccountsMitraListTheBerandaWaitsForCobaLagi() =
        runTest(dispatcher) {
            val vm = viewModel(Portal(Result.success(PAGE)), members = Result.failure(IOException()))
            dispatcher.scheduler.advanceUntilIdle()

            // No guessed menu (a keluarga called Siswa, Ujian hidden): the retry screen.
            assertNull(vm.uiState.value.beranda)
            assertNull(vm.uiState.value.unavailable)
            assertFalse(vm.uiState.value.isLoading)
        }

    @Test
    fun offlineKeepsTheRetryScreen() =
        runTest(dispatcher) {
            val vm = viewModel(Portal(Result.failure(IOException())))
            dispatcher.scheduler.advanceUntilIdle()

            assertNull(vm.uiState.value.unavailable)
            assertNull(vm.uiState.value.beranda)
            assertFalse(vm.uiState.value.isLoading)
        }

    @Test
    fun hiddenStartIsRememberedPerMitra() =
        runTest(dispatcher) {
            val store = PortalStartStore(MemoryKeyValueStore())
            viewModel(Portal(Result.success(PAGE)), store = store).setStartHidden(true)

            assertTrue(store.isHidden(CODE))
            assertFalse(store.isHidden("BIMPRES"))
            assertTrue(viewModel(Portal(Result.success(PAGE)), store = store).uiState.value.startHidden)
        }

    @Test
    fun noStudentsCardWaitsForTheChecklistToBeHidden() =
        runTest(dispatcher) {
            val empty = PAGE.copy(seats = PAGE.seats?.copy(used = 0, active = 0, pending = 0), studentsCount = 0)
            val vm = viewModel(Portal(Result.success(empty)))
            dispatcher.scheduler.advanceUntilIdle()

            val beranda = checkNotNull(vm.uiState.value.beranda)
            assertFalse(beranda.showsNoStudents(startHidden = false))
            assertTrue(beranda.showsNoStudents(startHidden = true))
        }

    @Test
    fun theOpenMenuKeepsItsItemsWhenTheMitraChangesUnderIt() =
        runTest(dispatcher) {
            val members = Members(Result.success(MEMBERS))
            val portal = Portal(Result.success(PAGE))
            val store = PortalStartStore(MemoryKeyValueStore())
            val vm =
                PortalViewModel(
                    SavedStateHandle(mapOf(PortalViewModel.ARG_CODE to CODE)),
                    portal,
                    members,
                    store,
                    Progress(),
                )
            dispatcher.scheduler.advanceUntilIdle()
            vm.setMenuOpen(true)
            val opened = checkNotNull(vm.uiState.value.menu).menu

            // Rencana Belajar comes into the plan while the menu is open (review R-3).
            members.list = Result.success(MEMBERS.map { if (it.code == CODE) it.copy(features = emptyMap()) else it })
            vm.refresh()
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(
                opened,
                vm.uiState.value.menu
                    ?.menu,
            )
            assertTrue(PortalMenuItem.Plans in checkNotNull(vm.uiState.value.beranda).menu.flatMap { it.items })
            vm.setMenuOpen(false)
            vm.setMenuOpen(true)
            assertTrue(PortalMenuItem.Plans in checkNotNull(vm.uiState.value.menu).menu.flatMap { it.items })
        }

    @Test
    fun aMitraNotYetInTheAccountListShowsTheMenuLoadingUntilItIs() =
        runTest(dispatcher) {
            val members = Members(Result.success(MEMBERS.filter { it.code != CODE }))
            val store = PortalStartStore(MemoryKeyValueStore())
            val vm =
                PortalViewModel(
                    SavedStateHandle(mapOf(PortalViewModel.ARG_CODE to CODE)),
                    Portal(Result.success(PAGE)),
                    members,
                    store,
                    Progress(),
                )
            dispatcher.scheduler.runCurrent()
            assertFalse(checkNotNull(vm.uiState.value.beranda).memberKnown)
            vm.setMenuOpen(true)
            assertTrue(vm.uiState.value.menuOpen)
            assertNull(vm.uiState.value.menu)

            // The Mitra reaches `GET /akun` a moment later: the open menu fills in with its Ujian.
            members.list = Result.success(MEMBERS)
            dispatcher.scheduler.advanceUntilIdle()
            val menu = checkNotNull(vm.uiState.value.menu)
            assertTrue(menu.memberKnown)
            assertTrue(PortalMenuItem.Exams in menu.menu.flatMap { it.items })
        }

    private companion object {
        const val CODE = "SMANUS"
        const val RAKA = 11L
        const val NADIA = 12L

        val MEMBERS =
            listOf(
                MitraMembership("SMP1", "SMP 1 Bantargedung", "sekolah", "siswa"),
                MitraMembership(
                    CODE,
                    "SMA Nusantara",
                    "sekolah",
                    "pengelola",
                    exams = true,
                    features = mapOf("study_plans" to false),
                ),
                MitraMembership("BIMPRES", "Bimbel Prestasi", "bimbel", "pengajar"),
                MitraMembership("LAMA", "Bimbel Lama", "bimbel", "siswa", former = true),
            )

        val PAGE =
            MitraPortalPage(
                organization = MitraRef("SMA Nusantara", CODE),
                role = "pengelola",
                seats = PortalSeats(limit = 100, active = 88, pending = 4, used = 88),
                teachers = PortalTeachers(used = 3, pending = 0, limit = 5),
                subscription = PortalSubscription("Paket Sekolah 100", "2027-06-30T00:00:00+07:00"),
                planActive = true,
                classesCount = 4,
                studentsCount = 88,
                bankQuestionsCount = 0,
                publishedPracticeCount = 0,
            )
    }
}
