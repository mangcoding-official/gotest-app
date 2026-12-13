package com.gotest.app.feature.mitra

import com.gotest.app.R
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.domain.ChildLastAttempt
import com.gotest.app.feature.mitra.domain.ChildStats
import com.gotest.app.feature.mitra.domain.ChildSubject
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.ChildText
import com.gotest.app.feature.mitra.ui.students.StatTone
import com.gotest.app.feature.mitra.ui.students.activeDays
import com.gotest.app.feature.mitra.ui.students.lastResult
import com.gotest.app.feature.mitra.ui.students.statTone
import com.gotest.app.feature.mitra.ui.students.subjectStat
import com.gotest.app.feature.mitra.ui.students.targetExample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The kabar per anak on a keluarga's Anak page (uji ruang keluarga putaran 2): `students[].stats` and its words. */
class FamilyStudentStatsTest {
    private val json = NetworkModule.provideJson()

    private fun page(students: String): StudentsPage =
        json.decodeFromString(
            StudentsPage.serializer(),
            """{"organization":{"name":"Keluarga Ayu","code":"KELAYU"},"canAddChild":true,"students":[$students]}""",
        )

    @Test
    fun statsOfAKeluargaChildRead() {
        val read =
            page(
                """{"id":12,"userId":512,"name":"Raka","managed":true,"stats":{"activeDays7":3,
                "lastAttempt":{"practiceName":"Latihan Pecahan","score":80,"scale":null,
                  "submittedAt":"2026-12-12T10:00:00+07:00","correct":8,"wrong":1,"empty":1},
                "weakestSubject":{"name":"Matematika","percent":55,"total":20},"strongestSubject":null}}""",
            )
        val stats = checkNotNull(read.students.single().stats)

        assertEquals(3, stats.activeDays7)
        val attempt = checkNotNull(stats.lastAttempt)
        assertEquals("Latihan Pecahan", attempt.practiceName)
        assertEquals(8, attempt.correct)
        assertEquals(ChildSubject("Matematika", 55.0, 20), stats.weakestSubject)
        assertNull(stats.strongestSubject)
    }

    @Test
    fun aChildWhoNeverPracticedHasStatsWithoutAnAttempt() {
        val read =
            page(
                """{"id":13,"userId":513,"name":"Dita","stats":{"activeDays7":0,"lastAttempt":null,
                "weakestSubject":null,"strongestSubject":null}}""",
            )

        assertEquals(ChildStats(), read.students.single().stats)
    }

    @Test
    fun withoutStatsTheBoxIsLeftOut() {
        // Another kind of Mitra sends null; a server before the change sends nothing.
        assertNull(page("""{"id":11,"userId":511,"name":"Alya","stats":null}""").students.single().stats)
        assertNull(page("""{"id":11,"userId":511,"name":"Alya"}""").students.single().stats)
    }

    @Test
    fun lastAttemptCountsCorrectOverAllQuestions() {
        val result = lastResult(attempt(correct = 8, wrong = 1, empty = 1))

        assertEquals(ChildText(R.string.family_stats_correct, listOf(8, 10)), result.text)
        assertEquals(80.0, result.percent, 0.0)
    }

    @Test
    fun withoutCountsTheScoreOverItsScaleIsShown() {
        val hundred = lastResult(attempt(score = 72.5))
        assertEquals(ChildText(R.string.family_stats_score, listOf("72,5", "100")), hundred.text)
        assertEquals(72.5, hundred.percent, 0.0)

        val thousand = lastResult(attempt(score = 640.0, scale = 1000.0))
        assertEquals(ChildText(R.string.family_stats_score, listOf("640", "1.000")), thousand.text)
        assertEquals(64.0, thousand.percent, 0.0)

        // Counts that add up to nothing fall back to the score as well.
        assertEquals(R.string.family_stats_score, lastResult(attempt(score = 0.0, correct = 0, wrong = 0)).text.id)
    }

    @Test
    fun barColoursFollowTheTopicThresholds() {
        assertEquals(StatTone.Success, statTone(75.0))
        assertEquals(StatTone.Success, statTone(100.0))
        assertEquals(StatTone.Warning, statTone(74.9))
        assertEquals(StatTone.Warning, statTone(60.0))
        assertEquals(StatTone.Danger, statTone(59.9))
        assertEquals(StatTone.Danger, statTone(0.0))
    }

    @Test
    fun aWeakSubjectBelowBaikNeedsPractice() {
        val weak = ChildSubject("Matematika", 55.0, 20)
        val stat = subjectStat(ChildStats(weakestSubject = weak, strongestSubject = ChildSubject("IPA", 90.0, 30)))

        assertEquals(R.string.family_stats_weakest, stat.label)
        assertEquals(weak, stat.subject)
    }

    @Test
    fun withEverySubjectAtBaikTheStrongestIsShown() {
        val strong = ChildSubject("IPA", 90.0, 30)
        val both = subjectStat(ChildStats(weakestSubject = ChildSubject("IPS", 75.0, 12), strongestSubject = strong))
        assertEquals(R.string.family_stats_strongest, both.label)
        assertEquals(strong, both.subject)

        // One subject only: it is the strongest.
        val only = ChildSubject("Matematika", 80.0, 15)
        val single = subjectStat(ChildStats(weakestSubject = only))
        assertEquals(R.string.family_stats_strongest, single.label)
        assertEquals(only, single.subject)
    }

    @Test
    fun withoutSubjectsThereIsNotEnoughYet() {
        val stat = subjectStat(ChildStats(lastAttempt = attempt(correct = 1)))

        assertEquals(R.string.family_stats_subjects, stat.label)
        assertNull(stat.subject)
    }

    @Test
    fun activeDaysStayWithinTheWeek() {
        assertEquals(3, activeDays(ChildStats(activeDays7 = 3)))
        assertEquals(7, activeDays(ChildStats(activeDays7 = 9)))
        assertEquals(0, activeDays(ChildStats(activeDays7 = -1)))
    }

    @Test
    fun theExamExampleFollowsTheLevelInAKeluarga() {
        assertEquals(R.string.child_target_placeholder_sd, targetExample("sd", family = true))
        assertEquals(R.string.child_target_placeholder_smp, targetExample("smp", family = true))
        assertEquals(R.string.child_target_placeholder, targetExample("sma", family = true))
        assertEquals(R.string.child_target_placeholder, targetExample("", family = true))
        assertEquals(R.string.child_target_placeholder, targetExample("sd", family = false))
    }

    private fun attempt(
        score: Double = 0.0,
        scale: Double? = null,
        correct: Int? = null,
        wrong: Int? = null,
        empty: Int? = null,
    ) = ChildLastAttempt("Latihan", score, scale, null, correct, wrong, empty)
}
