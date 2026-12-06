package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.ChildLoginReply
import com.gotest.app.feature.mitra.domain.ClassDetail
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.domain.ClassPerson
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.InvitationLink
import com.gotest.app.feature.mitra.domain.InvitationReply
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.RosterPreview
import com.gotest.app.feature.mitra.domain.RosterPreviewReply
import com.gotest.app.feature.mitra.domain.RosterResult
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.classes.ClassDetailViewModel
import com.gotest.app.feature.mitra.ui.classes.ClassesViewModel
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.students.ChildAction
import com.gotest.app.feature.mitra.ui.students.RosterAction
import com.gotest.app.feature.mitra.ui.students.StudentAction
import com.gotest.app.feature.mitra.ui.students.StudentsDialog
import com.gotest.app.feature.mitra.ui.students.StudentsViewModel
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The people pages (T-058 A4-2a): load, a write that succeeds loads the page again, a 422 stays in the form. */
@OptIn(ExperimentalCoroutinesApi::class)
class PeopleViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun handle(vararg extra: Pair<String, Any>) =
        SavedStateHandle(mapOf(StudentsViewModel.ARG_CODE to CODE, StudentsViewModel.ARG_FAMILY to false, *extra))

    private fun students(
        repo: StudentsDouble,
        children: ChildrenDouble = ChildrenDouble(),
    ) = StudentsViewModel(handle(), repo, children, NoFiles, NoFiles)

    @Test
    fun studentsLoadAndA404PageSaysWhy() =
        runTest(dispatcher) {
            val vm = students(StudentsDouble(Result.success(PAGE)))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PAGE, vm.state.value.page)
            assertFalse(vm.state.value.isLoading)

            val gone = students(StudentsDouble(Result.failure(ApiError(404, "Halaman tidak ditemukan.", "not_found"))))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("Halaman tidak ditemukan.", gone.state.value.unavailable)
            assertNull(gone.state.value.page)
        }

    @Test
    fun inviteShowsTheLinkOnceAndLoadsTheListAgain() =
        runTest(dispatcher) {
            val repo = StudentsDouble(Result.success(PAGE))
            repo.invite =
                Result.success(InvitationReply(invitationLink = InvitationLink("a@b.id", "https://gotest.id/u/1")))
            val vm = students(repo)
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(StudentsDialog.Invite)

            vm.onStudentAction(StudentAction.Invite("A", "a@b.id"))
            dispatcher.scheduler.advanceUntilIdle()

            val shown = vm.state.value.dialog as StudentsDialog.LinkShown
            assertEquals("https://gotest.id/u/1", shown.link.url)
            assertEquals(2, repo.loads)
            assertFalse(vm.state.value.busy)
        }

    @Test
    fun a422KeepsTheFormOpenWithTheSentenceUnderItsField() =
        runTest(dispatcher) {
            val repo = StudentsDouble(Result.success(PAGE))
            repo.invite = Result.failure(refused("email", "Format email belum benar."))
            val vm = students(repo)
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(StudentsDialog.Invite)

            vm.onStudentAction(StudentAction.Invite("", "salah"))
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(StudentsDialog.Invite, vm.state.value.dialog)
            assertEquals("Format email belum benar.", vm.state.value.error("email"))
            assertEquals(1, repo.loads)
        }

    @Test
    fun aRefusalOfAConfirmationClosesItAndShowsTheServerSentence() =
        runTest(dispatcher) {
            val repo = StudentsDouble(Result.success(PAGE))
            repo.remove = Result.failure(ApiError(404, "Data tidak ditemukan.", "not_found"))
            val vm = students(repo)
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(StudentsDialog.Remove(STUDENT))

            vm.onStudentAction(StudentAction.Remove(STUDENT.id))
            dispatcher.scheduler.advanceUntilIdle()

            assertNull(vm.state.value.dialog)
            assertEquals(PortalEffect.Message("Data tidak ditemukan."), vm.effects.first())
            assertEquals(2, repo.loads)
        }

    @Test
    fun aRefusalNamingNoFieldOfTheFormShowsAboveItsButtons() =
        runTest(dispatcher) {
            val children = ChildrenDouble()
            children.add = Result.failure(refused("seats", "Kursi penuh. Anak baru tidak bisa bergabung."))
            val vm = students(StudentsDouble(Result.success(PAGE)), children)
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(StudentsDialog.AddChild)

            vm.onChildAction(ChildAction.Add(ChildForm("Budi", "smp")))
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(StudentsDialog.AddChild, vm.state.value.dialog)
            assertEquals(
                "Kursi penuh. Anak baru tidak bisa bergabung.",
                vm.state.value.error(PortalPageState.FORM_ERROR),
            )
        }

    @Test
    fun aNewChildShowsItsPinOnce() =
        runTest(dispatcher) {
            val children = ChildrenDouble()
            val login = ChildLogin("Budi", "PRT482", "123456", "https://gotest.id/masuk-anak")
            children.add = Result.success(ChildLoginReply(childLogin = login))
            val vm = students(StudentsDouble(Result.success(PAGE)), children)
            dispatcher.scheduler.advanceUntilIdle()

            vm.onChildAction(ChildAction.Add(ChildForm("Budi", "smp")))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(StudentsDialog.ChildLoginShown(login), vm.state.value.dialog)

            vm.open(null)
            assertNull(vm.state.value.dialog)
        }

    @Test
    fun aCheckedListOpensItsPreview() =
        runTest(dispatcher) {
            val repo = StudentsDouble(Result.success(PAGE))
            val preview = RosterPreview("tok", emptyList(), seatsLeft = 3)
            repo.preview = Result.success(RosterPreviewReply(rosterPreview = preview))
            val vm = students(repo)
            dispatcher.scheduler.advanceUntilIdle()
            vm.open(StudentsDialog.Upload())

            vm.onRosterAction(RosterAction.Check("content://daftar", null))
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(StudentsDialog.RosterChecked(preview), vm.state.value.dialog)
            assertFalse(vm.state.value.busy)
        }

    @Test
    fun classMembersStartFromTheServerAndSaveTheTicks() =
        runTest(dispatcher) {
            val repo = ClassesDouble(Result.success(CLASS))
            val vm = ClassDetailViewModel(handle(ClassDetailViewModel.ARG_CLASS_ID to 61L), repo)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(setOf(501L), vm.draft.value.students)

            vm.toggleStudent(502)
            vm.toggleTeacher(601)
            vm.saveMembers()
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(setOf(501L, 502L), repo.synced?.first?.toSet())
            assertEquals(emptyList<Long>(), repo.synced?.second)
            assertEquals(2, repo.detailLoads)
        }

    @Test
    fun ticksNotSavedYetStayThroughAReloadWhileTheirPeopleAreListed() =
        runTest(dispatcher) {
            val repo = ClassesDouble(Result.success(CLASS))
            val vm = ClassDetailViewModel(handle(ClassDetailViewModel.ARG_CLASS_ID to 61L), repo)
            dispatcher.scheduler.advanceUntilIdle()
            vm.toggleStudent(502)

            // Bagas left the Mitra meanwhile; the reload keeps the other ticks.
            repo.detail = Result.success(CLASS.copy(students = listOf(ClassPerson(501, "Alya"))))
            vm.refresh()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(setOf(501L), vm.draft.value.students)
            assertEquals(setOf(601L), vm.draft.value.teachers)

            vm.toggleTeacher(601)
            vm.refresh()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(emptySet<Long>(), vm.draft.value.teachers)
        }

    @Test
    fun withoutChangesAReloadFollowsTheServer() =
        runTest(dispatcher) {
            val repo = ClassesDouble(Result.success(CLASS))
            val vm = ClassDetailViewModel(handle(ClassDetailViewModel.ARG_CLASS_ID to 61L), repo)
            dispatcher.scheduler.advanceUntilIdle()

            val changed = CLASS.organizationClass.copy(studentIds = listOf(501, 502))
            repo.detail = Result.success(CLASS.copy(organizationClass = changed))
            vm.refresh()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(setOf(501L, 502L), vm.draft.value.students)
        }

    @Test
    fun thePinFileIsTakenOnlyOnceSavedAndAFailedSaveKeepsItWithoutAskingTheServerAgain() =
        runTest(dispatcher) {
            val repo = StudentsDouble(Result.success(PAGE))
            val vm = students(repo)
            dispatcher.scheduler.advanceUntilIdle()
            val result = RosterResult(children = 2, childLoginUrl = "/api/v1/mitra/SMANUS/siswa/unggah/tok/akun-anak")
            vm.open(StudentsDialog.RosterDone(result, "tok"))

            // Offline: the server kept the file, so the button stays as it was.
            vm.onRosterAction(RosterAction.DownloadPins("tok"))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.Failed, vm.effects.first())
            assertEquals(StudentsDialog.RosterDone(result, "tok"), vm.state.value.dialog)

            // It came but could not be saved: kept, offered again and to share, not taken.
            repo.logins = Result.success(PortalFile(byteArrayOf(1), "pin-akun-anak.xlsx", "application/octet-stream"))
            vm.onRosterAction(RosterAction.DownloadPins("tok"))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.SaveFailed, vm.effects.first())
            val held = vm.state.value.dialog as StudentsDialog.RosterDone
            assertTrue(held.pinsHeld)
            assertFalse(held.pinsTaken)

            vm.onRosterAction(RosterAction.DownloadPins("tok"))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.SaveFailed, vm.effects.first())
            assertEquals(2, repo.loginCalls)

            // Sharing it fails too here (no Android storage): still not taken.
            vm.onRosterAction(RosterAction.SharePins)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.SaveFailed, vm.effects.first())
            assertFalse((vm.state.value.dialog as StudentsDialog.RosterDone).pinsTaken)
        }

    @Test
    fun allStudentsTicksEveryoneThenNobody() =
        runTest(dispatcher) {
            val vm =
                ClassDetailViewModel(
                    handle(ClassDetailViewModel.ARG_CLASS_ID to 61L),
                    ClassesDouble(Result.success(CLASS)),
                )
            dispatcher.scheduler.advanceUntilIdle()

            vm.toggleAllStudents()
            assertEquals(setOf(501L, 502L), vm.draft.value.students)
            vm.toggleAllStudents()
            assertTrue(
                vm.draft.value.students
                    .isEmpty(),
            )
        }

    @Test
    fun aNewClassOpensAndATakenNameStaysInTheForm() =
        runTest(dispatcher) {
            val repo = ClassesDouble(Result.success(CLASS))
            repo.list = Result.failure(java.io.IOException())
            repo.create = Result.failure(refused("name", "Nama kelas ini sudah dipakai."))
            val vm = ClassesViewModel(handle(), repo)
            dispatcher.scheduler.advanceUntilIdle()

            vm.create(ClassForm("XI IPA 1"))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("Nama kelas ini sudah dipakai.", vm.state.value.error("name"))

            repo.create = Result.success(CreatedReply(id = 64))
            vm.create(ClassForm("XI IPA 3"))
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(PortalEffect.OpenClass(64), vm.effects.first())
        }

    @Test
    fun aWriteWhileAnotherIsOnItsWayIsIgnored() =
        runTest(dispatcher) {
            val repo = StudentsDouble(Result.success(PAGE))
            repo.remove = Result.success(ActionReply())
            val vm = students(repo)
            dispatcher.scheduler.advanceUntilIdle()

            vm.onStudentAction(StudentAction.Remove(STUDENT.id))
            assertTrue(vm.state.value.busy)
            vm.open(StudentsDialog.Invite)
            assertNull(vm.state.value.dialog)
            dispatcher.scheduler.advanceUntilIdle()
            assertFalse(vm.state.value.busy)
        }

    private companion object {
        const val CODE = "SMANUS"
        val STUDENT = PortalStudent(11, 511, "Alya", "alya@mail.com")
        val PAGE =
            StudentsPage(
                organization = MitraRef("SMA Nusantara", CODE),
                canManageStudents = true,
                students = listOf(STUDENT),
            )
        val CLASS =
            ClassPage(
                organization = MitraRef("SMA Nusantara", CODE),
                canManage = true,
                organizationClass = ClassDetail(61, "XI IPA 1", studentIds = listOf(501), teacherIds = listOf(601)),
                students = listOf(ClassPerson(501, "Alya"), ClassPerson(502, "Bagas")),
                teachers = listOf(ClassPerson(601, "Ibu Ratna")),
            )
    }
}
