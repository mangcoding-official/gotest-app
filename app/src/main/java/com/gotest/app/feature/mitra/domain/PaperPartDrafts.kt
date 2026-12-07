package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * Tambah/Ubah Naratif (web ExamGroupForm) and Perbaiki kunci (web ExamKeyForm) as typed, T-058 A4-4b.
 */

/** A reading passage as typed: its title, its text with basic formatting, and its own picture. */
data class GroupDraft(
    /** Null for a new passage. */
    val id: Long? = null,
    val title: String = "",
    val passage: RichField = RichField.EMPTY,
    val mediaPath: String? = null,
    val mediaUrl: String? = null,
) {
    /** `POST …/kelompok` and `PUT …/kelompok/{g}`. */
    fun body(): JsonObject =
        buildJsonObject {
            put("title", title)
            put("passage", passage.html)
            put("mediaPath", mediaPath?.let(::JsonPrimitive) ?: JsonNull)
        }

    companion object {
        /** Ubah Naratif, or null when the passage holds a formula, a table, or other formatting (gotest.id only). */
        fun of(group: QuizGroup): GroupDraft? =
            RichField.of(group.passage)?.let { passage ->
                GroupDraft(group.id, group.title.orEmpty(), passage, group.mediaPath, group.mediaUrl)
            }

        fun support(group: QuizGroup): RichSupport = RichHtml.support(group.passage)
    }
}

/**
 * Perbaiki kunci of [question] on a worked paper: only its key changes, with a note. A choice, Benar-Salah, or
 * Mencocokkan key is picked as an answer is ([answer]); Isian singkat lists its [accepted] answers.
 */
data class KeyDraft(
    val question: ExamQuestion,
    val number: Int,
    val answer: ExamAnswer? = null,
    val accepted: List<String> = listOf(""),
    val note: String = "",
) {
    val numeric: Boolean
        get() = (question.content.asObject()["answer_type"] as? JsonPrimitive)?.content == "number"

    /** The key as the server keeps it (web `answerAsKey`). */
    fun key(): JsonObject {
        val pair: Pair<String, JsonElement>? =
            when (question.type) {
                ExamItemType.SINGLE -> {
                    (answer as? ExamAnswer.Single)?.let { "correct" to JsonPrimitive(it.selected) }
                }

                ExamItemType.MULTIPLE -> {
                    "correct" to JsonArray((answer as? ExamAnswer.Multiple)?.selected.orEmpty().map(::JsonPrimitive))
                }

                ExamItemType.TRUE_FALSE -> {
                    val answers = (answer as? ExamAnswer.TrueFalse)?.answers.orEmpty()
                    "answers" to JsonObject(answers.mapValues { JsonPrimitive(it.value) })
                }

                ExamItemType.MATCHING -> {
                    val pairs = (answer as? ExamAnswer.Matching)?.pairs.orEmpty()
                    "pairs" to JsonObject(pairs.mapValues { JsonPrimitive(it.value) })
                }

                else -> {
                    "accepted" to JsonArray(accepted.map { JsonPrimitive(it.trim()) })
                }
            }
        return JsonObject(listOfNotNull(pair).toMap())
    }

    /** Simpan Kunci waits for a change: the same key written another way is none (web `sameKey`). */
    val changed: Boolean get() = normalized(key()) != normalized(question.answerKey.asObject())

    /** `PUT …/soal/{q}/kunci`. */
    fun body(): JsonObject =
        buildJsonObject {
            put("answerKey", key())
            put("note", note)
        }

    companion object {
        /** The key of [question] as an answer to pick from (web `keyAsAnswer`). */
        fun of(
            question: ExamQuestion,
            number: Int,
        ): KeyDraft {
            val key = question.answerKey.asObject()
            val answer =
                when (question.type) {
                    ExamItemType.SINGLE -> {
                        (key["correct"] as? JsonPrimitive)?.content?.let { ExamAnswer.Single(it) }
                    }

                    ExamItemType.MULTIPLE -> {
                        ExamAnswer.Multiple(key.strings("correct"))
                    }

                    ExamItemType.SHORT -> {
                        null
                    }

                    else -> {
                        ExamAnswer.fromJson(question.type, key)
                    }
                }
            return KeyDraft(question, number, answer, key.strings("accepted").ifEmpty { listOf("") })
        }

        private fun normalized(key: JsonObject): List<Any?> =
            listOf(
                key.strings("correct").let { if (key["correct"] is JsonArray) it.sorted() else it },
                key["answers"].asObject().toSortedMap().mapValues { it.value.toString() },
                key["pairs"].asObject().toSortedMap().mapValues { it.value.toString() },
                key.strings("accepted"),
            )
    }
}
