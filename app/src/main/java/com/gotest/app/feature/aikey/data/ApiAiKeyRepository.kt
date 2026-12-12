package com.gotest.app.feature.aikey.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.aikey.domain.AiKeyBalance
import com.gotest.app.feature.aikey.domain.AiKeyCard
import com.gotest.app.feature.aikey.domain.AiKeyReply
import com.gotest.app.feature.aikey.domain.AiKeyRepository
import com.gotest.app.feature.aikey.domain.AiKeyScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/** The same five calls under `akun/kunci-ai` and `mitra/{code}/kunci-ai`; [base] is the part before `kunci-ai`. */
interface AiKeyApi {
    @GET("api/v1/{base}/kunci-ai")
    suspend fun card(
        @Path("base", encoded = true) base: String,
    ): AiKeyCard

    @POST("api/v1/{base}/kunci-ai")
    suspend fun save(
        @Path("base", encoded = true) base: String,
        @Body body: AiKeySaveBody,
    ): AiKeyReply

    @POST("api/v1/{base}/kunci-ai/{id}/uji")
    suspend fun test(
        @Path("base", encoded = true) base: String,
        @Path("id") id: Long,
    ): AiKeyReply

    @GET("api/v1/{base}/kunci-ai/{id}/saldo")
    suspend fun balance(
        @Path("base", encoded = true) base: String,
        @Path("id") id: Long,
    ): AiKeyBalance

    @DELETE("api/v1/{base}/kunci-ai/{id}")
    suspend fun delete(
        @Path("base", encoded = true) base: String,
        @Path("id") id: Long,
    )
}

/** The one body that carries a key; it is not kept anywhere after the call. */
@Serializable
data class AiKeySaveBody(
    @SerialName("provider") val provider: String,
    @SerialName("secret") val secret: String,
) {
    /** Never prints the key, should this body end up in a log or a crash report. */
    override fun toString(): String = "AiKeySaveBody(provider=$provider)"
}

/** Kunci AI over [AiKeyApi]. */
@Singleton
class ApiAiKeyRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : AiKeyRepository {
        private val api = retrofit.create(AiKeyApi::class.java)

        override suspend fun card(scope: AiKeyScope): Result<AiKeyCard> = apiCall(json) { api.card(scope.base()) }

        override suspend fun save(
            scope: AiKeyScope,
            provider: String,
            secret: String,
        ): Result<AiKeyReply> = apiCall(json) { api.save(scope.base(), AiKeySaveBody(provider, secret)) }

        override suspend fun test(
            scope: AiKeyScope,
            id: Long,
        ): Result<AiKeyReply> = apiCall(json) { api.test(scope.base(), id) }

        override suspend fun balance(
            scope: AiKeyScope,
            id: Long,
        ): Result<AiKeyBalance> = apiCall(json) { api.balance(scope.base(), id) }

        override suspend fun delete(
            scope: AiKeyScope,
            id: Long,
        ): Result<Unit> = apiCall(json) { api.delete(scope.base(), id) }
    }

/** `akun`, or `mitra/{code}` with the code escaped as one path part. */
internal fun AiKeyScope.base(): String =
    when (this) {
        AiKeyScope.Self -> "akun"
        is AiKeyScope.Mitra -> "mitra/" + URLEncoder.encode(code, "UTF-8").replace("+", "%20")
    }
