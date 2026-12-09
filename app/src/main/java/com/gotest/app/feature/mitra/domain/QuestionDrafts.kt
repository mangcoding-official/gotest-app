package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/*
 * Tambah Soal and Ubah Soal of a paper or a quiz as typed (web ExamQuestionForm, T-058 A4-4b). The body is the web's
 * `payload`; the server (AssessmentQuestionData) checks everything again.
 */

/**
 * One field with basic formatting: [doc] as edited, and the HTML it came from. A field that was not changed is sent
 * back exactly as the server sent it, so nothing the phone does not write can be lost.
 */
data class RichField(
    val doc: RichDoc,
    val original: String = "",
    val start: RichDoc = doc,
) {
    val html: String get() = if (doc == start) original else doc.toHtml()

    val isEmpty: Boolean get() = doc.isEmpty

    fun with(doc: RichDoc): RichField = copy(doc = doc)

    companion object {
        val EMPTY = RichField(RichDoc())

        /** [html] to edit, or null when it holds a formula, a table, or formatting the phone does not write. */
        fun of(html: String?): RichField? {
            val source = html.orEmpty()
            val parsed = RichHtml.parse(source) ?: return null
            return RichField(parsed, source, parsed)
        }
    }
}

/** An option of a choice question: its text and its own picture. */
data class ChoiceRow(
    val id: String,
    val text: RichField = RichField.EMPTY,
    val mediaPath: String? = null,
    val mediaUrl: String? = null,
)

/** A statement of Benar-Salah, or a row of either column of Mencocokkan. */
data class TextRow(
    val id: String,
    val text: RichField = RichField.EMPTY,
)

