package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraPortalRepository
import com.gotest.app.feature.mitra.domain.PortalSeats
import com.gotest.app.feature.mitra.domain.PortalSubscription
import com.gotest.app.feature.ruang.data.ApiRuangRepository
import com.gotest.app.feature.ruang.domain.PortalPages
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
 * `GET /mitra/{code}` (API H1, T-058) as StudentPortal::dashboard + startCounts build it for a pengelola and a
 * pengajar, and the Isi paket switches of `organizations` in `GET /akun`, with the app's Json.
 */
class ApiMitraPortalTest {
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

    @Test
    fun managerBerandaReadsSeatsTeachersPlanAndNews() =
        runTest {
            reply(200, MANAGER)
            val page = ApiMitraPortalRepository(retrofit, json).dashboard("SMANUS").getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS", server.takeRequest().url.encodedPath)
            assertTrue(page.isManager)
            assertEquals("SMA Nusantara", page.organization.name)
            val seats = checkNotNull(page.seats)
            assertEquals(100, seats.limit)
            assertEquals(110, seats.entryLimit)
            assertEquals(88, seats.active)
            assertEquals(88, seats.used)
            assertEquals(4, seats.pending)
            assertEquals(PortalSeats.STATE_NEAR, seats.state)
            assertEquals("Kuota siswa hampir penuh: 92 dari 100.", seats.message)
            assertEquals(2, seats.rejectedLastWeek)
            assertFalse(seats.unlimited)
            assertEquals(5, page.teachers?.limit)
            assertEquals(1, page.teachers?.pending)
            assertEquals("Paket Sekolah 100", page.subscription?.planName)
            assertFalse(checkNotNull(page.subscription).noEndDate)
            // A server without `trial` reads as no masa coba.
            assertFalse(checkNotNull(page.subscription).trial)
            assertTrue(page.planActive)
            assertFalse(page.neverHadPlan)
            assertEquals(4, page.classesCount)
            assertEquals(61, page.activeStudents)
            assertTrue(page.upcomingSessions.single().isRunning)
            val (approved, rejected) = page.communityNews
            assertTrue(approved.approved)
            assertEquals(812L, approved.packageId)
            assertEquals("Dua soal belum punya pembahasan", rejected.reason)
            assertEquals(0, page.bankQuestionsCount)
            assertEquals(3, page.publishedPracticeCount)
        }

    @Test
    fun aMasaCobaPlanSaysSo() {
        // uji ruang keluarga 13 Des, T3: the Paket card on Beranda names the masa coba, as Pengaturan does.
        val plan =
            json.decodeFromString<PortalSubscription>(
                """{"planName": "Keluarga", "endsAt": "2027-01-12T00:00:00+07:00", "trial": true}""",
            )

        assertTrue(plan.trial)
        assertEquals("Keluarga", plan.planName)
    }

    @Test
    fun teacherBerandaHasNoPlanTeachersOrClosedCounts() =
        runTest {
            reply(200, TEACHER)
            val page = ApiMitraPortalRepository(retrofit, json).dashboard("BIMPRES").getOrThrow()

            assertFalse(page.isManager)
            val seats = checkNotNull(page.seats)
            assertEquals(PortalSeats.STATE_FULL, seats.state)
            assertEquals("Kursi siswa sudah penuh. Hubungi pengelola Mitra.", seats.message)
            // No `used` or `unlimited` for a pengajar: OrganizationMembershipService::seats is the pengelola's.
            assertNull(seats.used)
            assertNull(page.teachers)
            assertNull(page.subscription)
            assertTrue(page.communityNews.isEmpty())
            assertNull(page.bankQuestionsCount)
            assertNull(page.publishedPracticeCount)
        }

    @Test
    fun teacherWithoutSeatsReadsNull() =
        runTest {
            reply(200, TEACHER.replace(TEACHER_SEATS, "null"))
            val page = ApiMitraPortalRepository(retrofit, json).dashboard("BIMPRES").getOrThrow()

            assertNull(page.seats)
            assertFalse(page.planActive)
            assertTrue(page.neverHadPlan)
        }

    @Test
    fun formerStaffGetsTheServerNotFound() =
        runTest {
            reply(404, """{"message":"Halaman tidak ditemukan.","code":"not_found"}""")
            val error = ApiMitraPortalRepository(retrofit, json).dashboard("LAMA").exceptionOrNull() as ApiError

            assertEquals(404, error.status)
            assertEquals("not_found", error.code)
            assertEquals("Halaman tidak ditemukan.", error.message)
        }

