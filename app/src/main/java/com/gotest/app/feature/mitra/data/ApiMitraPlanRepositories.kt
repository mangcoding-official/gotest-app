package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CopyBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.PlanBody
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.RecordBody
import com.gotest.app.feature.mitra.domain.TaskBody
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** The plans of the portal over [MitraPlanApi] (T-058 A4-5). */
@Singleton
class ApiMitraPlansRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraPlansRepository {
        private val api = retrofit.create(MitraPlanApi::class.java)

        override suspend fun plans(code: String): Result<PlansPage> = apiCall(json) { api.plans(code) }

        override suspend fun createPlan(
            code: String,
            body: PlanBody,
        ): Result<CreatedReply> = apiCall(json) { api.createPlan(code, body) }

        override suspend fun plan(
            code: String,
            planId: Long,
        ): Result<PlanDetailPage> = apiCall(json) { api.plan(code, planId) }

        override suspend fun updatePlan(
            code: String,
            planId: Long,
            body: PlanBody,
        ): Result<ActionReply> = apiCall(json) { api.updatePlan(code, planId, body) }

        override suspend fun deletePlan(
            code: String,
            planId: Long,
        ): Result<ActionReply> = apiCall(json) { api.deletePlan(code, planId) }

        override suspend fun copyPlan(
            code: String,
            planId: Long,
            body: CopyBody,
        ): Result<CreatedReply> = apiCall(json) { api.copyPlan(code, planId, body) }

        override suspend fun archivePlan(
            code: String,
            planId: Long,
        ): Result<ActionReply> = apiCall(json) { api.archivePlan(code, planId) }

        override suspend fun unarchivePlan(
            code: String,
            planId: Long,
        ): Result<ActionReply> = apiCall(json) { api.unarchivePlan(code, planId) }
    }

/** The tasks, records, and quizzes of the portal's plans over [MitraPlanTaskApi]. */
@Singleton
class ApiMitraPlanTasksRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraPlanTasksRepository {
        private val api = retrofit.create(MitraPlanTaskApi::class.java)

        override suspend fun addTask(
            code: String,
            planId: Long,
            body: TaskBody,
        ): Result<CreatedReply> = apiCall(json) { api.addTask(code, planId, body) }

        override suspend fun updateTask(
            code: String,
            planId: Long,
            taskId: Long,
            body: TaskBody,
        ): Result<ActionReply> = apiCall(json) { api.updateTask(code, planId, taskId, body) }

        override suspend fun deleteTask(
            code: String,
            planId: Long,
            taskId: Long,
            scope: String?,
        ): Result<ActionReply> = apiCall(json) { api.deleteTask(code, planId, taskId, scope) }

        override suspend fun record(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
            body: RecordBody,
        ): Result<ActionReply> = apiCall(json) { api.record(code, planId, taskId, studentId, body) }

        override suspend fun unrecord(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
        ): Result<ActionReply> = apiCall(json) { api.unrecord(code, planId, taskId, studentId) }

        override suspend fun quiz(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPage> = apiCall(json) { api.quiz(code, planId, taskId) }

        override suspend fun quizPreview(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPreviewPage> = apiCall(json) { api.quizPreview(code, planId, taskId) }

        override suspend fun quizFollowing(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<ActionReply> = apiCall(json) { api.quizFollowing(code, planId, taskId) }
    }
