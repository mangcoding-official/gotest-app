package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CopyBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.PlanBody
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.RecordBody
import com.gotest.app.feature.mitra.domain.TaskBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Rencana Belajar of the portal (API T-038): the plans. */
interface MitraPlanApi {
    @GET("api/v1/mitra/{code}/rencana")
    suspend fun plans(
        @Path("code") code: String,
    ): PlansPage

    @POST("api/v1/mitra/{code}/rencana")
    suspend fun createPlan(
        @Path("code") code: String,
        @Body body: PlanBody,
    ): CreatedReply

    @GET("api/v1/mitra/{code}/rencana/{plan}")
    suspend fun plan(
        @Path("code") code: String,
        @Path("plan") plan: Long,
    ): PlanDetailPage

    @PUT("api/v1/mitra/{code}/rencana/{plan}")
    suspend fun updatePlan(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Body body: PlanBody,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/rencana/{plan}")
    suspend fun deletePlan(
        @Path("code") code: String,
        @Path("plan") plan: Long,
    ): ActionReply

    @POST("api/v1/mitra/{code}/rencana/{plan}/salin")
    suspend fun copyPlan(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Body body: CopyBody,
    ): CreatedReply

    @POST("api/v1/mitra/{code}/rencana/{plan}/arsip")
    suspend fun archivePlan(
        @Path("code") code: String,
        @Path("plan") plan: Long,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/rencana/{plan}/arsip")
    suspend fun unarchivePlan(
        @Path("code") code: String,
        @Path("plan") plan: Long,
    ): ActionReply
}

/** The tasks of a plan, Catat tugas luar, and the quiz of a task (API T-038). */
interface MitraPlanTaskApi {
    @POST("api/v1/mitra/{code}/rencana/{plan}/tugas")
    suspend fun addTask(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Body body: TaskBody,
    ): CreatedReply

    @PUT("api/v1/mitra/{code}/rencana/{plan}/tugas/{task}")
    suspend fun updateTask(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Path("task") task: Long,
        @Body body: TaskBody,
    ): ActionReply

    /** `scope` goes in the address: the server reads it with the body's fields alike (`$request->all()`). */
    @DELETE("api/v1/mitra/{code}/rencana/{plan}/tugas/{task}")
    suspend fun deleteTask(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Path("task") task: Long,
        @Query("scope") scope: String?,
    ): ActionReply

    @PUT("api/v1/mitra/{code}/rencana/{plan}/tugas/{task}/catatan/{student}")
    suspend fun record(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Path("task") task: Long,
        @Path("student") student: Long,
        @Body body: RecordBody,
    ): ActionReply

    @DELETE("api/v1/mitra/{code}/rencana/{plan}/tugas/{task}/catatan/{student}")
    suspend fun unrecord(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Path("task") task: Long,
        @Path("student") student: Long,
    ): ActionReply

    @GET("api/v1/mitra/{code}/rencana/{plan}/tugas/{task}/kuis")
    suspend fun quiz(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Path("task") task: Long,
    ): QuizPage

    @GET("api/v1/mitra/{code}/rencana/{plan}/tugas/{task}/kuis/pratinjau")
    suspend fun quizPreview(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Path("task") task: Long,
    ): QuizPreviewPage

    @POST("api/v1/mitra/{code}/rencana/{plan}/tugas/{task}/kuis/seterusnya")
    suspend fun quizFollowing(
        @Path("code") code: String,
        @Path("plan") plan: Long,
        @Path("task") task: Long,
    ): ActionReply
}