/** The question as typed: the fields of every type, so switching type keeps what was written (web `Draft`). */
data class QuestionDraft(
    /** Null for a new question. */
    val id: Long? = null,
    val groupId: Long? = null,
    val type: String = ExamItemType.SINGLE,
    val prompt: RichField = RichField.EMPTY,
    /** A picture saved with the question outside its text (older questions); it may be replaced or removed. */
    val mediaPath: String? = null,
    val mediaUrl: String? = null,
    val points: String = "",
    val scoringMode: String = SCORING_ALL,
    val fixedOptionOrder: Boolean = false,
    val options: List<ChoiceRow> = listOf("a", "b", "c", "d").map { ChoiceRow(it) },
    val correct: List<String> = emptyList(),
    val labels: List<String> = listOf("Benar", "Salah"),
    val statements: List<TextRow> = rows("s", 2),
    val tfAnswers: Map<String, Int> = emptyMap(),
    val left: List<TextRow> = rows("l", 2),
    val right: List<TextRow> = rows("r", 2),
    val pairs: Map<String, String> = emptyMap(),
    val answerType: String = ANSWER_TEXT,
    val accepted: List<String> = listOf(""),
    /** The pembahasan of a quiz question (K-RB7); an Ujian paper has none. */
    val explanation: RichField = RichField.EMPTY,
    val quiz: Boolean = false,
    /**
     * A question of the Bank Soal Mitra (F6-2): no points, scoring, or option order, and its pembahasan may stay
     * empty; the topic and passage are sent next to [body].
     */
    val bank: Boolean = false,
) {
    val choice: Boolean get() = type == ExamItemType.SINGLE || type == ExamItemType.MULTIPLE

    /** "Cara menilai" applies to these types. */
    val partialType: Boolean get() = type in PARTIAL_TYPES

    /** The body of `POST …/soal` and `PUT …/soal/{q}`, as the web's `payload`. */
    fun body(): JsonObject =
        buildJsonObject {
            if (quiz || bank) put("explanation", explanation.html)
            put("groupId", groupId?.let(::JsonPrimitive) ?: JsonNull)
            put("type", type)
            put("prompt", prompt.html)
            put("mediaPath", mediaPath?.let(::JsonPrimitive) ?: JsonNull)
            put("points", pointsValue())
            put("scoringMode", if (partialType) JsonPrimitive(scoringMode) else JsonNull)
            put("fixedOptionOrder", choice && fixedOptionOrder)
            put("content", content())
            put("answerKey", answerKey())
        }

    /** Empty is 1 point on the server; a typed number with a comma or a dot; anything else is left to its check. */
    private fun pointsValue(): JsonElement {
        val typed = points.trim()
        if (typed.isEmpty()) return JsonNull
        return typed.replace(',', '.').toDoubleOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(typed)
    }

    private fun content(): JsonObject =
        when {
            choice -> {
                JsonObject(mapOf("options" to JsonArray(options.map { it.json() })))
            }

            type == ExamItemType.TRUE_FALSE -> {
                JsonObject(
                    mapOf(
                        "labels" to JsonArray(labels.map(::JsonPrimitive)),
                        "statements" to JsonArray(statements.map { it.json() }),
                    ),
                )
            }

            type == ExamItemType.MATCHING -> {
                JsonObject(
                    mapOf("left" to JsonArray(left.map { it.json() }), "right" to JsonArray(right.map { it.json() })),
                )
            }

            else -> {
                JsonObject(mapOf("answer_type" to JsonPrimitive(answerType)))
            }
        }

    private fun answerKey(): JsonObject {
        val value: JsonElement =
            when {
                type == ExamItemType.SINGLE -> {
                    correct.firstOrNull { id -> options.any { it.id == id } }?.let(::JsonPrimitive) ?: JsonNull
                }

                type == ExamItemType.MULTIPLE -> {
                    JsonArray(correct.filter { id -> options.any { it.id == id } }.map(::JsonPrimitive))
                }

                type == ExamItemType.TRUE_FALSE -> {
                    val known = tfAnswers.filterKeys { id -> statements.any { it.id == id } }
                    JsonObject(known.mapValues { JsonPrimitive(it.value) })
                }

                type == ExamItemType.MATCHING -> {
                    val known = pairs.filter { (from, to) -> left.any { it.id == from } && right.any { it.id == to } }
                    JsonObject(known.mapValues { JsonPrimitive(it.value) })
                }

                else -> {
                    JsonArray(accepted.map { JsonPrimitive(it.trim()) })
                }
            }
        val name =
            when (type) {
                ExamItemType.SINGLE, ExamItemType.MULTIPLE -> "correct"
                ExamItemType.TRUE_FALSE -> "answers"
                ExamItemType.MATCHING -> "pairs"
                else -> "accepted"
            }
        return JsonObject(mapOf(name to value))
    }

    companion object {
        const val SCORING_ALL = "all_or_nothing"
        const val SCORING_PARTIAL = "partial"
        const val ANSWER_TEXT = "text"
        const val ANSWER_NUMBER = "number"
        val TYPES =
            listOf(
                ExamItemType.SINGLE,
                ExamItemType.MULTIPLE,
                ExamItemType.TRUE_FALSE,
                ExamItemType.MATCHING,
                ExamItemType.SHORT,
            )
        private val PARTIAL_TYPES = setOf(ExamItemType.MULTIPLE, ExamItemType.TRUE_FALSE, ExamItemType.MATCHING)

        /** Tambah Soal, in a passage when [groupId] is given. */
        fun new(
            groupId: Long?,
            quiz: Boolean,
        ): QuestionDraft = QuestionDraft(groupId = groupId, quiz = quiz)

        /**
         * Ubah Soal of [question] (web `startDraft`), or null when one of its fields holds a formula, a table, or other
         * formatting: it is then changed on gotest.id only.
         */
        fun of(
            question: ExamQuestion,
            quiz: Boolean,
        ): QuestionDraft? {
            if (support(question) != RichSupport.Editable) return null
            val content = question.content.asObject()
            val key = question.answerKey.asObject()
            val start = QuestionDraft(quiz = quiz)
            return start.copy(
                id = question.id,
                groupId = question.groupId,
                type = question.type,
                prompt = checked(question.prompt),
                mediaPath = question.mediaPath,
                mediaUrl = question.mediaUrl,
                points = examPoints(question.points),
                scoringMode = question.scoringMode ?: SCORING_ALL,
                fixedOptionOrder = question.fixedOptionOrder,
                options = content.objects("options")?.map { it.choiceRow() } ?: start.options,
                correct = key.strings("correct"),
                labels = content.strings("labels").takeIf { it.size == 2 } ?: start.labels,
                statements = content.objects("statements")?.map { it.textRow() } ?: start.statements,
                tfAnswers = key.intMap("answers"),
                left = content.objects("left")?.map { it.textRow() } ?: start.left,
                right = content.objects("right")?.map { it.textRow() } ?: start.right,
                pairs = key.textMap("pairs"),
                answerType = content.text("answer_type") ?: ANSWER_TEXT,
                accepted = key.strings("accepted").ifEmpty { start.accepted },
                explanation = checked(question.explanation),
            )
        }

        /** The question's fields with formatting: whether the phone may change them all. */
        fun support(question: ExamQuestion): RichSupport {
            val content = question.content.asObject()
            val texts =
                listOf(question.prompt, question.explanation) +
                    listOf("options", "statements", "left", "right").flatMap { side ->
                        content.objects(side).orEmpty().map { it.text("text") }
                    }
            val found = texts.map { RichHtml.support(it) }
            return when {
                RichSupport.Formula in found -> RichSupport.Formula
                RichSupport.Other in found -> RichSupport.Other
                else -> RichSupport.Editable
            }
        }
    }
}

