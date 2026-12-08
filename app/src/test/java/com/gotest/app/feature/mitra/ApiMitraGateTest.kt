package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraGateRepository
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GatePlan
import com.gotest.app.feature.mitra.domain.GateRegistration
import com.gotest.app.feature.mitra.domain.GateRegistry
import com.gotest.app.feature.mitra.domain.TeamContactForm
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

/** Gerbang Mitra (API 8 Desember 2026), with the shapes of the server's ApiPartnerGateTest and the app's Json. */
class ApiMitraGateTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var repository: ApiMitraGateRepository

    @Before
    fun setUp() {
        server.start()
        val retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
        repository = ApiMitraGateRepository(retrofit, json)
    }

    @After
    fun tearDown() = server.close()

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
    fun pilihanReadsEveryKindWithItsModeAndTheTeamNumber() =
        runTest {
            reply(200, OPTIONS)

            val options = repository.options().getOrThrow()

            assertEquals("/api/v1/daftar-mitra/pilihan", server.takeRequest().url.encodedPath)
            assertEquals(listOf("keluarga", "guru", "sekolah", "bimbel"), options.kinds.map(GateKind::value))
            assertFalse(options.kinds[0].viaTeam)
            assertTrue(options.kinds[2].viaTeam)
            assertEquals("Sekolah", options.kinds[2].label)
            assertEquals("6281234567890", options.teamWhatsapp)
            assertEquals(GateRegistry("npsn", "NPSN", 8, true), options.kinds[2].registry)
            assertNull(options.kinds[0].registry)
        }

    @Test
    fun detailsReadTheStepWithoutPrices() =
        runTest {
            reply(200, DETAILS)

            val details = repository.details("keluarga").getOrThrow()

            val request = server.takeRequest()
            assertEquals("/api/v1/mitra/daftar", request.url.encodedPath)
            assertEquals("keluarga", request.url.queryParameter("jenis"))
            assertEquals("Keluarga Rina", details.defaultName)
            assertEquals(
                listOf(GatePlan(7, "Keluarga Kecil", 2, 2), GatePlan(8, "Keluarga Besar", null, null)),
                details.plans,
            )
            assertEquals(90, details.trialDays)
            assertNull(details.registry)
            assertNull(details.refusal)
            assertEquals("KLG-1", details.owned.single().code)
        }

    @Test
    fun detailsReadARefusalAndARegistry() =
        runTest {
            reply(200, REFUSED)

            val details = repository.details("guru").getOrThrow()

            assertEquals(GateRegistry("nib", "NIB", 13, false), details.registry)
            assertEquals("limit", details.refusal?.reason)
            assertTrue(details.refusal?.offersBack == true)
            assertTrue(details.trialUsed)
        }

    @Test
    fun aTeamKindIsRefusedWithLewatTim() =
        runTest {
            reply(422, """{"message":"Pendaftaran Mitra Sekolah lewat tim Gotest.","code":"lewat_tim"}""")

            val error = repository.details("sekolah").exceptionOrNull() as ApiError

            assertEquals("lewat_tim", error.code)
            assertEquals("Pendaftaran Mitra Sekolah lewat tim Gotest.", error.message)
        }

    @Test
    fun registerSendsOnlyWhatWasFilledAndReadsNext() =
        runTest {
            reply(201, CREATED)

            val form = GateRegistration(type = "keluarga", name = " Keluarga Rina ", planId = 8)
            val created = repository.register(form).getOrThrow()

            val sent = server.takeRequest().body?.utf8()
            assertEquals("""{"type":"keluarga","name":"Keluarga Rina","plan_id":8}""", sent)
            assertEquals("keluarga-rina-ab12", created.organization.code)
            assertTrue(created.addsChildren)
            assertEquals("2027-03-07T03:00:00+00:00", created.trialEndsAt)
        }

    @Test
    fun registerSendsTheNumberUnderItsFieldAndAnEmptyNameIsLeftOut() =
        runTest {
            reply(201, GURU_CREATED)
            val nib = GateRegistry("nib", "NIB", 13, false)

            val created =
                repository.register(GateRegistration("guru", "  ", nib, "1234 5678 90123")).getOrThrow()

            assertEquals("""{"type":"guru","nib":"1234567890123"}""", server.takeRequest().body?.utf8())
            assertFalse(created.addsChildren)
            assertNull(created.trialEndsAt)
        }

    @Test
    fun registerKeepsTheFieldMessages() =
        runTest {
            reply(422, """{"message":"Pilih paket.","code":"validation","errors":{"plan_id":["Pilih paket."]}}""")

            val form = GateRegistration("keluarga", "Keluarga Rina")
            val error = repository.register(form).exceptionOrNull() as ApiError

            assertEquals("Pilih paket.", error.fieldError("plan_id"))
        }

    @Test
    fun hubungiTimSendsTheEmptyTrapAndLeavesOutEmptyOptionalFields() =
        runTest {
            reply(201, """{"pesan":"Terima kasih. Tim Gotest akan menghubungi Anda lewat WhatsApp."}""")

            val thanks =
                repository
                    .contactTeam(
                        TeamContactForm(
                            organizationName = "SMA Negeri 1 Bandung",
                            type = "sekolah",
                            contactName = "Bu Sari",
                            whatsapp = "0812-3456-7890",
                        ),
                    ).getOrThrow()

            val request = server.takeRequest()
            assertEquals("/api/v1/hubungi-tim", request.url.encodedPath)
            assertEquals(
                """{"organization_name":"SMA Negeri 1 Bandung","type":"sekolah","contact_name":"Bu Sari",""" +
                    """"whatsapp":"0812-3456-7890","website":""}""",
                request.body?.utf8(),
            )
            assertEquals("Terima kasih. Tim Gotest akan menghubungi Anda lewat WhatsApp.", thanks)
        }

    @Test
    fun hubungiTimSendsEveryFilledField() =
        runTest {
            reply(201, """{"pesan":"Terima kasih."}""")

            repository.contactTeam(
                TeamContactForm(
                    organizationName = "Bimbel Cerdas",
                    type = "bimbel",
                    registry = "1234567890123",
                    contactName = "Pak Budi",
                    whatsapp = "081234567890",
                    email = "budi@contoh.id",
                    studentEstimate = "120",
                    message = "Mohon dihubungi sore.",
                ),
            )

            assertEquals(
                """{"organization_name":"Bimbel Cerdas","type":"bimbel","registry":"1234567890123",""" +
                    """"contact_name":"Pak Budi","whatsapp":"081234567890","email":"budi@contoh.id",""" +
                    """"student_estimate":120,"message":"Mohon dihubungi sore.","website":""}""",
                server.takeRequest().body?.utf8(),
            )
        }

    @Test
    fun hubungiTimTooManySendsKeepsTheServerSentence() =
        runTest {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(429)
                    .addHeader("Retry-After", "1800")
                    .body("""{"message":"$TOO_MANY","code":"too_many_requests"}""")
                    .build(),
            )

            val form = TeamContactForm("X", "bimbel", "", "Y", "0812")
            val error = repository.contactTeam(form).exceptionOrNull() as ApiError

            assertEquals(429, error.status)
            assertEquals(TOO_MANY, error.message)
            assertEquals(1800L, error.retryAfterSeconds)
        }

    private companion object {
        const val TOO_MANY =
            "Terlalu banyak permintaan dari jaringan ini. Coba lagi nanti, atau hubungi tim Gotest lewat WhatsApp."

        val OPTIONS =
            """
            {"jenis":[{"value":"keluarga","label":"Keluarga","mode":"sendiri"},
            {"value":"guru","label":"Guru les / Tutor","mode":"tim"},
            {"value":"sekolah","label":"Sekolah","mode":"tim",
            "registry":{"field":"npsn","label":"NPSN","digits":8,"required":true}},
            {"value":"bimbel","label":"Bimbel","mode":"tim"}],
            "tim_whatsapp":"6281234567890"}
            """.trimIndent()

        val DETAILS =
            """
            {"type":"keluarga","typeLabel":"Mitra Keluarga","defaultName":"Keluarga Rina","registry":null,
            "refusal":null,"owned":[{"name":"Keluarga Lama","code":"KLG-1"}],
            "plans":[{"id":7,"name":"Keluarga Kecil","adults":2,"children":2},
            {"id":8,"name":"Keluarga Besar","adults":null,"children":null}],
            "trialDays":90,"trialUsed":false,"need_education_level":false}
            """.trimIndent()

        val REFUSED =
            """
            {"type":"guru","typeLabel":"Mitra Guru les / Tutor","defaultName":"",
            "registry":{"field":"nib","label":"NIB","digits":13,"required":false},
            "refusal":{"reason":"limit","message":"Satu akun bisa mendaftarkan paling banyak 3 Mitra."},
            "owned":[],"plans":[],"trialDays":null,"trialUsed":true,"need_education_level":false}
            """.trimIndent()

        const val GURU_CREATED =
            """{"organization":{"code":"les-ani","name":"Les Ani","type":"guru"},""" +
                """"next":"beranda","trial_ends_at":null}"""

        val CREATED =
            """
            {"organization":{"code":"keluarga-rina-ab12","name":"Keluarga Rina","type":"keluarga"},
            "next":"anak","trial_ends_at":"2027-03-07T03:00:00+00:00"}
            """.trimIndent()
    }
}
