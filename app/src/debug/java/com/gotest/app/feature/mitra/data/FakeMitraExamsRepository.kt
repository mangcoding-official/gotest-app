package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamPaperBody
import com.gotest.app.feature.mitra.domain.ExamPaperInfo
import com.gotest.app.feature.mitra.domain.ExamPaperRow
import com.gotest.app.feature.mitra.domain.ExamScheduling
import com.gotest.app.feature.mitra.domain.ExamsPage
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.PickStudent
import com.gotest.app.feature.mitra.domain.QuizPaper
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.ReorderBody
import com.gotest.app.feature.mitra.domain.asObject
import com.gotest.app.feature.ruang.domain.ExamBlock
import com.gotest.app.feature.ruang.domain.ExamItem
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject
import javax.inject.Singleton

/** Debug Ujian papers (debug builds only), with the web's sentences. */
@Singleton
class FakeMitraExamsRepository
    @Inject
    constructor(
        private val store: FakeMitraExamStore,
    ) : MitraExamsRepository {
        private val people get() = store.people

        override suspend fun exams(code: String): Result<ExamsPage> {
            simulateLatency()
            val count = people.people(code).size
            val rows =
                store.papers.values.filter { !it.quiz }.sortedByDescending { it.id }.map { paper ->
                    ExamPaperRow(
                        id = paper.id,
                        title = paper.title,
                        questionCount = paper.questions.size,
                        totalPoints = paper.questions.sumOf { it.points },
                        locked = paper.locked,
                        createdBy = paper.createdBy,
                        schedules = paper.schedules.sortedByDescending { it.opensAt }.map { it.row(count) },
                    )
                }
            return Result.success(
                ExamsPage(
                    organization = people.organization(code),
                    assessments = rows,
                    canCreate = store.open(code),
                    classes = store.classes(code),
                    students = students(code),
                ),
            )
        }

        override suspend fun createPaper(
            code: String,
            body: ExamPaperBody,
        ): Result<CreatedReply> {
            simulateLatency()
            if (!store.open(code)) return refused("title", store.refusal(code).orEmpty())
            if (body.title.isBlank()) return refused("title", "Isi judul Ujian.")
            val id = people.nextId()
            store.papers[id] = FakePaper(id, body.title.trim(), body.instructions)
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun paper(
            code: String,
            paperId: Long,
            scheduling: Boolean,
        ): Result<ExamEditorPage> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            return Result.success(
                ExamEditorPage(
                    organization = people.organization(code),
                    assessment = ExamPaperInfo(paper.id, paper.title, paper.instructions),
                    groups = paper.groups,
                    questions = paper.questions,
                    locked = paper.locked,
                    scheduleRefusal = store.refusal(code),
                    scheduling = if (scheduling) ExamScheduling(store.classes(code), students(code)) else null,
                ),
            )
        }

        override suspend fun updatePaper(
            code: String,
            paperId: Long,
            body: ExamPaperBody,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            if (body.title.isBlank()) return refused("title", "Isi judul Ujian.")
            store.papers[paperId] = paper.copy(title = body.title.trim(), instructions = body.instructions)
            return Result.success(ActionReply(null))
        }

        override suspend fun deletePaper(
            code: String,
            paperId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            if (paper.locked) {
                return refused("assessment", "Naskah yang sudah dikerjakan siswa tidak bisa dihapus.")
            }
            store.papers.remove(paperId)
            return Result.success(ActionReply(null))
        }

        override suspend fun copyPaper(
            code: String,
            paperId: Long,
        ): Result<CreatedReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            if (!store.open(code)) return refused("assessment", store.refusal(code).orEmpty())
            val id = people.nextId()
            store.papers[id] =
                paper.copy(id = id, title = "Salinan ${paper.title}", locked = false, schedules = mutableListOf())
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun preview(
            code: String,
            paperId: Long,
        ): Result<QuizPreviewPage> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            val items =
                paper.questions.shuffled().mapIndexed { index, question ->
                    val content = question.content.asObject()
                    val student = JsonObject(content.filterKeys { it != "answer_key" })
                    ExamItem(question.id, index + 1, question.type, question.prompt.orEmpty(), content = student)
                }
            val blocks = items.map { ExamBlock(BLOCK_SINGLE, listOf(it.id)) }
            return Result.success(QuizPreviewPage(QuizPaper(paper.id, paper.title, paper.instructions), blocks, items))
        }

        override suspend fun reorder(
            code: String,
            paperId: Long,
            body: ReorderBody,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            if (paper.locked) {
                return refused("questionIds", "Naskah sudah dikerjakan siswa, jadi soalnya tidak bisa diubah.")
            }
            val questions =
                paper.questions.map { question ->
                    question.copy(position = body.questionIds.indexOf(question.id) + 1)
                }
            store.papers[paperId] = paper.copy(questions = questions)
            return Result.success(ActionReply(null))
        }

        private fun students(code: String): List<PickStudent> {
            val classes = people.classes[code].orEmpty()
            return people.people(code).map { person ->
                val ids = classes.filter { person.id in it.studentIds }.map { it.id }
                PickStudent(person.id, person.name, person.email, ids)
            }
        }

        private companion object {
            const val BLOCK_SINGLE = "single"
        }
    }
