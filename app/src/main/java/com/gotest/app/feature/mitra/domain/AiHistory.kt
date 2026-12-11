package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Riwayat Buat dengan AI (Ardy, 9 Desember 2026; web AiHistoryList, AiHistory::list): the person's own generations of
 * the last 30 days in the Bank Soal Mitra or in one Ujian paper or quiz. The ones still made in the background come
 * first (`running`, at most 10), then the rest by page (`items`, 20 a page). 403 when the account may not use the AI.
 * Lanjutkan and Hapus (T-069, DEC-191): 404 for a row of another person or one already gone, 422 `{message, code}`
 * otherwise (`busy` while a step of a quick generation is made).
 */

/** `GET bank-soal/ai/riwayat?halaman=N` or `GET ujian/{a}/ai/riwayat?halaman=N`. */
@Serializable
data class AiHistoryPage(
    @SerialName("running") val running: List<AiHistoryRow> = emptyList(),
    @SerialName("items") val items: List<AiHistoryRow> = emptyList(),
    @SerialName("page") val page: AiHistoryPaging = AiHistoryPaging(),
    /** How many rows Hapus yang sudah selesai takes away (T-069): not running and no draft waiting. */
    @SerialName("clearable") val clearable: Int = 0,
    @SerialName("clearUrl") val clearUrl: String? = null,
) {
    val isEmpty: Boolean get() = running.isEmpty() && items.isEmpty()

    /** Hapus yang sudah selesai is shown. */
    val canClear: Boolean get() = clearable > 0 && clearUrl != null
}

@Serializable
data class AiHistoryPaging(
    @SerialName("current") val current: Int = 1,
    @SerialName("last") val last: Int = 1,
    @SerialName("total") val total: Int = 0,
)

/** One generation, with its words as the server writes them (`stateText`, `draftsText`, `modeLabel`). */
@Serializable
data class AiHistoryRow(
    @SerialName("id") val id: Long,
    /** ISO date-time. */
    @SerialName("createdAt") val createdAt: String? = null,
    /** "Bank Soal", or "Ujian: …" / "Kuis: …". */
    @SerialName("place") val place: String = "",
    @SerialName("topic") val topic: String = "",
    /** `cepat` or `latar`. */
    @SerialName("mode") val mode: String = "",
    @SerialName("modeLabel") val modeLabel: String = "",
    /** `berjalan`, `menunggu`, `belum_selesai`, `selesai`, or `berhenti`. */
    @SerialName("state") val state: String = "",
    @SerialName("stateText") val stateText: String = "",
    /** Why it stopped, only for `berhenti`. */
    @SerialName("reason") val reason: String? = null,
    @SerialName("requested") val requested: Int = 0,
    @SerialName("produced") val produced: Int = 0,
    /** Drafts not saved or thrown away yet. */
    @SerialName("pending") val pending: Int = 0,
    @SerialName("draftsText") val draftsText: String? = null,
    /** The status address of the generation; null when there is nothing to check and it no longer runs. */
    @SerialName("viewUrl") val viewUrl: String? = null,
    /** Whose it is when not the viewer's own; always null in the app. */
    @SerialName("owner") val owner: String? = null,
    /** Questions still to make (T-069, DEC-191). */
    @SerialName("remaining") val remaining: Int = 0,
    /** Stopped or left unfinished with questions left, not made in the background now, not for a lasting reason. */
    @SerialName("canResume") val canResume: Boolean = false,
    /** Not made in the background now. */
    @SerialName("canDelete") val canDelete: Boolean = false,
    /** `POST …/ai/riwayat/{id}/lanjutkan`, or null when this place has no address for it. */
    @SerialName("resumeUrl") val resumeUrl: String? = null,
    /** `DELETE …/ai/riwayat/{id}`, or null. */
    @SerialName("deleteUrl") val deleteUrl: String? = null,
) {
    /** Lanjutkan is shown, with "Buat sisanya, N soal." (web: `canResume && resumeUrl`). */
    val resumable: Boolean get() = canResume && resumeUrl != null

    /** Hapus is shown. */
    val deletable: Boolean get() = canDelete && deleteUrl != null

    /** Made in the background and not done yet: shown with its progress (web `following`). */
    val following: Boolean
        get() = mode == AiGeneration.MODE_BACKGROUND && (state == STATE_RUNNING || state == STATE_WAITING)

    /** A tap opens the drafts or the progress of this generation. */
    val opens: Boolean get() = viewUrl != null

    /** "Lihat perkembangan" while it is made with no draft yet to check, otherwise "Lihat draf". */
    val showsProgress: Boolean get() = following && pending == 0

    /** How much of the request is made, 0 to 1. */
    val share: Float get() = if (requested > 0) produced.toFloat() / requested else 0f

    val stopped: Boolean get() = state == STATE_STOPPED

    companion object {
        const val STATE_RUNNING = "berjalan"
        const val STATE_WAITING = "menunggu"
        const val STATE_UNFINISHED = "belum_selesai"
        const val STATE_DONE = "selesai"
        const val STATE_STOPPED = "berhenti"
    }
}

/** Hapus of one row: the server's sentence and how many drafts not saved went with it. */
@Serializable
data class AiHistoryRemoved(
    @SerialName("message") override val message: String? = null,
    @SerialName("removedDrafts") val removedDrafts: Int = 0,
) : PortalReply

/** Hapus yang sudah selesai: the server's sentence and how many rows went. */
@Serializable
data class AiHistoryCleared(
    @SerialName("message") override val message: String? = null,
    @SerialName("deleted") val deleted: Int = 0,
) : PortalReply

interface MitraAiHistoryRepository {
    /** Page [page] (from 1) of the Riwayat of [target]. */
    suspend fun history(
        code: String,
        target: AiTarget,
        page: Int,
    ): Result<AiHistoryPage>

    /**
     * Lanjutkan (T-069): the generation again. Made in the background it is back in the queue (`mode` `latar`); made
     * quickly the server already made the next group, and the review goes on through the usual continue address.
     */
    suspend fun resume(
        code: String,
        target: AiTarget,
        generation: Long,
    ): Result<AiGeneration>

    suspend fun delete(
        code: String,
        target: AiTarget,
        generation: Long,
    ): Result<AiHistoryRemoved>

    suspend fun clear(
        code: String,
        target: AiTarget,
    ): Result<AiHistoryCleared>
}
