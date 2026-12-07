package com.gotest.app.feature.mitra.domain

/*
 * Ujian of the portal (API H5, T-037; T-058 A4-4a). A failure is an [com.gotest.app.core.network.ApiError] (403
 * `feature_not_in_plan` when the plan leaves Ujian out, 403 `forbidden` for another member's schedule, 404 `not_found`
 * for another teacher's paper, 422 with the web's sentence per field), or an IOException offline. Writes answer
 * `{message: null}`; the page is then loaded again. Writing questions and passages is A4-4b, still on gotest.id.
 */

/** The papers: list, page, Pratinjau, and Buat, Ubah, Hapus, Salin, urutan. */
interface MitraExamsRepository {
    suspend fun exams(code: String): Result<ExamsPage>

    /** [CreatedReply.id] is the new paper, which opens. */
    suspend fun createPaper(
        code: String,
        body: ExamPaperBody,
    ): Result<CreatedReply>

    /** [scheduling] asks for the classes and students of Buat Jadwal (`?jadwal=1`). */
    suspend fun paper(
        code: String,
        paperId: Long,
        scheduling: Boolean = false,
    ): Result<ExamEditorPage>

    suspend fun updatePaper(
        code: String,
        paperId: Long,
        body: ExamPaperBody,
    ): Result<ActionReply>

    suspend fun deletePaper(
        code: String,
        paperId: Long,
    ): Result<ActionReply>

    /** [CreatedReply.id] is the copy, which opens. */
    suspend fun copyPaper(
        code: String,
        paperId: Long,
    ): Result<CreatedReply>

    /** The paper as a student works it, shuffled, without the key; nothing is saved. */
    suspend fun preview(
        code: String,
        paperId: Long,
    ): Result<QuizPreviewPage>

    suspend fun reorder(
        code: String,
        paperId: Long,
        body: ReorderBody,
    ): Result<ActionReply>
}

/** The schedules of a paper: make and run them, the Rekap, one student's answers, Koreksi poin, and the CSV. */
interface MitraExamSchedulesRepository {
    /** [CreatedReply.id] is the new schedule. */
    suspend fun createSchedule(
        code: String,
        paperId: Long,
        body: ExamScheduleBody,
    ): Result<CreatedReply>

    suspend fun updateSchedule(
        code: String,
        target: ScheduleRef,
        body: ExamScheduleBody,
    ): Result<ActionReply>

    /** Hapus, Buka sekarang, Tutup sekarang, Tampilkan nilai. */
    suspend fun scheduleAction(
        code: String,
        target: ScheduleRef,
        action: ScheduleAction,
    ): Result<ActionReply>

    suspend fun extend(
        code: String,
        target: ScheduleRef,
        closesAt: String,
    ): Result<ActionReply>

    suspend fun recap(
        code: String,
        target: ScheduleRef,
    ): Result<ExamRecapPage>

    /** The CSV of a closed schedule; 422 `schedule` before it closes. */
    suspend fun exportRecap(
        code: String,
        target: ScheduleRef,
    ): Result<PortalFile>

    suspend fun attempt(
        code: String,
        target: ScheduleRef,
        attemptId: Long,
    ): Result<ExamAttemptPage>

    /** Kumpulkan, or Buka kembali. */
    suspend fun attemptAction(
        code: String,
        target: ScheduleRef,
        attemptId: Long,
        action: AttemptAction,
    ): Result<ActionReply>

    suspend fun correct(
        code: String,
        target: ScheduleRef,
        attemptId: Long,
        itemId: Long,
        body: CorrectionBody,
    ): Result<ActionReply>
}

/** One schedule of one paper. */
data class ScheduleRef(
    val paperId: Long,
    val scheduleId: Long,
)

/** A schedule action without fields, by its path under `jadwal/{schedule}` (DELETE for [Delete]). */
enum class ScheduleAction(
    val path: String,
) {
    Delete(""),
    OpenNow("buka-sekarang"),
    Close("tutup"),
    Release("tampilkan-nilai"),
}

/** A student's attempt action, by its path under `siswa/{attempt}`. */
enum class AttemptAction(
    val path: String,
) {
    Submit("kumpulkan"),
    Reopen("buka-kembali"),
}
