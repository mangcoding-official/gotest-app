package com.gotest.app.feature.aikey.domain

/**
 * Kunci AI of the account or of a Mitra. A failure is an [com.gotest.app.core.network.ApiError] (403 for a member who
 * is not pengelola, or `feature_not_in_plan`; 422 `validation` on `secret` or `provider`, or `provider_error` for
 * Cek saldo), or an IOException offline.
 */
interface AiKeyRepository {
    suspend fun card(scope: AiKeyScope): Result<AiKeyCard>

    /** Sends [secret] once; the server tests it with the provider before it saves it. */
    suspend fun save(
        scope: AiKeyScope,
        provider: String,
        secret: String,
    ): Result<AiKeyReply>

    suspend fun test(
        scope: AiKeyScope,
        id: Long,
    ): Result<AiKeyReply>

    suspend fun balance(
        scope: AiKeyScope,
        id: Long,
    ): Result<AiKeyBalance>

    suspend fun delete(
        scope: AiKeyScope,
        id: Long,
    ): Result<Unit>
}
