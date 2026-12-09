package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.AiBackground
import com.gotest.app.feature.mitra.domain.AiBackgroundRun
import com.gotest.app.feature.mitra.domain.AiCredit
import com.gotest.app.feature.mitra.domain.AiCreditChecker
import com.gotest.app.feature.mitra.domain.AiCreditModel
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiForm
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiPool
import com.gotest.app.feature.mitra.ui.bank.AiRunner
import com.gotest.app.feature.mitra.ui.bank.AiViewModel
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Buat cepat and Buat di latar belakang (keputusan Ardy 9 Desember 2026): the way chosen by the count, the request
 * body, a group asked again after `busy`, the drafts kept when a group fails, and a background generation asked every
 * 5 seconds only while the screen is shown, until it is done.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AiRunModesTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun vm(
        ai: AiDouble,
        vararg args: Pair<String, Any?>,
    ) = AiViewModel(
        SavedStateHandle(mapOf("code" to CODE, *args)),
        ai,
        LibraryDouble(),
        BankDouble(),
        EditorDouble(),
        NoFiles,
    )

    @Test
    fun moreThanTenQuestionsAreMadeInTheBackgroundUnlessChosen() {
        assertEquals(AiGeneration.MODE_QUICK, AiForm(count = "10").runModeOf())
        assertEquals(AiGeneration.MODE_BACKGROUND, AiForm(count = "11").runModeOf())
        assertEquals(AiGeneration.MODE_QUICK, AiForm(count = "25", runMode = AiGeneration.MODE_QUICK).runModeOf())
        assertEquals(
            AiGeneration.MODE_BACKGROUND,
            AiForm(count = "3", runMode = AiGeneration.MODE_BACKGROUND).runModeOf(),
        )
    }

    @Test
    fun theBodySendsTheWayAndTheQualityCheck() {
        val options = PAGE.ai
        val credit = AiForm(topic = "Pecahan", count = "20", creditCheck = true).body(options)
        assertEquals(JsonPrimitive("latar"), credit["run_mode"])
        assertEquals(JsonPrimitive(true), credit["periksa"])
        val quick = AiForm(topic = "Pecahan", count = "5", creditCheck = false).body(options)
        assertEquals(JsonPrimitive("cepat"), quick["run_mode"])
        assertEquals(JsonPrimitive(false), quick["periksa"])
    }

    @Test
    fun failuresThatMayPassWaitBeforeAskingAgain() {
        assertEquals(15, AiRunner.passingWait(ApiError(422, "Kelompok sebelumnya masih dibuat.", "busy")))
        assertEquals(20, AiRunner.passingWait(ApiError(429, "Terlalu sering.", null)))
        assertEquals(5, AiRunner.passingWait(ApiError(503, "Gangguan.", null)))
        assertEquals(5, AiRunner.passingWait(IOException()))
        assertNull(AiRunner.passingWait(ApiError(422, "Penyedia meminta menunggu.", "wait")))
        assertNull(AiRunner.passingWait(ApiError(422, "Sisa jatah hari ini 3 soal.", null)))
    }

    @Test
    fun aBusyGroupIsAskedAgainAfterFifteenSeconds() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(PAGE))
            ai.start = Result.success(RUNNING)
            ai.proceedQueue += Result.failure(ApiError(422, BUSY, "busy"))
            ai.proceedQueue += Result.success(DONE)
            val vm = vm(ai)
            idle()
            vm.settings { it.copy(form = it.form.copy(topic = "Tata surya", count = "2")) }
            vm.generate()
            idle()
            assertEquals(2, ai.proceeds.size)
            assertTrue(vm.runner.state.value.retried)
            assertNull(vm.work.value.error)
            assertEquals(
                AiGeneration.STATUS_DONE,
                vm.work.value.generation
                    ?.status,
            )
            assertEquals(
                2,
                vm.work.value.generation
                    ?.items
                    ?.size,
            )
        }

    @Test
    fun theDraftsMadeStayWhenAGroupKeepsFailing() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(PAGE))
            ai.start = Result.success(RUNNING)
            ai.proceed = Result.failure(ApiError(422, BUSY, "busy"))
            val vm = vm(ai)
            idle()
            vm.settings { it.copy(form = it.form.copy(topic = "Tata surya", count = "2")) }
            vm.generate()
            idle()
            assertEquals(3, ai.proceeds.size)
            assertEquals(BUSY, vm.work.value.error)
            assertEquals(
                listOf(DRAFT),
                vm.work.value.generation
                    ?.items,
            )
            assertFalse(vm.runner.state.value.running)
        }

    @Test
    fun aProviderThatAsksToWaitShowsItsSentenceWithoutAskingAgain() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(PAGE))
            ai.start = Result.success(RUNNING)
            ai.proceed = Result.failure(ApiError(422, "Penyedia meminta menunggu. Lanjutkan setelah 40 detik.", "wait"))
            val vm = vm(ai)
            idle()
            vm.settings { it.copy(form = it.form.copy(topic = "Tata surya", count = "2")) }
            vm.generate()
            idle()
            assertEquals(1, ai.proceeds.size)
            assertEquals("Penyedia meminta menunggu. Lanjutkan setelah 40 detik.", vm.work.value.error)
        }

    @Test
    fun aBackgroundGenerationIsAskedUntilDoneOnlyWhileTheScreenIsShown() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(PAGE))
            ai.start = Result.success(BACKGROUND)
            ai.statuses += Result.success(BACKGROUND.copy(produced = 10, remaining = 10))
            ai.statuses +=
                Result.success(BACKGROUND.copy(status = "done", produced = 20, remaining = 0, items = listOf(DRAFT)))
            val vm = vm(ai)
            idle()
            vm.follower.setShown(true)
            vm.settings { it.copy(form = it.form.copy(topic = "Tata surya", count = "20")) }
            vm.generate()
            dispatcher.scheduler.runCurrent()
            val body = ai.starts.single()
            assertEquals(JsonPrimitive("latar"), body["run_mode"])
            assertNull(body["step"])
            assertTrue(
                vm.work.value.generation!!
                    .inBackground,
            )
            // The answer of the start is fresh: the first question waits 5 seconds.
            assertEquals(0, ai.statusReads)
            dispatcher.scheduler.advanceTimeBy(5_001)
            assertEquals(1, ai.statusReads)
            assertTrue(vm.runner.state.value.watching)
            assertTrue(vm.runner.state.value.running)
            assertEquals(10, vm.runner.state.value.produced)
            dispatcher.scheduler.advanceTimeBy(5_001)
            assertEquals(2, ai.statusReads)
            idle()
            assertTrue(ai.proceeds.isEmpty())
            assertEquals(
                AiGeneration.STATUS_DONE,
                vm.work.value.generation
                    ?.status,
            )
            assertEquals(
                listOf(DRAFT),
                vm.work.value.generation
                    ?.items,
            )
            assertFalse(vm.runner.state.value.running)

            // Done: asking stopped, even when the screen shows again.
            ai.statuses += Result.success(BACKGROUND)
            vm.follower.setShown(false)
            vm.follower.setShown(true)
            idle()
            assertEquals(2, ai.statusReads)
        }

    @Test
    fun leavingTheScreenStopsTheAskingAndComingBackAsksAtOnce() =
        runTest(dispatcher) {
            val ai = AiDouble(page = Result.success(PAGE))
            ai.statuses += Result.success(BACKGROUND)
            val vm = vm(ai, AiViewModel.KEY_GENERATION to BACKGROUND.id)
            vm.follower.setShown(true)
            dispatcher.scheduler.runCurrent()
            dispatcher.scheduler.advanceTimeBy(1_000)
            assertEquals(1, ai.statusReads)
            assertEquals(
                BACKGROUND.id,
                vm.work.value.generation
                    ?.id,
            )
            vm.follower.setShown(false)
            dispatcher.scheduler.advanceTimeBy(60_000)
            assertEquals(1, ai.statusReads)

            ai.statuses += Result.success(BACKGROUND.copy(status = "done", produced = 20, remaining = 0))
            vm.follower.setShown(true)
            idle()
            assertEquals(2, ai.statusReads)
            assertEquals(
                AiGeneration.STATUS_DONE,
                vm.work.value.generation
                    ?.status,
            )
        }

    @Test
    fun aGenerationStillMadeInTheBackgroundHereBlocksANewOne() =
        runTest(dispatcher) {
            val running = AiBackgroundRun(55, "running", "https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/55")
            val page = PAGE.copy(ai = PAGE.ai.copy(background = AiBackground(running)))
            val ai = AiDouble(page = Result.success(page))
            val vm = vm(ai)
            idle()
            assertEquals(
                running,
                vm.state.value.page
                    ?.runningInBackground,
            )
            // Not opened by itself: the screen shows it with Lihat.
            assertEquals(0, ai.statusReads)
            assertNull(vm.work.value.generation)
        }

    private companion object {
        const val CODE = "SMANUS"
        const val BUSY = "Kelompok sebelumnya masih dibuat. Tunggu sebentar."
        val PAGE =
            AiPage(
                MitraRef("SMA Nusantara", CODE),
                AiOptions(
                    credit =
                        AiCredit(
                            available = true,
                            models = listOf(AiCreditModel("google", "flash", perQuestion = 50)),
                            pools = listOf(AiPool("mitra", "Kredit Mitra", 120_000)),
                            checker = AiCreditChecker(available = true),
                        ),
                    maxPerRequest = 30,
                ),
                remainingSlots = 30,
            )
        val DRAFT = AiDraft(id = 3, passed = true)
        val RUNNING =
            AiGeneration(id = 9, status = "running", requested = 2, produced = 1, remaining = 1, items = listOf(DRAFT))
        val DONE =
            AiGeneration(
                id = 9,
                status = AiGeneration.STATUS_DONE,
                requested = 2,
                produced = 2,
                items = listOf(DRAFT, DRAFT.copy(id = 4)),
            )
        val BACKGROUND =
            AiGeneration(
                id = 12,
                status = "running",
                requested = 20,
                remaining = 20,
                mode = AiGeneration.MODE_BACKGROUND,
                statusUrl = "https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/12",
            )
    }
}
