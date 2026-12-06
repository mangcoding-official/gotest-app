package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AddToPlanBody
import com.gotest.app.feature.mitra.domain.AddToPlanReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.DiscoverPreview
import com.gotest.app.feature.mitra.domain.ParticipantsBody
import com.gotest.app.feature.mitra.domain.PracticeBody
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.SessionBody
import com.gotest.app.feature.mitra.domain.SessionDetailPage
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.domain.TargetsBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import retrofit2.http.Streaming

/** Try Out sekolah of the portal (API H4, T-036). */
interface MitraSessionApi {
    @GET("api/v1/mitra/{code}/simulasi")
    suspend fun sessions(
        @Path("code") code: String,
    ): SessionsPage

    @GET("api/v1/mitra/{code}/simulasi/{session}")
    suspend fun session(
        @Path("code") code: String,
        @Path("session") session: Long,
    ): SessionDetailPage

    @POST("api/v1/mitra/{code}/simulasi")
    suspend fun create(
        @Path("code") code: String,
        @Body body: SessionBody,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/simulasi/{session}/peserta")
    suspend fun participants(
        @Path("code") code: String,
        @Path("session") session: Long,
        @Body body: ParticipantsBody,
    ): ActionReply

    @POST("api/v1/mitra/{code}/simulasi/{session}/batal")
    suspend fun cancel(
        @Path("code") code: String,
        @Path("session") session: Long,
    ): ActionReply

    @Streaming
    @GET("api/v1/mitra/{code}/simulasi/{session}/unduh")
    suspend fun export(
        @Path("code") code: String,
        @Path("session") session: Long,
    ): Response<ResponseBody>
}

/** Latihan sekolah of the portal (API H4, T-036; `canCreate`, `planEnded`, and `?salin=` since T-058). */
interface MitraPracticeApi {
    @GET("api/v1/mitra/{code}/latihan")
    suspend fun practice(
        @Path("code") code: String,
        @Query("salin") copyFrom: Long?,
    ): PracticePage

    @GET("api/v1/mitra/{code}/latihan/{package}")
    suspend fun practicePackage(
        @Path("code") code: String,
        @Path("package") packageId: Long,
    ): PracticeDetailPage

    @POST("api/v1/mitra/{code}/latihan")
    suspend fun create(
        @Path("code") code: String,
        @Body body: PracticeBody,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/latihan/{package}/kelas")
    suspend fun targets(
        @Path("code") code: String,
        @Path("package") packageId: Long,
        @Body body: TargetsBody,
    ): ActionReply

    @POST("api/v1/mitra/{code}/latihan/{package}/arsip")
    suspend fun archive(
        @Path("code") code: String,
        @Path("package") packageId: Long,
    ): ActionReply
}

/** Temukan Soal of the portal (DEC-171). */
interface MitraDiscoverApi {
    @GET("api/v1/mitra/{code}/temukan-soal")
    suspend fun discover(
        @Path("code") code: String,
        @QueryMap query: Map<String, String>,
    ): DiscoverPage

    @GET("api/v1/mitra/{code}/temukan-soal/{package}/pratinjau")
    suspend fun preview(
        @Path("code") code: String,
        @Path("package") packageId: Long,
    ): DiscoverPreview

    @POST("api/v1/mitra/{code}/temukan-soal/{package}/rencana")
    suspend fun addToPlan(
        @Path("code") code: String,
        @Path("package") packageId: Long,
        @Body body: AddToPlanBody,
    ): AddToPlanReply
}
