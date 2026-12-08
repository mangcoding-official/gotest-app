package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraTeachersRepository
import com.gotest.app.feature.mitra.domain.TeacherAccountForm
import com.gotest.app.feature.mitra.domain.TeachersPage
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.teachers.TeachersDialog
import com.gotest.app.feature.mitra.ui.teachers.TeachersViewModel
import com.gotest.app.feature.ruang.domain.MitraRef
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

/** Orang tua dan tutor / Pengajar (review T-15): Tambah waits for a plan, and a refusal about the Mitra is general. */
@OptIn(ExperimentalCoroutinesApi::class)
class TeachersViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class Teachers : MitraTeachersRepository {
        var create: Result<CreatedReply> = Result.failure(IOException())

        override suspend fun teachers(code: String) = Result.success(TeachersPage(MitraRef(NAME, CODE)))

        override suspend fun inviteTeacher(
            code: String,
            name: String,
            contact: String,
        ): Result<InvitationReply> = Result.failure(IOException())

        override suspend fun createTeacher(
            code: String,
            form: TeacherAccountForm,
        ) = create

        override suspend fun removeTeacher(
            code: String,
            memberId: Long,
        ): Result<ActionReply> = Result.failure(IOException())
    }

    private class Portal(
        private val reply: Result<MitraPortalPage>,
    ) : MitraPortalRepository {
        override suspend fun dashboard(code: String) = reply
    }

    private fun viewModel(
        teachers: Teachers = Teachers(),
        plan: Result<MitraPortalPage>,
    ) = TeachersViewModel(
        SavedStateHandle(mapOf(TeachersViewModel.ARG_CODE to CODE, TeachersViewModel.ARG_FAMILY to true)),
        teachers,
        StudentsDouble(Result.failure(IOException())),
        Portal(plan),
    )

    @Test
    fun withoutARunningPlanTheAddButtonWaits() =
        runTest(dispatcher) {
            val vm = viewModel(plan = Result.success(MitraPortalPage(MitraRef(NAME, CODE), "pengelola")))
            dispatcher.scheduler.advanceUntilIdle()

            assertFalse(checkNotNull(vm.state.value.page).planActive)
        }

    @Test
    fun whenBerandaCannotBeReadTheButtonStaysAndTheServerDecides() =
        runTest(dispatcher) {
            val vm = viewModel(plan = Result.failure(IOException()))
            dispatcher.scheduler.advanceUntilIdle()

            assertTrue(checkNotNull(vm.state.value.page).planActive)
        }

    @Test
    fun aRefusalNamingTheMitraShowsAboveTheButtonsNotUnderEmail() =
        runTest(dispatcher) {
            val teachers = Teachers()
            val vm = viewModel(teachers, Result.failure(IOException()))
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(TeachersDialog.Add)

            val plan = "Paket $NAME belum aktif atau sudah berakhir."
            teachers.create = Result.failure(refused("email", plan))
            vm.createAccount(TeacherAccountForm(name = "Tutor", email = "tutor@mail.com", password = "rahasia123"))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(plan, vm.state.value.error(PortalPageState.FORM_ERROR))
            assertNull(vm.state.value.error("email"))

            val taken = "Email ini sudah punya akun Gotest. Undang lewat tautan."
            teachers.create = Result.failure(refused("email", taken))
            vm.createAccount(TeacherAccountForm(name = "Tutor", email = "tutor@mail.com", password = "rahasia123"))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(taken, vm.state.value.error("email"))
            assertNull(vm.state.value.error(PortalPageState.FORM_ERROR))
        }

    private companion object {
        const val CODE = "KELRINA"
        const val NAME = "Keluarga Rina"
    }
}
