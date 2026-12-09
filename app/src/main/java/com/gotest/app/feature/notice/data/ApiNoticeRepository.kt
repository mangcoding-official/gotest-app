package com.gotest.app.feature.notice.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.notice.domain.NoticePage
import com.gotest.app.feature.notice.domain.NoticeRepository
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import javax.inject.Inject
import javax.inject.Singleton

/** Pemberitahuan (Api/V1/NotificationController, keputusan Ardy 9 Desember 2026). */
interface NoticeApi {
    @GET("api/v1/pemberitahuan")
    suspend fun notices(): NoticePage

    /** `{ok: true}`. */
    @POST("api/v1/pemberitahuan/{notification}/dibaca")
    suspend fun read(
        @Path("notification") id: String,
    ): JsonObject
}

@Singleton
class ApiNoticeRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : NoticeRepository {
        private val api = retrofit.create(NoticeApi::class.java)

        override suspend fun notices(): Result<NoticePage> = apiCall(json) { api.notices() }

        override suspend fun markRead(id: String): Result<Unit> = apiCall(json) { api.read(id) }.map { }
    }
