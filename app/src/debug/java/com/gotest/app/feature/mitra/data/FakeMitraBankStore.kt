package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.BankRow
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.TopicPath
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/** One question of the debug Bank Soal. */
data class FakeBankQuestion(
    val editor: ExamQuestion,
    val topicId: Long? = null,
    val stimulusId: Long? = null,
    val archived: Boolean = false,
    val creator: String = "Bu Rina",
    val ai: Boolean = false,
    val frozen: Boolean = false,
)

/** One draft or published package of the debug Susun paket. */
data class FakePackage(
    val id: Long,
    val mode: String,
    val name: String,
    val sections: List<Pair<String?, List<Long>>>,
    val published: Boolean = false,
)

/**
 * The debug Bank Soal Mitra (debug builds only): a few questions of SMA Nusantara with topics and a passage, shared by
 * the fake Bank Soal, library, AI, and Susun paket repositories.
 */
@Singleton
class FakeMitraBankStore
    @Inject
    constructor(
        val exams: FakeMitraExamStore,
    ) {
        val topics: MutableList<TopicPath> =
            mutableListOf(
                path(TOPIC_PROBABILITY, "Matematika", "Peluang", "Peluang Kejadian", 1),
                path(TOPIC_SPACE, "IPA", "Fisika", "Tata Surya", 2),
            )

        val passages: MutableMap<Long, PassageChoice> =
            mutableMapOf(
                PASSAGE to
                    PassageChoice(
                        id = PASSAGE,
                        title = "Bacaan Tata Surya",
                        excerpt = "Tata surya terdiri atas matahari dan delapan planet.",
                        passage = "<p>Tata surya terdiri atas matahari dan delapan planet.</p>",
                        questions = 1,
                        creatorName = "Bu Rina",
                    ),
            )

        val questions: MutableMap<Long, FakeBankQuestion> =
            mutableMapOf(
                FIRST to
                    FakeBankQuestion(choice(FIRST, "<p>Planet terdekat dari matahari?</p>"), TOPIC_SPACE, PASSAGE),
                SECOND to FakeBankQuestion(short(SECOND), TOPIC_PROBABILITY, frozen = true),
                THIRD to FakeBankQuestion(choice(THIRD, "<p>Peluang muncul angka genap pada dadu?</p>"), ai = true),
            )

        val packages: MutableMap<Long, FakePackage> =
            mutableMapOf(
                DRAFT to FakePackage(DRAFT, "practice", "Latihan Peluang", listOf(null to listOf(SECOND))),
            )

        fun nextId(): Long = exams.people.nextId()

        fun row(
            id: Long,
            item: FakeBankQuestion,
        ): BankRow {
            val topic = topics.firstOrNull { it.id == item.topicId }
            return BankRow(
                id = id,
                prompt = item.editor.prompt.orEmpty(),
                type = item.editor.type,
                topic = topic?.label,
                topicName = topic?.topic,
                creatorName = item.creator,
                packages = packages.values.count { pack -> pack.sections.any { id in it.second } },
                archived = item.archived,
                canEdit = true,
                mine = true,
                ai = item.ai,
            )
        }

        fun pickRow(id: Long): PickRow? {
            val item = questions[id] ?: return null
            val passage = item.stimulusId?.let { passages[it] }
            return PickRow(
                id = id,
                prompt = item.editor.prompt.orEmpty(),
                type = item.editor.type,
                topic = topics.firstOrNull { it.id == item.topicId }?.label,
                topicName = topics.firstOrNull { it.id == item.topicId }?.topic,
                creatorName = item.creator,
                archived = item.archived,
                ai = item.ai,
                hasExplanation = !item.editor.explanation.isNullOrBlank(),
                passage = passage,
                passageQuestionIds =
                    questions.filter { it.value.stimulusId == item.stimulusId && passage != null }.keys.toList(),
                editor = item.editor,
            )
        }

        companion object {
            const val TOPIC_PROBABILITY = 501L
            const val TOPIC_SPACE = 502L
            const val PASSAGE = 601L
            const val FIRST = 701L
            const val SECOND = 702L
            const val THIRD = 703L
            const val DRAFT = 801L

            /** A bank question from the editor's fields. */
            fun fromBody(
                id: Long,
                body: JsonObject,
            ): ExamQuestion =
                ExamQuestion(
                    id = id,
                    type = body.text("type").orEmpty(),
                    prompt = body.text("prompt"),
                    content = body["content"],
                    answerKey = body["answerKey"],
                    points = 1.0,
                    explanation = body.text("explanation"),
                    mediaPath = body.text("mediaPath"),
                )

            fun path(
                id: Long,
                category: String,
                subject: String,
                topic: String,
                parent: Long,
            ): TopicPath = TopicPath(id, "$category › $subject › $topic", category, subject, topic, parent, parent)

            fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

            fun JsonObject.long(name: String): Long? = (this[name] as? JsonPrimitive)?.longOrNull

            private fun choice(
                id: Long,
                prompt: String,
            ): ExamQuestion =
                ExamQuestion(
                    id = id,
                    type = ExamItemType.SINGLE,
                    prompt = prompt,
                    content =
                        buildJsonObject {
                            put(
                                "options",
                                JsonArray(
                                    listOf("Merkurius", "Venus", "Bumi", "Mars").mapIndexed { index, text ->
                                        buildJsonObject {
                                            put("id", "abcd"[index].toString())
                                            put("text", text)
                                        }
                                    },
                                ),
                            )
                        },
                    answerKey = buildJsonObject { put("correct", "a") },
                    points = 1.0,
                    explanation = "<p>Merkurius paling dekat.</p>",
                )

            private fun short(id: Long): ExamQuestion =
                ExamQuestion(
                    id = id,
                    type = ExamItemType.SHORT,
                    prompt = "<p>Banyak titik sampel dua koin?</p>",
                    content = buildJsonObject { put("answer_type", "number") },
                    answerKey = buildJsonObject { put("accepted", JsonArray(listOf(JsonPrimitive("4")))) },
                    points = 1.0,
                )
        }
    }
