package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.ExamItemType

/*
 * The buttons of the question form (web ExamQuestionForm): rows added and removed with the web's limits and codes,
 * the key kept to the rows that are there, and each field with formatting found by its key.
 */

/** Nothing written yet in any field: no text and no picture. */
val QuestionDraft.blank: Boolean
    get() {
        val texts = listOf(prompt, explanation) + options.map { it.text } + (statements + left + right).map { it.text }
        val pictures = listOf(mediaPath) + options.map { it.mediaPath }
        return texts.all { it.isEmpty } && pictures.all { it == null } && accepted.all { it.isBlank() }
    }

/** "+ Tambah pilihan": the first free letter a–f, up to 6 options. */
fun QuestionDraft.addOption(): QuestionDraft {
    if (options.size >= MAX_OPTIONS) return this
    val id = "abcdef".map { it.toString() }.firstOrNull { letter -> options.none { it.id == letter } }
    return copy(options = options + ChoiceRow(id ?: nextId("o", options.map { it.id })))
}

/** Hapus of an option, at least 2 stay; it leaves the key. */
fun QuestionDraft.removeOption(id: String): QuestionDraft =
    if (options.size <= 2) this else copy(options = options.filter { it.id != id }, correct = correct - id)

/** Benar of an option: one for pilihan ganda, any number for pilihan ganda kompleks. */
fun QuestionDraft.toggleCorrect(id: String): QuestionDraft =
    when {
        type == ExamItemType.SINGLE -> copy(correct = listOf(id))
        id in correct -> copy(correct = correct - id)
        else -> copy(correct = correct + id)
    }

/** "+ Tambah pernyataan" of Benar-Salah, up to 10; Hapus keeps one. */
fun QuestionDraft.addStatement(): QuestionDraft =
    if (statements.size >= MAX_STATEMENTS) {
        this
    } else {
        copy(statements = statements + TextRow(nextId("s", statements.map { it.id })))
    }

fun QuestionDraft.removeStatement(id: String): QuestionDraft =
    if (statements.size <= 1) this else copy(statements = statements.filter { it.id != id }, tfAnswers = tfAnswers - id)

/** "+ Tambah pernyataan" of the left column, up to 8; the right column grows with it to stay as long. */
fun QuestionDraft.addLeft(): QuestionDraft {
    if (left.size >= MAX_LEFT) return this
    val grown = left + TextRow(nextId("l", left.map { it.id }))
    val more = if (right.size < grown.size) right + TextRow(nextId("r", right.map { it.id })) else right
    return copy(left = grown, right = more)
}

/** Hapus of a row: the left column keeps 2, the right column as many as the left; its pairs go. */
fun QuestionDraft.removeRow(
    leftSide: Boolean,
    id: String,
): QuestionDraft =
    when {
        leftSide && left.size > 2 -> {
            copy(left = left.filter { it.id != id }, pairs = pairs - id)
        }

        !leftSide && right.size > maxOf(2, left.size) -> {
            copy(right = right.filter { it.id != id }, pairs = pairs.filterValues { it != id })
        }

        else -> {
            this
        }
    }

/** "+ Tambah pasangan", up to 10. */
fun QuestionDraft.addRight(): QuestionDraft =
    if (right.size >= MAX_RIGHT) this else copy(right = right + TextRow(nextId("r", right.map { it.id })))

/** Pasangannya of a left row; null clears it. A right row already used elsewhere is not offered. */
fun QuestionDraft.setPair(
    leftId: String,
    rightId: String?,
): QuestionDraft = copy(pairs = if (rightId == null) pairs - leftId else pairs + (leftId to rightId))

/** The next free code of a row (`s3` after `s1`, `s2`), so a removed row's code is not reused by accident. */
private fun nextId(
    prefix: String,
    ids: List<String>,
): String = prefix + ((ids.mapNotNull { it.removePrefix(prefix).toIntOrNull() }.maxOrNull() ?: 0) + 1)

private const val MAX_OPTIONS = 6
private const val MAX_STATEMENTS = 10
private const val MAX_LEFT = 8
private const val MAX_RIGHT = 10
