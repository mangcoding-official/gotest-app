package com.gotest.app.feature.mitra.domain

/**
 * The web's flash sentences of the Bank Soal and the builder (MitraBankQuestionController, MitraBankPassageController,
 * MitraBankTopicController, MitraPackageController). The API answers these actions with `message: null`, so the app
 * shows the web's sentence itself.
 */
object BankSentences {
    const val SAVED = "Soal tersimpan."
    const val SAVED_AGAIN = "Soal tersimpan. Tulis soal berikutnya."
    const val ARCHIVED = "Soal diarsipkan."
    const val RESTORED = "Soal dipulihkan."
    const val DELETED = "Soal dihapus."
    const val COPIED = "Salinan dibuat. Kamu sedang membuka salinannya."
    const val PASSAGE_SAVED = "Bacaan tersimpan."
    const val PASSAGE_ARCHIVED = "Bacaan diarsipkan."
    const val PASSAGE_RESTORED = "Bacaan dipulihkan."
    const val PASSAGE_DELETED = "Bacaan dihapus."
    const val RENAMED = "Nama diganti."
    const val REMOVED = "Dihapus."
    const val DRAFT_DELETED = "Draf dihapus."
}

/** The server's sentence, or the web's [fallback] when the API answers `message: null`. */
fun PortalReply.sentence(fallback: String): String = message ?: fallback

/** [this] answer with the web's [fallback] sentence when the API sends none, for a write that shows it. */
fun Result<ActionReply>.said(fallback: String): Result<ActionReply> = map { it.copy(message = it.sentence(fallback)) }