    @Test
    fun accountReadsPlanFeaturesAndAnEmptyPhpMap() =
        runTest {
            reply(200, ACCOUNT)
            val (school, family) = ApiRuangRepository(retrofit, json).memberships().getOrThrow()

            assertTrue(school.opensPortal)
            assertTrue(school.exams)
            assertEquals(false, school.features["study_plans"])
            assertEquals(true, school.features["practice"])
            assertFalse(family.exams)
            // PHP sends an empty map as `[]`.
            assertTrue(family.features.isEmpty())
            // `pages` (Organization::portalPages, a19d89f1): a sekolah has every page, a keluarga none.
            assertEquals(PortalPages(), school.openPages)
            assertEquals(
                PortalPages(classes = false, eventCodes = false, sessions = false, activity = false),
                family.openPages,
            )
        }

    private companion object {
        val MANAGER =
            """
            {
              "organization": {"name": "SMA Nusantara", "code": "SMANUS"},
              "role": "pengelola",
              "communityNews": [
                {"id": 41, "name": "Latihan Trigonometri Dasar", "mode": "practice", "packageId": 812,
                 "approved": true, "reason": null, "reviewedAt": "2026-12-04T10:00:00+07:00"},
                {"id": 42, "name": "Try Out Kimia Kelas 11", "mode": "tryout", "packageId": 900,
                 "approved": false, "reason": "Dua soal belum punya pembahasan",
                 "reviewedAt": "2026-12-03T10:00:00+07:00"}
              ],
              "seats": {
                "used": 88, "pending": 4, "limit": 100, "unlimited": false, "planSeats": 100, "extraSeats": 0,
                "tolerance": 10, "entryLimit": 110, "active": 88, "state": "near",
                "message": "Kuota siswa hampir penuh: 92 dari 100.",
                "plan_seats": 100, "extra_seats": 0, "entry_limit": 110,
                "rejected_7d": 2, "can_buy_seats": true, "pending_order": null,
                "premium": {"seats": 0, "used": 0, "can_buy": true, "minimum": 5},
                "plan_name": "Paket Sekolah 100", "ends_at": "2027-06-30T00:00:00+07:00"
              },
              "teachers": {"used": 3, "pending": 1, "limit": 5},
              "subscription":
                {"planName": "Paket Sekolah 100", "endsAt": "2027-06-30T00:00:00+07:00", "noEndDate": false},
              "planActive": true,
              "neverHadPlan": false,
              "classesCount": 4,
              "studentsCount": 88,
              "activeStudents": 61,
              "upcomingSessions": [
                {"id": 501, "title": "Try Out UTBK Gelombang 2", "state": "running",
                 "startsAt": "2026-12-05T08:00:00+07:00"}
              ],
              "bankQuestionsCount": 0,
              "publishedPracticeCount": 3
            }
            """.trimIndent()

        const val TEACHER_SEATS =
            """{"plan_seats": 50, "extra_seats": 0, "limit": 50, "entry_limit": 55, "active": 55, "pending": 0,""" +
                """ "state": "full", "message": "Kursi siswa sudah penuh. Hubungi pengelola Mitra."}"""

        val TEACHER =
            """
            {
              "organization": {"name": "Bimbel Prestasi", "code": "BIMPRES"},
              "role": "pengajar",
              "communityNews": [],
              "seats": $TEACHER_SEATS,
              "teachers": null,
              "subscription": null,
              "planActive": false,
              "neverHadPlan": true,
              "classesCount": 0,
              "studentsCount": 0,
              "activeStudents": 0,
              "upcomingSessions": [],
              "bankQuestionsCount": null,
              "publishedPracticeCount": null
            }
            """.trimIndent()

        val ACCOUNT =
            """
            {
              "organizations": [
                {"code": "SMANUS", "name": "SMA Nusantara", "type": "sekolah", "role": "pengelola", "former": false,
                 "endsAt": "2027-06-30T00:00:00+07:00", "exams": true, "has_exams": true,
                 "features": {"practice": true, "tryout": true, "study_plans": false, "progress": true, "exam": true},
                 "pages": {"classes": true, "event_codes": true, "sessions": true, "activity": true}},
                {"code": "KELRHM", "name": "Keluarga Rahman", "type": "keluarga", "role": "pengajar", "former": false,
                 "endsAt": null, "exams": false, "has_exams": false, "features": [],
                 "pages": {"classes": false, "event_codes": false, "sessions": false, "activity": false}}
              ]
            }
            """.trimIndent()
    }
}
