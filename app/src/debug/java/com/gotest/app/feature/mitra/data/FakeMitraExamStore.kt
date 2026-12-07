package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.ExamScheduleRow
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ExamTargets
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Ujian of the portal (debug builds only), shared by the two fake repositories. SMA Nusantara has a worked paper
 * of the five question types with a running and a closed schedule, and an empty paper; Bimbel Prestasi's plan leaves
 * Ujian closed.
 */
@Singleton
class FakeMitraExamStore
    @Inject
    constructor(
        val people: FakeMitraPeopleStore,
    ) {
        val papers: MutableMap<Long, FakePaper> =
            listOf(
                FakePaper(
                    id = WORKED_PAPER,
                    title = "Ulangan Harian Bab 3 Peluang",
                    instructions = "<p>Kerjakan sendiri. Waktu 60 menit.</p>",
                    groups = listOf(QuizGroup(GROUP_ID, 1, "Bacaan Dadu", "<p>Sebuah dadu dilempar sekali.</p>")),
                    questions = questions(),
                    locked = true,
                    schedules =
                        mutableListOf(
                            FakeExamSchedule(RUNNING_SCHEDULE, hoursFromNow(-1), hoursFromNow(2), hasAttempts = true),
                            FakeExamSchedule(CLOSED_SCHEDULE, hoursFromNow(-DAY), hoursFromNow(-DAY + 2), true),
                        ),
                ),
                FakePaper(id = EMPTY_PAPER, title = "Kuis Persamaan Kuadrat"),
            ).associateBy { it.id }.toMutableMap()

        /** The quiz paper of a plan task, made with two questions the first time it is read. */
        fun quizPaper(
            taskId: Long,
            title: String,
            locked: Boolean,
        ): FakePaper =
            papers.getOrPut(QUIZ_PAPERS + taskId) {
                val explained =
                    questions().take(2).map { it.copy(groupId = null, explanation = "<p>Ada 3 mata genap.</p>") }
                FakePaper(id = QUIZ_PAPERS + taskId, title = title, questions = explained, locked = locked, quiz = true)
            }

        fun open(code: String): Boolean = code != FakeMitraPortalRepository.TEACHER_CODE

        fun refusal(code: String): String? =
            if (open(code)) null else "Paket ${people.organization(code).name} tidak termasuk Ujian."

        fun classes(code: String): List<NamedOption> =
            people.classes[code].orEmpty().map { NamedOption(it.id, it.name) }

        companion object {
            const val WORKED_PAPER = 801L
            const val EMPTY_PAPER = 802L
            const val RUNNING_SCHEDULE = 8101L
            const val CLOSED_SCHEDULE = 8102L
            private const val GROUP_ID = 41L
            private const val QUIZ_PAPERS = 900_000L
            private const val DAY = 24L

            fun hoursFromNow(hours: Long): Instant =
                Instant.now().truncatedTo(ChronoUnit.MINUTES).plus(hours, ChronoUnit.HOURS)

            private fun option(
                id: String,
                text: String,
            ) = buildJsonObject {
                put("id", id)
                put("text", text)
            }

            private fun entries(vararg rows: Pair<String, String>) =
                JsonArray(rows.map { (id, text) -> option(id, text) })

            private fun content(vararg fields: Pair<String, JsonElement>) = JsonObject(mapOf(*fields))

            private fun questions(): List<ExamQuestion> {
                val math = "<span data-type=\"inline-math\" data-latex=\"\\frac{1}{2}\"></span>"
                val options = entries("o1" to "1/6", "o2" to "<p>$math</p>", "o3" to "1/3", "o4" to "2/3")
                return listOf(
                    ExamQuestion(
                        id = 1,
                        groupId = GROUP_ID,
                        position = 1,
                        type = ExamItemType.SINGLE,
                        prompt = "<p>Peluang muncul mata dadu genap adalah ...</p>",
                        content = content("options" to options),
                        answerKey = content("correct" to JsonPrimitive("o2")),
                        points = 2.0,
                    ),
                    ExamQuestion(
                        id = 2,
                        groupId = GROUP_ID,
                        position = 2,
                        type = ExamItemType.MULTIPLE,
                        prompt = "<p>Pilih semua kejadian yang peluangnya 1/2.</p>",
                        content = content("options" to entries("o1" to "Genap", "o2" to "Prima", "o3" to "Ganjil")),
                        answerKey = content("correct" to JsonArray(listOf("o1", "o2", "o3").map(::JsonPrimitive))),
                        points = 3.0,
                        scoringMode = "partial",
                    ),
                    ExamQuestion(
                        id = 3,
                        position = 3,
                        type = ExamItemType.TRUE_FALSE,
                        prompt = "<p>Tentukan benar atau salah.</p>",
                        content =
                            content(
                                "labels" to JsonArray(listOf(JsonPrimitive("Benar"), JsonPrimitive("Salah"))),
                                "statements" to entries("s1" to "Peluang selalu ≤ 1", "s2" to "Peluang bisa negatif"),
                            ),
                        answerKey =
                            content("answers" to content("s1" to JsonPrimitive(0), "s2" to JsonPrimitive(1))),
                        points = 2.0,
                    ),
                    ExamQuestion(
                        id = 4,
                        position = 4,
                        type = ExamItemType.MATCHING,
                        prompt = "<p>Cocokkan kejadian dengan peluangnya.</p>",
                        content =
                            content(
                                "left" to entries("l1" to "Muncul angka 6", "l2" to "Muncul angka genap"),
                                "right" to entries("r1" to "1/2", "r2" to "1/6"),
                            ),
                        answerKey =
                            content("pairs" to content("l1" to JsonPrimitive("r2"), "l2" to JsonPrimitive("r1"))),
                        points = 2.0,
                    ),
                    ExamQuestion(
                        id = 5,
                        position = 5,
                        type = ExamItemType.SHORT,
                        prompt = "<p>Berapa banyak titik sampel pelemparan dua dadu?</p>",
                        content = content("answer_type" to JsonPrimitive("number")),
                        answerKey = content("accepted" to JsonArray(listOf(JsonPrimitive("36")))),
                        points = 1.0,
                    ),
                )
            }
        }
    }

