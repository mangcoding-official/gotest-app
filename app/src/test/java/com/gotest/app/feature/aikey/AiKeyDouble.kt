package com.gotest.app.feature.aikey

import com.gotest.app.feature.aikey.domain.AiKeyBalance
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.aikey.domain.AiKeyProvider
import com.gotest.app.feature.aikey.domain.AiKeyReply
import com.gotest.app.feature.aikey.domain.AiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyRow
import com.gotest.app.feature.aikey.domain.AiKeyScope

/** Kunci AI for the view model tests: one card, and every call it got. */
class AiKeyDouble(
    var card: Result<AiKeyCard> = Result.success(CARD),
    var saveResult: Result<AiKeyReply> = Result.success(AiKeyReply("Kunci tersimpan.", KEY)),
    var testResult: Result<AiKeyReply> = Result.success(AiKeyReply("Kunci berhasil diuji.", KEY)),
    var balanceResult: Result<AiKeyBalance> = Result.success(AiKeyBalance(remaining = 16.5)),
) : AiKeyRepository {
    var cardLoads = 0
    val scopes = mutableListOf<AiKeyScope>()
    val saved = mutableListOf<Pair<String, String>>()
    val tested = mutableListOf<Long>()
    val balances = mutableListOf<Long>()
    val deleted = mutableListOf<Long>()

    override suspend fun card(scope: AiKeyScope): Result<AiKeyCard> {
        cardLoads++
        scopes += scope
        return card
    }

    override suspend fun save(
        scope: AiKeyScope,
        provider: String,
        secret: String,
    ): Result<AiKeyReply> {
        saved += provider to secret
        return saveResult
    }

    override suspend fun test(
        scope: AiKeyScope,
        id: Long,
    ): Result<AiKeyReply> {
        tested += id
        return testResult
    }

    override suspend fun balance(
        scope: AiKeyScope,
        id: Long,
    ): Result<AiKeyBalance> {
        balances += id
        return balanceResult
    }

    override suspend fun delete(
        scope: AiKeyScope,
        id: Long,
    ): Result<Unit> {
        deleted += id
        return Result.success(Unit)
    }

    companion object {
        val KEY =
            AiKeyRow(
                id = 7,
                provider = "openai",
                masked = "••••wxyz",
                label = "OpenAI",
                active = true,
                primary = true,
                hasBalance = true,
            )
        val NO_BALANCE =
            KEY.copy(id = 8, provider = "google", masked = "••••abcd", label = "Google", hasBalance = false)
        val CARD =
            AiKeyCard(
                available = true,
                providers = listOf(AiKeyProvider("google", "Google Gemini"), AiKeyProvider("openai", "OpenAI")),
                keys = listOf(KEY, NO_BALANCE),
                guide = "Biaya ditagih ke pemilik kunci.",
            )
    }
}
