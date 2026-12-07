package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * The questions and reading passages of an Ujian paper or of a Rencana Belajar quiz (API H5, T-037; T-058 A4-4b):
 * the same routes take both, for whoever may change the paper or the quiz's plan. Bodies are the web's (see
 * [QuestionDraft.body], [GroupDraft.body], [KeyDraft.body]); a 422 names the field as the web shows it, such as
 * `content.options.0.text`. A worked paper refuses everything but [fixKey] with 422 `questions` or `groups`.
 */
interface MitraExamEditorRepository {
    /** [CreatedReply.id] is the new question. */
    suspend fun addQuestion(
        code: String,
        paperId: Long,
        body: JsonObject,
    ): Result<CreatedReply>

    suspend fun updateQuestion(
        code: String,
        paperId: Long,
        questionId: Long,
        body: JsonObject,
    ): Result<ActionReply>

    suspend fun deleteQuestion(
        code: String,
        paperId: Long,
        questionId: Long,
    ): Result<ActionReply>

    /** Perbaiki kunci: every collected attempt of the paper is scored again; manual points stay. */
    suspend fun fixKey(
        code: String,
        paperId: Long,
        questionId: Long,
        body: JsonObject,
    ): Result<ActionReply>

    suspend fun addGroup(
        code: String,
        paperId: Long,
        body: JsonObject,
    ): Result<CreatedReply>

    suspend fun updateGroup(
        code: String,
        paperId: Long,
        groupId: Long,
        body: JsonObject,
    ): Result<ActionReply>

    /** The passage goes; its questions stay as questions without a passage. */
    suspend fun deleteGroup(
        code: String,
        paperId: Long,
        groupId: Long,
    ): Result<ActionReply>

    /** A picture for a question, an option, or a passage: JPG, PNG, or WebP up to 2 MB (422 `image`). */
    suspend fun uploadImage(
        code: String,
        paperId: Long,
        upload: RosterUpload,
    ): Result<MediaReply>
}

/** `POST …/media`: the picture's address to show and its stored path to send with the question. */
@Serializable
data class MediaReply(
    @SerialName("url") val url: String,
    @SerialName("path") val path: String,
)