/** A field with formatting: `prompt`, `explanation`, `options.{id}`, `statements.{id}`, `left.{id}`, `right.{id}`. */
fun QuestionDraft.field(key: String): RichField? {
    val (side, id) = key.split('.', limit = 2).let { it[0] to it.getOrNull(1) }
    return when (side) {
        "prompt" -> prompt
        "explanation" -> explanation
        "options" -> options.firstOrNull { it.id == id }?.text
        "statements" -> statements.firstOrNull { it.id == id }?.text
        "left" -> left.firstOrNull { it.id == id }?.text
        "right" -> right.firstOrNull { it.id == id }?.text
        else -> null
    }
}

/** The draft with the field [key] set to [value]. */
fun QuestionDraft.withField(
    key: String,
    value: RichField,
): QuestionDraft {
    val (side, id) = key.split('.', limit = 2).let { it[0] to it.getOrNull(1) }
    val rows = { list: List<TextRow> -> list.map { if (it.id == id) it.copy(text = value) else it } }
    return when (side) {
        "prompt" -> copy(prompt = value)
        "explanation" -> copy(explanation = value)
        "options" -> copy(options = options.map { if (it.id == id) it.copy(text = value) else it })
        "statements" -> copy(statements = rows(statements))
        "left" -> copy(left = rows(left))
        "right" -> copy(right = rows(right))
        else -> this
    }
}

/** The rows `s1`, `s2`, … of a new question. */
private fun rows(
    prefix: String,
    count: Int,
): List<TextRow> = (1..count).map { TextRow("$prefix$it") }

/** Points as the web's field shows them ("1,5"). */
private fun examPoints(value: Double): String =
    java.math.BigDecimal
        .valueOf(value)
        .stripTrailingZeros()
        .toPlainString()
        .replace('.', ',')

private fun ChoiceRow.json(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("text", text.html)
        put("media_path", mediaPath?.let(::JsonPrimitive) ?: JsonNull)
    }

private fun TextRow.json(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("text", text.html)
    }

private fun JsonObject.objects(name: String): List<JsonObject>? =
    (this[name] as? JsonArray)?.mapNotNull { it as? JsonObject }

private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

/** A field already checked by [QuestionDraft.support]. */
private fun checked(html: String?): RichField = RichField.of(html) ?: RichField.EMPTY

private fun JsonObject.choiceRow(): ChoiceRow =
    ChoiceRow(
        id = text("id").orEmpty(),
        text = checked(text("text")),
        mediaPath = text("media_path"),
        mediaUrl = text("media_url"),
    )

private fun JsonObject.textRow(): TextRow = TextRow(text("id").orEmpty(), checked(text("text")))

private fun JsonObject.intMap(name: String): Map<String, Int> =
    this[name]
        .asObject()
        .mapNotNull { (id, value) -> (value as? JsonPrimitive)?.intOrNull?.let { id to it } }
        .toMap()

private fun JsonObject.textMap(name: String): Map<String, String> =
    this[name]
        .asObject()
        .mapNotNull { (id, value) -> (value as? JsonPrimitive)?.contentOrNull?.let { id to it } }
        .toMap()
