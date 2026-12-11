package com.gotest.app.feature.home

import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.home.data.ApiDashboardRepository
import com.gotest.app.feature.home.domain.DashboardPage
import com.gotest.app.feature.home.domain.DashboardStats
import com.gotest.app.feature.home.domain.SchoolSpace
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

/**
 * `stats` of each `schoolSpaces` row in `GET /dashboard` (numbers for a student, null for staff), the caption under
 * the Beranda numbers, and the "{n} soal dikerjakan" line of a space row.
 */
class DashboardSpaceStatsTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var dashboard: ApiDashboardRepository

    @Before
    fun setUp() {
        server.start()
        val retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
        dashboard = ApiDashboardRepository(retrofit, json)
    }

    @After
    fun tearDown() = server.close()

    private fun reply(body: String) =
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .body(body)
                .build(),
        )

    @Test
    fun aStudentRowCarriesItsNumbersAndAStaffRowNull() =
        runTest {
            reply(
                """
                {"schoolSpaces":[
                  {"name":"SMP 1","code":"SMP1","role":"siswa","nextSession":null,
                   "stats":{"questionsDone":48,"accuracy":71,"packagesDone":4}},
                  {"name":"SMA 1","code":"SMA1","role":"pengajar","nextSession":null,"stats":null},
                  {"name":"Bimbel","code":"BIM1","role":"siswa"}
                ],
                "stats":{"questionsDone":10,"accuracy":80,"packagesDone":1}}
                """.trimIndent(),
            )
            val page = dashboard.dashboard().getOrThrow()

            val (student, staff, older) = page.schoolSpaces
            assertEquals(DashboardStats(48, 71, 4), student.stats)
            assertNull(staff.stats)
            assertNull(older.stats)
            // The independent-area numbers are unchanged.
            assertEquals(DashboardStats(10, 80, 1), page.stats)
        }

    @Test
    fun theSpaceLineShowsOnlyForAStudentRowWithStats() {
        assertEquals(48, space("siswa", DashboardStats(48, 71, 4)).questionsDone)
        assertEquals(0, space("siswa", DashboardStats()).questionsDone)
        assertNull(space("siswa", null).questionsDone)
        assertNull(space("pengelola", null).questionsDone)
        assertNull(space("pengajar", DashboardStats(5, 5, 5)).questionsDone)
    }

    @Test
    fun theCaptionShowsOnlyWhenTheAccountIsAStudentInAMitra() {
        assertFalse(DashboardPage().showsGotestSource)
        assertFalse(DashboardPage(schoolSpaces = listOf(space("pengelola", null))).showsGotestSource)
        assertTrue(DashboardPage(schoolSpaces = listOf(space("siswa", null))).showsGotestSource)
        assertTrue(
            DashboardPage(
                schoolSpaces = listOf(space("pengajar", null), space("siswa", DashboardStats())),
            ).showsGotestSource,
        )
    }

    private fun space(
        role: String,
        stats: DashboardStats?,
    ) = SchoolSpace(name = "Mitra", code = "M1", role = role, stats = stats)
}
