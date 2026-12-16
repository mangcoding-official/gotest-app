package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.core.session.KeyValueStore
import com.gotest.app.core.session.SessionStore
import com.gotest.app.core.session.TokenCipher
import com.gotest.app.feature.mitra.data.GateProgressPrefs
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.ChildLoginReply
import com.gotest.app.feature.mitra.domain.GateCreated
import com.gotest.app.feature.mitra.domain.GateDetails
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateOptions
import com.gotest.app.feature.mitra.domain.GateOrganization
import com.gotest.app.feature.mitra.domain.GatePlan
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.mitra.domain.GateRefusal
import com.gotest.app.feature.mitra.domain.GateRegistration
import com.gotest.app.feature.mitra.domain.GateRegistry
import com.gotest.app.feature.mitra.domain.GateSteps
import com.gotest.app.feature.mitra.domain.MitraGateRepository
import com.gotest.app.feature.mitra.domain.StudentSeats
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.domain.TeamContactForm
import com.gotest.app.feature.mitra.ui.gate.ContactField
import com.gotest.app.feature.mitra.ui.gate.GateChildrenViewModel
import com.gotest.app.feature.mitra.ui.gate.GateContactViewModel
import com.gotest.app.feature.mitra.ui.gate.GateCreatedEffect
import com.gotest.app.feature.mitra.ui.gate.GateDetailsEvent
import com.gotest.app.feature.mitra.ui.gate.GateDetailsViewModel
import com.gotest.app.feature.mitra.ui.gate.GateTypesEffect
import com.gotest.app.feature.mitra.ui.gate.GateTypesViewModel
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
import java.io.IOException

