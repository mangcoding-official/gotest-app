package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.SuggestionReply
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Perkembangan and Progres of the portal over one Retrofit interface. */
@Singleton
class ApiMitraInsightRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraProgressRepository {
        private val api = retrofit.create(MitraInsightApi::class.java)

        override suspend fun studentProgress(
            code: String,
            studentId: Long,
            planId: Long?,
        ): Result<StudentProgressPage> = apiCall(json) { api.studentProgress(code, studentId, planId) }

        override suspend fun progressList(code: String): Result<ProgressListPage> =
            apiCall(json) { api.progressList(code) }

        override suspend fun setPrimaryPlan(
            code: String,
            studentId: Long,
            planId: Long,
        ): Result<ActionReply> = apiCall(json) { api.primaryPlan(code, studentId, PrimaryPlanBody(planId)) }

        override suspend fun suggest(
            code: String,
            studentId: Long,
            topicKey: String,
            planId: Long,
        ): Result<SuggestionReply> = apiCall(json) { api.suggest(code, studentId, SuggestionBody(topicKey, planId)) }
    }
