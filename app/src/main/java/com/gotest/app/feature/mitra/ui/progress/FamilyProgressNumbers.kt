package com.gotest.app.feature.mitra.ui.progress

import com.gotest.app.feature.mitra.domain.FamilyResults
import com.gotest.app.feature.mitra.domain.ProgressStudentRow
import com.gotest.app.feature.ruang.data.parseServerTime
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.domain.ProgressSubject
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlin.math.roundToInt

/** The three figures on top of a child's Perkembangan (T-071 D1), over every attempt the server sent. */
data class FamilyProgressNumbers(
    /** Correct answers of all questions, 0 to 100; null without a question. */
    val correctPercent: Int?,
    /** Finished Latihan; a Try Out does not count. */
    val finished: Int,
    /** The day of the last attempt in WIB; null without a readable time. */
    val lastStudied: LocalDate?,
)

fun familyProgressNumbers(attempts: List<ProgressAttempt>): FamilyProgressNumbers {
    val total = attempts.sumOf { it.total }
    return FamilyProgressNumbers(
        correctPercent = if (total > 0) (attempts.sumOf { it.correct } * PERCENT / total).roundToInt() else null,
        finished = attempts.count { it.kind == ProgressAttempt.KIND_PRACTICE },
        lastStudied = wibDay(FamilyResults.latestOf(attempts)?.submittedAt),
    )
}

/** "Perlu latihan": under the pass mark of a plan task, once there are enough questions to say so. */
val ProgressSubject.needsPractice: Boolean
    get() = total >= MIN_QUESTIONS && percent < PASS_PERCENT

/** The subject the main button gives a Latihan for; null when nothing needs practice or nothing is known yet. */
fun weakestSubject(subjects: List<ProgressSubject>): ProgressSubject? =
    subjects.filter { it.needsPractice }.minByOrNull { it.percent }

/**
 * The child Progres Anak opens at once. Null with more children, and with one who left: the list is the only way to
 * their results.
 */
fun onlyChild(students: List<ProgressStudentRow>): ProgressStudentRow? =
    students.singleOrNull()?.takeUnless { it.former }

/** The day of a server time in WIB, or null for none or one that cannot be read. */
internal fun wibDay(value: String?): LocalDate? =
    value?.let {
        try {
            parseServerTime(it).atZone(ZoneId.of("Asia/Jakarta")).toLocalDate()
        } catch (_: DateTimeParseException) {
            null
        }
    }

private const val MIN_QUESTIONS = 5
private const val PASS_PERCENT = 70
private const val PERCENT = 100.0
