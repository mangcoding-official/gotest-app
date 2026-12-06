package com.gotest.app.feature.mitra.domain

/*
 * Try Out sekolah, Latihan sekolah, and Temukan Soal of the portal (T-058 A4-3, API H4 and DEC-171). A failure is an
 * [com.gotest.app.core.network.ApiError] (403 `feature_not_in_plan` when the Mitra's plan leaves the part out, 403
 * `forbidden` for an action on another member's Try Out or Latihan, 404 `not_found`, 422 with the web's sentence per
 * field), or an IOException offline.
 */

interface MitraSessionsRepository {
    suspend fun sessions(code: String): Result<SessionsPage>

    suspend fun session(
        code: String,
        sessionId: Long,
    ): Result<SessionDetailPage>

    /** [CreatedReply.id] is the new session, which opens. */
    suspend fun createSession(
        code: String,
        body: SessionBody,
    ): Result<CreatedReply>

    suspend fun updateParticipants(
        code: String,
        sessionId: Long,
        participants: List<Long>,
    ): Result<ActionReply>

    suspend fun cancelSession(
        code: String,
        sessionId: Long,
    ): Result<ActionReply>

    /** The CSV of results; a pengajar's has the students of their classes only. */
    suspend fun exportSession(
        code: String,
        sessionId: Long,
    ): Result<PortalFile>
}

interface MitraPracticeRepository {
    /** [copyFrom] is `?salin=`: the answer then carries [PracticePage.copyFrom]. */
    suspend fun practice(
        code: String,
        copyFrom: Long? = null,
    ): Result<PracticePage>

    suspend fun practicePackage(
        code: String,
        packageId: Long,
    ): Result<PracticeDetailPage>

    /** [CreatedReply.id] is the new Latihan, which opens. */
    suspend fun createPractice(
        code: String,
        body: PracticeBody,
    ): Result<CreatedReply>

    suspend fun updateTargets(
        code: String,
        packageId: Long,
        classIds: List<Long>,
    ): Result<ActionReply>

    suspend fun archivePractice(
        code: String,
        packageId: Long,
    ): Result<ActionReply>
}

interface MitraDiscoverRepository {
    suspend fun discover(
        code: String,
        filters: DiscoverFilters,
    ): Result<DiscoverPage>

    suspend fun preview(
        code: String,
        packageId: Long,
    ): Result<DiscoverPreview>

    suspend fun addToPlan(
        code: String,
        packageId: Long,
        body: AddToPlanBody,
    ): Result<AddToPlanReply>
}
