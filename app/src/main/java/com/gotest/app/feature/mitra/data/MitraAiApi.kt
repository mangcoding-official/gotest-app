package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AddQuestionsBody
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiSavedReply
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.CommunityBody
import com.gotest.app.feature.mitra.domain.CommunityCheck
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.CreatorStats
import com.gotest.app.feature.mitra.domain.PackageBody
import com.gotest.app.feature.mitra.domain.PublishBody
import com.gotest.app.feature.mitra.domain.PublishReply
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Buat dengan AI (API T-059). [place] is `bank-soal` or `ujian/{assessment}`: both answer the same shapes.
 */
interface MitraAiApi {
    @GET("api/v1/mitra/{code}/bank-soal/ai")
    suspend fun bankPage(
        @Path("code") code: String,
    ): AiPage

    @POST("api/v1/mitra/{code}/{place}/ai")
    suspend fun start(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Body body: JsonObject,
    ): AiGeneration

    @GET("api/v1/mitra/{code}/{place}/ai/{generation}")
    suspend fun generation(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") id: Long,
    ): AiGeneration

    @POST("api/v1/mitra/{code}/{place}/ai/{generation}/lanjut")
    suspend fun proceed(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") id: Long,
        @Body body: JsonObject,
    ): AiGeneration

    @POST("api/v1/mitra/{code}/{place}/ai/{generation}/perbaiki")
    suspend fun revise(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") id: Long,
        @Body body: JsonObject,
    ): AiGeneration

    /** [action] is `simpan`, or `simpan-bank` for a paper's draft into the Bank Soal. */
    @POST("api/v1/mitra/{code}/{place}/ai/{generation}/butir/{item}/{action}")
    suspend fun save(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") id: Long,
        @Path("item") itemId: Long,
        @Path("action") action: String,
        @Body body: JsonObject,
    ): CreatedReply

    @POST("api/v1/mitra/{code}/{place}/ai/{generation}/butir/{item}/buang")
    suspend fun discard(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") id: Long,
        @Path("item") itemId: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/{place}/ai/{generation}/simpan-banyak")
    suspend fun saveMany(
        @Path("code") code: String,
        @Path("place", encoded = true) place: String,
        @Path("generation") id: Long,
        @Body body: JsonObject,
    ): AiSavedReply
}

/** Susun paket, Komunitas, and Statistik pembuat (API T-059). */
interface MitraPackagesApi {
    @GET("api/v1/mitra/{code}/paket/susun")
    suspend fun builder(
        @Path("code") code: String,
        @Query("jenis") type: String,
        @Query("soal") questionIds: String?,
    ): BuilderPage

    @GET("api/v1/mitra/{code}/paket/{examPackage}/susun")
    suspend fun edit(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
        @Query("langkah") step: String?,
    ): BuilderPage

    @POST("api/v1/mitra/{code}/paket")
    suspend fun create(
        @Path("code") code: String,
        @Body body: PackageBody,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/paket/{examPackage}")
    suspend fun update(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
        @Body body: PackageBody,
    ): CreatedReply

    @DELETE("api/v1/mitra/{code}/paket/{examPackage}")
    suspend fun delete(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/paket/{examPackage}/terbitkan")
    suspend fun publish(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
        @Body body: JsonObject,
    ): PublishReply

    @POST("api/v1/mitra/{code}/paket/{examPackage}/salin")
    suspend fun copy(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
    ): CreatedReply

    @POST("api/v1/mitra/{code}/paket/{examPackage}/soal")
    suspend fun addQuestions(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
        @Body body: AddQuestionsBody,
    ): ActionReply

    @GET("api/v1/mitra/{code}/paket/{examPackage}/komunitas")
    suspend fun communityCheck(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
    ): CommunityCheck

    @POST("api/v1/mitra/{code}/paket/{examPackage}/komunitas")
    suspend fun share(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
        @Body body: CommunityBody,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/paket/{examPackage}/komunitas")
    suspend fun withdraw(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
    ): ActionReply

    @GET("api/v1/mitra/{code}/paket/{examPackage}/statistik")
    suspend fun stats(
        @Path("code") code: String,
        @Path("examPackage") id: Long,
    ): CreatorStats
}
