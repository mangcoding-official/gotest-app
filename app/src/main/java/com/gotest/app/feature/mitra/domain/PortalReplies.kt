package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * What a write of the portal answers (API H2, H3): `{message, ...}`, then the app loads the page again like Inertia.
 * Where the web flashes `invitationLink`, `joinCodeLink`, `childLogin`, `rosterPreview`, or `rosterResult`, the API
 * sends it in the answer.
 */

/** Every answer carries the web's sentence for the action, or null when the web shows none. */
interface PortalReply {
    val message: String?
}

@Serializable
data class ActionReply(
    @SerialName("message") override val message: String? = null,
) : PortalReply

/** Buat kelas and Buat akun pengajar: the new class or member. */
@Serializable
data class CreatedReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("id") val id: Long,
) : PortalReply

@Serializable
data class InvitationReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("invitationLink") val invitationLink: InvitationLink,
) : PortalReply

/** The link of an invitation, shown once to copy or send. */
@Serializable
data class InvitationLink(
    @SerialName("email") val email: String,
    @SerialName("url") val url: String,
    @SerialName("expiresDays") val expiresDays: Int = 7,
    /** The link also goes out by WhatsApp (DEC-125). */
    @SerialName("whatsapp") val whatsapp: Boolean = false,
    /** Buat Tautan Baru: the earlier link stops working. */
    @SerialName("refreshed") val refreshed: Boolean = false,
)

@Serializable
data class JoinCodeReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("joinCodeLink") val joinCodeLink: JoinCodeLink,
) : PortalReply

@Serializable
data class JoinCodeLink(
    @SerialName("label") val label: String,
    @SerialName("url") val url: String,
    @SerialName("code") val code: String,
)

@Serializable
data class ChildLoginReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("childLogin") val childLogin: ChildLogin,
) : PortalReply

/** How a child signs in; the PIN is in this answer once and is kept nowhere (preflight API 6). */
@Serializable
data class ChildLogin(
    @SerialName("name") val name: String,
    @SerialName("familyCode") val familyCode: String,
    @SerialName("pin") val pin: String,
    @SerialName("loginUrl") val loginUrl: String,
) {
    /** What a parent sends to the child: the app's steps first, the web address last (T-061 L5). */
    fun message(): String =
        listOf(
            "Halo $name! Ini cara masuk ke Gotest:",
            "1. Buka aplikasi Gotest, lalu Masuk.",
            "2. Pilih Masuk dengan kode keluarga, lalu ketik kode $familyCode.",
            "3. Pilih nama $name, lalu ketik PIN.",
            "PIN: $pin",
            "Lewat peramban: $loginUrl",
        ).joinToString("\n")
}

/** Beri Premium and Lepas Premium (paket-plan 6b.6): the server's sentence and the seats now. */
@Serializable
data class PremiumReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("premium") val premium: PremiumSeats? = null,
) : PortalReply

/** A file the portal hands over (data anak, links CSV, PINs), with the name the server gave it. */
class PortalFile(
    val bytes: ByteArray,
    val fileName: String,
    val mime: String,
)
