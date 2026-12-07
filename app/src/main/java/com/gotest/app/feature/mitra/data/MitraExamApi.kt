package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CorrectionBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamAttemptPage
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamPaperBody
import com.gotest.app.feature.mitra.domain.ExamRecapPage
import com.gotest.app.feature.mitra.domain.ExamScheduleBody
import com.gotest.app.feature.mitra.domain.ExamsPage
import com.gotest.app.feature.mitra.domain.ExtendBody
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.ReorderBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/** The Ujian papers of the portal (API H5, T-037). */
interface MitraExamApi {
    @GET("api/v1/mitra/{code}/ujian")
    suspend fun exams(
        @Path("code") code: String,
    ): ExamsPage

    @POST("api/v1/mitra/{code}/ujian")
    suspend fun create(
        @Path("code") code: String,
        @Body body: ExamPaperBody,
    ): CreatedReply

    /** [jadwal] 1 adds `scheduling`; null leaves the query out. */
    @GET("api/v1/mitra/{code}/ujian/{assessment}")
    suspend fun paper(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Query("jadwal") jadwal: Int?,
    ): ExamEditorPage

    @PUT("api/v1/mitra/{code}/ujian/{assessment}")
    suspend fun update(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Body body: ExamPaperBody,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/ujian/{assessment}")
    suspend fun delete(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/ujian/{assessment}/salin")
    suspend fun copy(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
    ): CreatedReply

    @GET("api/v1/mitra/{code}/ujian/{assessment}/pratinjau")
    suspend fun preview(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
    ): QuizPreviewPage

    @PUT("api/v1/mitra/{code}/ujian/{assessment}/urutan")
    suspend fun reorder(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Body body: ReorderBody,
    ): ActionReply
}

/** The schedules of an Ujian paper (API H5, T-037). */
interface MitraExamScheduleApi {
    @POST("api/v1/mitra/{code}/ujian/{assessment}/jadwal")
    suspend fun create(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Body body: ExamScheduleBody,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}")
    suspend fun update(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
        @Body body: ExamScheduleBody,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}")
    suspend fun delete(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
    ): ActionReply

    /** `buka-sekarang`, `tutup`, `tampilkan-nilai`. */
    @POST("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}/{action}")
    suspend fun action(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
        @Path("action") action: String,
    ): ActionReply

    @POST("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}/perpanjang")
    suspend fun extend(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
        @Body body: ExtendBody,
    ): ActionReply

    @GET("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}")
    suspend fun recap(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
    ): ExamRecapPage

    @Streaming
    @GET("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}/unduh")
    suspend fun export(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
    ): Response<ResponseBody>

    @GET("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}/siswa/{attempt}")
    suspend fun attempt(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
        @Path("attempt") attemptId: Long,
    ): ExamAttemptPage

    /** `kumpulkan`, `buka-kembali`. */
    @POST("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}/siswa/{attempt}/{action}")
    suspend fun attemptAction(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
        @Path("attempt") attemptId: Long,
        @Path("action") action: String,
    ): ActionReply

    @PUT("api/v1/mitra/{code}/ujian/{assessment}/jadwal/{schedule}/siswa/{attempt}/butir/{item}")
    suspend fun correct(
        @Path("code") code: String,
        @Path("assessment") paperId: Long,
        @Path("schedule") scheduleId: Long,
        @Path("attempt") attemptId: Long,
        @Path("item") itemId: Long,
        @Body body: CorrectionBody,
    ): ActionReply
}
