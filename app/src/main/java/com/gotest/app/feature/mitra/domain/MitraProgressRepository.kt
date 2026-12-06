package com.gotest.app.feature.mitra.domain

/**
 * Perkembangan and Progres of the portal (T-058 A4-2b, API H1 and T-038). A failure is an
 * [com.gotest.app.core.network.ApiError] (404 `not_found` for a child outside this member's reach, 403 for a plan
 * the member may only read, 422 with the web's sentence), or an IOException offline.
 */
interface MitraProgressRepository {
    /** [planId] is the plan whose progress is shown (`rencana`); null for the main plan. */
    suspend fun studentProgress(
        code: String,
        studentId: Long,
        planId: Long?,
    ): Result<StudentProgressPage>

    suspend fun progressList(code: String): Result<ProgressListPage>

    suspend fun setPrimaryPlan(
        code: String,
        studentId: Long,
        planId: Long,
    ): Result<ActionReply>

    /** [planId] is the plan whose suggestion is shown (`planProgress.plan.id`). */
    suspend fun suggest(
        code: String,
        studentId: Long,
        topicKey: String,
        planId: Long,
    ): Result<SuggestionReply>
}
