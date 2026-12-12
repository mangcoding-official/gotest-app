package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.data.parseServerTime
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * The children on a parent's Beranda (T-061 L6, T-108): `children[]` of `GET /mitra/{code}`, or, from a server that
 * does not send it, each child's last Latihan read from Progres and Perkembangan.
 */
sealed interface FamilyResults {
    data object Loading : FamilyResults

    data object Failed : FamilyResults

    data class Loaded(
        val children: List<FamilyChildRow>,
    ) : FamilyResults {
        /** For the checklist's "Lihat hasil anak" step. */
        val childrenWithResults: Int get() = children.count { it.lastAttempt != null }
    }

    companion object {
        /** The attempt finished last; one without a readable time counts as the oldest. */
        fun latestOf(attempts: List<ProgressAttempt>): ProgressAttempt? =
            attempts.maxByOrNull { attempt -> attempt.submittedAt?.let(::instantOrNull) ?: Instant.MIN }

        /** A child read the old way (Progres + Perkembangan), with what those pages know. */
        fun childOf(
            id: Long,
            name: String,
            latest: ProgressAttempt?,
        ): FamilyChildRow =
            FamilyChildRow(
                userId = id,
                name = name,
                lastAttempt =
                    latest?.let {
                        ChildLastAttempt(practiceName = it.title, score = it.score, submittedAt = it.submittedAt)
                    },
            )

        private fun instantOrNull(value: String): Instant? =
            try {
                parseServerTime(value)
            } catch (_: DateTimeParseException) {
                null
            }
    }
}
