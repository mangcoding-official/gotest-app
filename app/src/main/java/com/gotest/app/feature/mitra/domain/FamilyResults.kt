package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.data.parseServerTime
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * "Hasil terbaru anak" on a parent's Beranda (T-061 L6): each child with the last Latihan or Try Out they finished,
 * read from the existing Progres (`GET /mitra/{code}/progres`) and Perkembangan (`GET …/perkembangan/{anak}`) pages.
 */
data class ChildResult(
    val id: Long,
    val name: String,
    val latest: ProgressAttempt?,
)

sealed interface FamilyResults {
    data object Loading : FamilyResults

    data object Failed : FamilyResults

    data class Loaded(
        val children: List<ChildResult>,
    ) : FamilyResults {
        /** For the checklist's "Lihat hasil anak" step. */
        val childrenWithResults: Int get() = children.count { it.latest != null }
    }

    companion object {
        /** The attempt finished last; one without a readable time counts as the oldest. */
        fun latestOf(attempts: List<ProgressAttempt>): ProgressAttempt? =
            attempts.maxByOrNull { attempt -> attempt.submittedAt?.let(::instantOrNull) ?: Instant.MIN }

        private fun instantOrNull(value: String): Instant? =
            try {
                parseServerTime(value)
            } catch (_: DateTimeParseException) {
                null
            }
    }
}