/** Gerbang Mitra in the app: Jenis, Data dan paket, Tambah anak, and Hubungi tim over a double of the API. */
@OptIn(ExperimentalCoroutinesApi::class)
class GateViewModelsTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun session(signedIn: Boolean) =
        SessionStore(MemoryStore(), PlainCipher()).apply { if (signedIn) save("token") }

    private fun types(
        repo: GateDouble,
        signedIn: Boolean = false,
    ) = GateTypesViewModel(SavedStateHandle(), repo, session(signedIn))

    private val progress = GateProgressPrefs(MemoryStore())

    private fun details(
        repo: GateDouble,
        type: String = GateKind.FAMILY,
    ) = GateDetailsViewModel(
        SavedStateHandle(mapOf(GateDetailsViewModel.ARG_TYPE to type, GateDetailsViewModel.ARG_GUEST to true)),
        repo,
        progress,
    )

    @Test
    fun jenisSendsATeamKindToHubungiTimAndASelfKindToTheAccountOrTheDetails() =
        runTest(dispatcher) {
            val guest = types(GateDouble())
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(4, guest.uiState.value.kinds.size)

            guest.pick("sekolah")
            guest.proceed()
            assertEquals(GateTypesEffect.Contact("sekolah", "6281234567890"), guest.effects.first())

            guest.pick(GateKind.FAMILY)
            guest.proceed()
            assertEquals(GateTypesEffect.Account(GateKind.FAMILY, "Keluarga"), guest.effects.first())

            val signedIn = types(GateDouble(), signedIn = true)
            dispatcher.scheduler.advanceUntilIdle()
            signedIn.pick(GateKind.FAMILY)
            signedIn.proceed()
            assertEquals(GateTypesEffect.Details(GateKind.FAMILY), signedIn.effects.first())
        }

    @Test
    fun jenisThatCannotLoadSaysSoAndTriesAgain() =
        runTest(dispatcher) {
            val repo = GateDouble(options = Result.failure(IOException()))
            val vm = types(repo)
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(vm.uiState.value.failed)

            repo.options = Result.success(OPTIONS)
            vm.load()
            dispatcher.scheduler.advanceUntilIdle()
            assertFalse(vm.uiState.value.failed)
            assertEquals(OPTIONS.kinds, vm.uiState.value.kinds)
        }

    @Test
    fun onePlanIsChosenByItselfAndTheNameIsTheServers() =
        runTest(dispatcher) {
            val vm = details(GateDouble(details = Result.success(FAMILY.copy(plans = PLANS.take(1)))))
            dispatcher.scheduler.advanceUntilIdle()
            val state = vm.uiState.value

            assertEquals("Keluarga Rina", state.name)
            assertEquals(7L, state.planId)
            assertTrue(state.canSubmit)
            assertEquals(GateSteps(account = 1, details = 2, children = 3), state.steps)
        }

    @Test
    fun severalPlansWaitForOneToBeChosenThenTheMitraIsMadeAndGoesToAnak() =
        runTest(dispatcher) {
            val repo = GateDouble()
            val vm = details(repo)
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(vm.uiState.value.planId)
            assertFalse(vm.uiState.value.canSubmit)

            vm.onEvent(GateDetailsEvent.PlanPicked(8))
            vm.onEvent(GateDetailsEvent.NameChanged("Keluarga Putri"))
            vm.onEvent(GateDetailsEvent.Submit)
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(GateRegistration(GateKind.FAMILY, "Keluarga Putri", null, "", 8), repo.registered)
            assertEquals(
                GateCreatedEffect("keluarga-putri-ab12", addsChildren = true, guest = true),
                vm.effects.first(),
            )
        }

    @Test
    fun aGuruMitraGoesStraightToItsPortal() =
        runTest(dispatcher) {
            val repo =
                GateDouble(
                    details = Result.success(GateDetails(type = "guru")),
                    created = GateCreated(GateOrganization("les-ani", "Les Ani", "guru"), GateCreated.NEXT_HOME),
                )
            val vm = details(repo, type = "guru")
            dispatcher.scheduler.advanceUntilIdle()
            vm.onEvent(GateDetailsEvent.NameChanged("Les Ani"))
            vm.onEvent(GateDetailsEvent.Submit)
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(GateCreatedEffect("les-ani", addsChildren = false, guest = true), vm.effects.first())
            assertEquals(GateSteps(account = 2, details = 3, children = null), vm.uiState.value.steps)
        }

    @Test
    fun aRefusalIsShownAndNothingIsSent() =
        runTest(dispatcher) {
            val refusal = GateRefusal("Akun anak tidak bisa mendaftarkan Mitra.", "child")
            val repo = GateDouble(details = Result.success(FAMILY.copy(refusal = refusal, plans = emptyList())))
            val vm = details(repo)
            dispatcher.scheduler.advanceUntilIdle()
            vm.onEvent(GateDetailsEvent.Submit)
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(
                refusal,
                vm.uiState.value.details
                    ?.refusal,
            )
            assertNull(repo.registered)
        }

    @Test
    fun aTeamKindReadsLewatTim() =
        runTest(dispatcher) {
            val lewatTim = ApiError(422, "Pendaftaran Mitra Sekolah lewat tim Gotest.", "lewat_tim")
            val vm = details(GateDouble(details = Result.failure(lewatTim)), type = "sekolah")
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals("Pendaftaran Mitra Sekolah lewat tim Gotest.", vm.uiState.value.viaTeam)
            assertFalse(vm.uiState.value.failed)
        }

    @Test
    fun a422StaysUnderItsFieldAndRegistrationReadsForTheWholeForm() =
        runTest(dispatcher) {
            val repo = GateDouble(details = Result.success(FAMILY.copy(plans = PLANS.take(1))))
            val vm = details(repo)
            dispatcher.scheduler.advanceUntilIdle()

            repo.register = Result.failure(refused("name", "Tulis nama Mitra-mu."))
            vm.onEvent(GateDetailsEvent.Submit)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("Tulis nama Mitra-mu.", vm.uiState.value.problem.fields["name"])
            assertNull(vm.uiState.value.problem.form)

            val limit = "Satu akun bisa mendaftarkan paling banyak 3 Mitra."
            repo.register = Result.failure(refused("registration", limit))
            vm.onEvent(GateDetailsEvent.Submit)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(limit, vm.uiState.value.problem.form)
            assertTrue(
                vm.uiState.value.problem.fields
                    .isEmpty(),
            )
        }

    @Test
    fun tambahAnakAddsAChildKeepsItsLoginOnThePageOnlyAndClearsTheForm() =
        runTest(dispatcher) {
            val children = ChildrenDouble()
            val login = ChildLogin("Budi", "KLG123", "4821", "gotest.id/anak")
            children.add = Result.success(ChildLoginReply(childLogin = login))
            val handle = SavedStateHandle(mapOf(GateChildrenViewModel.ARG_CODE to "KELPRA"))
            val students = StudentsDouble(Result.failure(IOException()))
            val vm = GateChildrenViewModel(handle, children, students)
            assertFalse(vm.uiState.value.canSubmit)

            vm.onName("Budi")
            vm.onLevel("sd")
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals("Budi", state.added.single().name)
            assertEquals(listOf(login), state.logins)
            assertTrue(state.withoutPin.isEmpty())
            assertEquals("", state.name)

            // The app closed in between: the child stays, the PIN does not.
            val again = GateChildrenViewModel(handle, children, students).uiState.value
            assertEquals("Budi", again.withoutPin.single().name)
            assertTrue(again.logins.isEmpty())
        }

    @Test
    fun tambahAnakIsStepThreeOfThreeAndShowsTheSeatsAndTheFamilyCodeOfTheAnakPage() =
        runTest(dispatcher) {
            val children = ChildrenDouble()
            children.add = Result.success(ChildLoginReply(childLogin = ChildLogin("Budi", "AGXAZ5", "4821", "")))
            val page =
                StudentsPage(
                    organization = MitraRef("Keluarga Rina", "KELPRA"),
                    seats = StudentSeats(used = 0, limit = 2),
                    familyCode = "AGXAZ5",
                )
            val students = StudentsDouble(Result.success(page))
            val handle =
                SavedStateHandle(
                    mapOf(GateChildrenViewModel.ARG_CODE to "KELPRA", GateChildrenViewModel.ARG_GUEST to true),
                )
            val vm = GateChildrenViewModel(handle, children, students)
            dispatcher.scheduler.advanceUntilIdle()

            // T-061: a keluarga counts Akun, Data keluarga, and Tambah anak.
            assertEquals(3, vm.uiState.value.steps.children)
            assertEquals(3, vm.uiState.value.steps.total)
            assertEquals(0 to 2, vm.uiState.value.seatsUsed)
            assertEquals("AGXAZ5", vm.uiState.value.familyCode)

            students.page = Result.success(page.copy(seats = StudentSeats(used = 1, limit = 2)))
            vm.onName("Budi")
            vm.onLevel("sd")
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            // The seats are read again after a child is added.
            assertEquals(1 to 2, vm.uiState.value.seatsUsed)
            assertEquals(2, students.loads)
        }

    @Test
    fun tambahAnakWithoutTheAnakPageShowsNoSeats() =
        runTest(dispatcher) {
            val handle = SavedStateHandle(mapOf(GateChildrenViewModel.ARG_CODE to "KELPRA"))
            val vm = GateChildrenViewModel(handle, ChildrenDouble(), StudentsDouble(Result.failure(IOException())))
            dispatcher.scheduler.advanceUntilIdle()

            assertNull(vm.uiState.value.seatsUsed)
            assertNull(vm.uiState.value.familyCode)
            assertEquals(2, vm.uiState.value.steps.total)
        }

    @Test
    fun theGateStepIsKeptUntilTheMitraIsMade() =
        runTest(dispatcher) {
            progress.save(GateProgress(GateKind.FAMILY, "Keluarga", guest = true))
            val repo = GateDouble(details = Result.success(FAMILY.copy(plans = PLANS.take(1))))
            val vm = details(repo)
            dispatcher.scheduler.advanceUntilIdle()
            // Opening Data dan paket keeps the kind (and the ribbon's label) on this phone.
            assertEquals(GateProgress(GateKind.FAMILY, "Keluarga", guest = true), progress.saved())

            repo.register = Result.failure(IOException())
            vm.onEvent(GateDetailsEvent.Submit)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(GateKind.FAMILY, progress.saved()?.type)

            repo.register = Result.success(CREATED)
            vm.onEvent(GateDetailsEvent.Submit)
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(progress.saved())
        }

    @Test
    fun theKeptGateStepReadsBackAndClears() {
        val store = GateProgressPrefs(MemoryStore())
        assertNull(store.saved())
        store.save(GateProgress("guru", "Guru | Les", guest = false))
        assertEquals(GateProgress("guru", "Guru | Les", guest = false), store.saved())
        store.clear()
        assertNull(store.saved())
    }

    @Test
    fun hubungiTimSendsTheFormAndShowsTheServersThanks() =
        runTest(dispatcher) {
            val repo = GateDouble()
            val vm = contact(repo)
            // The NPSN field shows once the kinds are read from the server.
            dispatcher.scheduler.advanceUntilIdle()
            vm.onChange(ContactField.Organization, "SMA Negeri 1 Bandung")
            vm.onChange(ContactField.Registry, "20219001")
            vm.onChange(ContactField.Contact, "Bu Sari")
            vm.onChange(ContactField.WhatsApp, "0812-3456-7890")
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(
                TeamContactForm("SMA Negeri 1 Bandung", "sekolah", "20219001", "Bu Sari", "0812-3456-7890"),
                repo.contacted,
            )
            assertEquals("Terima kasih. Tim Gotest akan menghubungi Anda lewat WhatsApp.", vm.uiState.value.sent)
            assertEquals("6281234567890", vm.uiState.value.teamWhatsapp)
        }

    @Test
    fun hubungiTimShowsA422UnderItsFieldAndA429ForTheWholeForm() =
        runTest(dispatcher) {
            val repo = GateDouble(contact = Result.failure(refused("whatsapp", "Isi nomor WhatsApp.")))
            val vm = contact(repo)
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("Isi nomor WhatsApp.", vm.uiState.value.error(ContactField.WhatsApp))

            repo.contact = Result.failure(refused("npsn", "NPSN terdiri dari 8 angka."))
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("NPSN terdiri dari 8 angka.", vm.uiState.value.error(ContactField.Registry))

            val tooMany =
                "Terlalu banyak permintaan dari jaringan ini. Coba lagi nanti, atau hubungi tim Gotest lewat WhatsApp."
            repo.contact = Result.failure(ApiError(429, tooMany, "too_many_requests"))
            vm.submit()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(tooMany, vm.uiState.value.problem.form)
            assertNull(vm.uiState.value.sent)
        }

    @Test
    fun hubungiTimReadsTheKindsNpsnOrNibFromTheServer() =
        runTest(dispatcher) {
            val vm = contact(GateDouble())
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(GateRegistry("npsn", "NPSN", 8, true), vm.uiState.value.registry)

            val failed = contact(GateDouble(options = Result.failure(ApiError(500, "x", "server_error"))))
            dispatcher.scheduler.advanceUntilIdle()
            assertNull(failed.uiState.value.registry)
        }

    private fun contact(repo: GateDouble) =
        GateContactViewModel(
            SavedStateHandle(
                mapOf(GateContactViewModel.ARG_TYPE to "sekolah", GateContactViewModel.ARG_WHATSAPP to "6281234567890"),
            ),
            repo,
        )

    private class GateDouble(
        var options: Result<GateOptions> = Result.success(OPTIONS),
        var details: Result<GateDetails> = Result.success(FAMILY),
        created: GateCreated = CREATED,
        var contact: Result<String> = Result.success("Terima kasih. Tim Gotest akan menghubungi Anda lewat WhatsApp."),
    ) : MitraGateRepository {
        var register: Result<GateCreated> = Result.success(created)
        var registered: GateRegistration? = null
        var contacted: TeamContactForm? = null

        override suspend fun options() = options

        override suspend fun details(type: String) = details

        override suspend fun register(form: GateRegistration): Result<GateCreated> {
            registered = form
            return register
        }

        override suspend fun contactTeam(form: TeamContactForm): Result<String> {
            contacted = form
            return contact
        }
    }

    private class MemoryStore : KeyValueStore {
        private val values = mutableMapOf<String, String>()

        override fun getString(key: String): String? = values[key]

        override fun putString(
            key: String,
            value: String,
        ) {
            values[key] = value
        }

        override fun remove(key: String) {
            values.remove(key)
        }
    }

    private class PlainCipher : TokenCipher {
        override fun encrypt(plain: String): String = plain

        override fun decrypt(encrypted: String): String = encrypted
    }

    private companion object {
        val CREATED = GateCreated(GateOrganization("keluarga-putri-ab12", "Keluarga Putri", GateKind.FAMILY), "anak")

        val OPTIONS =
            GateOptions(
                kinds =
                    listOf(
                        GateKind(GateKind.FAMILY, "Keluarga", GateKind.MODE_SELF),
                        GateKind("guru", "Guru les / Tutor", GateKind.MODE_TEAM),
                        GateKind("sekolah", "Sekolah", GateKind.MODE_TEAM, GateRegistry("npsn", "NPSN", 8, true)),
                        GateKind("bimbel", "Bimbel", GateKind.MODE_TEAM),
                    ),
                teamWhatsapp = "6281234567890",
            )

        val PLANS = listOf(GatePlan(7, "Keluarga Kecil", 2, 2), GatePlan(8, "Keluarga Besar", 2, 10))

        val FAMILY =
            GateDetails(
                type = GateKind.FAMILY,
                typeLabel = "Mitra Keluarga",
                defaultName = "Keluarga Rina",
                plans = PLANS,
                trialDays = 90,
            )
    }
}
