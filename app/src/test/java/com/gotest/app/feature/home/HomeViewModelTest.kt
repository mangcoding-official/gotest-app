package com.gotest.app.feature.home

import androidx.compose.runtime.snapshots.Snapshot
import com.gotest.app.R
import com.gotest.app.core.domain.repository.UserRepository
import com.gotest.app.core.model.PackageType
import com.gotest.app.core.model.PlanTier
import com.gotest.app.core.model.Subscription
import com.gotest.app.core.model.UserProfile
import com.gotest.app.core.model.UserStats
import com.gotest.app.core.session.SessionNotices
import com.gotest.app.feature.home.domain.DashboardPage
import com.gotest.app.feature.home.domain.DashboardRepository
import com.gotest.app.feature.home.domain.DashboardStats
import com.gotest.app.feature.home.domain.SchoolSpace
import com.gotest.app.feature.home.domain.SearchPage
import com.gotest.app.feature.home.domain.SearchRepository
import com.gotest.app.feature.home.ui.home.FamilyPracticeLoad
import com.gotest.app.feature.home.ui.home.HomePackage
import com.gotest.app.feature.home.ui.home.HomeUiEvent
import com.gotest.app.feature.home.ui.home.HomeUiState
import com.gotest.app.feature.home.ui.home.HomeViewModel
import com.gotest.app.feature.home.ui.search.SearchUiEvent
import com.gotest.app.feature.home.ui.search.SearchUiState
import com.gotest.app.feature.home.ui.search.SearchViewModel
import com.gotest.app.feature.mitra.data.GateProgressPrefs
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.practice.domain.PracticePackage
import com.gotest.app.feature.ruang.MemoryKeyValueStore
import com.gotest.app.feature.ruang.ScriptedRuangRepository
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import com.gotest.app.feature.ruang.domain.RuangPage
import com.gotest.app.feature.ruang.domain.RuangPractice
import com.gotest.app.feature.tryout.domain.TryoutPackage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** T-026 A2c-1: Beranda keeps what it showed when a reload fails, and Cari waits for the typing to stop. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val replies = ArrayDeque<Result<DashboardPage>>()
    private val searched = mutableListOf<String>()

    private val dashboard =
        object : DashboardRepository {
            override suspend fun dashboard() = replies.removeFirst()
        }

    private var profile = userProfile(managedBy = null)
    private var accountFails = false

    private val users =
        object : UserRepository {
            override fun observeProfile(): Flow<UserProfile> =
                flow { if (accountFails) throw IOException() else emit(profile) }

            override suspend fun updateProfile(
                fullName: String,
                email: String,
            ) = Result.success(Unit)

            override suspend fun updateAvatar(avatarUrl: String) = Result.success(Unit)

            override suspend fun changePassword(
                currentPassword: String,
                newPassword: String,
            ) = Result.success(Unit)

            override suspend fun deleteAccount() = Result.success(Unit)
        }

    private val ruang = ScriptedRuangRepository()

    private val gate = GateProgressPrefs(MemoryKeyValueStore())

    private fun TestScope.viewModel(): HomeViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return HomeViewModel(users, dashboard, SessionNotices(), ruang, gate)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun aFirstLoadThatFailsShowsTheErrorAndRetryLoadsAgain() =
        runTest {
            replies += Result.failure(IOException())
            replies += Result.success(DashboardPage())
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()
            assertEquals(HomeUiState.Error, vm.uiState.value)

            vm.onEvent(HomeUiEvent.Retry)
            advanceUntilIdle()

            assertTrue(vm.uiState.value is HomeUiState.Ready)
        }

    @Test
    fun aReloadThatFailsKeepsThePageShown() =
        runTest {
            val first = DashboardPage(practicePackages = listOf(PracticePackage(1, "Latihan 1")))
            replies += Result.success(first)
            replies += Result.failure(IOException())
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            vm.onEvent(HomeUiEvent.Refresh)
            vm.onEvent(HomeUiEvent.SelectRecommendedType(PackageType.Tryout))
            advanceUntilIdle()

            val ready = vm.uiState.value as HomeUiState.Ready
            assertEquals(first, ready.page)
            assertEquals(PackageType.Tryout, ready.packageType)
        }

    @Test
    fun aMitraWithoutTryOutSekolahIsListedSoItsCardLeavesTryOutOut() =
        runTest {
            replies += Result.success(DashboardPage())
            ruang.members =
                Result.success(
                    listOf(
                        MitraMembership(code = "KEL", name = "Keluarga Rina", type = "keluarga", role = "pengelola")
                            .copy(pages = PortalPages(classes = false, eventCodes = false, sessions = false)),
                        MitraMembership(code = "SMA", name = "SMA 1", type = "sekolah", role = "pengelola"),
                    ),
                )
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            assertEquals(setOf("KEL"), (vm.uiState.value as HomeUiState.Ready).noSessionSpaces)
        }

    @Test
    fun aGateLeftHalfWayIsOfferedAndBatalForgetsIt() =
        runTest {
            gate.save(GateProgress("keluarga", guest = true))
            replies += Result.success(DashboardPage())
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()
            assertEquals(GateProgress("keluarga", guest = true), (vm.uiState.value as HomeUiState.Ready).pendingGate)

            vm.onEvent(HomeUiEvent.DismissMitraGate)
            advanceUntilIdle()

            assertNull((vm.uiState.value as HomeUiState.Ready).pendingGate)
            assertNull(gate.saved())
        }

    @Test
    fun aGateLeftOnThisPhoneIsNotOfferedToAChildAndStaysForTheParent() =
        runTest {
            profile = userProfile(managedBy = "Keluarga Rina")
            gate.save(GateProgress("keluarga", guest = true))
            replies += Result.success(DashboardPage())
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            assertNull((vm.uiState.value as HomeUiState.Ready).pendingGate)
            assertEquals(GateProgress("keluarga", guest = true), gate.saved())
        }

    @Test
    fun aGateLeftHalfWayStaysWithoutTheAccountAndTheNameComesBackWithTheNextLoad() =
        runTest {
            accountFails = true
            gate.save(GateProgress("keluarga"))
            replies += Result.success(DashboardPage())
            replies += Result.success(DashboardPage())
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()
            val offline = vm.uiState.value as HomeUiState.Ready
            assertEquals(GateProgress("keluarga"), offline.pendingGate)
            assertEquals("", offline.profile.firstName)

            accountFails = false
            vm.onEvent(HomeUiEvent.Refresh)
            advanceUntilIdle()

            val ready = vm.uiState.value as HomeUiState.Ready
            assertEquals(profile.firstName, ready.profile.firstName)
            assertEquals(GateProgress("keluarga"), ready.pendingGate)
        }

    @Test
    fun aGateLeftOnThisPhoneIsNotOfferedToAPossibleChildWithoutTheAccount() =
        runTest {
            accountFails = true
            gate.save(GateProgress("keluarga"))
            familyAndSchool()
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            assertNull((vm.uiState.value as HomeUiState.Ready).pendingGate)
        }

    /** A child of a keluarga that is a student of a school too, as the dashboard and `/akun` list them. */
    private fun familyAndSchool() {
        ruang.members =
            Result.success(
                listOf(
                    MitraMembership(code = "KEL", name = "Keluarga Rina", type = "keluarga", role = "siswa"),
                    MitraMembership(code = "SMA", name = "SMA 1", type = "sekolah", role = "siswa"),
                ),
            )
        replies +=
            Result.success(
                DashboardPage(
                    schoolSpaces =
                        listOf(
                            SchoolSpace(name = "Keluarga Rina", code = "KEL", role = "siswa"),
                            SchoolSpace(name = "SMA 1", code = "SMA", role = "siswa"),
                        ),
                ),
            )
    }

    @Test
    fun aChildSeesTheNumbersAndLatihanOfItsKeluargaOnOneCard() =
        runTest {
            profile = userProfile(managedBy = "Keluarga Rina")
            familyAndSchool()
            val open = RuangPractice(1, "Latihan Pecahan", canStart = true)
            ruang.pages["KEL"] =
                Result.success(
                    RuangPage(
                        MitraRef("Keluarga Rina", "KEL"),
                        practice = listOf(open, RuangPractice(2, "Lama", closed = true, finishedCount = 1)),
                        stats = DashboardStats(questionsDone = 10, accuracy = 10, packagesDone = 1),
                    ),
                )
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            val ready = vm.uiState.value as HomeUiState.Ready
            assertEquals(listOf("SMA"), ready.spaceCards.map { it.code })
            assertEquals(10, ready.familyStats?.questionsDone)
            assertEquals(
                listOf(open),
                ready.familyPractice
                    ?.spaces
                    ?.single()
                    ?.practice,
            )
        }

    @Test
    fun aRuangKeluargaThatFailsKeepsItsWayInAndTheGotestNumbers() =
        runTest {
            profile = userProfile(managedBy = "Keluarga Rina")
            familyAndSchool()
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            val ready = vm.uiState.value as HomeUiState.Ready
            val load = ready.familyPractice
            assertTrue(load is FamilyPracticeLoad.Failed)
            assertEquals(listOf("KEL"), load?.spaces?.map { it.code })
            assertEquals(listOf("SMA"), ready.spaceCards.map { it.code })
            assertNull(ready.familyStats)
        }

    @Test
    fun aStudentWithItsOwnAccountKeepsTheGotestNumbers() =
        runTest {
            familyAndSchool()
            ruang.pages["KEL"] =
                Result.success(RuangPage(MitraRef("Keluarga Rina", "KEL"), stats = DashboardStats(10, 10, 1)))
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            assertNull((vm.uiState.value as HomeUiState.Ready).familyStats)
        }

    @Test
    fun theMitraCardStaysWhenTheKindOfMitraIsNotKnown() =
        runTest {
            familyAndSchool()
            ruang.members = Result.failure(IOException())
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            val ready = vm.uiState.value as HomeUiState.Ready
            assertNull(ready.familyPractice)
            assertEquals(listOf("KEL", "SMA"), ready.spaceCards.map { it.code })
        }

    @Test
    fun theCardButtonFollowsTheWebsRules() {
        fun practice(item: PracticePackage) = HomePackage.Practice(item).actionLabel

        fun tryout(item: TryoutPackage) = HomePackage.Tryout(item).actionLabel

        assertEquals(
            R.string.home_package_continue_practice,
            practice(PracticePackage(1, "A", continueAttemptId = 9, premiumLocked = true)),
        )
        assertEquals(R.string.practice_premium_only, practice(PracticePackage(1, "A", premiumLocked = true)))
        assertEquals(
            R.string.home_package_review,
            practice(PracticePackage(1, "A", finishedCount = 1, allowRetry = false, premiumLocked = true)),
        )
        assertEquals(R.string.home_package_retry_practice, practice(PracticePackage(1, "A", finishedCount = 2)))
        assertEquals(R.string.home_package_detail, tryout(TryoutPackage(1, "B", finishedCount = 1, allowRetry = false)))
        assertEquals(R.string.home_package_start_tryout, tryout(TryoutPackage(1, "B")))
    }

    @Test
    fun searchAsksOnceTheTypingStops() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val vm =
                SearchViewModel(
                    object : SearchRepository {
                        override suspend fun search(query: String): Result<SearchPage> {
                            searched += query
                            return Result.failure(IOException())
                        }
                    },
                )
            backgroundScope.launch { vm.uiState.collect {} }

            // The field's text is Compose state; the app's frames tell snapshotFlow about each change.
            vm.onEvent(SearchUiEvent.QueryChange("ut"))
            Snapshot.sendApplyNotifications()
            advanceUntilIdle()
            vm.onEvent(SearchUiEvent.QueryChange(" utbk "))
            Snapshot.sendApplyNotifications()
            advanceUntilIdle()

            assertEquals(listOf("ut", "utbk"), searched)
            // A failed search shows no groups: "Tidak ada hasil yang cocok.", as on the web.
            assertEquals(SearchUiState.Results(query = "utbk"), vm.uiState.value)
        }

    private fun userProfile(managedBy: String?) =
        UserProfile(
            id = "1",
            fullName = "Raka Pratama",
            email = "",
            avatarUrl = null,
            stats = UserStats(0, 0, 0, 0, 0, 0),
            subscription = Subscription(PlanTier.FreeTrial, "", null, LocalDate.of(2027, 3, 10), null),
            managedBy = managedBy,
        )
}
