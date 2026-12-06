package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraInsightRepository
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

/**
 * Pengaturan, Catatan Aktivitas, and Panduan (T-058 A4-2b) as SettingsPortal builds them, read with the app's Json;
 * and NPSN/NIB and Ajukan paket as the app sends them.
 */
class ApiMitraSettingsTest {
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
        body: String,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .build(),
    )

    private fun repository() = ApiMitraInsightRepository(retrofit, json)

    @Test
    fun settingsReadThePlanSeatsRegistryAndPlanOptionsWithoutPrices() =
        runTest {
            reply(200, SETTINGS)
            val page = repository().settings("SMANUS").getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/pengaturan", server.takeRequest().url.encodedPath)
            assertEquals("Sekolah", page.typeLabel)
            assertEquals("npsn", page.registry?.field)
            assertEquals(8, page.registry?.digits)
            assertNull(page.registry?.value)
            assertEquals("Sekolah 100", page.subscription?.planName)
            assertNull(page.subscription?.trialEndsAt)
            assertEquals(2, page.seats.pending)
            assertEquals(10, page.seatPanel?.extraSeats)
            assertEquals(2, page.seatPanel?.premium?.left)
            assertEquals(5, page.teachers.limit)
            val unlimited = page.planRequest.options.last()
            assertNull(unlimited.seatLimit)
            assertTrue(unlimited.premiumMembers)
            assertFalse(page.planRequest.pending)
            assertEquals(listOf("Buat soal dengan AI"), page.features?.excluded)
            assertTrue(page.history.first().current)
            assertEquals("ardy@smanus.sch.id", page.managers.single().email)
        }

    @Test
    fun aFamilyHasNoRegistryAndNoEndDate() =
        runTest {
            reply(200, FAMILY_SETTINGS)
            val page = repository().settings("KELPRA").getOrThrow()

            assertNull(page.registry)
            assertTrue(page.subscription?.noEndDate == true)
            assertNull(page.seatPanel)
        }

    @Test
    fun registryGoesOnItsOwnFieldAndARefusalNamesIt() =
        runTest {
            reply(200, NIB_SAVED)
            val saved = repository().updateRegistry("BIMPRES", "nib", "").getOrThrow()
            val put = server.takeRequest()
            assertEquals("PUT", put.method)
            assertEquals("/api/v1/mitra/BIMPRES/pengaturan/lembaga", put.url.encodedPath)
            assertEquals("""{"nib":""}""", put.body?.utf8())
            assertNull(saved.registry?.value)

            reply(422, REGISTRY_REFUSED)
            val error = repository().updateRegistry("SMANUS", "npsn", "123").exceptionOrNull() as ApiError
            assertEquals("NPSN terdiri dari 8 angka.", error.fieldErrors["npsn"]?.first())
        }

    @Test
    fun planRequestSendsThePlanAndANoteOnlyWhenTyped() =
        runTest {
            reply(200, """{"message":null}""")
            repository().requestPlan("SMANUS", 12, "").getOrThrow()
            val first = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/paket/ajukan", first.url.encodedPath)
            assertEquals("""{"plan_id":12}""", first.body?.utf8())

            reply(200, """{"message":null}""")
            repository().requestPlan("SMANUS", 12, "Mulai Januari").getOrThrow()
            assertEquals("""{"plan_id":12,"note":"Mulai Januari"}""", server.takeRequest().body?.utf8())
        }

    @Test
    fun activityAsksForAPageAndReadsLaravelsPagination() =
        runTest {
            reply(200, ACTIVITY)
            val page = repository().activity("SMANUS", 2).getOrThrow()

            val request = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/aktivitas", request.url.encodedPath)
            assertEquals("2", request.url.queryParameter("page"))
            assertEquals(2, page.entries.currentPage)
            assertTrue(page.entries.hasMore)
            assertEquals(120, page.entries.total)
            val team = page.entries.data.last()
            assertEquals("Tim konten Gotest", team.actor)
            assertNull(team.role)
        }

    @Test
    fun guideReadsTheRolePlanAndSeats() =
        runTest {
            reply(200, GUIDE)
            val page = repository().guide("BIMPRES").getOrThrow()

            assertEquals("/api/v1/mitra/BIMPRES/panduan", server.takeRequest().url.encodedPath)
            assertFalse(page.isManager)
            assertNull(page.plan?.seatLimit)
            assertEquals(12, page.seats.used)
        }

    private companion object {
        const val NIB_SAVED = """
{"message":null,"registry":{"field":"nib","label":"NIB","digits":13,"required":false,"value":null}}
"""

        const val REGISTRY_REFUSED = """
{"message":"NPSN terdiri dari 8 angka.","code":"validation",
 "errors":{"npsn":["NPSN terdiri dari 8 angka."]}}
"""

        const val SETTINGS = """
{"organization":{"name":"SMA Nusantara","code":"SMANUS"},"typeLabel":"Sekolah",
 "registry":{"field":"npsn","label":"NPSN","digits":8,"required":true,"value":null},
 "subscription":{"planName":"Sekolah 100","seatLimit":100,"teacherLimit":5,"startsAt":"2026-04-01T00:00:00+07:00",
   "endsAt":"2027-04-01T00:00:00+07:00","noEndDate":false,"trialEndsAt":null},
 "planRequest":{"options":[
   {"id":11,"name":"Sekolah 100","seatLimit":100,"teacherLimit":5,"durationMonths":12,"premiumMembers":false,
    "features":["Latihan Mitra"]},
   {"id":13,"name":"Sekolah Unlimited","seatLimit":null,"teacherLimit":null,"durationMonths":12,"premiumMembers":true,
    "features":[]}],"pending":false},
 "features":{"included":["Latihan Mitra","Ujian"],"excluded":["Buat soal dengan AI"]},
 "pendingOrder":null,
 "seats":{"used":5,"pending":2,"limit":100,"unlimited":false,"planSeats":100,"extraSeats":10,"tolerance":10,
   "entryLimit":110},
 "seatPanel":{"plan_seats":100,"extra_seats":10,"limit":110,"entry_limit":120,"active":5,"pending":2,"state":"normal",
   "message":null,"can_buy_seats":true,"pending_order":null,
   "premium":{"seats":3,"used":1,"can_buy":true,"minimum":5},"plan_name":"Sekolah 100","ends_at":"2027-04-01"},
 "teachers":{"used":3,"pending":1,"limit":5},
 "history":[{"id":2,"planName":"Sekolah 100","startsAt":"2026-04-01T00:00:00+07:00","endsAt":"2027-04-01T00:00:00+07:00",
   "current":true}],
 "managers":[{"id":1,"name":"Ardy","email":"ardy@smanus.sch.id"}]}
"""

        const val FAMILY_SETTINGS = """
{"organization":{"name":"Keluarga Pratama","code":"KELPRA"},"typeLabel":"Keluarga","registry":null,
 "subscription":{"planName":"Gratis Keluarga","seatLimit":3,"teacherLimit":1,"startsAt":"2026-11-01T00:00:00+07:00",
   "endsAt":"2036-11-01T00:00:00+07:00","noEndDate":true,"trialEndsAt":null},
 "planRequest":{"options":[],"pending":false},"features":null,"pendingOrder":null,
 "seats":{"used":2,"pending":0,"limit":3,"unlimited":false},"seatPanel":null,
 "teachers":{"used":0,"pending":0,"limit":1},"history":[],"managers":[]}
"""

        const val ACTIVITY = """
{"organization":{"name":"SMA Nusantara","code":"SMANUS"},
 "entries":{"current_page":2,"data":[
   {"id":70,"at":"2026-12-01T09:00:00+07:00","actor":"Ardy","role":"pengelola","action":"created",
    "subjectType":"ExamSession","subjectLabel":"Try Out Akhir"},
   {"id":69,"at":"2026-12-01T08:00:00+07:00","actor":"Tim konten Gotest","role":null,"action":"community_approved",
    "subjectType":"ExamPackage","subjectLabel":"Latihan Trigonometri"}],
  "first_page_url":"https://gotest.id/api/v1/mitra/SMANUS/aktivitas?page=1","from":51,"last_page":3,
  "next_page_url":"https://gotest.id/api/v1/mitra/SMANUS/aktivitas?page=3",
  "path":"https://gotest.id/api/v1/mitra/SMANUS/aktivitas",
  "per_page":50,"prev_page_url":null,"to":100,"total":120,"links":[]}}
"""

        const val GUIDE = """
{"organization":{"name":"Bimbel Prestasi","code":"BIMPRES"},"role":"pengajar",
 "plan":{"name":"Bimbel Unlimited","seatLimit":null,"teacherLimit":null,"endsAt":"2027-01-01T00:00:00+07:00"},
 "seats":{"used":12,"pending":0,"limit":null,"unlimited":true}}
"""
    }
}
