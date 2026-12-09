package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamSources
import com.gotest.app.feature.mitra.domain.FromExamPage
import com.gotest.app.feature.mitra.domain.IdsReply
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PassageChoices
import com.gotest.app.feature.mitra.domain.PassageReply
import com.gotest.app.feature.mitra.domain.PassagesPage
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.TopicReply
import com.gotest.app.feature.mitra.domain.TopicsPage
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

/** The questions of the Bank Soal Mitra (API T-059). */
interface MitraBankApi {
    @GET("api/v1/mitra/{code}/bank-soal")
    suspend fun bank(
        @Path("code") code: String,
        @QueryMap query: Map<String, String>,
    ): BankPage

    @GET("api/v1/mitra/{code}/bank-soal/tulis")
    suspend fun newQuestion(
        @Path("code") code: String,
        @Query("paket") packageId: Long?,
        @Query("bagian") section: Int?,
    ): BankEditorPage

    @GET("api/v1/mitra/{code}/bank-soal/{question}")
    suspend fun question(
        @Path("code") code: String,
        @Path("question") id: Long,
    ): BankEditorPage

    @POST("api/v1/mitra/{code}/bank-soal")
    suspend fun create(
        @Path("code") code: String,
        @Body body: JsonObject,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/bank-soal/{question}")
    suspend fun update(
        @Path("code") code: String,
        @Path("question") id: Long,
        @Body body: JsonObject,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/bank-soal/{question}")
    suspend fun delete(
        @Path("code") code: String,
        @Path("question") id: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/bank-soal/{question}/salin")
    suspend fun copy(
        @Path("code") code: String,
        @Path("question") id: Long,
    ): CreatedReply

    @POST("api/v1/mitra/{code}/bank-soal/{question}/arsip")
    suspend fun archive(
        @Path("code") code: String,
        @Path("question") id: Long,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/bank-soal/{question}/arsip")
    suspend fun restore(
        @Path("code") code: String,
        @Path("question") id: Long,
    ): ActionReply

    @PUT("api/v1/mitra/{code}/bank-soal/{question}/kunci")
    suspend fun fixKey(
        @Path("code") code: String,
        @Path("question") id: Long,
        @Body body: JsonObject,
    ): ActionReply

    @POST("api/v1/mitra/{code}/bank-soal/massal")
    suspend fun bulk(
        @Path("code") code: String,
        @Body body: JsonObject,
    ): ActionReply

    @Multipart
    @POST("api/v1/mitra/{code}/bank-soal/media")
    suspend fun media(
        @Path("code") code: String,
        @Part image: MultipartBody.Part,
    ): MediaReply

    @GET("api/v1/mitra/{code}/bank-soal/pilih")
    suspend fun pick(
        @Path("code") code: String,
        @QueryMap query: Map<String, String>,
    ): Paged<PickRow>
}

/** Kategori & Topik, Naratif, and the question sources of a paper (API T-059). */
interface MitraBankLibraryApi {
    @GET("api/v1/mitra/{code}/bank-soal/topik")
    suspend fun topics(
        @Path("code") code: String,
    ): TopicsPage

    @POST("api/v1/mitra/{code}/bank-soal/topik")
    suspend fun createTopic(
        @Path("code") code: String,
        @Body body: JsonObject,
    ): TopicReply

    @PUT("api/v1/mitra/{code}/bank-soal/topik/{level}/{id}")
    suspend fun renameTopic(
        @Path("code") code: String,
        @Path("level") level: String,
        @Path("id") id: Long,
        @Body body: JsonObject,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/bank-soal/topik/{level}/{id}")
    suspend fun deleteTopic(
        @Path("code") code: String,
        @Path("level") level: String,
        @Path("id") id: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/bank-soal/topik/gabung/{id}")
    suspend fun mergeTopic(
        @Path("code") code: String,
        @Path("id") id: Long,
        @Body body: JsonObject,
    ): ActionReply

    @POST("api/v1/mitra/{code}/bank-soal/topik/salin-gotest")
    suspend fun copyGotestTopics(
        @Path("code") code: String,
        @Body body: JsonObject,
    ): ActionReply

    @GET("api/v1/mitra/{code}/bank-soal/naratif")
    suspend fun passages(
        @Path("code") code: String,
        @QueryMap query: Map<String, String>,
    ): PassagesPage

    @GET("api/v1/mitra/{code}/bank-soal/naratif/pilih")
    suspend fun passageChoices(
        @Path("code") code: String,
        @QueryMap query: Map<String, String>,
    ): PassageChoices

    @POST("api/v1/mitra/{code}/bank-soal/naratif")
    suspend fun createPassage(
        @Path("code") code: String,
        @Body body: JsonObject,
    ): PassageReply

    @PUT("api/v1/mitra/{code}/bank-soal/naratif/{stimulus}")
    suspend fun updatePassage(
        @Path("code") code: String,
        @Path("stimulus") id: Long,
        @Body body: JsonObject,
    ): ActionReply

    @POST("api/v1/mitra/{code}/bank-soal/naratif/{stimulus}/arsip")
    suspend fun archivePassage(
        @Path("code") code: String,
        @Path("stimulus") id: Long,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/bank-soal/naratif/{stimulus}/arsip")
    suspend fun restorePassage(
        @Path("code") code: String,
        @Path("stimulus") id: Long,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/bank-soal/naratif/{stimulus}")
    suspend fun deletePassage(
        @Path("code") code: String,
        @Path("stimulus") id: Long,
    ): ActionReply
}

/** Between the Bank Soal and Ujian: Ambil dari Ujian, Ambil dari Bank Soal, and a paper's sources (T-059). */
interface MitraBankTransferApi {
    @GET("api/v1/mitra/{code}/bank-soal/ambil-ujian")
    suspend fun fromExam(
        @Path("code") code: String,
        @Query("naskah") paperId: Long?,
    ): FromExamPage

    @POST("api/v1/mitra/{code}/bank-soal/ambil-ujian")
    suspend fun copyFromExam(
        @Path("code") code: String,
        @Body body: JsonObject,
    ): IdsReply

    @POST("api/v1/mitra/{code}/ujian/{assessment}/ambil-bank")
    suspend fun copyToExam(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Body body: JsonObject,
    ): ActionReply

    @GET("api/v1/mitra/{code}/ujian/{assessment}/sumber-soal")
    suspend fun sources(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
    ): ExamSources
}
