package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiHistoryCleared
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiHistoryRemoved
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

/** Riwayat Buat dengan AI: [place] is `bank-soal` or `ujian/{assessment}`, as for [MitraAiApi]. */
interface MitraAiHistoryApi {
    @GET("api/v1/mitra/{code}/{place}/ai/riwayat")
    suspend fun history(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Query("halaman") page: Int,
    ): AiHistoryPage

    @POST("api/v1/mitra/{code}/{place}/ai/riwayat/{generation}/lanjutkan")
    suspend fun resume(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") generation: Long,
    ): AiGeneration

    @DELETE("api/v1/mitra/{code}/{place}/ai/riwayat/{generation}")
    suspend fun delete(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") generation: Long,
    ): AiHistoryRemoved

    @DELETE("api/v1/mitra/{code}/{place}/ai/riwayat")
    suspend fun clear(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
    ): AiHistoryCleared
}

/** Riwayat Buat dengan AI over [MitraAiHistoryApi]. */
@Singleton
class ApiMitraAiHistoryRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraAiHistoryRepository {
        private val api = retrofit.create(MitraAiHistoryApi::class.java)

        override suspend fun history(
            code: String,
            target: AiTarget,
            page: Int,
        ): Result<AiHistoryPage> = apiCall(json) { api.history(code, target.place(), page.coerceAtLeast(1)) }

        override suspend fun resume(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiGeneration> = apiCall(json) { api.resume(code, target.place(), generation) }

        override suspend fun delete(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiHistoryRemoved> = apiCall(json) { api.delete(code, target.place(), generation) }

        override suspend fun clear(
            code: String,
            target: AiTarget,
        ): Result<AiHistoryCleared> = apiCall(json) { api.clear(code, target.place()) }
    }
