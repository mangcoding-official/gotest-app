package com.gotest.app.core.web

import com.gotest.app.core.network.NetworkModule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** R-2: a gotest.id page opens signed in, and the plain address opens whenever the server says no. */
@OptIn(ExperimentalCoroutinesApi::class)
class WebSignInTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var repository: ApiWebSignInRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server.start()
        val retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
        repository = ApiWebSignInRepository(retrofit, json)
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
            .body(body)
            .build(),
    )

    @Test
    fun theRequestSendsTheDestinationAndReadsTheAddress() =
        runTest {
            reply(200, """{"url":"https://gotest.id/web-masuk/abc?sig=1","berlaku_detik":60}""")

            val url = repository.signInUrl("/mitra/sma1/bank-soal").getOrThrow()

            assertEquals("https://gotest.id/web-masuk/abc?sig=1", url)
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/web-masuk", request.url.encodedPath)
            val body = Json.parseToJsonElement(request.body!!.utf8()).jsonObject
            assertEquals(setOf("tujuan"), body.keys)
            assertEquals("/mitra/sma1/bank-soal", body.getValue("tujuan").jsonPrimitive.content)
        }

    @Test
    fun theSignInAddressOpensOnceAndIsNotKept() =
        runTest {
            reply(200, """{"url":"https://gotest.id/web-masuk/secret","berlaku_detik":60}""")
            val viewModel = WebOpenerViewModel(repository)

            viewModel.open("/dashboard")

            assertEquals("https://gotest.id/web-masuk/secret", viewModel.opens.first())
            assertFalse(viewModel.busy.value)
            // Delivered once: nothing is replayed to a screen that collects again.
            val again = mutableListOf<String>()
            val collector = launch { viewModel.opens.toList(again) }
            runCurrent()
            collector.cancel()
            assertTrue(again.isEmpty())
        }

    @Test
    fun everyRefusalOpensThePlainAddress() =
        runTest {
            val refusals =
                listOf(
                    422 to """{"message":"Tujuan tidak valid.","errors":{"tujuan":["Tujuan tidak valid."]}}""",
                    401 to """{"message":"Sesi berakhir."}""",
                    403 to """{"message":"Akun diblokir.","code":"account_blocked"}""",
                    429 to """{"message":"Terlalu banyak permintaan."}""",
                )
            refusals.forEach { (code, body) ->
                reply(code, body)
                val viewModel = WebOpenerViewModel(repository)

                viewModel.open("/mitra/sma1/komunitas")

                assertEquals("HTTP $code", webAddress("/mitra/sma1/komunitas"), viewModel.opens.first())
                assertFalse(viewModel.busy.value)
            }
            assertEquals(refusals.size, server.requestCount)
        }

    @Test
    fun aDroppedConnectionOpensThePlainAddress() =
        runTest {
            val offline =
                object : WebSignInRepository {
                    override suspend fun signInUrl(path: String): Result<String> =
                        Result.failure(IOException("offline"))
                }
            val viewModel = WebOpenerViewModel(offline)

            viewModel.open("/riwayat")

            assertEquals(webAddress("/riwayat"), viewModel.opens.first())
        }

    @Test
    fun moreTapsWhileTheServerAnswersOpenThePageOnce() =
        runTest {
            val answer = CompletableDeferred<Result<String>>()
            val asked = mutableListOf<String>()
            val slow =
                object : WebSignInRepository {
                    override suspend fun signInUrl(path: String): Result<String> {
                        asked += path
                        return answer.await()
                    }
                }
            val viewModel = WebOpenerViewModel(slow)
            val opened = mutableListOf<String>()
            val collector = launch { viewModel.opens.toList(opened) }

            viewModel.open("/mitra/sma1/ai")
            viewModel.open("/mitra/sma1/ai")
            assertTrue(viewModel.busy.value)
            answer.complete(Result.success("https://gotest.id/web-masuk/one"))
            runCurrent()
            collector.cancel()

            assertEquals(listOf("/mitra/sma1/ai"), asked)
            assertEquals(listOf("https://gotest.id/web-masuk/one"), opened)
            assertFalse(viewModel.busy.value)
        }

    @Test
    fun aFullAddressOpensAsItIsWithoutAsking() =
        runTest {
            val viewModel = WebOpenerViewModel(repository)

            viewModel.open("https://example.com/promo")

            assertEquals("https://example.com/promo", viewModel.opens.first())
            assertEquals(0, server.requestCount)
        }
}
