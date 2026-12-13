package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Beranda of the Mitra portal, `GET /mitra/{code}` (API H1, T-035): the web's Mitra/Dashboard props plus the
 * "Mulai dari sini" counts (StudentPortal::dashboard + startCounts). camelCase like the web; the `seats` panel keeps
 * the snake_case keys of SeatOrders::panel. Prices and seat orders are read nowhere: the app sells nothing.
 */

@Serializable
data class MitraPortalPage(
    @SerialName("organization") val organization: MitraRef,
    /** `pengelola` or `pengajar`. */
    @SerialName("role") val role: String,
    /** Pemeriksaan Komunitas of the last 14 days, the pengelola's only. */
    @SerialName("communityNews") val communityNews: List<CommunityNews> = emptyList(),
    /** The pengelola's seats with the seat state; a pengajar gets counts and state only. */
    @SerialName("seats") val seats: PortalSeats? = null,
    /** The pengelola's only. */
    @SerialName("teachers") val teachers: PortalTeachers? = null,
    /** The pengelola's only, while a plan runs. */
    @SerialName("subscription") val subscription: PortalSubscription? = null,
    @SerialName("planActive") val planActive: Boolean = false,
    /** A Mitra that never had a plan is asked to choose one instead of being told its plan ended. */
    @SerialName("neverHadPlan") val neverHadPlan: Boolean = false,
    @SerialName("classesCount") val classesCount: Int = 0,
    @SerialName("studentsCount") val studentsCount: Int = 0,
    /** Students who worked on a school Try Out or Latihan in the last 7 days. */
    @SerialName("activeStudents") val activeStudents: Int = 0,
    @SerialName("upcomingSessions") val upcomingSessions: List<UpcomingSession> = emptyList(),
    /** Null when the Bank Soal is closed to this Mitra: the "soal" step is left out. */
    @SerialName("bankQuestionsCount") val bankQuestionsCount: Int? = null,
    /** Null when Latihan is not in the plan: the "latihan" step is left out. */
    @SerialName("publishedPracticeCount") val publishedPracticeCount: Int? = null,
    /** Each child of a keluarga (T-060 BE-1, T-108); null for any other Mitra or from an older server. */
    @SerialName("children") val children: List<FamilyChildRow>? = null,
) {
    val isManager: Boolean get() = role == ROLE_MANAGER

    companion object {
        const val ROLE_MANAGER = "pengelola"
    }
}

/**
 * The seat state (paket-plan 6b.2, 6b.3). [used], [unlimited] come with the pengelola's panel only
 * (OrganizationMembershipService::seats); [active] and [pending] come for both roles.
 */
@Serializable
data class PortalSeats(
    @SerialName("limit") val limit: Int? = null,
    @SerialName("entry_limit") val entryLimit: Int? = null,
    @SerialName("plan_seats") val planSeats: Int? = null,
    @SerialName("extra_seats") val extraSeats: Int = 0,
    @SerialName("active") val active: Int = 0,
    @SerialName("pending") val pending: Int = 0,
    /** `normal`, `near`, `tolerance`, or `full`. */
    @SerialName("state") val state: String = STATE_NORMAL,
    /** The web's sentence for the state; null while `normal`. */
    @SerialName("message") val message: String? = null,
    @SerialName("used") val used: Int? = null,
    @SerialName("unlimited") val unlimited: Boolean = false,
    /** Students refused at the door in the last 7 days. */
    @SerialName("rejected_7d") val rejectedLastWeek: Int = 0,
) {
    companion object {
        const val STATE_NORMAL = "normal"
        const val STATE_NEAR = "near"
        const val STATE_TOLERANCE = "tolerance"
        const val STATE_FULL = "full"
    }
}

/** Teachers against the plan's teacher limit; a null limit means no limit. */
@Serializable
data class PortalTeachers(
    @SerialName("used") val used: Int = 0,
    @SerialName("pending") val pending: Int = 0,
    @SerialName("limit") val limit: Int? = null,
)

@Serializable
data class PortalSubscription(
    @SerialName("planName") val planName: String,
    @SerialName("endsAt") val endsAt: String,
    /** Gratis Keluarga runs without an end date. */
    @SerialName("noEndDate") val noEndDate: Boolean = false,
    /** A masa coba (`source` trial); false from a server without it (uji ruang keluarga 13 Des, T3). */
    @SerialName("trial") val trial: Boolean = false,
)

@Serializable
data class UpcomingSession(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    /** `scheduled`, `running`, or `closed`. */
    @SerialName("state") val state: String,
    @SerialName("startsAt") val startsAt: String,
) {
    val isRunning: Boolean get() = state == STATE_RUNNING

    companion object {
        const val STATE_RUNNING = "running"
    }
}

/** One result of Pemeriksaan Komunitas (F6-4). */
@Serializable
data class CommunityNews(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    /** `practice` or `tryout`. */
    @SerialName("mode") val mode: String,
    @SerialName("packageId") val packageId: Long? = null,
    @SerialName("approved") val approved: Boolean = false,
    @SerialName("reason") val reason: String? = null,
    @SerialName("reviewedAt") val reviewedAt: String? = null,
) {
    companion object {
        const val MODE_PRACTICE = "practice"
    }
}
