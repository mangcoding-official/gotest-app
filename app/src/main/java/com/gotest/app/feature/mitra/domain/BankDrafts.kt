package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * What the Bank Soal and the package builder send (T-059): a bank question with its topic and passage, and a draft
 * package whose questions keep a passage together (DEC-056).
 */

/** The text of [html] on one line for a list row (web `htmlToText`, `line-clamp`). */
fun plainText(html: String?): String {
    val text = html.orEmpty().replace(BREAKS, " ").replace(TAGS, "")
    return (HtmlEntities.decode(text) ?: text).replace(SPACES, " ").trim()
}

private val BREAKS = Regex("<(br|/p|/li|/div)[^>]*>", RegexOption.IGNORE_CASE)
private val TAGS = Regex("<[^>]*>")
private val SPACES = Regex("\\s+")

/**
 * The body of `POST bank-soal` and `PUT bank-soal/{q}`: the editor's fields with [topicId] and [passageId], and for
 * "Tulis soal baru" from the builder the draft and section [returnTo] names.
 */
fun bankQuestionBody(
    draft: QuestionDraft,
    topicId: Long?,
    passageId: Long?,
    returnTo: ReturnTo? = null,
): JsonObject {
    val fields = draft.body().toMutableMap()
    fields["partnerTopicId"] = topicId?.let(::JsonPrimitive) ?: JsonNull
    fields["stimulusId"] = passageId?.let(::JsonPrimitive) ?: JsonNull
    if (returnTo != null && draft.id == null) {
        fields["paket"] = JsonPrimitive(returnTo.packageId)
        fields["bagian"] = JsonPrimitive(returnTo.section)
    }
    return JsonObject(fields)
}

/** `ids`, `action` (`topik` or `arsip`), and for Pindah topik the topic (null takes it away). */
fun bulkBody(
    ids: List<Long>,
    action: String,
    topicId: Long? = null,
): JsonObject =
    JsonObject(
        buildMap {
            put("ids", JsonArray(ids.map(::JsonPrimitive)))
            put("action", JsonPrimitive(action))
            if (action == BULK_TOPIC) put("partnerTopicId", topicId?.let(::JsonPrimitive) ?: JsonNull)
        },
    )

const val BULK_TOPIC = "topik"
const val BULK_ARCHIVE = "arsip"

/** Keeps a passage's questions next to each other, at the place of the first one (web `keepPassagesTogether`). */
fun keepPassagesTogether(rows: List<PickRow>): List<PickRow> {
    val out = mutableListOf<PickRow>()
    val placed = mutableSetOf<Long>()
    rows.forEach { row ->
        if (row.id in placed) return@forEach
        val passage = row.passage?.id
        val same = if (passage == null) listOf(row) else rows.filter { it.passage?.id == passage }
        same.filter { it.id !in placed }.forEach {
            out += it
            placed += it.id
        }
    }
    return out
}

/** The questions as units: a passage with its questions moves as one block (web `units`). */
fun passageUnits(rows: List<PickRow>): List<List<PickRow>> {
    val out = mutableListOf<MutableList<PickRow>>()
    rows.forEach { row ->
        val last = out.lastOrNull()
        if (last != null && row.passage != null && last.first().passage?.id == row.passage.id) {
            last += row
        } else {
            out += mutableListOf(row)
        }
    }
    return out
}

/** A section of the builder as typed. */
data class SectionDraft(
    val title: String = "",
    val minutes: String = "",
    val questions: List<PickRow> = emptyList(),
    val draws: List<Draw> = emptyList(),
) {
    val drawn: Int get() = draws.sumOf { it.questionCount }

    /** Naikkan or Turunkan of unit [unit] by [delta]. */
    fun move(
        unit: Int,
        delta: Int,
    ): SectionDraft {
        val list = passageUnits(questions).toMutableList()
        val target = unit + delta
        if (unit !in list.indices || target !in list.indices) return this
        val moved = list[unit]
        list[unit] = list[target]
        list[target] = moved
        return copy(questions = list.flatten())
    }

    /** Keluarkan of one question, or of a whole passage. */
    fun without(ids: Set<Long>): SectionDraft = copy(questions = questions.filter { it.id !in ids })
}

/**
 * The package builder as typed (web Mitra/Packages/Build state): Isi dasar, the sections with their questions and
 * Gotest draws, and the classes of a Latihan. [body] is what every step saves.
 */
