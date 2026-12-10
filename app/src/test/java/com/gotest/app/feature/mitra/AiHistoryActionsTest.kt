package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraAiHistoryRepository
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiHistoryCleared
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiHistoryRemoved
import com.gotest.app.feature.mitra.domain.AiHistoryRow
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import com.gotest.app.feature.mitra.navigation.resumeDestination
import com.gotest.app.feature.mitra.ui.bank.AiHistoryDialog
import com.gotest.app.feature.mitra.ui.bank.AiHistoryViewModel
import com.gotest.app.feature.mitra.ui.bank.AiViewModel
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.navigation.MitraAiDestination
import com.gotest.app.navigation.MitraAiHistoryDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Lanjutkan, Hapus, and Hapus yang sudah selesai of the Riwayat Buat dengan AI (T-069, DEC-191; AiHistoryActionsTest on
 * the web): the new fields, the addresses and methods, the server's sentence after each, a refusal read again, and
 * Lanjutkan of a quick generation opening its review that goes on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AiHistoryActionsTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        server.start()
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        server.close()
        Dispatchers.resetMain()
    }

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun repository(): ApiMitraAiHistoryRepository {
        val retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
        return ApiMitraAiHistoryRepository(retrofit, json)
    }

    private fun reply(
        code: Int,
        body: String,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .headers(Headers.headersOf("Content-Type", "application/json"))
            .body(body)
            .build(),
    )

    /** The method and path of the next request. */
    private fun sent(): String {
        val request = server.takeRequest()
        return "${request.method} ${request.url.encodedPath}"
    }

    @Test
    fun theListReadsLanjutkanHapusAndHapusYangSudahSelesai() {
        val page = json.decodeFromString<AiHistoryPage>(LIST)
        val stopped = page.items.single()
        assertEquals(5, stopped.remaining)
        assertTrue(stopped.resumable)
        assertTrue(stopped.deletable)
        assertEquals("https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/riwayat/4/lanjutkan", stopped.resumeUrl)
        assertEquals(2, page.clearable)
        assertTrue(page.canClear)

        val running = page.running.single()
        assertFalse(running.resumable)
        assertFalse(running.deletable)
        // An older server without the fields: no button.
        val old = json.decodeFromString<AiHistoryPage>("""{"running":[],"items":[{"id":1}]}""")
        assertFalse(old.items.single().resumable || old.items.single().deletable || old.canClear)
        assertFalse(stopped.copy(resumeUrl = null).resumable)
        assertFalse(page.copy(clearable = 0).canClear)
    }

    @Test
    fun eachActionGoesToItsAddressWithItsMethodAndReadsTheAnswer() =
        runTest(dispatcher) {
            val api = repository()
            reply(200, """{"id":4,"status":"running","mode":"latar","remaining":5,"requested":10}""")
            val resumed = api.resume("SMANUS", AiTarget.Bank, 4).getOrThrow()
            assertEquals("POST /api/v1/mitra/SMANUS/bank-soal/ai/riwayat/4/lanjutkan", sent())
            assertEquals(AiGeneration.MODE_BACKGROUND, resumed.mode)

            reply(200, """{"message":"Riwayat dihapus. 4 draf ikut terhapus.","removedDrafts":4}""")
            val removed = api.delete("SMANUS", AiTarget.Paper(31), 4).getOrThrow()
            assertEquals("DELETE /api/v1/mitra/SMANUS/ujian/31/ai/riwayat/4", sent())
            assertEquals(AiHistoryRemoved("Riwayat dihapus. 4 draf ikut terhapus.", 4), removed)

            reply(200, """{"message":"2 riwayat dihapus.","deleted":2}""")
            val cleared = api.clear("SMANUS", AiTarget.Bank).getOrThrow()
            assertEquals("DELETE /api/v1/mitra/SMANUS/bank-soal/ai/riwayat", sent())
            assertEquals(AiHistoryCleared("2 riwayat dihapus.", 2), cleared)

            reply(422, """{"message":"Riwayat sedang diproses. Coba lagi sebentar.","remaining":5,"code":"busy"}""")
            val busy = api.resume("SMANUS", AiTarget.Paper(31), 4).exceptionOrNull() as ApiError
            assertEquals("POST /api/v1/mitra/SMANUS/ujian/31/ai/riwayat/4/lanjutkan", sent())
            assertEquals(422, busy.status)
            assertEquals("busy", busy.code)
        }

    @Test
    fun lanjutkanInTheBackgroundReadsTheListAgainAndAQuickOneOpensItsReview() =
        runTest(dispatcher) {
            val double = ActionsDouble()
            val vm = AiHistoryViewModel(SavedStateHandle(mapOf("code" to "SMANUS", "paperId" to 31L)), double)
            idle()
            double.resumed =
                Result.success(AiGeneration(id = 4, status = "running", mode = AiGeneration.MODE_BACKGROUND))
            vm.resume(STOPPED)
            idle()
            assertEquals(listOf("resume 4"), double.writes)
            assertEquals(2, double.reads)
            assertFalse(vm.state.value.busy)

            double.resumed = Result.success(AiGeneration(id = 4, status = "paused", mode = AiGeneration.MODE_QUICK))
            vm.resume(STOPPED)
            idle()
            assertEquals(PortalEffect.OpenItem(4), vm.effects.first())
            assertEquals(3, double.reads)

            // No button, no request.
            vm.resume(STOPPED.copy(canResume = false))
            idle()
            assertEquals(2, double.writes.size)
        }

    @Test
    fun aSecondTapWhileLanjutkanIsOnItsWaySendsNothing() =
        runTest(dispatcher) {
            val double = ActionsDouble()
            val vm = AiHistoryViewModel(SavedStateHandle(mapOf("code" to "SMANUS")), double)
            idle()
            double.resumed = Result.success(AiGeneration(id = 4, mode = AiGeneration.MODE_BACKGROUND))
            vm.resume(STOPPED)
            vm.resume(STOPPED)
            assertTrue(vm.state.value.busy)
            idle()
            assertEquals(listOf("resume 4"), double.writes)
        }

    @Test
    fun hapusAndHapusYangSudahSelesaiShowTheServersSentenceAndReadTheListAgain() =
        runTest(dispatcher) {
            val double = ActionsDouble()
            val vm = AiHistoryViewModel(SavedStateHandle(mapOf("code" to "SMANUS")), double)
            idle()
            vm.delete()
            idle()
            assertTrue(double.writes.isEmpty())

            vm.open(AiHistoryDialog.Delete(STOPPED))
            vm.delete()
            idle()
            assertEquals(listOf("delete 4"), double.writes)
            assertEquals(PortalEffect.Message("Riwayat dihapus. 4 draf ikut terhapus."), vm.effects.first())
            assertNull(vm.state.value.dialog)
            assertEquals(2, double.reads)

            vm.open(AiHistoryDialog.Clear(2))
            vm.clear()
            idle()
            assertEquals("clear", double.writes.last())
            assertEquals(PortalEffect.Message("2 riwayat dihapus."), vm.effects.first())
            assertEquals(3, double.reads)
        }

    @Test
    fun aRefusalShowsTheServersSentenceAndReadsTheListAgain() =
        runTest(dispatcher) {
            val double = ActionsDouble()
            val vm = AiHistoryViewModel(SavedStateHandle(mapOf("code" to "SMANUS")), double)
            idle()
            double.removed = Result.failure(ApiError(404, "Data tidak ditemukan.", null))
            vm.open(AiHistoryDialog.Delete(STOPPED))
            vm.delete()
            idle()
            assertEquals(PortalEffect.Message("Data tidak ditemukan."), vm.effects.first())
            assertNull(vm.state.value.dialog)
            assertEquals(2, double.reads)

            double.removed = Result.failure(ApiError(422, STILL_RUNNING, null))
            vm.open(AiHistoryDialog.Delete(STOPPED))
            vm.delete()
            idle()
            assertEquals(PortalEffect.Message(STILL_RUNNING), vm.effects.first())

            double.resumed = Result.failure(ApiError(422, BUSY, "busy"))
            vm.resume(STOPPED)
            idle()
            assertEquals(PortalEffect.Message(BUSY), vm.effects.first())
            assertEquals(4, double.reads)
            assertFalse(vm.state.value.busy)
        }

    @Test
    fun aQuickGenerationOpenedToGoOnMakesItsNextGroupsWithItsOwnKey() =
        runTest(dispatcher) {
            assertEquals(
                MitraAiDestination("SMANUS", family = true, paperId = 31, generation = 4, resume = true),
                resumeDestination(MitraAiHistoryDestination("SMANUS", family = true, paperId = 31), 4),
            )
            val ai = AiDouble(page = Result.success(AI_PAGE))
            ai.statuses += Result.success(AiGeneration(id = 4, status = "running", requested = 10, remaining = 5))
            ai.proceedQueue += Result.success(AiGeneration(id = 4, status = AiGeneration.STATUS_DONE, requested = 10))
            val state = SavedStateHandle(mapOf("code" to "SMANUS", "generation" to 4L, "resume" to true))
            val vm = AiViewModel(state, ai, LibraryDouble(), BankDouble(), EditorDouble(), NoFiles)
            idle()
            assertEquals(1, ai.statusReads)
            // No credential_id: the server uses the key the generation started with.
            assertEquals(listOf(buildJsonObject { put("step", true) }), ai.proceeds)
            assertEquals(
                AiGeneration.STATUS_DONE,
                vm.work.value.generation
                    ?.status,
            )
            assertEquals(false, state.get<Boolean>(AiViewModel.KEY_RESUME))
        }

    private class ActionsDouble : MitraAiHistoryRepository {
        var reads = 0
        val writes = mutableListOf<String>()
        var resumed: Result<AiGeneration> = Result.success(AiGeneration(id = 4))
        var removed: Result<AiHistoryRemoved> =
            Result.success(AiHistoryRemoved("Riwayat dihapus. 4 draf ikut terhapus.", 4))

        override suspend fun history(
            code: String,
            target: AiTarget,
            page: Int,
        ): Result<AiHistoryPage> {
            reads++
            return Result.success(AiHistoryPage(items = listOf(STOPPED), clearable = 2, clearUrl = CLEAR_URL))
        }

        override suspend fun resume(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiGeneration> {
            writes += "resume $generation"
            return resumed
        }

        override suspend fun delete(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiHistoryRemoved> {
            writes += "delete $generation"
            return removed
        }

        override suspend fun clear(
            code: String,
            target: AiTarget,
        ): Result<AiHistoryCleared> {
            writes += "clear"
            return Result.success(AiHistoryCleared("2 riwayat dihapus.", 2))
        }
    }

    private companion object {
        const val CLEAR_URL = "https://gotest.id/c"
        const val BUSY = "Riwayat sedang diproses. Coba lagi sebentar."
        const val STILL_RUNNING = "Pembuatan ini masih berjalan. Tunggu sampai selesai atau berhenti."

        val AI_PAGE = AiPage(MitraRef("SMA Nusantara", "SMANUS"), AiOptions(maxPerRequest = 30), remainingSlots = 30)

        val STOPPED =
            AiHistoryRow(
                id = 4,
                state = AiHistoryRow.STATE_STOPPED,
                pending = 4,
                remaining = 5,
                canResume = true,
                canDelete = true,
                resumeUrl = "https://gotest.id/r",
                deleteUrl = "https://gotest.id/d",
            )

        val LIST =
            """
            {"running":[{"id":5,"mode":"latar","state":"berjalan","requested":20,"produced":5,"remaining":15,
            "canResume":false,"canDelete":false,
            "resumeUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/riwayat/5/lanjutkan",
            "deleteUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/riwayat/5"}],
            "items":[{"id":4,"mode":"cepat","state":"berhenti","stateText":"Berhenti, 5 dari 10 soal jadi",
            "requested":10,"produced":5,"pending":0,"remaining":5,"canResume":true,"canDelete":true,
            "resumeUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/riwayat/4/lanjutkan",
            "deleteUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/riwayat/4"}],
            "page":{"current":1,"last":1,"total":2},"clearable":2,
            "clearUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/riwayat"}
            """.trimIndent()
    }
}
