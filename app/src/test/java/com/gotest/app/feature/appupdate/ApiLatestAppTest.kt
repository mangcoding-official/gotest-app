package com.gotest.app.feature.appupdate

import com.gotest.app.core.data.api.ApiReferenceSource
import com.gotest.app.core.data.api.ApiSignInOptionsRepository
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.appupdate.data.ApiLatestAppRepository
import com.gotest.app.feature.appupdate.domain.LatestApp
import com.gotest.app.feature.auth.domain.SignInOptions
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** DEC-198: `aplikasi_terbaru` of `GET /referensi`, read with the sign-in options in one request per run. */
class ApiLatestAppTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var source: ApiReferenceSource
    private lateinit var repository: ApiLatestAppRepository

    @Before
    fun setUp() {
        server.start()
        source = ApiReferenceSource(retrofit(), json)
        repository = ApiLatestAppRepository(source)
    }

    @After
    fun tearDown() = server.close()

    private fun reference(latestApp: String?): String {
        val entry = latestApp?.let { ""","aplikasi_terbaru":$it""" }.orEmpty()
        return """{"education_levels":[],"phone_sign_in":true,"google_sign_in":false,"email_code":false,""" +
            """"password_reset_whatsapp":false,"min_app_version":null$entry}"""
    }

    private fun reply(body: String) =
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body(body)
                .build(),
        )

    @Test
    fun theNewestBuildIsRead() =
        runTest {
            reply(
                reference(
                    """{"versi":41,"nama_versi":"1.0.41","catatan":"Riwayat bisa disaring.",""" +
                        """"tautan":"https://gotest.id/unduh/gotest.apk"}""",
                ),
            )

            assertEquals(
                LatestApp(41, "1.0.41", "Riwayat bisa disaring.", "https://gotest.id/unduh/gotest.apk"),
                repository.latest(),
            )
        }

    @Test
    fun anOlderServerWithoutTheKeyStillGivesTheSignInOptions() =
        runTest {
            reply(reference(latestApp = null))

            assertNull(repository.latest())
            assertEquals(SignInOptions(phone = true), ApiSignInOptionsRepository(source).options())
            assertEquals(1, server.requestCount)
        }

    @Test
    fun aNullEntryIsNoBuild() =
        runTest {
            reply(reference("null"))

            assertNull(repository.latest())
        }

    @Test
    fun anEntryWithoutVersionOrLinkIsNoBuild() =
        runTest {
            reply(reference("""{"nama_versi":"1.0.41","tautan":"https://gotest.id/unduh/gotest.apk"}"""))
            assertNull(repository.latest())

            val other = ApiReferenceSource(retrofit(), json)
            reply(reference("""{"versi":41,"nama_versi":"1.0.41","tautan":null}"""))
            assertNull(ApiLatestAppRepository(other).latest())
        }

    @Test
    fun blankNotesAndNameFallBack() =
        runTest {
            reply(reference("""{"versi":41,"nama_versi":"","catatan":"  ","tautan":"https://gotest.id/a.apk"}"""))

            assertEquals(LatestApp(41, "41", null, "https://gotest.id/a.apk"), repository.latest())
        }

    private fun retrofit() =
        NetworkModule
            .provideRetrofit(OkHttpClient(), json)
            .newBuilder()
            .baseUrl(server.url("/"))
            .build()
}