data class BuilderDraft(
    val tryout: Boolean,
    val id: Long? = null,
    val name: String = "",
    val description: String = "",
    val timerMode: String = PracticeTimer.NONE,
    val durationMinutes: String = DEFAULT_MINUTES,
    val perQuestionSeconds: String = DEFAULT_SECONDS,
    val allowRetry: Boolean = true,
    val categoryId: Long? = null,
    val sections: List<SectionDraft> = emptyList(),
    val classIds: List<Long> = emptyList(),
) {
    val ownCount: Int get() = sections.sumOf { it.questions.size }
    val drawCount: Int get() = sections.sumOf { it.drawn }
    val total: Int get() = ownCount + drawCount
    val minutes: Int get() = sections.sumOf { it.minutes.toIntOrNull() ?: 0 }
    val archived: Int get() = sections.sumOf { section -> section.questions.count { it.archived } }
    val withoutExplanation: Int get() = sections.sumOf { section -> section.questions.count { !it.hasExplanation } }
    val questionIds: List<Long> get() = sections.flatMap { section -> section.questions.map { it.id } }

    fun section(
        index: Int,
        change: (SectionDraft) -> SectionDraft,
    ): BuilderDraft =
        copy(
            sections =
                sections.mapIndexed { at, section ->
                    if (at ==
                        index
                    ) {
                        change(section)
                    } else {
                        section
                    }
                },
        )

    /** "Tambah bagian": the next "Bagian N" of 30 minutes. */
    fun addSection(): BuilderDraft =
        copy(sections = sections + SectionDraft("Bagian ${sections.size + 1}", DEFAULT_SECTION_MINUTES))

    fun removeSection(index: Int): BuilderDraft =
        if (sections.size <= 1) this else copy(sections = sections.filterIndexed { at, _ -> at != index })

    /** Questions picked for section [index]: those not in the package yet, a passage kept together. */
    fun addQuestions(
        index: Int,
        rows: List<PickRow>,
    ): BuilderDraft {
        val known = questionIds.toSet()
        return section(index) {
            it.copy(
                questions =
                    keepPassagesTogether(it.questions + rows.filter { row -> row.id !in known }),
            )
        }
    }

    /** The body of `POST paket` and `PUT paket/{p}` (web `payload()`). */
    fun body(): PackageBody =
        PackageBody(
            mode = if (tryout) BuilderPage.MODE_TRYOUT else BuilderPage.MODE_PRACTICE,
            name = name,
            description = description,
            timerMode = timerMode,
            durationMinutes = if (timerMode == PracticeTimer.PACKAGE) durationMinutes.toIntOrNull() else null,
            perQuestionSeconds =
                if (timerMode ==
                    PracticeTimer.PER_QUESTION
                ) {
                    perQuestionSeconds.toIntOrNull()
                } else {
                    null
                },
            allowRetry = allowRetry,
            categoryId = if (drawCount > 0) categoryId else null,
            sections =
                sections.map { section ->
                    SectionBody(
                        title = section.title.takeIf { tryout },
                        durationMinutes = section.minutes.toIntOrNull().takeIf { tryout },
                        questions = section.questions.map { it.id },
                        draws = section.draws,
                    )
                },
        )

    companion object {
        private const val DEFAULT_MINUTES = "30"
        private const val DEFAULT_SECONDS = "90"
        private const val DEFAULT_SECTION_MINUTES = "30"

        /** The builder as it opens: the draft as saved, or a new one with the questions chosen in the Bank Soal. */
        fun of(page: BuilderPage): BuilderDraft {
            val pack = page.pack
            if (pack == null) {
                val first =
                    SectionDraft(
                        title = if (page.tryout) "Bagian 1" else "",
                        minutes = if (page.tryout) DEFAULT_SECTION_MINUTES else "",
                        questions = keepPassagesTogether(page.preselected),
                    )
                return BuilderDraft(tryout = page.tryout, sections = listOf(first), classIds = page.targetClassIds)
            }
            return BuilderDraft(
                tryout = page.tryout,
                id = pack.id,
                name = pack.name,
                description = pack.description.orEmpty(),
                timerMode = pack.timerMode,
                durationMinutes = (pack.durationMinutes ?: DEFAULT_MINUTES.toInt()).toString(),
                perQuestionSeconds = (pack.perQuestionSeconds ?: DEFAULT_SECONDS.toInt()).toString(),
                allowRetry = pack.allowRetry,
                categoryId = pack.categoryId,
                sections =
                    pack.sections.map {
                        SectionDraft(
                            it.title.orEmpty(),
                            it.durationMinutes?.toString().orEmpty(),
                            it.questions,
                            it.draws,
                        )
                    },
                classIds = page.targetClassIds,
            )
        }
    }
}
