package com.gotest.app.feature.aikey.domain

import com.gotest.app.feature.mitra.domain.PortalReply
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Kunci AI (Ardy, 12 Desember 2026): one's own AI keys, of the account (`akun/kunci-ai`) or of a Mitra
 * (`mitra/{code}/kunci-ai`, pengelola only). The server never sends a key back; the app shows only [AiKeyRow.masked].
 */

/** Whose keys a Kunci AI screen shows: the account's own, or the Mitra [Mitra.code]'s. */
sealed interface AiKeyScope {
    data object Self : AiKeyScope

    data class Mitra(
        val code: String,
    ) : AiKeyScope

    companion object {
        /** The scope of a destination argument: an empty code is the account's own keys. */
        fun of(code: String?): AiKeyScope = if (code.isNullOrBlank()) Self else Mitra(code)
    }
}

/** `GET kunci-ai`. With [available] false the server sends nothing else. */
@Serializable
data class AiKeyCard(
    @SerialName("available") val available: Boolean = false,
    @SerialName("providers") val providers: List<AiKeyProvider> = emptyList(),
    @SerialName("keys") val keys: List<AiKeyRow> = emptyList(),
    @SerialName("guide") val guide: String = "",
    /** `self` or `mitra`. */
    @SerialName("scope") val scope: String = SCOPE_SELF,
    /** The Mitra's last 30 days; null for the account's own keys. */
    @SerialName("usage") val usage: AiKeyUsage? = null,
) {
    companion object {
        const val SCOPE_SELF = "self"
        const val SCOPE_MITRA = "mitra"
    }
}

/** A provider a key can be saved for, with how to get one. */
@Serializable
data class AiKeyProvider(
    @SerialName("code") val code: String,
    @SerialName("label") val label: String,
    @SerialName("guide") val guide: String = "",
)

/** One saved key, as the server shows it: never the key itself, only [masked] ("••••abcd"). */
@Serializable
data class AiKeyRow(
    @SerialName("id") val id: Long,
    @SerialName("provider") val provider: String,
    @SerialName("tier") val tier: String? = null,
    @SerialName("project") val project: String? = null,
    @SerialName("masked") val masked: String,
    @SerialName("label") val label: String,
    @SerialName("active") val active: Boolean = false,
    @SerialName("primary") val primary: Boolean = false,
    @SerialName("testedAt") val testedAt: String? = null,
    @SerialName("lastUsedAt") val lastUsedAt: String? = null,
    /** False when Gotest does not allow this key any more ("Tidak diizinkan Gotest"). */
    @SerialName("allowed") val allowed: Boolean = true,
    /** The provider tells the balance: Cek saldo shows. */
    @SerialName("hasBalance") val hasBalance: Boolean = false,
)

/** What the Mitra's keys did in the last 30 days. */
@Serializable
data class AiKeyUsage(
    @SerialName("produced") val produced: Long = 0,
    @SerialName("inputTokens") val inputTokens: Long = 0,
    @SerialName("outputTokens") val outputTokens: Long = 0,
    @SerialName("generations") val generations: Long = 0,
)

/** `POST kunci-ai` (201) and `POST kunci-ai/{id}/uji`: the server's sentence and the key as saved. */
@Serializable
data class AiKeyReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("key") val key: AiKeyRow? = null,
) : PortalReply

/** `GET kunci-ai/{id}/saldo`, in the provider's own money (US dollars); null when the provider does not say. */
@Serializable
data class AiKeyBalance(
    @SerialName("spend") val spend: Double? = null,
    @SerialName("maxBudget") val maxBudget: Double? = null,
    @SerialName("remaining") val remaining: Double? = null,
    @SerialName("resetAt") val resetAt: String? = null,
)
