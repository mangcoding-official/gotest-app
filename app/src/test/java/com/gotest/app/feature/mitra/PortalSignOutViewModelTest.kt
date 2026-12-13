package com.gotest.app.feature.mitra

import com.gotest.app.core.domain.repository.AuthRepository
import com.gotest.app.feature.mitra.ui.PortalSignOutViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keluar in the portal menu (uji ruang keluarga 13 Des, T1): Profil's question, then the first screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class PortalSignOutViewModelTest {
    private class Auth : AuthRepository {
        var signOuts = 0

        override val isSignedIn: StateFlow<Boolean> = MutableStateFlow(true)

        override suspend fun signIn(
            email: String,
            password: String,
        ) = Result.success(Unit)

        override suspend fun register(
            fullName: String,
            email: String,
            password: String,
        ) = Result.success(Unit)

        override suspend fun requestPasswordReset(email: String): Result<String> = Result.success("")

        override suspend fun signOut() {
            signOuts++
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun askingShowsTheQuestionAndBatalSignsNothingOut() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val auth = Auth()
            val vm = PortalSignOutViewModel(auth)

            vm.ask()
            assertTrue(vm.state.value.showDialog)
            vm.dismiss()
            runCurrent()

            assertFalse(vm.state.value.showDialog)
            assertEquals(0, auth.signOuts)
        }

    @Test
    fun keluarSignsOutOnceAndLeaves() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val auth = Auth()
            val vm = PortalSignOutViewModel(auth)
            var left = 0
            val collector = backgroundScope.launch { vm.signedOut.collect { left++ } }

            vm.ask()
            vm.confirm()
            // A second tap while signing out changes nothing.
            vm.confirm()
            vm.ask()
            runCurrent()

            assertEquals(1, auth.signOuts)
            assertEquals(1, left)
            assertFalse(vm.state.value.showDialog)
            collector.cancel()
        }
}
