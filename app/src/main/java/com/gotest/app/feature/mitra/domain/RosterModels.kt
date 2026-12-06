package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Unggah Daftar (API H2, API-K10, T-025): `POST siswa/unggah` checks the file and answers `rosterPreview`;
 * `POST siswa/unggah/{token}` sends it and answers `rosterResult`. The checked rows wait 30 minutes on the server.
 */

@Serializable
data class RosterPreviewReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("rosterPreview") val rosterPreview: RosterPreview,
) : PortalReply

@Serializable
data class RosterPreview(
    @SerialName("token") val token: String,
    @SerialName("rows") val rows: List<RosterRow> = emptyList(),
    /** Null for a plan without a seat limit. */
    @SerialName("seatsLeft") val seatsLeft: Int? = null,
    /** Rows past the entry limit, marked `seats_full` and not sent. */
    @SerialName("seatsShort") val seatsShort: Int = 0,
) {
    fun count(status: String): Int = rows.count { it.status == status }

    /** Rows that take a seat: invitations and child accounts. */
    val seatRows: Int get() = count(RosterRow.OK) + count(RosterRow.CHILD)

    /** What "Proses {n} baris" sends (web RosterPreviewDialog `acting`). */
    val acting: Int
        get() {
            val fitting = seatsLeft?.let { minOf(seatRows, it) } ?: seatRows
            return fitting + count(RosterRow.MEMBER_TO_CLASS)
        }

    val showsClass: Boolean get() = rows.any { it.className != null }
}

@Serializable
data class RosterRow(
    @SerialName("row") val row: Int,
    @SerialName("name") val name: String = "",
    @SerialName("email") val email: String = "",
    /** The class the row names, as found in the Mitra or as typed. */
    @SerialName("class") val className: String? = null,
    @SerialName("status") val status: String,
) {
    /** Kirim acts on it (green), it needs nothing (grey), or it is refused (red). */
    val goes: Boolean get() = status in GO
    val needsNothing: Boolean get() = status in NOTHING

    companion object {
        const val OK = "ok"
        const val CHILD = "child"
        const val MEMBER_TO_CLASS = "member_to_class"
        private val GO = setOf(OK, CHILD, MEMBER_TO_CLASS)
        private val NOTHING = setOf("in_class", "member")
    }
}

@Serializable
data class RosterResultReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("rosterResult") val rosterResult: RosterResult,
) : PortalReply

@Serializable
data class RosterResult(
    @SerialName("created") val created: Int = 0,
    @SerialName("skipped") val skipped: Int = 0,
    @SerialName("skippedReasons") val skippedReasons: List<SkippedReason> = emptyList(),
    /** Making child accounts stopped part way; the accounts already made are in the PIN file. */
    @SerialName("childError") val childError: Boolean = false,
    @SerialName("toClass") val toClass: Int = 0,
    @SerialName("children") val children: Int = 0,
    @SerialName("downloadUrl") val downloadUrl: String? = null,
    /** Null without child accounts; the PIN file can be taken once. */
    @SerialName("childLoginUrl") val childLoginUrl: String? = null,
)

@Serializable
data class SkippedReason(
    @SerialName("reason") val reason: String,
    @SerialName("count") val count: Int,
)

/** A list the pengelola picked on the phone, read before it is sent. */
class RosterUpload(
    val bytes: ByteArray,
    val fileName: String,
    val mime: String,
)
