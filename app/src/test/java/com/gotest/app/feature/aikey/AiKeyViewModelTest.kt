package com.gotest.app.feature.aikey

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.aikey.domain.AiKeyScope
import com.gotest.app.feature.aikey.ui.AiKeyBalanceState
import com.gotest.app.feature.aikey.ui.AiKeyDialog
import com.gotest.app.feature.aikey.ui.AiKeyViewModel
import com.gotest.app.feature.mitra.ui.people.PortalEffect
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

/** Kunci AI (Ardy, 12 Desember 2026): Simpan forgets the key, a refusal shows under it, Hapus, and Cek saldo. */
@OptIn(ExperimentalCoroutinesApi::class)
class AiKeyViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        repo: AiKeyDouble,
        code: String? = null,
    ): AiKeyViewModel {
        val handle = SavedStateHandle(code?.let { mapOf(AiKeyViewModel.ARG_CODE to it) } ?: emptyMap())
        return AiKeyViewModel(handle, repo).also { dispatcher.scheduler.advanceUntilIdle() }
    }

    @Test
    fun anEmptyCodeIsTheAccountAndACodeIsThatMitra() {
        assertEquals(AiKeyScope.Self, viewModel(AiKeyDouble()).scope)
        val repo = AiKeyDouble()
        assertEquals(AiKeyScope.Mitra("SMANUS"), viewModel(repo, "SMANUS").scope)
        assertEquals(listOf<AiKeyScope>(AiKeyScope.Mitra("SMANUS")), repo.scopes)
    }

    @Test
    fun aSavedKeyIsForgottenAndTheCardLoadsAgain() =
        runTest(dispatcher) {
            val repo = AiKeyDouble()
            val vm = viewModel(repo)
            vm.chooseProvider("openai")
            vm.editSecret("  sk-proj-1234567890  ")

            vm.save()
            assertEquals("", vm.form.value.secret)
            assertTrue(vm.form.value.saving)
            dispatcher.scheduler.advanceUntilIdle()

            assertEquals(listOf("openai" to "sk-proj-1234567890"), repo.saved)
            assertEquals("", vm.form.value.secret)
            assertFalse(vm.form.value.saving)
            assertEquals(2, repo.cardLoads)
            assertEquals(PortalEffect.Message("Kunci tersimpan."), vm.effects.first())
        }

    @Test
    fun theFirstProviderIsUsedUntilAnotherIsChosen() =
        runTest(dispatcher) {
            val repo = AiKeyDouble()
            val vm = viewModel(repo)
            vm.editSecret("sk-1")

            vm.save()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals("google", repo.saved.single().first)
        }

    @Test
    fun aRefusedKeyShowsTheServerSentenceUnderTheFieldAndIsNotKept() =
        runTest(dispatcher) {
            val message = "Kunci ditolak penyedia. Periksa lagi kuncinya."
            val refusal = ApiError(422, message, "validation", mapOf("secret" to listOf(message)))
            val repo = AiKeyDouble(saveResult = Result.failure(refusal))
            val vm = viewModel(repo)
            vm.editSecret("salah-123")

            vm.save()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(message, vm.state.value.error("secret"))
            assertEquals("", vm.form.value.secret)
            assertFalse(vm.form.value.saving)
            assertEquals(1, repo.cardLoads)

            vm.editSecret("s")
            assertNull(vm.state.value.error("secret"))
        }

    @Test
    fun aBlankKeyIsNotSent() =
        runTest(dispatcher) {
            val repo = AiKeyDouble()
            val vm = viewModel(repo)
            vm.editSecret("   ")

            vm.save()
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(repo.saved.isEmpty())
        }

    @Test
    fun deleteAsksFirstThenRemovesTheKeyAndLoadsAgain() =
        runTest(dispatcher) {
            val repo = AiKeyDouble()
            val vm = viewModel(repo)
            vm.confirmDelete()
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(repo.deleted.isEmpty())

            vm.open(AiKeyDialog.Delete(AiKeyDouble.KEY))
            vm.confirmDelete()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf(AiKeyDouble.KEY.id), repo.deleted)
            assertNull(vm.state.value.dialog)
            assertEquals(2, repo.cardLoads)
        }

    @Test
    fun balanceIsAskedOnlyForAKeyWhoseProviderTellsIt() =
        runTest(dispatcher) {
            val repo = AiKeyDouble()
            val vm = viewModel(repo)

            vm.checkBalance(AiKeyDouble.NO_BALANCE.id)
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(repo.balances.isEmpty())
            assertNull(vm.balances.value[AiKeyDouble.NO_BALANCE.id])

            vm.checkBalance(AiKeyDouble.KEY.id)
            assertEquals(AiKeyBalanceState.Loading, vm.balances.value[AiKeyDouble.KEY.id])
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf(AiKeyDouble.KEY.id), repo.balances)
            val shown = vm.balances.value[AiKeyDouble.KEY.id] as AiKeyBalanceState.Shown
            assertEquals(16.5, shown.balance.remaining)
        }

    @Test
    fun aProviderErrorOnTheBalanceShowsTheServerSentence() =
        runTest(dispatcher) {
            val refusal = ApiError(422, "Penyedia tidak menjawab.", "provider_error")
            val vm = viewModel(AiKeyDouble(balanceResult = Result.failure(refusal)))

            vm.checkBalance(AiKeyDouble.KEY.id)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(
                AiKeyBalanceState.Failed("Penyedia tidak menjawab."),
                vm.balances.value[AiKeyDouble.KEY.id],
            )
        }

    @Test
    fun retestShowsTheServerSentenceAndLoadsAgain() =
        runTest(dispatcher) {
            val repo = AiKeyDouble()
            val vm = viewModel(repo)

            vm.test(AiKeyDouble.KEY.id)
            assertEquals(AiKeyDouble.KEY.id, vm.form.value.testing)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf(AiKeyDouble.KEY.id), repo.tested)
            assertNull(vm.form.value.testing)
            assertEquals(PortalEffect.Message("Kunci berhasil diuji."), vm.effects.first())
            assertEquals(2, repo.cardLoads)
        }

    @Test
    fun aClosedCardHasNoProviderToSaveWith() =
        runTest(dispatcher) {
            val repo = AiKeyDouble(card = Result.success(AiKeyCard(available = false)))
            val vm = viewModel(repo)
            vm.editSecret("sk-1")

            vm.save()
            dispatcher.scheduler.advanceUntilIdle()
            assertFalse(checkNotNull(vm.state.value.page).available)
            assertTrue(repo.saved.isEmpty())
        }

    @Test
    fun aPlanWithoutAiShowsTheServerSentence() =
        runTest(dispatcher) {
            val refusal = ApiError(403, "Paket belum termasuk AI.", "feature_not_in_plan")
            val vm = viewModel(AiKeyDouble(card = Result.failure(refusal)), "SMANUS")

            assertEquals("Paket belum termasuk AI.", vm.state.value.unavailable)
        }
}
