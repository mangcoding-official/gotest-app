package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPaper
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.QuizQuestion
import com.gotest.app.feature.mitra.domain.QuizTask
import com.gotest.app.feature.mitra.domain.RecordBody
import com.gotest.app.feature.mitra.domain.TaskBody
import com.gotest.app.feature.mitra.domain.TaskChild
import com.gotest.app.feature.mitra.domain.TaskQuiz
import com.gotest.app.feature.ruang.domain.ExamBlock
import com.gotest.app.feature.ruang.domain.ExamItem
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

/** Debug tasks, records, and quizzes of the portal's plans (debug builds only) over [FakeMitraPlanStore]. */
@Singleton
class FakeMitraPlanTasksRepository
    @Inject
    constructor(
        private val store: FakeMitraPlanStore,
        private val people: FakeMitraPeopleStore,
    ) : MitraPlanTasksRepository {
        override suspend fun addTask(
            code: String,
            planId: Long,
            body: TaskBody,
        ): Result<CreatedReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            invalid<CreatedReply>(body)?.let { return it }
            val id = people.nextId()
            val children =
                plan.row.targets.students
                    .map { store.child(it.id, it.name, done = false) }
            plan.tasks += taskOf(id, body, null).copy(assigneeCount = children.size, children = children)
            val message =
                if (body.repeatWeekly == true) {
                    "Tugas ditambahkan ke setiap minggu sampai tanggal ujian."
                } else {
                    "Tugas ditambahkan."
                }
            return Result.success(CreatedReply(message, id))
        }

        override suspend fun updateTask(
            code: String,
            planId: Long,
            taskId: Long,
            body: TaskBody,
        ): Result<ActionReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            val index = plan.tasks.indexOfFirst { it.id == taskId }
            if (index < 0) return notFound()
            invalid<ActionReply>(body)?.let { return it }
            plan.tasks[index] = taskOf(taskId, body, plan.tasks[index])
            return Result.success(ActionReply("Tugas disimpan."))
        }

        override suspend fun deleteTask(
            code: String,
            planId: Long,
            taskId: Long,
            scope: String?,
        ): Result<ActionReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            if (!plan.tasks.removeIf { it.id == taskId }) return notFound()
            return Result.success(ActionReply("Tugas dihapus dari rencana."))
        }

        override suspend fun record(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
            body: RecordBody,
        ): Result<ActionReply> {
            simulateLatency()
            val score = body.score?.replace(',', '.')?.toDoubleOrNull()
            if (body.score != null && (score == null || score > MAX_SCORE)) {
                return refused("score", "Isi nilai 0 sampai 100, paling banyak satu angka di belakang koma.")
            }
            val label = if (body.correct != null) "${body.correct} dari ${body.total}" else null
            return changeChild(code, planId, taskId, studentId, "Catatan tugas disimpan.") {
                it.copy(status = "done", score = score, scoreLabel = label, recordedBy = "staff", note = body.note)
            }
        }

        override suspend fun unrecord(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
        ): Result<ActionReply> =
            changeChild(code, planId, taskId, studentId, "Catatan tugas dihapus.") {
                it.copy(status = "not_started", score = null, scoreLabel = null, recordedBy = null, note = null)
            }

        override suspend fun quiz(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPage> {
            simulateLatency()
            val task = store.of(code, planId)?.tasks?.firstOrNull { it.id == taskId && it.quiz != null }
            task ?: return notFound()
            return Result.success(
                QuizPage(
                    questions =
                        listOf(
                            QuizQuestion(1, null, 1, ExamItemType.SINGLE, "<p>Peluang muncul angka genap?</p>"),
                            QuizQuestion(2, null, 2, ExamItemType.TRUE_FALSE, "<p>Tentukan benar atau salah.</p>"),
                        ),
                    locked = task.quiz?.locked == true,
                    maxQuestions = MAX_QUIZ,
                    task = QuizTask(task.id, task.title, task.workOn, task.repeat, if (task.repeat) 2 else 0),
                    canManage = true,
                ),
            )
        }

        override suspend fun quizPreview(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<QuizPreviewPage> {
            simulateLatency()
            val task = store.of(code, planId)?.tasks?.firstOrNull { it.id == taskId && it.quiz != null }
            task ?: return notFound()
            val options =
                JsonArray(
                    listOf("1/2", "1/3", "2/3").mapIndexed { index, text ->
                        buildJsonObject {
                            put("id", JsonPrimitive("o$index"))
                            put("text", JsonPrimitive(text))
                        }
                    },
                )
            val content = buildJsonObject { put("options", options) }
            val item = ExamItem(1, 1, ExamItemType.SINGLE, "<p>Peluang muncul angka genap?</p>", content = content)
            return Result.success(
                QuizPreviewPage(QuizPaper(1, task.title), listOf(ExamBlock("single", listOf(item.id))), listOf(item)),
            )
        }

        override suspend fun quizFollowing(
            code: String,
            planId: Long,
            taskId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            store.of(code, planId)?.tasks?.firstOrNull { it.id == taskId } ?: return notFound()
            return Result.success(ActionReply("Soal kuis ini dipakai juga di 2 minggu berikutnya."))
        }

        private suspend fun changeChild(
            code: String,
            planId: Long,
            taskId: Long,
            studentId: Long,
            message: String,
            change: (TaskChild) -> TaskChild,
        ): Result<ActionReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            val index = plan.tasks.indexOfFirst { it.id == taskId }
            val task = plan.tasks.getOrNull(index) ?: return notFound()
            if (task.children.none { it.userId == studentId }) return notFound()
            val children = task.children.map { if (it.userId == studentId) change(it) else it }
            plan.tasks[index] = task.copy(children = children, doneCount = children.count { it.status == "done" })
            return Result.success(ActionReply(message))
        }

        private fun <T> invalid(body: TaskBody): Result<T>? =
            when {
                body.type !in PlanTask.TYPES -> {
                    refused("type", "Pilih jenis tugas.")
                }

                body.title.isBlank() -> {
                    refused("title", "Tulis judul tugas.")
                }

                body.type == PlanTask.TYPE_PRACTICE && body.topicId == null && body.packageId == null -> {
                    refused("topic_id", "Latihan Gotest perlu topik dari daftar topik resmi.")
                }

                else -> {
                    null
                }
            }

        private fun taskOf(
            id: Long,
            body: TaskBody,
            old: PlanTask?,
        ): PlanTask {
            val sunday = LocalDate.parse(body.workOn).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            val topic = FakeMitraPlanStore.TOPICS.firstOrNull { it.id == body.topicId }
            return PlanTask(
                id = id,
                type = body.type,
                title = body.title.trim(),
                subjectText = body.subjectText,
                topic = topic?.let { NamedOption(it.id, it.name) },
                topicText = body.topicText,
                targetQuestions =
                    body.targetQuestions
                        ?: PlanTask.DEFAULT_PRACTICE_QUESTIONS.takeIf { body.type == PlanTask.TYPE_PRACTICE },
                minScore = body.minScore ?: PlanTask.DEFAULT_MIN_SCORE,
                workOn = body.workOn,
                dueOn = body.dueOn ?: sunday.toString(),
                repeat = body.repeatWeekly ?: (old?.repeat == true),
                quiz = old?.quiz ?: if (body.type == PlanTask.TYPE_QUIZ) TaskQuiz(people.nextId()) else null,
                hasResults = old?.hasResults == true,
                doneCount = old?.doneCount ?: 0,
                assigneeCount = old?.assigneeCount ?: 0,
                children = old?.children.orEmpty(),
            )
        }

        private companion object {
            const val MAX_SCORE = 100.0
            const val MAX_QUIZ = 50
        }
    }
