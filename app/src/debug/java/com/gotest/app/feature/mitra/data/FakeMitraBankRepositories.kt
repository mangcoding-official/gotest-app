package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraBankStore.Companion.long
import com.gotest.app.feature.mitra.data.FakeMitraBankStore.Companion.text
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.BankQuestionMeta
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.DraftPackageRef
import com.gotest.app.feature.mitra.domain.ExamSources
import com.gotest.app.feature.mitra.domain.FromExamPage
import com.gotest.app.feature.mitra.domain.IdsReply
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PaperChoice
import com.gotest.app.feature.mitra.domain.PaperRef
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.PassageChoices
import com.gotest.app.feature.mitra.domain.PassageReply
import com.gotest.app.feature.mitra.domain.PassagesPage
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.ReturnTo
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.domain.TopicCategory
import com.gotest.app.feature.mitra.domain.TopicLeaf
import com.gotest.app.feature.mitra.domain.TopicReply
import com.gotest.app.feature.mitra.domain.TopicSubject
import com.gotest.app.feature.mitra.domain.TopicsPage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** The debug Bank Soal Mitra (debug builds only). */
@Singleton
class FakeMitraBankRepository
    @Inject
    constructor(
        private val store: FakeMitraBankStore,
    ) : MitraBankRepository {
        override suspend fun bank(
            code: String,
            query: Map<String, String>,
        ): Result<BankPage> {
            simulateLatency()
            val archived = query["status"] == BankFilters.ARCHIVED
            val search = query["q"].orEmpty()
            val rows =
                store.questions
                    .filter { (_, item) -> item.archived == archived }
                    .filter { (_, item) ->
                        item.editor.prompt
                            .orEmpty()
                            .contains(search, ignoreCase = true)
                    }.filter { (_, item) -> query["topik"]?.toLongOrNull()?.let { it == item.topicId } ?: true }
                    .map { (id, item) -> store.row(id, item) }
            val drafts =
                store.packages.values.filter { !it.published }.map { pack ->
                    DraftPackageRef(pack.id, pack.name, pack.mode, pack.sections.map { it.first ?: "Bagian 1" })
                }
            return Result.success(
                BankPage(
                    organization = store.exams.people.organization(code),
                    questions = Paged(rows, total = rows.size),
                    filters =
                        BankFilters(
                            q = search,
                            status = if (archived) BankFilters.ARCHIVED else BankFilters.ACTIVE,
                        ),
                    activeTotal = store.questions.count { !it.value.archived },
                    archivedView = archived,
                    topics = store.topics.toList(),
                    isManager = true,
                    hasExams = true,
                    aiAvailable = true,
                    drafts = drafts,
                ),
            )
        }

        override suspend fun editor(
            code: String,
            id: Long?,
            packageId: Long?,
            section: Int?,
        ): Result<BankEditorPage> {
            simulateLatency()
            if (id != null) return question(code, id)
            val target = packageId?.let { store.packages[it] }?.let { ReturnTo(it.id, section ?: 0, it.name) }
            val organization = store.exams.people.organization(code)
            return Result.success(BankEditorPage(organization, topics = store.topics.toList(), returnTo = target))
        }

        private fun question(
            code: String,
            id: Long,
        ): Result<BankEditorPage> {
            val item = store.questions[id] ?: return notFound()
            val meta =
                BankQuestionMeta(
                    topicId = item.topicId,
                    passage = item.stimulusId?.let { store.passages[it] },
                    creatorName = item.creator,
                    canEdit = true,
                    frozen = item.frozen,
                    canFixKey = item.frozen,
                    archived = item.archived,
                    deletable = !item.frozen,
                )
            val organization = store.exams.people.organization(code)
            return Result.success(BankEditorPage(organization, item.editor, meta, store.topics.toList()))
        }

        override suspend fun create(
            code: String,
            body: JsonObject,
        ): Result<CreatedReply> {
            simulateLatency()
            if (body.text("prompt").isNullOrBlank()) return refused("prompt", "Tulis pertanyaannya.")
            val id = store.nextId()
            store.questions[id] = FakeBankQuestion(FakeMitraBankStore.fromBody(id, body), body.long("partnerTopicId"))
            val pack = body.long("paket")?.let { store.packages[it] }
            if (pack != null) {
                val sections =
                    pack.sections.mapIndexed { index, part ->
                        if (index ==
                            0
                        ) {
                            part.first to part.second + id
                        } else {
                            part
                        }
                    }
                store.packages[pack.id] = pack.copy(sections = sections)
            }
            return Result.success(CreatedReply(pack?.let { "Soal tersimpan dan masuk ${it.name}." }, id))
        }

        override suspend fun update(
            code: String,
            id: Long,
            body: JsonObject,
        ): Result<ActionReply> {
            simulateLatency()
            val item = store.questions[id] ?: return notFound()
            if (item.frozen) {
                return refused(
                    "prompt",
                    "Soal ini sudah dikerjakan siswa. Untuk mengubah isinya, buat salinan.",
                )
            }
            store.questions[id] =
                item.copy(
                    editor = FakeMitraBankStore.fromBody(id, body),
                    topicId = body.long("partnerTopicId"),
                    stimulusId = body.long("stimulusId"),
                )
            return Result.success(ActionReply())
        }

        override suspend fun delete(
            code: String,
            id: Long,
        ): Result<ActionReply> {
            simulateLatency()
            store.questions.remove(id) ?: return notFound()
            return Result.success(ActionReply())
        }

        override suspend fun copy(
            code: String,
            id: Long,
        ): Result<CreatedReply> {
            simulateLatency()
            val item = store.questions[id] ?: return notFound()
            val copy = store.nextId()
            store.questions[copy] = item.copy(editor = item.editor.copy(id = copy), frozen = false, ai = false)
            return Result.success(CreatedReply(null, copy))
        }

        override suspend fun archive(
            code: String,
            id: Long,
            archived: Boolean,
        ): Result<ActionReply> {
            simulateLatency()
            val item = store.questions[id] ?: return notFound()
            store.questions[id] = item.copy(archived = archived)
            return Result.success(ActionReply())
        }

        override suspend fun fixKey(
            code: String,
            id: Long,
            body: JsonObject,
        ): Result<ActionReply> {
            simulateLatency()
            val item = store.questions[id] ?: return notFound()
            store.questions[id] = item.copy(editor = item.editor.copy(answerKey = body["answerKey"]))
            return Result.success(ActionReply("Kunci diperbarui. Nilai 3 pengerjaan sudah dihitung ulang."))
        }

        override suspend fun bulk(
            code: String,
            body: JsonObject,
        ): Result<ActionReply> {
            simulateLatency()
            val ids = (body["ids"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }.orEmpty()
            if (ids.isEmpty()) return refused("ids", "Pilih soal dulu.")
            val topic = body.text("action") == "topik"
            ids.forEach { id ->
                val item = store.questions[id] ?: return@forEach
                store.questions[id] =
                    if (topic) item.copy(topicId = body.long("partnerTopicId")) else item.copy(archived = true)
            }
            return Result.success(
                ActionReply(if (topic) "${ids.size} soal dipindah topiknya." else "${ids.size} soal diarsipkan."),
            )
        }

        override suspend fun uploadImage(
            code: String,
            upload: RosterUpload,
        ): Result<MediaReply> {
            simulateLatency()
            return Result.success(
                MediaReply("https://gotest.id/storage/bank/${upload.fileName}", "bank/${upload.fileName}"),
            )
        }

        override suspend fun pick(
            code: String,
            query: Map<String, String>,
        ): Result<Paged<PickRow>> {
            simulateLatency()
            val ids = query["ids"]?.split(',')?.mapNotNull { it.toLongOrNull() }
            val search = query["q"].orEmpty()
            val rows =
                (
                    ids ?: store.questions
                        .filter { !it.value.archived }
                        .keys
                        .toList()
                ).mapNotNull { store.pickRow(it) }
                    .filter { it.prompt.contains(search, ignoreCase = true) }
            return Result.success(Paged(rows, total = rows.size))
        }

        override suspend fun fromExam(
            code: String,
            paperId: Long?,
        ): Result<FromExamPage> {
            simulateLatency()
            val papers =
                store.exams.papers.values
                    .filter { !it.quiz }
            val paper = paperId?.let { store.exams.papers[it] }
            return Result.success(
                FromExamPage(
                    organization = store.exams.people.organization(code),
                    papers = papers.map { PaperChoice(it.id, it.title, it.questions.size) },
                    paper = paper?.let { PaperRef(it.id, it.title) },
                    groups = paper?.groups.orEmpty(),
                    questions = paper?.questions.orEmpty(),
                    topics = store.topics.toList(),
                ),
            )
        }

        override suspend fun copyFromExam(
            code: String,
            body: JsonObject,
        ): Result<IdsReply> {
            simulateLatency()
            val paper = body.long("assessmentId")?.let { store.exams.papers[it] } ?: return notFound()
            val chosen =
                (body["questionIds"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }
                    .orEmpty()
            if (chosen.isEmpty()) return refused("questionIds", "Pilih soal dulu.")
            val ids =
                paper.questions.filter { it.id in chosen }.map { question ->
                    val id = store.nextId()
                    store.questions[id] = FakeBankQuestion(question.copy(id = id, groupId = null))
                    id
                }
            return Result.success(IdsReply(null, ids))
        }

        override suspend fun copyToExam(
            code: String,
            paperId: Long,
            questionIds: List<Long>,
        ): Result<ActionReply> {
            simulateLatency()
            val paper = store.exams.papers[paperId] ?: return notFound()
            if (questionIds.isEmpty()) return refused("questionIds", "Pilih soal dulu.")
            val added =
                questionIds.mapNotNull { store.questions[it] }.mapIndexed { index, item ->
                    item.editor.copy(id = store.nextId(), position = paper.questions.size + index + 1)
                }
            store.exams.papers[paperId] = paper.copy(questions = paper.questions + added)
            return Result.success(ActionReply("${added.size} soal disalin ke naskah."))
        }
    }

/** The debug Kategori & Topik and Naratif (debug builds only). */
@Singleton
class FakeMitraBankLibraryRepository
    @Inject
    constructor(
        private val store: FakeMitraBankStore,
        private val ai: FakeMitraAiRepository,
    ) : MitraBankLibraryRepository {
        override suspend fun topics(code: String): Result<TopicsPage> {
            simulateLatency()
            val tree =
                store.topics.groupBy { it.categoryId }.map { (categoryId, paths) ->
                    val subjects =
                        paths.groupBy { it.subjectId }.map { (subjectId, rows) ->
                            val leaves = rows.map { path -> TopicLeaf(path.id, path.topic, count(path.id)) }
                            TopicSubject(subjectId, rows.first().subject, leaves.sumOf { it.questions }, leaves)
                        }
                    TopicCategory(categoryId, paths.first().category, subjects.sumOf { it.questions }, subjects)
                }
            return Result.success(
                TopicsPage(
                    organization = store.exams.people.organization(code),
                    tree = tree,
                    topics = store.topics.toList(),
                    canManage = true,
                    gotestCategories = listOf(NamedOption(1, "UTBK SNBT"), NamedOption(2, "TKA SMA")),
                ),
            )
        }

        private fun count(topicId: Long): Int = store.questions.values.count { it.topicId == topicId }

        override suspend fun createTopic(
            code: String,
            category: String,
            subject: String,
            topic: String,
        ): Result<TopicReply> {
            simulateLatency()
            if (category.isBlank()) return refused("category", "Isi nama kategori.")
            if (subject.isBlank()) return refused("subject", "Isi nama mata pelajaran.")
            if (topic.isBlank()) return refused("topic", "Isi nama topik.")
            val id = store.nextId()
            val path = FakeMitraBankStore.path(id, category.trim(), subject.trim(), topic.trim(), id)
            store.topics += path
            return Result.success(TopicReply(null, id, path))
        }

        override suspend fun renameTopic(
            code: String,
            level: String,
            id: Long,
            name: String,
        ): Result<ActionReply> {
            simulateLatency()
            if (name.isBlank()) return refused("name", "Isi namanya.")
            store.topics.replaceAll {
                if (it.id ==
                    id
                ) {
                    it.copy(topic = name, label = "${it.category} › ${it.subject} › $name")
                } else {
                    it
                }
            }
            return Result.success(ActionReply())
        }

        override suspend fun deleteTopic(
            code: String,
            level: String,
            id: Long,
        ): Result<ActionReply> {
            simulateLatency()
            store.topics.removeAll { it.id == id || (it.categoryId == id && level == "kategori") }
            return Result.success(ActionReply())
        }

        override suspend fun mergeTopic(
            code: String,
            id: Long,
            target: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val moved = store.questions.count { it.value.topicId == id }
            store.questions.replaceAll { _, item -> if (item.topicId == id) item.copy(topicId = target) else item }
            store.topics.removeAll { it.id == id }
            return Result.success(ActionReply("Topik digabungkan. $moved soal dipindah."))
        }

        override suspend fun copyGotestTopics(
            code: String,
            categoryId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val id = store.nextId()
            store.topics += FakeMitraBankStore.path(id, "UTBK SNBT", "Penalaran Matematika", "Aritmetika", id)
            return Result.success(ActionReply("1 topik ditambahkan."))
        }

        override suspend fun passages(
            code: String,
            query: Map<String, String>,
        ): Result<PassagesPage> {
            simulateLatency()
            val archived = query["status"] == BankFilters.ARCHIVED
            val gotest = query["tab"] == PassageChoice.SOURCE_GOTEST
            val rows =
                if (gotest) {
                    listOf(
                        PassageChoice(
                            GOTEST_PASSAGE,
                            "Teks Iklan Layanan",
                            "Iklan layanan masyarakat",
                            source = PassageChoice.SOURCE_GOTEST,
                        ),
                    )
                } else {
                    store.passages.values
                        .filter { it.archived == archived }
                        .map { it.copy(canEdit = true) }
                }
            return Result.success(
                PassagesPage(
                    organization = store.exams.people.organization(code),
                    tab = if (gotest) PassageChoice.SOURCE_GOTEST else PassageChoice.SOURCE_MITRA,
                    passages = Paged(rows, total = rows.size),
                ),
            )
        }

        override suspend fun passageChoices(
            code: String,
            query: Map<String, String>,
        ): Result<PassageChoices> {
            val page = passages(code, query - "status").getOrThrow()
            return Result.success(PassageChoices(page.passages.data))
        }

        override suspend fun createPassage(
            code: String,
            body: JsonObject,
        ): Result<PassageReply> {
            simulateLatency()
            val text = body.text("passage").orEmpty()
            if (text.isBlank()) return refused("passage", "Isi teks bacaan atau unggah gambarnya.")
            val id = store.nextId()
            val passage = PassageChoice(id, body.text("title"), text.replace(Regex("<[^>]*>"), ""), text)
            store.passages[id] = passage
            return Result.success(PassageReply(null, id, passage))
        }

        override suspend fun updatePassage(
            code: String,
            id: Long,
            body: JsonObject,
        ): Result<ActionReply> {
            simulateLatency()
            val passage = store.passages[id] ?: return notFound()
            val text = body.text("passage").orEmpty()
            store.passages[id] =
                passage.copy(title = body.text("title"), passage = text, excerpt = text.replace(Regex("<[^>]*>"), ""))
            return Result.success(ActionReply())
        }

        override suspend fun archivePassage(
            code: String,
            id: Long,
            archived: Boolean,
        ): Result<ActionReply> {
            simulateLatency()
            val passage = store.passages[id] ?: return notFound()
            store.passages[id] = passage.copy(archived = archived)
            return Result.success(ActionReply())
        }

        override suspend fun deletePassage(
            code: String,
            id: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val used = store.questions.values.count { it.stimulusId == id }
            if (used > 0) return refused("passage", "Dipakai $used soal.")
            store.passages.remove(id)
            return Result.success(ActionReply())
        }

        override suspend fun sources(
            code: String,
            paperId: Long,
        ): Result<ExamSources> {
            simulateLatency()
            val options = ai.options().copy(bankTarget = true)
            return Result.success(
                ExamSources(
                    options,
                    com.gotest.app.feature.mitra.domain
                        .BankSourceOptions(topics = store.topics.toList()),
                ),
            )
        }

        private companion object {
            const val GOTEST_PASSAGE = 9001L
        }
    }
