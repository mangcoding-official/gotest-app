package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MediaReply
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

/** The questions, passages, key fixes, and pictures of an Ujian paper or a quiz (API H5, T-037). */
interface MitraExamEditorApi {
    @POST("api/v1/mitra/{code}/ujian/{assessment}/soal")
    suspend fun addQuestion(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Body body: JsonObject,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/ujian/{assessment}/soal/{question}")
    suspend fun updateQuestion(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("question") questionId: Long,
        @Body body: JsonObject,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/ujian/{assessment}/soal/{question}")
    suspend fun deleteQuestion(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("question") questionId: Long,
    ): ActionReply

    @PUT("api/v1/mitra/{code}/ujian/{assessment}/soal/{question}/kunci")
    suspend fun fixKey(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("question") questionId: Long,
        @Body body: JsonObject,
    ): ActionReply

    @POST("api/v1/mitra/{code}/ujian/{assessment}/kelompok")
    suspend fun addGroup(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Body body: JsonObject,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/ujian/{assessment}/kelompok/{group}")
    suspend fun updateGroup(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("group") groupId: Long,
        @Body body: JsonObject,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/ujian/{assessment}/kelompok/{group}")
    suspend fun deleteGroup(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("group") groupId: Long,
    ): ActionReply

    @Multipart
    @POST("api/v1/mitra/{code}/ujian/{assessment}/media")
    suspend fun media(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Part image: MultipartBody.Part,
    ): MediaReply
}
