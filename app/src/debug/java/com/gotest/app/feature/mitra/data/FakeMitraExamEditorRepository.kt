package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.mitra.domain.RosterUpload
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Debug questions, passages, key fixes, and pictures of the debug papers and quizzes (debug builds only). */
@Singleton
class FakeMitraExamEditorRepository
    @Inject
    constructor(
        private val store: FakeMitraExamStore,
    ) : MitraExamEditorRepository {
        override suspend fun addQuestion(
            code: String,
            paperId: Long,
            body: JsonObject,
        ): Result<CreatedReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            val refusal = refusal<CreatedReply>(paper, body)
            if (refusal != null) return refusal
            val id = store.people.nextId()
            val position = (paper.questions.maxOfOrNull { it.position } ?: 0) + 1
            store.papers[paperId] = paper.copy(questions = paper.questions + question(id, position, body))
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun updateQuestion(
            code: String,
            paperId: Long,
            questionId: Long,
            body: JsonObject,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            val refusal = refusal<ActionReply>(paper, body)
            if (refusal != null) return refusal
            val questions =
                paper.questions.map { if (it.id == questionId) question(it.id, it.position, body) else it }
            store.papers[paperId] = paper.copy(questions = questions)
            return Result.success(ActionReply(null))
        }

        override suspend fun deleteQuestion(
            code: String,
            paperId: Long,
            questionId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            if (paper.locked) return refused("questions", LOCKED)
            store.papers[paperId] = paper.copy(questions = paper.questions.filter { it.id != questionId })
            return Result.success(ActionReply(null))
        }

        override suspend fun fixKey(
            code: String,
            paperId: Long,
            questionId: Long,
            body: JsonObject,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            val key = body["answerKey"] as? JsonObject ?: return refused("answerKey", "Isi kunci jawaban.")
            val questions = paper.questions.map { if (it.id == questionId) it.copy(answerKey = key) else it }
            store.papers[paperId] = paper.copy(questions = questions)
            return Result.success(ActionReply(null))
        }

        override suspend fun addGroup(
            code: String,
            paperId: Long,
            body: JsonObject,
        ): Result<CreatedReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            val refusal = groupRefusal<CreatedReply>(paper, body)
            if (refusal != null) return refusal
            val id = store.people.nextId()
            val position = (paper.groups.maxOfOrNull { it.position } ?: 0) + 1
            store.papers[paperId] = paper.copy(groups = paper.groups + group(id, position, body))
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun updateGroup(
            code: String,
            paperId: Long,
            groupId: Long,
            body: JsonObject,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            val refusal = groupRefusal<ActionReply>(paper, body)
            if (refusal != null) return refusal
            val groups = paper.groups.map { if (it.id == groupId) group(it.id, it.position, body) else it }
            store.papers[paperId] = paper.copy(groups = groups)
            return Result.success(ActionReply(null))
        }

        override suspend fun deleteGroup(
            code: String,
            paperId: Long,
            groupId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            if (paper.locked) return refused("groups", LOCKED)
            val questions = paper.questions.map { if (it.groupId == groupId) it.copy(groupId = null) else it }
            store.papers[paperId] = paper.copy(groups = paper.groups.filter { it.id != groupId }, questions = questions)
            return Result.success(ActionReply(null))
        }

        override suspend fun uploadImage(
            code: String,
            paperId: Long,
            upload: RosterUpload,
        ): Result<MediaReply> {
            simulateLatency()
            if (store.papers[paperId] == null) return notFound()
            val path = "ujian/1/debug-${store.people.nextId()}.png"
            return Result.success(MediaReply("/storage/$path", path))
        }

        private fun <T> refusal(
            paper: FakePaper,
            body: JsonObject,
        ): Result<T>? =
            when {
                paper.locked -> refused("questions", LOCKED)
                body.text("prompt").isNullOrBlank() && body.text("mediaPath") == null -> refused("prompt", ASK)
                else -> null
            }

        private fun <T> groupRefusal(
            paper: FakePaper,
            body: JsonObject,
        ): Result<T>? =
            when {
                paper.locked -> refused("groups", LOCKED)
                body.text("passage").isNullOrBlank() && body.text("mediaPath") == null -> refused("passage", PASSAGE)
                else -> null
            }

        private fun question(
            id: Long,
            position: Int,
            body: JsonObject,
        ): ExamQuestion {
            val mediaPath = body.text("mediaPath")
            return ExamQuestion(
                id = id,
                groupId = body.text("groupId")?.toLongOrNull(),
                position = position,
                type = body.text("type").orEmpty(),
                prompt = body.text("prompt"),
                mediaUrl = mediaPath?.let { "/storage/$it" },
                content = withUrls(body["content"] as? JsonObject),
                answerKey = body["answerKey"],
                points = (body["points"] as? JsonPrimitive)?.doubleOrNull ?: 1.0,
                scoringMode = body.text("scoringMode"),
                fixedOptionOrder = body.text("fixedOptionOrder") == "true",
                mediaPath = mediaPath,
                explanation = body.text("explanation"),
            )
        }

        /** The options get their picture's address next to its path, as the editor page sends them. */
        private fun withUrls(content: JsonObject?): JsonObject? {
            val options = content?.get("options") as? JsonArray ?: return content
            val shown =
                options.map { option ->
                    val row = option as? JsonObject
                    val url = row?.text("media_path")?.let { JsonPrimitive("/storage/$it") }
                    if (row == null || url == null) option else JsonObject(row + ("media_url" to url))
                }
            return JsonObject(content + ("options" to JsonArray(shown)))
        }

        private fun group(
            id: Long,
            position: Int,
            body: JsonObject,
        ): QuizGroup {
            val mediaPath = body.text("mediaPath")
            return QuizGroup(
                id = id,
                position = position,
                title = body.text("title")?.takeIf { it.isNotBlank() },
                passage = body.text("passage"),
                mediaUrl = mediaPath?.let { "/storage/$it" },
                mediaPath = mediaPath,
            )
        }

        private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

        private companion object {
            const val LOCKED =
                "Naskah ini sudah dikerjakan siswa, sehingga soalnya tidak bisa diubah. Salin naskah untuk membuat " +
                    "versi baru."
            const val ASK = "Isi pertanyaan."
            const val PASSAGE = "Isi teks bacaan atau unggah gambarnya."
        }
    }
