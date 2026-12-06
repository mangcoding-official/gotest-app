package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ActivityPage
import com.gotest.app.feature.mitra.domain.GuidePage
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.RegistryReply
import com.gotest.app.feature.mitra.domain.SettingsPage
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.SuggestionReply
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Perkembangan, Progres, Pengaturan, Aktivitas, and Panduan of the portal over one Retrofit interface. */
@Singleton
class ApiMitraInsightRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraProgressRepository,
        MitraSettingsRepository {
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

        override suspend fun settings(code: String): Result<SettingsPage> = apiCall(json) { api.settings(code) }

        override suspend fun updateRegistry(
            code: String,
            field: String,
            value: String,
        ): Result<RegistryReply> =
            apiCall(json) { api.registry(code, JsonObject(mapOf(field to JsonPrimitive(value)))) }

        override suspend fun requestPlan(
            code: String,
            planId: Long,
            note: String,
        ): Result<ActionReply> = apiCall(json) { api.requestPlan(code, PlanRequestBody(planId, note.ifBlank { null })) }

        override suspend fun activity(
            code: String,
            page: Int,
        ): Result<ActivityPage> = apiCall(json) { api.activity(code, page) }

        override suspend fun guide(code: String): Result<GuidePage> = apiCall(json) { api.guide(code) }
    }
