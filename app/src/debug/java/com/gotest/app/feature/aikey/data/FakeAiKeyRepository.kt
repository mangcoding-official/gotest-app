package com.gotest.app.feature.aikey.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.aikey.domain.AiKeyBalance
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.aikey.domain.AiKeyProvider
import com.gotest.app.feature.aikey.domain.AiKeyReply
import com.gotest.app.feature.aikey.domain.AiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyRow
import com.gotest.app.feature.aikey.domain.AiKeyScope
import com.gotest.app.feature.aikey.domain.AiKeyUsage
import com.gotest.app.feature.mitra.data.FakeMitraPortalRepository
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Kunci AI (debug builds only): the account has one Google key, SMA Nusantara (pengelola) one OpenAI key with
 * a balance and its usage, and every other Mitra is refused with `feature_not_in_plan`. A key shorter than 20
 * characters, or one starting with "salah", is refused as the provider would.
 */
@Singleton
class FakeAiKeyRepository
    @Inject
    constructor() : AiKeyRepository {
        private val keys =
            mutableMapOf<AiKeyScope, MutableList<AiKeyRow>>(
                AiKeyScope.Self to mutableListOf(row(1, "google", "abcd", primary = true)),
                AiKeyScope.Mitra(FakeMitraPortalRepository.MANAGER_CODE) to
                    mutableListOf(row(2, "openai", "wxyz", primary = true, hasBalance = true)),
            )
        private var nextId = 10L

        override suspend fun card(scope: AiKeyScope): Result<AiKeyCard> {
            simulateLatency()
            val list = keys[scope] ?: return notInPlan()
            val mitra = scope is AiKeyScope.Mitra
            return Result.success(
                AiKeyCard(
                    available = true,
                    providers = PROVIDERS,
                    keys = list.toList(),
                    guide = "Biaya dari penyedia AI ditagih ke pemilik kunci. Gotest tidak menampilkan kunci lagi.",
                    scope = if (mitra) AiKeyCard.SCOPE_MITRA else AiKeyCard.SCOPE_SELF,
                    usage = if (mitra) AiKeyUsage(produced = 84, generations = 9) else null,
                ),
            )
        }

        override suspend fun save(
            scope: AiKeyScope,
            provider: String,
            secret: String,
        ): Result<AiKeyReply> {
            simulateLatency()
            val list = keys[scope] ?: return notInPlan()
            if (PROVIDERS.none { it.code == provider }) return refused("provider", "Pilih penyedia AI.")
            if (secret.length < MIN_LENGTH || secret.startsWith("salah")) {
                return refused("secret", "Kunci ditolak penyedia. Periksa lagi kuncinya.")
            }
            val saved = row(nextId++, provider, secret.takeLast(MASK_TAIL), primary = list.isEmpty())
            list += saved
            return Result.success(AiKeyReply("Kunci tersimpan dan sudah diuji.", saved))
        }

        override suspend fun test(
            scope: AiKeyScope,
            id: Long,
        ): Result<AiKeyReply> {
            simulateLatency()
            val list = keys[scope] ?: return notInPlan()
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return Result.failure(ApiError(NOT_FOUND, "Kunci tidak ditemukan.", "not_found"))
            list[index] = list[index].copy(testedAt = Instant.now().toString())
            return Result.success(AiKeyReply("Kunci berhasil diuji.", list[index]))
        }

        override suspend fun balance(
            scope: AiKeyScope,
            id: Long,
        ): Result<AiKeyBalance> {
            simulateLatency()
            val key = keys[scope]?.firstOrNull { it.id == id } ?: return notInPlan()
            if (!key.hasBalance) {
                return Result.failure(ApiError(UNPROCESSABLE, "Penyedia tidak memberi tahu saldo.", "provider_error"))
            }
            return Result.success(AiKeyBalance(spend = 3.5, maxBudget = 20.0, remaining = 16.5, resetAt = null))
        }

        override suspend fun delete(
            scope: AiKeyScope,
            id: Long,
        ): Result<Unit> {
            simulateLatency()
            val list = keys[scope] ?: return notInPlan()
            list.removeAll { it.id == id }
            return Result.success(Unit)
        }

        private companion object {
            const val NOT_FOUND = 404
            const val FORBIDDEN = 403
            const val UNPROCESSABLE = 422
            const val MIN_LENGTH = 20
            const val MASK_TAIL = 4

            val PROVIDERS =
                listOf(
                    AiKeyProvider("google", "Google Gemini", "Buat kunci di Google AI Studio, lalu salin ke sini."),
                    AiKeyProvider("openai", "OpenAI", "Buat kunci di platform.openai.com bagian API keys."),
                )

            fun row(
                id: Long,
                provider: String,
                tail: String,
                primary: Boolean = false,
                hasBalance: Boolean = false,
            ) = AiKeyRow(
                id = id,
                provider = provider,
                masked = "••••$tail",
                label = PROVIDERS.first { it.code == provider }.label,
                active = true,
                primary = primary,
                testedAt = Instant.now().toString(),
                hasBalance = hasBalance,
            )

            fun <T> notInPlan(): Result<T> =
                Result.failure(
                    ApiError(FORBIDDEN, "Paket Mitra ini belum termasuk Buat soal dengan AI.", "feature_not_in_plan"),
                )

            fun <T> refused(
                field: String,
                message: String,
            ): Result<T> =
                Result.failure(ApiError(UNPROCESSABLE, message, "validation", mapOf(field to listOf(message))))
        }
    }
