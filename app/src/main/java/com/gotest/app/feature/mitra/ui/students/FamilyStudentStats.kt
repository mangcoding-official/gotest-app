package com.gotest.app.feature.mitra.ui.students

import androidx.annotation.StringRes
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.ChildLastAttempt
import com.gotest.app.feature.mitra.domain.ChildStats
import com.gotest.app.feature.mitra.domain.ChildSubject
import com.gotest.app.feature.mitra.ui.ChildText
import com.gotest.app.feature.mitra.ui.subjectColor
import com.gotest.app.feature.ruang.ui.components.formatGrade

// The words and choices of a child's kabar on the keluarga Anak page (uji ruang keluarga putaran 2), apart from
// Compose so they are tested. The colours follow the topic thresholds of the Beranda card (subjectColor).

/** The colour of a bar: success from 75, warning from 60, danger below. */
enum class StatTone { Success, Warning, Danger }

/** "Latihan terakhir": "8/10 benar" (or "80/100" without counts) and its share for the bar, 0 to 100. */
data class LastResult(
    val text: ChildText,
    val percent: Double,
)

/** The third column: its heading and the subject shown, or none ("Belum cukup soal"). */
data class SubjectStat(
    @param:StringRes val label: Int,
    val subject: ChildSubject?,
)

fun statTone(percent: Double): StatTone =
    when (subjectColor(percent)) {
        "green" -> StatTone.Success
        "yellow" -> StatTone.Warning
        else -> StatTone.Danger
    }

/** The days of the last 7 with practice, kept within 0 to 7 for the seven segments. */
fun activeDays(stats: ChildStats): Int = stats.activeDays7.coerceIn(0, WEEK_DAYS)

/** Benar over benar + salah + kosong; the score over its scale (100 when none) for a server without counts. */
fun lastResult(attempt: ChildLastAttempt): LastResult {
    val correct = attempt.correct
    val total = (correct ?: 0) + (attempt.wrong ?: 0) + (attempt.empty ?: 0)
    if (correct != null && total > 0) {
        return LastResult(ChildText(R.string.family_stats_correct, listOf(correct, total)), correct * PERCENT / total)
    }
    val scale = attempt.scale?.takeIf { it > 0 } ?: PERCENT
    return LastResult(
        ChildText(R.string.family_stats_score, listOf(formatGrade(attempt.score), formatGrade(scale))),
        attempt.score * PERCENT / scale,
    )
}

/**
 * "Perlu latihan" with the weakest subject while it is below Baik (75), otherwise "Paling kuat" with the strongest
 * (the only subject when there is one); "Per pelajaran" without either.
 */
fun subjectStat(stats: ChildStats): SubjectStat {
    val weakest = stats.weakestSubject
    val strongest = stats.strongestSubject ?: weakest
    return when {
        weakest != null && statTone(weakest.percent) != StatTone.Success -> {
            SubjectStat(R.string.family_stats_weakest, weakest)
        }

        strongest != null -> {
            SubjectStat(R.string.family_stats_strongest, strongest)
        }

        else -> {
            SubjectStat(R.string.family_stats_subjects, null)
        }
    }
}

const val WEEK_DAYS = 7
private const val PERCENT = 100.0
