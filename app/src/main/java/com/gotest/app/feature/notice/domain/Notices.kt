package com.gotest.app.feature.notice.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Pemberitahuan (keputusan Ardy 9 Desember 2026): the last notices of the account, newest first. For now only "Buat di
 * latar belakang" writes them (AiBackgroundRuns::present with `api` routes). No push to the phone yet.
 */

/** `GET /api/v1/pemberitahuan`. */
@Serializable
data class NoticePage(
    @SerialName("data") val data: List<Notice> = emptyList(),
    @SerialName("unread") val unread: Int = 0,
)

@Serializable
data class Notice(
    /** A uuid. */
    @SerialName("id") val id: String,
    /** `ai_generation`. */
    @SerialName("kind") val kind: String = "",
    /** `selesai` or `berhenti`. */
    @SerialName("state") val state: String? = null,
    /** "20 soal selesai dibuat. Periksa draf." */
    @SerialName("title") val title: String = "",
    /** Why it stopped, or null. */
    @SerialName("body") val body: String? = null,
    @SerialName("read") val read: Boolean = false,
    /** ISO date-time. */
    @SerialName("createdAt") val createdAt: String? = null,
    /** Null when the generation is gone. */
    @SerialName("generation") val generation: NoticeGeneration? = null,
) {
    val stopped: Boolean get() = state == STATE_STOPPED

    companion object {
        const val STATE_DONE = "selesai"
        const val STATE_STOPPED = "berhenti"
        const val KIND_AI = "ai_generation"
    }
}

/** Where the generation of a notice is: the Bank Soal Mitra ([mitraBank]) or the paper [assessmentId] of a Mitra. */
@Serializable
data class NoticeGeneration(
    @SerialName("id") val id: Long,
    @SerialName("place") val place: String = "",
    @SerialName("organizationCode") val organizationCode: String? = null,
    @SerialName("assessmentId") val assessmentId: Long? = null,
    @SerialName("mitraBank") val mitraBank: Boolean = false,
    /** Null for the Bank Soal Gotest, which the app does not have. */
    @SerialName("statusUrl") val statusUrl: String? = null,
    /** Riwayat Buat dengan AI of the bank or the paper; null for the Bank Soal Gotest. */
    @SerialName("historyUrl") val historyUrl: String? = null,
) {
    /** The paper of the generation; 0 for the Bank Soal Mitra. */
    val paperId: Long get() = if (mitraBank) 0 else assessmentId ?: 0

    /** The app can open it: a Mitra's Bank Soal or paper with an address for its state. */
    val opensInApp: Boolean get() = organizationCode != null && statusUrl != null && (mitraBank || paperId > 0)

    /** Its Riwayat can be opened in the app. */
    val historyInApp: Boolean get() = organizationCode != null && historyUrl != null && (mitraBank || paperId > 0)
}

interface NoticeRepository {
    suspend fun notices(): Result<NoticePage>

    /** `POST /api/v1/pemberitahuan/{id}/dibaca`. */
    suspend fun markRead(id: String): Result<Unit>
}
