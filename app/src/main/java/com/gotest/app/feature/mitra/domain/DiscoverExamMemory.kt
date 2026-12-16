package com.gotest.app.feature.mitra.domain

/** The exam chosen last in Temukan Soal of a keluarga (T-071 D6), kept on this phone per keluarga. */
interface DiscoverExamMemory {
    fun exam(code: String): Long?

    /** Null for "Semua". */
    fun remember(
        code: String,
        examId: Long?,
    )
}
