package com.gotest.app.feature.mitra.ui.progress

/** A Latihan the child has not done yet. */
internal data class UnfinishedPractice(
    val title: String,
    val questions: Int,
)

/** A question the child answered wrong, with the letters of their answer and of the key. */
internal data class WrongAnswer(
    val number: Int,
    val topic: String,
    val answer: String,
    val key: String,
)

/**
 * STATIS T-071: menunggu BE. Example content for the parts the server does not send yet: "Belum dikerjakan" on
 * Perkembangan, and "Jawaban per soal" and "Soal yang salah" on Hasil Latihan. Not for a release.
 */
internal object ContohStatis {
    val unfinished =
        listOf(
            UnfinishedPractice("Pecahan", 10),
            UnfinishedPractice("Bangun Datar", 10),
        )

    private val wrongSamples =
        listOf(
            WrongAnswer(number = 0, topic = "Pecahan senilai", answer = "C", key = "B"),
            WrongAnswer(number = 0, topic = "Penjumlahan pecahan", answer = "A", key = "D"),
        )

    /** Right or wrong per question, in an order made up from the real counts. */
    fun answers(
        correct: Int,
        total: Int,
    ): List<Boolean> = List(total.coerceAtLeast(0)) { it < correct }

    /** At most two wrong questions, never more than [answers] shows. */
    fun wrongAnswers(
        correct: Int,
        total: Int,
    ): List<WrongAnswer> =
        wrongSamples
            .take((total - correct).coerceAtLeast(0))
            .mapIndexed { index, sample -> sample.copy(number = correct + index + 1) }
}
