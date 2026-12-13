package com.gotest.app.core.network

import com.gotest.app.core.session.KeyValueStore
import com.gotest.app.core.session.SessionStore
import com.gotest.app.core.session.TokenCipher
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** DEC-198: a 426 `update_required` may say where the new build is downloaded (`tautan`). */
class UpdateRequiredTest {
    private val server = MockWebServer()
    private val session = SessionStore(MemoryStore(), PlainCipher())
    private val signals = SessionSignals()
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server.start()
        client =
            OkHttpClient
                .Builder()
                .addInterceptor(SessionGuardInterceptor(session, signals))
                .build()
    }

    @After
    fun tearDown() = server.close()

    private fun reply426(body: String): String {
        server.enqueue(
            MockResponse
                .Builder()
                .code(426)
                .body(body)
                .build(),
        )
        return client.newCall(Request.Builder().url(server.url("/api/v1/akun")).build()).execute().use {
            it.body.string()
        }
    }

    @Test
    fun `a 426 with tautan downloads from there and leaves the body for the screen`() {
        val body = reply426(withLink(LINK))

        assertEquals(UpdateRequired(link = LINK), signals.updateRequired.value)
        assertEquals(withLink(LINK), body)
    }

    @Test
    fun `a 426 with tautan null opens the Play Store`() {
        reply426(NULL_LINK)

        assertEquals(UpdateRequired(link = null), signals.updateRequired.value)
    }

    @Test
    fun `a 426 from an older server, without a body, opens the Play Store`() {
        reply426("")

        assertEquals(UpdateRequired(link = null), signals.updateRequired.value)
    }

    @Test
    fun `a later 426 without tautan keeps the link the first one gave`() {
        reply426(withLink(LINK))
        reply426(NULL_LINK)

        assertEquals(LINK, signals.updateRequired.value?.link)
    }

    @Test
    fun `the error reads tautan and min_version, a blank tautan is none`() {
        val json = Json { ignoreUnknownKeys = true }
        val error = ApiError.from(426, withLink(LINK), json, fallbackMessage = "")
        assertEquals(LINK, error.updateLink)
        assertEquals(MIN_VERSION, error.minVersion)
        assertEquals("update_required", error.code)

        assertNull(ApiError.from(426, withLink(" "), json, fallbackMessage = "").updateLink)
        assertNull(ApiError.from(426, NULL_LINK, json, fallbackMessage = "").updateLink)
    }

    private fun withLink(link: String) =
        """{"message":"Perbarui aplikasi Gotest.","code":"update_required","min_version":$MIN_VERSION,""" +
            """"tautan":"$link"}"""

    private companion object {
        const val LINK = "https://gotest.id/unduh/gotest-1.0.40.apk"
        const val MIN_VERSION = 40
        const val NULL_LINK =
            """{"message":"Perbarui aplikasi Gotest.","code":"update_required","min_version":40,"tautan":null}"""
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
}
