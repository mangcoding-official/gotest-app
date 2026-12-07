package com.gotest.app.feature.mitra.data

import com.gotest.app.core.network.apiCall
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.RosterUpload
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Questions, passages, key fixes, and pictures of a paper or quiz over [MitraExamEditorApi] (T-058 A4-4b). */
@Singleton
class ApiMitraExamEditorRepository
    @Inject
    constructor(
        retrofit: Retrofit,
        private val json: Json,
    ) : MitraExamEditorRepository {
        private val api = retrofit.create(MitraExamEditorApi::class.java)

        override suspend fun addQuestion(
            code: String,
            paperId: Long,
            body: JsonObject,
        ): Result<CreatedReply> = apiCall(json) { api.addQuestion(code, paperId, body) }

        override suspend fun updateQuestion(
            code: String,
            paperId: Long,
            questionId: Long,
            body: JsonObject,
        ): Result<ActionReply> = apiCall(json) { api.updateQuestion(code, paperId, questionId, body) }

        override suspend fun deleteQuestion(
            code: String,
            paperId: Long,
            questionId: Long,
        ): Result<ActionReply> = apiCall(json) { api.deleteQuestion(code, paperId, questionId) }

        override suspend fun fixKey(
            code: String,
            paperId: Long,
            questionId: Long,
            body: JsonObject,
        ): Result<ActionReply> = apiCall(json) { api.fixKey(code, paperId, questionId, body) }

        override suspend fun addGroup(
            code: String,
            paperId: Long,
            body: JsonObject,
        ): Result<CreatedReply> = apiCall(json) { api.addGroup(code, paperId, body) }

        override suspend fun updateGroup(
            code: String,
            paperId: Long,
            groupId: Long,
            body: JsonObject,
        ): Result<ActionReply> = apiCall(json) { api.updateGroup(code, paperId, groupId, body) }

        override suspend fun deleteGroup(
            code: String,
            paperId: Long,
            groupId: Long,
        ): Result<ActionReply> = apiCall(json) { api.deleteGroup(code, paperId, groupId) }

        override suspend fun uploadImage(
            code: String,
            paperId: Long,
            upload: RosterUpload,
        ): Result<MediaReply> =
            apiCall(json) {
                val file = upload.bytes.toRequestBody(upload.mime.toMediaType())
                api.media(code, paperId, MultipartBody.Part.createFormData("image", upload.fileName, file))
            }
    }
