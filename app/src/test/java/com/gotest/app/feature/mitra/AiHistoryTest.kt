package com.gotest.app.feature.mitra

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraAiHistoryRepository
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiHistoryCleared
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiHistoryPaging
import com.gotest.app.feature.mitra.domain.AiHistoryRemoved
import com.gotest.app.feature.mitra.domain.AiHistoryRow
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import com.gotest.app.feature.mitra.navigation.historyRowDestination
import com.gotest.app.feature.mitra.ui.bank.AiHistoryViewModel
import com.gotest.app.feature.notice.domain.NoticePage
import com.gotest.app.navigation.MitraAiDestination
import com.gotest.app.navigation.MitraAiHistoryDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
 * Riwayat Buat dengan AI (Ardy, 9 Desember 2026): the shape AiHistory::list gives the app (AiHistoryTest on the web),
 * the screen's pages and its asking every 5 seconds while something is still made, and where a row leads.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AiHistoryTest {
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

    private fun path(): String {
        val url = server.takeRequest().url
        return url.encodedPath + (url.encodedQuery?.let { "?$it" } ?: "")
    }

    @Test
    fun theListReadsRunningItemsThePageAndARowWithoutAnAddress() =
        runTest(dispatcher) {
            reply(200, HISTORY)
            val page = repository().history("SMANUS", AiTarget.Bank, 2).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/ai/riwayat?halaman=2", path())

            val running = page.running.single()
            assertTrue(running.following)
            assertTrue(running.showsProgress)
            assertEquals(0.25f, running.share)
            assertEquals("Sedang dibuat, 5 dari 20 soal", running.stateText)

            val (waiting, done) = page.items
            assertEquals("2 draf belum disimpan", waiting.draftsText)
            assertTrue(waiting.opens)
            assertFalse(waiting.showsProgress)
            assertNull(done.viewUrl)
            assertFalse(done.opens)
            assertEquals("Kunci AI tidak bisa dipakai.", done.reason)
            assertNull(done.owner)
            assertEquals(AiHistoryPaging(current = 2, last = 3, total = 45), page.page)
        }

    @Test
    fun aPapersListIsAskedAtItsOwnAddressAndA403IsRefused() =
        runTest(dispatcher) {
            reply(200, """{"running":[],"items":[],"page":{"current":1,"last":1,"total":0}}""")
            val empty = repository().history("SMANUS", AiTarget.Paper(31), 1).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/ujian/31/ai/riwayat?halaman=1", path())
            assertTrue(empty.isEmpty)

            reply(403, """{"message":"Pembuatan soal dengan AI belum tersedia untuk akun Anda."}""")
            val refused = repository().history("SMANUS", AiTarget.Bank, 1).exceptionOrNull() as ApiError
            path()
            assertEquals(403, refused.status)
        }

    @Test
    fun aNoticeAndTheAiOptionsCarryTheAddressOfTheList() {
        val notices =
            json.decodeFromString<NoticePage>(
                """{"data":[{"id":"n1","kind":"ai_generation","generation":{"id":9,"place":"ujian_mitra",
                "organizationCode":"SMANUS","assessmentId":31,"mitraBank":false,
                "statusUrl":"https://gotest.id/api/v1/mitra/SMANUS/ujian/31/ai/9",
                "historyUrl":"https://gotest.id/api/v1/mitra/SMANUS/ujian/31/ai/riwayat"}}],"unread":1}""",
            )
        val generation = checkNotNull(notices.data.single().generation)
        assertTrue(generation.historyInApp)
        assertEquals(31, generation.paperId)
        assertFalse(generation.copy(historyUrl = null).historyInApp)
    }

    @Test
    fun aRowWithAnAddressOpensItsReviewInThePlaceOfTheList() {
        val route = MitraAiHistoryDestination("SMANUS", family = true, paperId = 31)
        assertEquals(
            MitraAiDestination("SMANUS", family = true, paperId = 31, generation = 7),
            historyRowDestination(route, row(7, viewUrl = "https://gotest.id/x")),
        )
        assertNull(historyRowDestination(route, row(8, viewUrl = null)))
        assertEquals(
            MitraAiDestination("SMANUS", generation = 9),
            historyRowDestination(MitraAiHistoryDestination("SMANUS"), row(9, viewUrl = "https://gotest.id/y")),
        )
    }

    @Test
    fun theScreenLoadsTurnsPagesAndAsksAgainOnlyWhileSomethingIsMade() =
        runTest(dispatcher) {
            val double = HistoryDouble()
            double.pages += page(running = listOf(running()), last = 2)
            double.pages += page(running = listOf(running()), last = 2)
            double.pages += page(running = emptyList(), last = 2)
            val vm = AiHistoryViewModel(SavedStateHandle(mapOf("code" to "SMANUS", "paperId" to 31L)), double)
            dispatcher.scheduler.runCurrent()
            assertEquals(listOf(AiTarget.Paper(31) to 1), double.asked)
            vm.setShown(true)
            dispatcher.scheduler.runCurrent()
            assertEquals(2, double.asked.size)

            // Every 5 seconds while one is still made; the third answer has none running, so it stops.
            dispatcher.scheduler.advanceTimeBy(AiHistoryViewModel.REFRESH_MS + 1)
            assertEquals(3, double.asked.size)
            dispatcher.scheduler.advanceTimeBy(AiHistoryViewModel.REFRESH_MS * 4)
            assertEquals(3, double.asked.size)

            vm.goTo(2)
            dispatcher.scheduler.runCurrent()
            assertEquals(AiTarget.Paper(31) to 2, double.asked.last())
            vm.goTo(3)
            dispatcher.scheduler.runCurrent()
            assertEquals(4, double.asked.size)
        }

    @Test
    fun leavingTheScreenStopsAskingAndA403ShowsTheServersSentence() =
        runTest(dispatcher) {
            val double = HistoryDouble()
            repeat(3) { double.pages += page(running = listOf(running())) }
            val vm = AiHistoryViewModel(SavedStateHandle(mapOf("code" to "SMANUS")), double)
            vm.setShown(true)
            dispatcher.scheduler.runCurrent()
            vm.setShown(false)
            dispatcher.scheduler.advanceTimeBy(AiHistoryViewModel.REFRESH_MS * 3)
            assertEquals(listOf(AiTarget.Bank to 1), double.asked)

            val refused = HistoryDouble()
            refused.failure = ApiError(403, "Pembuatan soal dengan AI belum tersedia untuk akun Anda.", null)
            val closed = AiHistoryViewModel(SavedStateHandle(mapOf("code" to "SMANUS")), refused)
            dispatcher.scheduler.runCurrent()
            assertEquals("Pembuatan soal dengan AI belum tersedia untuk akun Anda.", closed.state.value.unavailable)
            assertNull(closed.state.value.page)
        }

    private class HistoryDouble : MitraAiHistoryRepository {
        val pages = ArrayDeque<AiHistoryPage>()
        val asked = mutableListOf<Pair<AiTarget, Int>>()
        var failure: Throwable? = null

        override suspend fun history(
            code: String,
            target: AiTarget,
            page: Int,
        ): Result<AiHistoryPage> {
            asked += target to page
            failure?.let { return Result.failure(it) }
            val next = if (pages.size > 1) pages.removeFirst() else pages.first()
            return Result.success(next.copy(page = next.page.copy(current = page)))
        }

        override suspend fun resume(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiGeneration> = Result.failure(UnsupportedOperationException())

        override suspend fun delete(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiHistoryRemoved> = Result.failure(UnsupportedOperationException())

        override suspend fun clear(
            code: String,
            target: AiTarget,
        ): Result<AiHistoryCleared> = Result.failure(UnsupportedOperationException())
    }

    private companion object {
        fun row(
            id: Long,
            viewUrl: String?,
        ) = AiHistoryRow(id = id, viewUrl = viewUrl)

        fun running() =
            AiHistoryRow(
                id = 1,
                mode = AiGeneration.MODE_BACKGROUND,
                state = AiHistoryRow.STATE_RUNNING,
                viewUrl = "https://gotest.id/x",
            )

        fun page(
            running: List<AiHistoryRow>,
            last: Int = 1,
        ) = AiHistoryPage(running, listOf(row(2, null)), AiHistoryPaging(1, last, 21))

        val HISTORY =
            """
            {"running":[{"id":5,"createdAt":"2026-12-09T15:00:00+07:00","place":"Bank Soal","topic":"Biologi · Sel",
            "mode":"latar","modeLabel":"Di latar belakang","state":"berjalan","stateText":"Sedang dibuat, 5 dari 20 soal",
            "reason":null,"requested":20,"produced":5,"pending":0,"draftsText":null,
            "viewUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/5","owner":null}],
            "items":[{"id":4,"createdAt":"2026-12-09T14:00:00+07:00","place":"Bank Soal","topic":"Bahasa Arab · Mufradat",
            "mode":"cepat","modeLabel":"Buat cepat","state":"selesai","stateText":"Selesai, 3 dari 3 soal jadi",
            "reason":null,"requested":3,"produced":3,"pending":2,"draftsText":"2 draf belum disimpan",
            "viewUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/4","owner":null},
            {"id":3,"createdAt":"2026-12-08T10:00:00+07:00","place":"Bank Soal","topic":"Tanpa topik",
            "mode":"latar","modeLabel":"Di latar belakang","state":"berhenti","stateText":"Berhenti, 0 dari 10 soal jadi",
            "reason":"Kunci AI tidak bisa dipakai.","requested":10,"produced":0,"pending":0,"draftsText":null,
            "viewUrl":null,"owner":null}],
            "page":{"current":2,"last":3,"total":45}}
            """.trimIndent()
    }
}
