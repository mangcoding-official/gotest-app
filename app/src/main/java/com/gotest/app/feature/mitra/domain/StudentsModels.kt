package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * The Siswa/Anak page of the portal, `GET /mitra/{code}/siswa` (API H2, T-058 A4-2a): the web's Mitra/Students props
 * from StudentPortal::students, camelCase like the web. `seatPanel` keeps only the Premium siswa seats the Mitra
 * already holds; its prices, order, and buy switches are read nowhere, because the app sells nothing (Play policy).
 */

@Serializable
data class StudentsPage(
    @SerialName("organization") val organization: MitraRef,
    /** The pengelola does everything here; a pengajar of a keluarga only the child accounts (K-F5c). */
    @SerialName("canManageStudents") val canManageStudents: Boolean = false,
    /** DEC-125: an invitation may go to a WhatsApp number. */
    @SerialName("inviteByPhone") val inviteByPhone: Boolean = false,
    /** Null for a pengajar of a keluarga. */
    @SerialName("seats") val seats: StudentSeats? = null,
    @SerialName("seatPanel") val seatPanel: StudentSeatPanel? = null,
    /** A keluarga or guru Mitra adds child accounts (F5, DEC-145). */
    @SerialName("canAddChild") val canAddChild: Boolean = false,
    /** Unggah Daftar reads a class column (Guru, Sekolah, Bimbel); false only in a keluarga (T-025). */
    @SerialName("rosterClasses") val rosterClasses: Boolean = false,
    /** In a Mitra Guru a row without an email becomes a child account (T-025). */
    @SerialName("rosterChildren") val rosterChildren: Boolean = false,
    @SerialName("familyCode") val familyCode: String? = null,
    @SerialName("childLoginUrl") val childLoginUrl: String = "",
    @SerialName("replacements") val replacements: ChildReplacements = ChildReplacements(),
    /** Children removed with Keluarkan whose data is still kept (AU-D01): download or delete only. */
    @SerialName("removedChildren") val removedChildren: List<RemovedChild> = emptyList(),
    @SerialName("students") val students: List<PortalStudent> = emptyList(),
    @SerialName("joinCodes") val joinCodes: List<JoinCode> = emptyList(),
    @SerialName("invitations") val invitations: List<PortalInvitation> = emptyList(),
) {
    /** Full at the entry limit: the quota plus the tolerance (paket-plan 6b.2). */
    val full: Boolean get() = seats?.full == true

    /** No running plan: nobody can be added until the plan is renewed. */
    val noPlan: Boolean get() = seats?.noPlan == true

    /** Premium siswa seats the Mitra holds; null when it holds none (paket-plan 6b.6). */
    val premium: PremiumSeats?
        get() = seatPanel?.premium?.takeIf { canManageStudents && it.seats > 0 }
}

@Serializable
data class StudentSeats(
    @SerialName("used") val used: Int = 0,
    @SerialName("pending") val pending: Int = 0,
    @SerialName("limit") val limit: Int? = null,
    @SerialName("unlimited") val unlimited: Boolean = false,
    @SerialName("entryLimit") val entryLimit: Int? = null,
) {
    val full: Boolean get() = limit != null && used + pending >= (entryLimit ?: limit)
    val noPlan: Boolean get() = limit == null && !unlimited
}

/** SeatOrders::panel, of which the app reads the Premium siswa seats only. */
@Serializable
data class StudentSeatPanel(
    @SerialName("premium") val premium: PremiumSeats? = null,
)

@Serializable
data class PremiumSeats(
    @SerialName("seats") val seats: Int = 0,
    @SerialName("used") val used: Int = 0,
) {
    val left: Int get() = (seats - used).coerceAtLeast(0)
}

/** "Penggantian anak: 1 dari 2 dalam 12 bulan", a keluarga's only (DEC-126 butir 4); null limit elsewhere. */
@Serializable
data class ChildReplacements(
    @SerialName("used") val used: Int = 0,
    @SerialName("limit") val limit: Int? = null,
)

@Serializable
data class RemovedChild(
    @SerialName("memberId") val memberId: Long,
    @SerialName("name") val name: String? = null,
    @SerialName("removedAt") val removedAt: String? = null,
    @SerialName("canDownload") val canDownload: Boolean = false,
    @SerialName("canDelete") val canDelete: Boolean = false,
)

@Serializable
data class PortalStudent(
    /** The membership id: Keluarkan, child actions, and Premium go by it. */
    @SerialName("id") val id: Long,
    /** The account id: the progress page goes by it. */
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String? = null,
    @SerialName("email") val email: String? = null,
    @SerialName("joinedAt") val joinedAt: String? = null,
    @SerialName("canOpenProgress") val canOpenProgress: Boolean = false,
    /** A child account, without email or number (F5). */
    @SerialName("managed") val managed: Boolean = false,
    @SerialName("educationLevel") val educationLevel: String? = null,
    @SerialName("examTarget") val examTarget: String? = null,
    /** `Y-m-d`. */
    @SerialName("examDate") val examDate: String? = null,
    @SerialName("premium") val premium: Boolean = false,
    /** A keluarga's child only: activity, last attempt, and subjects; null elsewhere and from an older server. */
    @SerialName("stats") val stats: ChildStats? = null,
)

/** An event code (kode event). */
@Serializable
data class JoinCode(
    @SerialName("id") val id: Long,
    @SerialName("label") val label: String,
    @SerialName("code") val code: String,
    @SerialName("url") val url: String,
    @SerialName("quota") val quota: Int? = null,
    @SerialName("used") val used: Int = 0,
    @SerialName("expiresAt") val expiresAt: String,
    @SerialName("open") val open: Boolean = false,
)

/** An open invitation of a student or a teacher. */
@Serializable
data class PortalInvitation(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String? = null,
    @SerialName("email") val email: String,
    @SerialName("expiresAt") val expiresAt: String,
    @SerialName("expired") val expired: Boolean = false,
    /** `queued`, `sent`, or `failed` for an invitation to a WhatsApp number (AU-F02); students only. */
    @SerialName("delivery") val delivery: String? = null,
) {
    companion object {
        const val DELIVERY_QUEUED = "queued"
        const val DELIVERY_SENT = "sent"
        const val DELIVERY_FAILED = "failed"
    }
}
