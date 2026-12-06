package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ActivityPage
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.RegistryReply
import com.gotest.app.feature.mitra.domain.SettingsPage
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.SuggestionReply
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Perkembangan and Progres (API H1, T-038 Rencana Belajar portal); Pengaturan, Aktivitas, and Panduan (API H1). */
interface MitraInsightApi {
    @GET("api/v1/mitra/{code}/perkembangan/{student}")
    suspend fun studentProgress(
        @Path("code") code: String,
        @Path("student") student: Long,
        @Query("rencana") plan: Long?,
    ): StudentProgressPage

    @GET("api/v1/mitra/{code}/progres")
    suspend fun progressList(
        @Path("code") code: String,
    ): ProgressListPage

    @PUT("api/v1/mitra/{code}/perkembangan/{student}/rencana-utama")
    suspend fun primaryPlan(
        @Path("code") code: String,
        @Path("student") student: Long,
        @Body body: PrimaryPlanBody,
    ): ActionReply

    @POST("api/v1/mitra/{code}/perkembangan/{student}/saran")
    suspend fun suggest(
        @Path("code") code: String,
        @Path("student") student: Long,
        @Body body: SuggestionBody,
    ): SuggestionReply

    @GET("api/v1/mitra/{code}/pengaturan")
    suspend fun settings(
        @Path("code") code: String,
    ): SettingsPage

    /** `{"npsn": "..."}` or `{"nib": "..."}`: the field of this kind of Mitra. */
    @PUT("api/v1/mitra/{code}/pengaturan/lembaga")
    suspend fun registry(
        @Path("code") code: String,
        @Body body: JsonObject,
    ): RegistryReply

    @POST("api/v1/mitra/{code}/paket/ajukan")
    suspend fun requestPlan(
        @Path("code") code: String,
        @Body body: PlanRequestBody,
    ): ActionReply

    @GET("api/v1/mitra/{code}/aktivitas")
    suspend fun activity(
        @Path("code") code: String,
        @Query("page") page: Int,
    ): ActivityPage

    @GET("api/v1/mitra/{code}/panduan")
    suspend fun guide(
        @Path("code") code: String,
    ): GuidePage
}

@Serializable
data class PlanRequestBody(
    @SerialName("plan_id") val planId: Long,
    @SerialName("note") val note: String? = null,
)

@Serializable
data class PrimaryPlanBody(
    @SerialName("plan_id") val planId: Long,
)

@Serializable
data class SuggestionBody(
    @SerialName("topic_key") val topicKey: String,
    @SerialName("plan_id") val planId: Long,
)
