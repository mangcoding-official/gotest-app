package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamSources
import com.gotest.app.feature.mitra.domain.FromExamPage
import com.gotest.app.feature.mitra.domain.IdsReply
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PassageChoices
import com.gotest.app.feature.mitra.domain.PassageReply
import com.gotest.app.feature.mitra.domain.PassagesPage
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.TopicReply
import com.gotest.app.feature.mitra.domain.TopicsPage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** The Bank Soal Mitra over [MitraBankApi] (T-059). */
@Singleton
class ApiMitraBankRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraBankRepository {
        private val api = retrofit.create(MitraBankApi::class.java)
        private val transfer = retrofit.create(MitraBankTransferApi::class.java)

        override suspend fun bank(
            code: String,
            query: Map<String, String>,
        ): Result<BankPage> = apiCall(json) { api.bank(code, query) }

        override suspend fun editor(
            code: String,
            id: Long?,
            packageId: Long?,
            section: Int?,
        ): Result<BankEditorPage> =
            apiCall(json) { if (id == null) api.newQuestion(code, packageId, section) else api.question(code, id) }

        override suspend fun create(
            code: String,
            body: JsonObject,
        ): Result<CreatedReply> = apiCall(json) { api.create(code, body) }

        override suspend fun update(
            code: String,
            id: Long,
            body: JsonObject,
        ): Result<ActionReply> = apiCall(json) { api.update(code, id, body) }

        override suspend fun delete(
            code: String,
            id: Long,
        ): Result<ActionReply> = apiCall(json) { api.delete(code, id) }

        override suspend fun copy(
            code: String,
            id: Long,
        ): Result<CreatedReply> = apiCall(json) { api.copy(code, id) }

        override suspend fun archive(
            code: String,
            id: Long,
            archived: Boolean,
        ): Result<ActionReply> = apiCall(json) { if (archived) api.archive(code, id) else api.restore(code, id) }

        override suspend fun fixKey(
            code: String,
            id: Long,
            body: JsonObject,
        ): Result<ActionReply> = apiCall(json) { api.fixKey(code, id, body) }

        override suspend fun bulk(
            code: String,
            body: JsonObject,
        ): Result<ActionReply> = apiCall(json) { api.bulk(code, body) }

        override suspend fun uploadImage(
            code: String,
            upload: RosterUpload,
        ): Result<MediaReply> =
            apiCall(json) {
                val file = upload.bytes.toRequestBody(upload.mime.toMediaType())
                api.media(code, MultipartBody.Part.createFormData("image", upload.fileName, file))
            }

        override suspend fun pick(
            code: String,
            query: Map<String, String>,
        ): Result<Paged<PickRow>> = apiCall(json) { api.pick(code, query) }

        override suspend fun fromExam(
            code: String,
            paperId: Long?,
        ): Result<FromExamPage> = apiCall(json) { transfer.fromExam(code, paperId) }

        override suspend fun copyFromExam(
            code: String,
            body: JsonObject,
        ): Result<IdsReply> = apiCall(json) { transfer.copyFromExam(code, body) }

        override suspend fun copyToExam(
            code: String,
            paperId: Long,
            questionIds: List<Long>,
        ): Result<ActionReply> =
            apiCall(json) {
                val body = buildJsonObject { put("questionIds", JsonArray(questionIds.map(::JsonPrimitive))) }
                transfer.copyToExam(code, paperId, body)
            }
    }

/** Kategori & Topik, Naratif, and the sources of a paper over [MitraBankLibraryApi] (T-059). */
@Singleton
class ApiMitraBankLibraryRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraBankLibraryRepository {
        private val api = retrofit.create(MitraBankLibraryApi::class.java)
        private val transfer = retrofit.create(MitraBankTransferApi::class.java)

        override suspend fun topics(code: String): Result<TopicsPage> = apiCall(json) { api.topics(code) }

        override suspend fun createTopic(
            code: String,
            category: String,
            subject: String,
            topic: String,
        ): Result<TopicReply> =
            apiCall(json) {
                val body =
                    buildJsonObject {
                        put("category", category)
                        put("subject", subject)
                        put("topic", topic)
                    }
                api.createTopic(code, body)
            }

        override suspend fun renameTopic(
            code: String,
            level: String,
            id: Long,
            name: String,
        ): Result<ActionReply> =
            apiCall(json) { api.renameTopic(code, level, id, buildJsonObject { put("name", name) }) }

        override suspend fun deleteTopic(
            code: String,
            level: String,
            id: Long,
        ): Result<ActionReply> = apiCall(json) { api.deleteTopic(code, level, id) }

        override suspend fun mergeTopic(
            code: String,
            id: Long,
            target: Long,
        ): Result<ActionReply> = apiCall(json) { api.mergeTopic(code, id, buildJsonObject { put("target", target) }) }

        override suspend fun copyGotestTopics(
            code: String,
            categoryId: Long,
        ): Result<ActionReply> =
            apiCall(json) { api.copyGotestTopics(code, buildJsonObject { put("categoryId", categoryId) }) }

        override suspend fun passages(
            code: String,
            query: Map<String, String>,
        ): Result<PassagesPage> = apiCall(json) { api.passages(code, query) }

        override suspend fun passageChoices(
            code: String,
            query: Map<String, String>,
        ): Result<PassageChoices> = apiCall(json) { api.passageChoices(code, query) }

        override suspend fun createPassage(
            code: String,
            body: JsonObject,
        ): Result<PassageReply> = apiCall(json) { api.createPassage(code, body) }

        override suspend fun updatePassage(
            code: String,
            id: Long,
            body: JsonObject,
        ): Result<ActionReply> = apiCall(json) { api.updatePassage(code, id, body) }

        override suspend fun archivePassage(
            code: String,
            id: Long,
            archived: Boolean,
        ): Result<ActionReply> =
            apiCall(json) { if (archived) api.archivePassage(code, id) else api.restorePassage(code, id) }

        override suspend fun deletePassage(
            code: String,
            id: Long,
        ): Result<ActionReply> = apiCall(json) { api.deletePassage(code, id) }

        override suspend fun sources(
            code: String,
            paperId: Long,
        ): Result<ExamSources> = apiCall(json) { transfer.sources(code, paperId) }
    }
