package com.gotest.app.feature.ruang

import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.home.domain.DashboardStats
import com.gotest.app.feature.ruang.domain.RuangPage
import com.gotest.app.feature.ruang.domain.RuangPractice
import com.gotest.app.feature.ruang.ui.components.isToDo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `stats` of `GET /ruang/{code}`: the student's work in this Mitra space only; absent or null hides the cards. */
class RuangStatsTest {
    private val json = NetworkModule.provideJson()

    private fun page(extra: String): RuangPage =
        json.decodeFromString(
            RuangPage.serializer(),
            """{"organization":{"name":"SMP 1","code":"SMP1"}$extra}""",
        )

    @Test
    fun statsAreReadWithTheirNumbers() {
        val page = page(""","stats":{"questionsDone":35,"accuracy":62,"packagesDone":3}""")

        assertEquals(DashboardStats(questionsDone = 35, accuracy = 62, packagesDone = 3), page.stats)
    }

    @Test
    fun zeroStatsStayStatsSoTheCardsShow() {
        val page = page(""","stats":{"questionsDone":0,"accuracy":0,"packagesDone":0}""")

        assertEquals(DashboardStats(), page.stats)
    }

    @Test
    fun nullOrMissingStatsFromAnOlderServerStillRead() {
        assertNull(page(""","stats":null""").stats)
        assertNull(page("").stats)
    }

    @Test
    fun theOrganizationTypeIsOptional() {
        assertNull(page("").organization.type)
        val typed =
            json.decodeFromString(
                RuangPage.serializer(),
                """{"organization":{"name":"Keluarga A","code":"KLG1","type":"keluarga"}}""",
            )
        assertEquals("keluarga", typed.organization.type)
    }

    @Test
    fun aLatihanIsToDoUntilFinishedAndAgainWhileANewTryRuns() {
        val fresh = RuangPractice(1, "Latihan", canStart = true)
        val done = fresh.copy(finishedCount = 1, lastAttemptId = 9, lastScore = 10.0)

        assertTrue(fresh.isToDo)
        assertFalse(done.isToDo)
        assertTrue(done.copy(continueAttemptId = 12).isToDo)
    }
}