/** One debug paper. */
data class FakePaper(
    val id: Long,
    val title: String,
    val instructions: String? = null,
    val groups: List<QuizGroup> = emptyList(),
    val questions: List<ExamQuestion> = emptyList(),
    val locked: Boolean = false,
    val createdBy: String = "Ibu Ratna",
    val schedules: MutableList<FakeExamSchedule> = mutableListOf(),
    /** The quiz of a plan task: written through the same routes, never listed as Ujian. */
    val quiz: Boolean = false,
)

/** One debug schedule; its state follows the clock, as on the server. */
data class FakeExamSchedule(
    val id: Long,
    val opensAt: Instant,
    val closesAt: Instant,
    val hasAttempts: Boolean = false,
    val durationMinutes: Int = 60,
    val closedAt: Instant? = null,
    val targets: ExamTargets = ExamTargets(),
    val showAnswerKey: Boolean = false,
    val released: Boolean = false,
) {
    val effectiveClose: Instant get() = closedAt ?: closesAt

    fun state(now: Instant = Instant.now()): String =
        when {
            !now.isBefore(effectiveClose) -> ExamScheduleState.CLOSED
            !now.isBefore(opensAt) -> ExamScheduleState.RUNNING
            else -> ExamScheduleState.SCHEDULED
        }

    fun row(participants: Int): ExamScheduleRow {
        val closed = state() == ExamScheduleState.CLOSED
        return ExamScheduleRow(
            id = id,
            opensAt = opensAt.toString(),
            closesAt = effectiveClose.toString(),
            opensAtInput = input(opensAt),
            closesAtInput = input(closesAt),
            canManage = true,
            hasAttempts = hasAttempts,
            durationMinutes = durationMinutes,
            state = state(),
            targets = targets,
            showAnswerKey = showAnswerKey,
            submittedCount = if (closed) participants else participants / 2,
            participantCount = participants,
            resultsReleased = released,
        )
    }

    companion object {
        private val INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

        fun input(at: Instant): String = LocalDateTime.ofInstant(at, ZoneId.of("Asia/Jakarta")).format(INPUT)
    }
}
