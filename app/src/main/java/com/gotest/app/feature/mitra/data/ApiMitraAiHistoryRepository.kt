package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import retrofit2.http.GET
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
    }
