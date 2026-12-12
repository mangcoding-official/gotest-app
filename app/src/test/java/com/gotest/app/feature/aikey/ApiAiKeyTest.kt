package com.gotest.app.feature.aikey

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.aikey.data.ApiAiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.aikey.domain.AiKeyRow
import com.gotest.app.feature.aikey.domain.AiKeyScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/** Kunci AI as the server sends it (Ardy, 12 Desember 2026), read with the app's Json, and the calls the app makes. */
class ApiAiKeyTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var retrofit: Retrofit

    @Before
    fun setUp() {
        server.start()
        retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
    }

    @After
    fun tearDown() = server.close()

    private fun reply(
        code: Int,
        body: String = "",
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .build(),
    )

    private fun repository() = ApiAiKeyRepository(retrofit, json)

    @Test
    fun theAccountCardReadsProvidersAndKeysWithoutUsage() =
        runTest {
            reply(200, SELF_CARD)
            val card = repository().card(AiKeyScope.Self).getOrThrow()

            assertEquals("/api/v1/akun/kunci-ai", server.takeRequest().url.encodedPath)
            assertTrue(card.available)
            assertEquals(AiKeyCard.SCOPE_SELF, card.scope)
            assertNull(card.usage)
            assertEquals("Google AI Studio", card.providers.first().guide)
            val key = card.keys.single()
            assertEquals("••••abcd", key.masked)
            assertTrue(key.primary)
            assertNull(key.tier)
            assertNull(key.lastUsedAt)
            assertEquals("2026-12-10T03:00:00Z", key.testedAt)
        }

    @Test
    fun theMitraCardReadsItsUsage() =
        runTest {
            reply(200, MITRA_CARD)
            val card = repository().card(AiKeyScope.Mitra("SMANUS")).getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/kunci-ai", server.takeRequest().url.encodedPath)
            assertEquals(AiKeyCard.SCOPE_MITRA, card.scope)
            assertEquals(84L, card.usage?.produced)
            assertEquals(9L, card.usage?.generations)
            assertEquals(12000L, card.usage?.inputTokens)
            val key = card.keys.single()
            assertFalse(key.allowed)
            assertTrue(key.hasBalance)
            assertEquals("paid", key.tier)
        }

    @Test
    fun aClosedCardIsOnlyItsFlag() =
        runTest {
            reply(200, """{"available":false}""")
            val card = repository().card(AiKeyScope.Self).getOrThrow()

            assertFalse(card.available)
            assertTrue(card.keys.isEmpty())
            assertTrue(card.providers.isEmpty())
            assertNull(card.usage)
        }

    @Test
    fun aKeyRowWithEveryFieldIsRead() {
        val row = json.decodeFromString<AiKeyRow>(KEY_ROW)

        assertEquals(3L, row.id)
        assertEquals("anthropic", row.provider)
        assertEquals("free", row.tier)
        assertEquals("proj-1", row.project)
        assertEquals("Anthropic", row.label)
        assertFalse(row.active)
        assertFalse(row.primary)
        assertEquals("2026-12-11T08:00:00Z", row.lastUsedAt)
        assertTrue(row.allowed)
        assertFalse(row.hasBalance)
    }

    @Test
    fun saveSendsTheProviderAndKeyAndReadsTheSavedRow() =
        runTest {
            reply(201, """{"message":"Kunci tersimpan.","key":$KEY_ROW}""")
            val saved = repository().save(AiKeyScope.Mitra("SMANUS"), "anthropic", "sk-ant-123").getOrThrow()

            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/mitra/SMANUS/kunci-ai", request.url.encodedPath)
            assertEquals("""{"provider":"anthropic","secret":"sk-ant-123"}""", request.body?.utf8())
            assertEquals("Kunci tersimpan.", saved.message)
            assertEquals(3L, saved.key?.id)
        }

    @Test
    fun aRefusedKeyKeepsTheServerSentenceOnItsField() =
        runTest {
            val message = "Kunci ditolak penyedia."
            reply(422, """{"message":"$message","code":"validation","errors":{"secret":["$message"]}}""")
            val error = repository().save(AiKeyScope.Self, "google", "salah").exceptionOrNull() as ApiError

            assertEquals(422, error.status)
            assertEquals("validation", error.code)
            assertEquals(message, error.fieldError("secret"))
        }

    @Test
    fun testBalanceAndDeleteUseTheKeyPaths() =
        runTest {
            reply(200, """{"message":"Kunci berhasil diuji.","key":$KEY_ROW}""")
            reply(200, """{"spend":3.5,"maxBudget":20,"remaining":16.5,"resetAt":null}""")
            reply(204)
            val repo = repository()

            assertEquals("Kunci berhasil diuji.", repo.test(AiKeyScope.Self, 3).getOrThrow().message)
            assertEquals(16.5, repo.balance(AiKeyScope.Self, 3).getOrThrow().remaining)
            assertTrue(repo.delete(AiKeyScope.Self, 3).isSuccess)
            assertEquals("/api/v1/akun/kunci-ai/3/uji", server.takeRequest().url.encodedPath)
            assertEquals("/api/v1/akun/kunci-ai/3/saldo", server.takeRequest().url.encodedPath)
            val delete = server.takeRequest()
            assertEquals("DELETE", delete.method)
            assertEquals("/api/v1/akun/kunci-ai/3", delete.url.encodedPath)
        }

    @Test
    fun aPlanWithoutAiIsRefusedWithItsCode() =
        runTest {
            reply(403, """{"message":"Paket belum termasuk AI.","code":"feature_not_in_plan"}""")
            val error = repository().card(AiKeyScope.Mitra("SMANUS")).exceptionOrNull() as ApiError

            assertEquals(403, error.status)
            assertEquals("feature_not_in_plan", error.code)
        }

    private companion object {
        const val KEY_ROW =
            """{"id":3,"provider":"anthropic","tier":"free","project":"proj-1","masked":"••••9xyz",
            "label":"Anthropic","active":false,"primary":false,"testedAt":null,
            "lastUsedAt":"2026-12-11T08:00:00Z","allowed":true,"hasBalance":false}"""

        const val SELF_CARD =
            """{"available":true,"providers":[{"code":"google","label":"Google Gemini","guide":"Google AI Studio"}],
            "keys":[{"id":1,"provider":"google","tier":null,"project":null,"masked":"••••abcd","label":"Google Gemini",
            "active":true,"primary":true,"testedAt":"2026-12-10T03:00:00Z","lastUsedAt":null,"allowed":true,
            "hasBalance":false}],"guide":"Biaya ditagih ke pemilik kunci.","scope":"self","usage":null}"""

        const val MITRA_CARD =
            """{"available":true,"providers":[{"code":"openai","label":"OpenAI","guide":"platform.openai.com"}],
            "keys":[{"id":2,"provider":"openai","tier":"paid","project":null,"masked":"••••wxyz","label":"OpenAI",
            "active":true,"primary":true,"testedAt":null,"lastUsedAt":null,"allowed":false,"hasBalance":true}],
            "guide":"Kunci Mitra.","scope":"mitra",
            "usage":{"produced":84,"inputTokens":12000,"outputTokens":30000,"generations":9}}"""
    }
}
