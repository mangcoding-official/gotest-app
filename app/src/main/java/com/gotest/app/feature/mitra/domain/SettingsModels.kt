package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Pengaturan, Catatan Aktivitas, and Panduan of the portal (API H1, SettingsPortal), the web's Mitra/Settings,
 * Mitra/Activity, and Mitra/Guide props, camelCase like the web. The app reads no price, order, or AI key: the API
 * sends none for Ajukan paket (API-K12 = A), and payments stay on gotest.id; AI keys have their own Kunci AI screen.
 */

@Serializable
data class SettingsPage(
    @SerialName("organization") val organization: MitraRef,
    /** "Sekolah", "Bimbel", "Guru", "Keluarga". */
    @SerialName("typeLabel") val typeLabel: String = "",
    /** NPSN (sekolah) or NIB (bimbel, guru); null for a keluarga. */
    @SerialName("registry") val registry: PartnerRegistry? = null,
    @SerialName("subscription") val subscription: SettingsSubscription? = null,
    @SerialName("planRequest") val planRequest: PlanRequest = PlanRequest(),
    /** Isi paket of the running plan (paket-plan 6a.5). */
    @SerialName("features") val features: PlanFeatureNames? = null,
    @SerialName("seats") val seats: StudentSeats = StudentSeats(),
    /** Kursi tambahan and Premium siswa (snake_case like SeatOrders::panel); the app reads the counts only. */
    @SerialName("seatPanel") val seatPanel: SettingsSeatPanel? = null,
    @SerialName("teachers") val teachers: PortalTeachers = PortalTeachers(),
    @SerialName("history") val history: List<PlanHistory> = emptyList(),
    @SerialName("managers") val managers: List<PortalManager> = emptyList(),
)

/** The NPSN or NIB field of this kind of Mitra and its value (PartnerRegistry::payload). */
@Serializable
data class PartnerRegistry(
    /** `npsn` or `nib`: the field sent to `PUT pengaturan/lembaga`. */
    @SerialName("field") val field: String,
    @SerialName("label") val label: String,
    @SerialName("digits") val digits: Int,
    @SerialName("required") val required: Boolean = false,
    @SerialName("value") val value: String? = null,
)

@Serializable
data class SettingsSubscription(
    @SerialName("planName") val planName: String,
    @SerialName("seatLimit") val seatLimit: Int? = null,
    @SerialName("teacherLimit") val teacherLimit: Int? = null,
    @SerialName("startsAt") val startsAt: String,
    @SerialName("endsAt") val endsAt: String,
    /** Gratis Keluarga runs as long as the Mitra is active. */
    @SerialName("noEndDate") val noEndDate: Boolean = false,
    /** "Masa coba sampai ..." for a masa coba or promo. */
    @SerialName("trialEndsAt") val trialEndsAt: String? = null,
)

/** Ajukan paket (K2): the paid plans that fit this Mitra, without their price, and whether one is being handled. */
@Serializable
data class PlanRequest(
    @SerialName("options") val options: List<PlanOption> = emptyList(),
    @SerialName("pending") val pending: Boolean = false,
)

@Serializable
data class PlanOption(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    /** Null for no limit. */
    @SerialName("seatLimit") val seatLimit: Int? = null,
    /** Null for no limit, 0 when the plan has no teachers. */
    @SerialName("teacherLimit") val teacherLimit: Int? = null,
    @SerialName("durationMonths") val durationMonths: Int = 0,
    /** Every member is Premium on Gotest too. */
    @SerialName("premiumMembers") val premiumMembers: Boolean = false,
)

@Serializable
data class PlanFeatureNames(
    @SerialName("included") val included: List<String> = emptyList(),
    @SerialName("excluded") val excluded: List<String> = emptyList(),
)

@Serializable
data class SettingsSeatPanel(
    @SerialName("extra_seats") val extraSeats: Int = 0,
    @SerialName("premium") val premium: PremiumSeats? = null,
)

@Serializable
data class PlanHistory(
    @SerialName("id") val id: Long,
    @SerialName("planName") val planName: String,
    @SerialName("startsAt") val startsAt: String,
    @SerialName("endsAt") val endsAt: String,
    @SerialName("current") val current: Boolean = false,
)

@Serializable
data class PortalManager(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String? = null,
    @SerialName("email") val email: String? = null,
)

/** `PUT pengaturan/lembaga`: the number as saved. */
@Serializable
data class RegistryReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("registry") val registry: PartnerRegistry? = null,
) : PortalReply

/** `GET aktivitas`: one page of 50, newest first. */
@Serializable
data class ActivityPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("entries") val entries: ActivityEntries = ActivityEntries(),
)

/** Laravel's page: the app reads its rows and where it is; `page` asks for the next one. */
@Serializable
data class ActivityEntries(
    @SerialName("data") val data: List<ActivityEntry> = emptyList(),
    @SerialName("current_page") val currentPage: Int = 1,
    @SerialName("last_page") val lastPage: Int = 1,
    @SerialName("total") val total: Int = 0,
) {
    val hasMore: Boolean get() = currentPage < lastPage
}

@Serializable
data class ActivityEntry(
    @SerialName("id") val id: Long,
    /** An instant (ISO 8601). */
    @SerialName("at") val at: String,
    /** The member's name, "Tim konten Gotest", or "Akun terhapus". */
    @SerialName("actor") val actor: String,
    /** `pengelola`, `pengajar`, `siswa`; null for the content team. */
    @SerialName("role") val role: String? = null,
    @SerialName("action") val action: String,
    /** The model's short name, such as `ExamSession`. */
    @SerialName("subjectType") val subjectType: String? = null,
    @SerialName("subjectLabel") val subjectLabel: String? = null,
)

/** `GET panduan`: the parts of the guide follow the role and the plan. */
@Serializable
data class GuidePage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("role") val role: String = MitraPortalPage.ROLE_MANAGER,
    @SerialName("plan") val plan: GuidePlan? = null,
    @SerialName("seats") val seats: StudentSeats = StudentSeats(),
    /** A Mitra that never had a plan reads how to choose one, instead of that its plan ended. */
    @SerialName("neverHadPlan") val neverHadPlan: Boolean = false,
    /** "Buat dengan AI" shows in this member's Bank Soal (the same server rule); AI stays on gotest.id. */
    @SerialName("aiAvailable") val aiAvailable: Boolean = false,
) {
    val isManager: Boolean get() = role == MitraPortalPage.ROLE_MANAGER
}

@Serializable
data class GuidePlan(
    @SerialName("name") val name: String,
    @SerialName("seatLimit") val seatLimit: Int? = null,
    @SerialName("teacherLimit") val teacherLimit: Int? = null,
    @SerialName("endsAt") val endsAt: String,
)
