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
import com.gotest.app.feature.home.domain.SearchPage
import com.gotest.app.feature.home.domain.SearchRepository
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
import com.gotest.app.feature.ruang.domain.InvitationPage
import com.gotest.app.feature.ruang.domain.JoinCodePage
import com.gotest.app.feature.ruang.domain.JoinedMitra
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.PortalPages
import com.gotest.app.feature.ruang.domain.RuangPage
import com.gotest.app.feature.ruang.domain.RuangRepository
import com.gotest.app.feature.tryout.domain.TryoutPackage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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

    private val users =
        object : UserRepository {
            override fun observeProfile(): Flow<UserProfile> = flowOf(profile)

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

    private var members: Result<List<MitraMembership>> = Result.failure(IOException())

    private val ruang =
        object : RuangRepository {
            override suspend fun memberships() = members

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
            members =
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
