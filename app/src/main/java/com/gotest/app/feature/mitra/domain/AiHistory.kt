package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Riwayat Buat dengan AI (Ardy, 9 Desember 2026; web AiHistoryList, AiHistory::list): the person's own generations of
 * the last 30 days in the Bank Soal Mitra or in one Ujian paper or quiz. The ones still made in the background come
 * first (`running`, at most 10), then the rest by page (`items`, 20 a page). 403 when the account may not use the AI.
 */

/** `GET bank-soal/ai/riwayat?halaman=N` or `GET ujian/{a}/ai/riwayat?halaman=N`. */
@Serializable
data class AiHistoryPage(
    @SerialName("running") val running: List<AiHistoryRow> = emptyList(),
    @SerialName("items") val items: List<AiHistoryRow> = emptyList(),
    @SerialName("page") val page: AiHistoryPaging = AiHistoryPaging(),
) {
    val isEmpty: Boolean get() = running.isEmpty() && items.isEmpty()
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
) {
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

interface MitraAiHistoryRepository {
    /** Page [page] (from 1) of the Riwayat of [target]. */
    suspend fun history(
        code: String,
        target: AiTarget,
        page: Int,
    ): Result<AiHistoryPage>
}
