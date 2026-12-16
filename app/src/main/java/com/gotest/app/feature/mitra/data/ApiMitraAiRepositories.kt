package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AddQuestionsBody
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiItemRef
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiSavedReply
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.CommunityBody
import com.gotest.app.feature.mitra.domain.CommunityCheck
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.CreatorStats
import com.gotest.app.feature.mitra.domain.MitraAiRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.domain.PackageBody
import com.gotest.app.feature.mitra.domain.PublishBody
import com.gotest.app.feature.mitra.domain.PublishReply
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Buat dengan AI over [MitraAiApi] (T-059). */
@Singleton
class ApiMitraAiRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraAiRepository {
        private val api = retrofit.create(MitraAiApi::class.java)

        override suspend fun bankPage(code: String): Result<AiPage> = apiCall(json) { api.bankPage(code) }

        override suspend fun start(
            code: String,
            target: AiTarget,
            body: JsonObject,
        ): Result<AiGeneration> = apiCall(json) { api.start(code, target.place(), body) }

        override suspend fun generation(
            code: String,
            target: AiTarget,
            id: Long,
        ): Result<AiGeneration> = apiCall(json) { api.generation(code, target.place(), id) }

        override suspend fun proceed(
            code: String,
            target: AiTarget,
            id: Long,
            body: JsonObject,
        ): Result<AiGeneration> = apiCall(json) { api.proceed(code, target.place(), id, body) }

        override suspend fun revise(
            code: String,
            target: AiTarget,
            id: Long,
            body: JsonObject,
        ): Result<AiGeneration> = apiCall(json) { api.revise(code, target.place(), id, body) }

        override suspend fun save(
            code: String,
            target: AiTarget,
            draft: AiItemRef,
            body: JsonObject,
        ): Result<CreatedReply> =
            apiCall(json) {
                val action = if (draft.toBank && target is AiTarget.Paper) "simpan-bank" else "simpan"
                api.save(code, target.place(), draft.generationId, draft.itemId, action, body)
            }

        override suspend fun discard(
            code: String,
            target: AiTarget,
            draft: AiItemRef,
        ): Result<ActionReply> = apiCall(json) { api.discard(code, target.place(), draft.generationId, draft.itemId) }

        override suspend fun saveMany(
            code: String,
            target: AiTarget,
            id: Long,
            body: JsonObject,
        ): Result<AiSavedReply> = apiCall(json) { api.saveMany(code, target.place(), id, body) }
    }

/** The part of the address before `/ai`: `bank-soal` or `ujian/{assessment}`. */
fun AiTarget.place(): String =
    when (this) {
        AiTarget.Bank -> "bank-soal"
        is AiTarget.Paper -> "ujian/$paperId"
    }

/** Susun paket, Komunitas, and Statistik pembuat over [MitraPackagesApi] (T-059). */
@Singleton
class ApiMitraPackagesRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraPackagesRepository {
        private val api = retrofit.create(MitraPackagesApi::class.java)

        override suspend fun builder(
            code: String,
            tryout: Boolean,
            questionIds: List<Long>,
        ): Result<BuilderPage> =
            apiCall(json) {
                val type = if (tryout) "tryout" else "latihan"
                api.builder(code, type, questionIds.takeIf { it.isNotEmpty() }?.joinToString(","))
            }

        override suspend fun edit(
            code: String,
            id: Long,
            atQuestions: Boolean,
        ): Result<BuilderPage> = apiCall(json) { api.edit(code, id, "soal".takeIf { atQuestions }) }

        override suspend fun create(
            code: String,
            body: PackageBody,
        ): Result<CreatedReply> = apiCall(json) { api.create(code, body) }

        override suspend fun update(
            code: String,
            id: Long,
            body: PackageBody,
        ): Result<CreatedReply> = apiCall(json) { api.update(code, id, body) }

        override suspend fun delete(
            code: String,
            id: Long,
        ): Result<ActionReply> = apiCall(json) { api.delete(code, id) }

        /** A Try Out sends an empty body; a Latihan its classes. */
        override suspend fun publish(
            code: String,
            id: Long,
            body: PublishBody?,
        ): Result<PublishReply> =
            apiCall(json) {
                val sent = body?.let { json.encodeToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())
                api.publish(code, id, sent)
            }

        override suspend fun copy(
            code: String,
            id: Long,
        ): Result<CreatedReply> = apiCall(json) { api.copy(code, id) }

        override suspend fun addQuestions(
            code: String,
            id: Long,
            body: AddQuestionsBody,
        ): Result<ActionReply> = apiCall(json) { api.addQuestions(code, id, body) }

        override suspend fun communityCheck(
            code: String,
            id: Long,
        ): Result<CommunityCheck> = apiCall(json) { api.communityCheck(code, id) }

        override suspend fun share(
            code: String,
            id: Long,
            body: CommunityBody,
        ): Result<ActionReply> = apiCall(json) { api.share(code, id, body) }

        override suspend fun withdraw(
            code: String,
            id: Long,
        ): Result<ActionReply> = apiCall(json) { api.withdraw(code, id) }

        override suspend fun stats(
            code: String,
            id: Long,
        ): Result<CreatorStats> = apiCall(json) { api.stats(code, id) }
    }
