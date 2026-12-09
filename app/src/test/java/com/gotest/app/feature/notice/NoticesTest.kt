package com.gotest.app.feature.notice

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraAiRepository
import com.gotest.app.feature.mitra.data.ApiMitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.notice.data.ApiNoticeRepository
import com.gotest.app.feature.notice.domain.Notice
import com.gotest.app.feature.notice.domain.NoticeGeneration
import com.gotest.app.feature.notice.domain.NoticePage
import com.gotest.app.feature.notice.domain.NoticeRepository
import com.gotest.app.feature.notice.ui.NoticeBellViewModel
import com.gotest.app.feature.notice.ui.NoticesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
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
import retrofit2.Retrofit
import java.io.IOException

/**
 * Buat di latar belakang and Pemberitahuan (keputusan Ardy 9 Desember 2026) as MitraAiDrafts::payload, AiRefused::body,
 * AiBackgroundRuns::current and ::present build them, read with the app's Json; and the Pemberitahuan list.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoticesTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var retrofit: Retrofit
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        server.start()
        retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
    }

    @After
    fun tearDown() {
        server.close()
        Dispatchers.resetMain()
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

    @Test
    fun aGenerationCarriesItsWayItsCodeAndWhereItsStateIsRead() =
        runTest {
            reply(200, GENERATION)
            val generation =
                ApiMitraAiRepository(retrofit, json).generation("SMANUS", AiTarget.Bank, 12).getOrThrow()
            assertEquals("/api/v1/mitra/SMANUS/bank-soal/ai/12", server.takeRequest().url.encodedPath)
            assertEquals(AiGeneration.MODE_BACKGROUND, generation.mode)
            assertEquals("rate_limited", generation.code)
            assertEquals("https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/12", generation.statusUrl)
            assertEquals(7L, generation.credentialId)
            assertTrue(generation.inBackground)
            assertFalse(generation.goesOnAtOnce)
            assertTrue(generation.copy(code = "time").goesOnAtOnce)
        }

    @Test
    fun aRefusalCarriesItsMessageRemainingAndCode() =
        runTest {
            reply(
                422,
                """{"message":"Kelompok sebelumnya masih dibuat. Tunggu sebentar.","remaining":null,"code":"busy"}""",
            )
            val busy =
                ApiMitraAiRepository(retrofit, json)
                    .proceed("SMANUS", AiTarget.Paper(801), 12, JsonObject(emptyMap()))
                    .exceptionOrNull() as ApiError
            assertEquals("/api/v1/mitra/SMANUS/ujian/801/ai/12/lanjut", server.takeRequest().url.encodedPath)
            assertEquals(422, busy.status)
            assertEquals("busy", busy.code)
            assertEquals("Kelompok sebelumnya masih dibuat. Tunggu sebentar.", busy.message)

            reply(422, """{"message":"Sisa jatah hari ini 3 soal.","remaining":3,"code":null}""")
            val limit =
                ApiMitraAiRepository(retrofit, json)
                    .start("SMANUS", AiTarget.Bank, JsonObject(emptyMap()))
                    .exceptionOrNull() as ApiError
            assertNull(limit.code)
            assertEquals("3", limit.detail("remaining"))
        }

    @Test
    fun theOptionsCarryTheGenerationStillMadeInTheBackground() =
        runTest {
            reply(200, """{"organization":{"name":"SMA Nusantara","code":"SMANUS"},"ai":{"background":$CURRENT}}""")
            val page = ApiMitraAiRepository(retrofit, json).bankPage("SMANUS").getOrThrow()
            val current = page.ai.background?.current!!
            assertEquals(55L, current.id)
            assertTrue(current.running)

            reply(200, """{"ai":{"background":{"current":null,"notices":[]}},"bank":null}""")
            val sources = ApiMitraBankLibraryRepository(retrofit, json).sources("SMANUS", 801).getOrThrow()
            assertNull(sources.ai?.background?.current)
        }

    @Test
    fun noticesAreReadAndMarkedAsRead() =
        runTest {
            reply(200, NOTICES)
            val page = ApiNoticeRepository(retrofit, json).notices().getOrThrow()
            assertEquals("/api/v1/pemberitahuan", server.takeRequest().url.encodedPath)
            assertEquals(1, page.unread)
            val done = page.data.first()
            assertEquals("20 soal selesai dibuat. Periksa draf.", done.title)
            assertEquals(Notice.STATE_DONE, done.state)
            assertEquals("SMANUS", done.generation?.organizationCode)
            assertEquals(0L, done.generation?.paperId)
            assertTrue(done.generation!!.opensInApp)
            val stopped = page.data[1]
            assertTrue(stopped.stopped)
            assertEquals("Coba lagi nanti.", stopped.body)
            assertEquals(801L, stopped.generation?.paperId)
            assertFalse(page.data[2].generation!!.opensInApp)

            reply(200, """{"ok":true}""")
            ApiNoticeRepository(retrofit, json).markRead("9a1b").getOrThrow()
            val sent = server.takeRequest()
            assertEquals("POST", sent.method)
            assertEquals("/api/v1/pemberitahuan/9a1b/dibaca", sent.url.encodedPath)
        }

    @Test
    fun tappingANoticeMarksItReadAndOpensItsGeneration() =
        runTest(dispatcher) {
            val notices = NoticeDouble()
            val vm = NoticesViewModel(notices)
            vm.refresh()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(
                1,
                vm.state.value.page
                    ?.unread,
            )

            vm.open(UNREAD)
            assertEquals(UNREAD.generation, vm.opens.first())
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf("n1"), notices.read)
            assertEquals(
                0,
                vm.state.value.page
                    ?.unread,
            )
            assertTrue(
                vm.state.value.page!!
                    .data
                    .first()
                    .read,
            )

            // Read already, of the Bank Soal Gotest: nothing to mark, nowhere in the app to go.
            vm.open(READ_GOTEST)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(listOf("n1"), notices.read)
        }

    @Test
    fun theBellKeepsItsNumberWhenAReadFails() =
        runTest(dispatcher) {
            val notices = NoticeDouble()
            val bell = NoticeBellViewModel(notices)
            bell.refresh()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(1, bell.unread.value)
            notices.offline = true
            bell.refresh()
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(1, bell.unread.value)

            val list = NoticesViewModel(notices)
            list.refresh()
            dispatcher.scheduler.advanceUntilIdle()
            assertTrue(list.state.value.failed)
        }

    private class NoticeDouble : NoticeRepository {
        val read = mutableListOf<String>()
        var offline = false

        override suspend fun notices(): Result<NoticePage> =
            if (offline) Result.failure(IOException()) else Result.success(NoticePage(listOf(UNREAD, READ_GOTEST), 1))

        override suspend fun markRead(id: String): Result<Unit> {
            read += id
            return Result.success(Unit)
        }
    }

    private companion object {
        val UNREAD =
            Notice(
                id = "n1",
                kind = Notice.KIND_AI,
                state = Notice.STATE_DONE,
                title = "20 soal selesai dibuat. Periksa draf.",
                generation =
                    NoticeGeneration(
                        9,
                        "ujian_mitra",
                        "SMANUS",
                        null,
                        true,
                        "https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/9",
                    ),
            )
        val READ_GOTEST =
            Notice(
                id = "n2",
                title = "Pembuatan soal berhenti. Belum ada soal yang jadi.",
                read = true,
                generation = NoticeGeneration(4, "bank_soal", null, null, false, null),
            )
        const val CURRENT =
            """{"current":{"id":55,"status":"running",""" +
                """"statusUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/55"},"notices":[]}"""
        const val GENERATION =
            """{"id":12,"status":"paused","progress":"10 dari 20 soal jadi.","requested":20,"produced":10,""" +
                """"batchSize":5,"checking":true,"remaining":10,"message":"Penyedia sedang membatasi permintaan.",""" +
                """"permanent":false,"retryAt":"2026-12-09T13:40:00+07:00","code":"rate_limited","mode":"latar",""" +
                """"statusUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/12","credentialId":7,""" +
                """"credit":null,"reviseUrl":"x","saveManyUrl":"x","continueUrl":"x","items":[]}"""
        const val NOTICES =
            """{"data":[""" +
                """{"id":"9a1b","kind":"ai_generation","state":"selesai",""" +
                """"title":"20 soal selesai dibuat. Periksa draf.",""" +
                """"body":null,"read":false,"createdAt":"2026-12-09T13:33:27+07:00","generation":{"id":12,""" +
                """"place":"ujian_mitra","organizationCode":"SMANUS","assessmentId":null,"mitraBank":true,""" +
                """"statusUrl":"https://gotest.id/api/v1/mitra/SMANUS/bank-soal/ai/12"}},""" +
                """{"id":"9a1c","kind":"ai_generation","state":"berhenti",""" +
                """"title":"Pembuatan soal berhenti. 4 dari 20 soal jadi.","body":"Coba lagi nanti.","read":true,""" +
                """"createdAt":"2026-12-08T10:00:00+07:00","generation":{"id":11,"place":"ujian_mitra",""" +
                """"organizationCode":"SMANUS","assessmentId":801,"mitraBank":false,""" +
                """"statusUrl":"https://gotest.id/api/v1/mitra/SMANUS/ujian/801/ai/11"}},""" +
                """{"id":"9a1d","kind":"ai_generation","state":"selesai",""" +
                """"title":"5 soal selesai dibuat. Periksa draf.",""" +
                """"body":null,"read":true,"createdAt":"2026-12-07T10:00:00+07:00","generation":{"id":10,""" +
                """"place":"bank_soal","organizationCode":null,"assessmentId":null,"mitraBank":false,""" +
                """"statusUrl":null}}""" +
                """],"unread":1}"""
    }
}
