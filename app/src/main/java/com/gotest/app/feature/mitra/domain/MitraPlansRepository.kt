package com.gotest.app.feature.mitra.domain

/**
 * Rencana Belajar of the portal (T-058 A4-5, API T-038): the plans. A failure is an
 * [com.gotest.app.core.network.ApiError] (403 `forbidden` for a plan the member only reads, 403
 * `feature_not_in_plan` when the Mitra's plan leaves out Rencana Belajar, 404 `not_found`, 422 with the web's
 * sentence per field), or an IOException offline.
 */
interface MitraPlansRepository {
    suspend fun plans(code: String): Result<PlansPage>

    suspend fun createPlan(
        code: String,
        body: PlanBody,
    ): Result<CreatedReply>

    suspend fun plan(
        code: String,
        planId: Long,
    ): Result<PlanDetailPage>

    suspend fun updatePlan(
        code: String,
        planId: Long,
        body: PlanBody,
    ): Result<ActionReply>

    suspend fun deletePlan(
        code: String,
        planId: Long,
    ): Result<ActionReply>

    /** The copy is a new plan of this member's: [CreatedReply.id] opens it. */
    suspend fun copyPlan(
        code: String,
        planId: Long,
        body: CopyBody,
    ): Result<CreatedReply>

    suspend fun archivePlan(
        code: String,
        planId: Long,
    ): Result<ActionReply>

    suspend fun unarchivePlan(
        code: String,
        planId: Long,
    ): Result<ActionReply>
}

/** The tasks of a plan, Catat tugas luar, and the quiz of a task (`quiz` in the Mitra's plan). */
interface MitraPlanTasksRepository {
    suspend fun addTask(
        code: String,
        planId: Long,
        body: TaskBody,
    ): Result<CreatedReply>

    suspend fun updateTask(
        code: String,
        planId: Long,
        taskId: Long,
        body: TaskBody,
    ): Result<ActionReply>

    /** [scope] `this` or `following` for a repeating task; null otherwise. */
    suspend fun deleteTask(
        code: String,
        planId: Long,
        taskId: Long,
        scope: String?,
    ): Result<ActionReply>

    suspend fun record(
        code: String,
        planId: Long,
        taskId: Long,
        studentId: Long,
        body: RecordBody,
    ): Result<ActionReply>

    suspend fun unrecord(
        code: String,
        planId: Long,
        taskId: Long,
        studentId: Long,
    ): Result<ActionReply>

    suspend fun quiz(
        code: String,
        planId: Long,
        taskId: Long,
    ): Result<QuizPage>

    suspend fun quizPreview(
        code: String,
        planId: Long,
        taskId: Long,
    ): Result<QuizPreviewPage>

    /** "Pakai soal ini untuk minggu berikutnya". */
    suspend fun quizFollowing(
        code: String,
        planId: Long,
        taskId: Long,
    ): Result<ActionReply>
}
