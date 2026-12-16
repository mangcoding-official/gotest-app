package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.ProgressStudentRow
import com.gotest.app.feature.mitra.ui.progress.familyProgressNumbers
import com.gotest.app.feature.mitra.ui.progress.needsPractice
import com.gotest.app.feature.mitra.ui.progress.onlyChild
import com.gotest.app.feature.mitra.ui.progress.weakestSubject
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.domain.ProgressSubject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Perkembangan of a child for a parent (T-071 D1): the figures, "Perlu latihan", and the only child. */
class FamilyProgressNumbersTest {
    private fun attempt(
        correct: Int,
        total: Int,
        at: String?,
        kind: String = ProgressAttempt.KIND_PRACTICE,
    ) = ProgressAttempt(1, kind, "Latihan", at, correct, total)

    @Test
    fun theShareCountsQuestionsNotAttempts() {
        val numbers =
            familyProgressNumbers(
                listOf(attempt(1, 10, "2026-12-08T03:00:00+00:00"), attempt(20, 20, "2026-12-09T03:00:00+00:00")),
            )
        assertEquals(70, numbers.correctPercent)
        assertEquals(2, numbers.finished)
    }

    @Test
    fun theLastDayIsInJakartaTime() {
        val numbers =
            familyProgressNumbers(
                listOf(attempt(1, 2, "2026-12-09T20:33:00+00:00"), attempt(1, 2, "2026-12-01T03:00:00+00:00")),
            )
        assertEquals(LocalDate.of(2026, 12, 10), numbers.lastStudied)
    }

    @Test
    fun withoutQuestionsOrTimesNothingIsMadeUp() {
        val none = familyProgressNumbers(emptyList())
        assertNull(none.correctPercent)
        assertEquals(0, none.finished)
        assertNull(none.lastStudied)
        assertNull(familyProgressNumbers(listOf(attempt(0, 0, null))).lastStudied)
    }

    @Test
    fun aTryOutIsNotAFinishedLatihan() {
        assertEquals(0, familyProgressNumbers(listOf(attempt(1, 2, null, kind = "simulasi"))).finished)
    }

    @Test
    fun needsPracticeIsUnderSeventyFromFiveQuestions() {
        assertTrue(ProgressSubject("Matematika", 69, 100, 69).needsPractice)
        assertFalse(ProgressSubject("Matematika", 7, 10, 70).needsPractice)
        assertTrue(ProgressSubject("IPA", 1, 5, 20).needsPractice)
        assertFalse(ProgressSubject("IPA", 0, 4, 0).needsPractice)
    }

    @Test
    fun theWeakestSubjectSkipsThoseWithFewQuestions() {
        val subjects =
            listOf(
                ProgressSubject("IPA", 0, 2, 0),
                ProgressSubject("Bahasa Indonesia", 6, 10, 60),
                ProgressSubject("Matematika", 1, 10, 10),
            )
        assertEquals("Matematika", weakestSubject(subjects)?.name)
        assertNull(weakestSubject(listOf(ProgressSubject("IPA", 9, 10, 90))))
        assertNull(weakestSubject(emptyList()))
    }

    @Test
    fun onlyASingleActiveChildSkipsTheList() {
        val raka = ProgressStudentRow(1, "Raka")
        val left = ProgressStudentRow(2, "Nisa", former = true)
        assertEquals(raka, onlyChild(listOf(raka)))
        assertNull(onlyChild(listOf(raka, left)))
        assertNull(onlyChild(listOf(left)))
        assertNull(onlyChild(emptyList()))
    }
}
