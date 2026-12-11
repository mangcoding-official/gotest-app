package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Gerbang Mitra in the app (owner direction 8 December 2026, the same rules as the web gate `/daftar-mitra`):
 * Jenis, Akun (a guest only), Data Mitra dan paket, and Tambah anak for a keluarga. No prices anywhere (DEC-185).
 */

/** One kind of Mitra of `GET /daftar-mitra/pilihan`: registered by the account itself, or through the team. */
@Serializable
data class GateKind(
    @SerialName("value") val value: String,
    @SerialName("label") val label: String,
    @SerialName("mode") val mode: String = MODE_TEAM,
    /** NPSN of a sekolah, NIB of a bimbel or guru (may be optional), null for a keluarga (server PartnerRegistry). */
    @SerialName("registry") val registry: GateRegistry? = null,
) {
    val viaTeam: Boolean get() = mode != MODE_SELF

    companion object {
        const val MODE_SELF = "sendiri"
        const val MODE_TEAM = "tim"
        const val FAMILY = "keluarga"
    }
}

/** `GET /daftar-mitra/pilihan`, for a guest too; [teamWhatsapp] is the team's `62…` number, or null. */
@Serializable
data class GateOptions(
    @SerialName("jenis") val kinds: List<GateKind> = emptyList(),
    @SerialName("tim_whatsapp") val teamWhatsapp: String? = null,
)

/** NPSN of a sekolah or NIB of a bimbel or guru (web PartnerRegistry::FIELDS). */
@Serializable
data class GateRegistry(
    @SerialName("field") val field: String,
    @SerialName("label") val label: String,
    @SerialName("digits") val digits: Int,
    @SerialName("required") val required: Boolean = false,
)

/** Why this account may not register a Mitra now: `team`, `child`, or `limit`. */
@Serializable
data class GateRefusal(
    @SerialName("message") val message: String,
    @SerialName("reason") val reason: String = "",
) {
    /** The web offers "Kembali ke Gotest" except to a team account. */
    val offersBack: Boolean get() = reason != REASON_TEAM

    private companion object {
        const val REASON_TEAM = "team"
    }
}

/** A Mitra this account already runs, with the code of its portal. */
@Serializable
data class GateOwned(
    @SerialName("name") val name: String,
    @SerialName("code") val code: String,
)

/** A plan for the masa coba, without a price; [adults] and [children] are null when not limited. */
@Serializable
data class GatePlan(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("adults") val adults: Int? = null,
    @SerialName("children") val children: Int? = null,
)

/** `GET /mitra/daftar?jenis=`: the Data Mitra dan paket step for the signed-in account. */
@Serializable
data class GateDetails(
    @SerialName("type") val type: String,
    @SerialName("typeLabel") val typeLabel: String = "",
    @SerialName("defaultName") val defaultName: String = "",
    @SerialName("registry") val registry: GateRegistry? = null,
    @SerialName("refusal") val refusal: GateRefusal? = null,
    @SerialName("owned") val owned: List<GateOwned> = emptyList(),
    @SerialName("plans") val plans: List<GatePlan> = emptyList(),
    @SerialName("trialDays") val trialDays: Int? = null,
    @SerialName("trialUsed") val trialUsed: Boolean = false,
)

/** What "Buat Mitra" sends; empty texts are left out of the request. */
data class GateRegistration(
    val type: String,
    val name: String,
    val registry: GateRegistry? = null,
    val registryValue: String = "",
    val planId: Long? = null,
)

@Serializable
data class GateOrganization(
    @SerialName("code") val code: String,
    @SerialName("name") val name: String,
    @SerialName("type") val type: String,
)

/** `POST /mitra/daftar` (201): [next] is `anak` (Tambah anak) or `beranda` (the portal). */
@Serializable
data class GateCreated(
    @SerialName("organization") val organization: GateOrganization,
    @SerialName("next") val next: String = NEXT_HOME,
    @SerialName("trial_ends_at") val trialEndsAt: String? = null,
) {
    val addsChildren: Boolean get() = next == NEXT_CHILDREN

    companion object {
        const val NEXT_CHILDREN = "anak"
        const val NEXT_HOME = "beranda"
    }
}

/** Hubungi tim Gotest (web Mitra/Onboarding/Contact); empty optional texts are left out of the request. */
data class TeamContactForm(
    val organizationName: String,
    val type: String,
    val registry: String = "",
    val contactName: String,
    val whatsapp: String,
    val email: String = "",
    val studentEstimate: String = "",
    val message: String = "",
)

@Serializable
data class TeamContactReply(
    @SerialName("pesan") val message: String,
)

/**
 * The step numbers of the gate, as the web's `PartnerOnboarding::steps`: Jenis is 1 and a guest has Akun. A keluarga
 * skips Jenis and ends with Tambah anak (T-061).
 */
data class GateSteps(
    val account: Int?,
    val details: Int,
    val children: Int?,
) {
    val total: Int get() = children ?: details

    companion object {
        fun of(
            type: String,
            guest: Boolean,
        ): GateSteps {
            // A keluarga starts from "Daftar sebagai orang tua", which already picks the kind: Akun, Data keluarga,
            // and Tambah anak are its steps (T-061 L2).
            if (type == GateKind.FAMILY) {
                val details = if (guest) FAMILY_GUEST_DETAILS else 1
                return GateSteps(account = if (guest) 1 else null, details = details, children = details + 1)
            }
            val details = if (guest) GUEST_DETAILS else DETAILS
            return GateSteps(
                account = if (guest) ACCOUNT else null,
                details = details,
                children = null,
            )
        }

        private const val ACCOUNT = 2
        private const val DETAILS = 2
        private const val GUEST_DETAILS = 3
        private const val FAMILY_GUEST_DETAILS = 2
    }
}

interface MitraGateRepository {
    suspend fun options(): Result<GateOptions>

    /** 422 `lewat_tim` for a kind registered through the team. */
    suspend fun details(type: String): Result<GateDetails>

    suspend fun register(form: GateRegistration): Result<GateCreated>

    /** The server's thanks (`pesan`); 429 when this network sent too many. */
    suspend fun contactTeam(form: TeamContactForm): Result<String>
}
