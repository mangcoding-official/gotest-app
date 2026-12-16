package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraBankStore.Companion.long
import com.gotest.app.feature.mitra.data.FakeMitraBankStore.Companion.text
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AddQuestionsBody
import com.gotest.app.feature.mitra.domain.AiCheckers
import com.gotest.app.feature.mitra.domain.AiCredit
import com.gotest.app.feature.mitra.domain.AiCreditModel
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiItemRef
import com.gotest.app.feature.mitra.domain.AiKey
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPage
import com.gotest.app.feature.mitra.domain.AiPool
import com.gotest.app.feature.mitra.domain.AiSavedReply
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.BuilderPackage
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.BuilderSection
import com.gotest.app.feature.mitra.domain.CommunityBody
import com.gotest.app.feature.mitra.domain.CommunityCategory
import com.gotest.app.feature.mitra.domain.CommunityCheck
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.CreatorStats
import com.gotest.app.feature.mitra.domain.MitraAiRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PackageBody
import com.gotest.app.feature.mitra.domain.PublishBody
import com.gotest.app.feature.mitra.domain.PublishReply
import com.gotest.app.feature.mitra.domain.StatsSummary
import com.gotest.app.feature.notice.data.FakeNoticeStore
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Buat dengan AI (debug builds only): Buat cepat makes its drafts at once, one of them "perlu dicek"; Buat di
 * latar belakang makes [GROUP] more each time its state is read, then leaves a Pemberitahuan. One finished background
 * generation of the Bank Soal waits for its notice.
 */
@Singleton
class FakeMitraAiRepository
    @Inject
    constructor(
        private val store: FakeMitraBankStore,
        private val notices: FakeNoticeStore,
    ) : MitraAiRepository {
        private val generations =
            mutableMapOf(FakeNoticeStore.SEED_GENERATION to seeded(FakeNoticeStore.SEED_GENERATION))

        /** Background generations still made: their code and paper, for the notice. */
        private val background = mutableMapOf<Long, Pair<String, Long>>()

        fun options(): AiOptions =
            AiOptions(
                checkers = AiCheckers(default = null),
                keys = listOf(AiKey(KEY, "Google ••••abcd (kunci pribadi)", "google")),
                credit =
                    AiCredit(
                        available = true,
                        models = listOf(AiCreditModel("google", "gemini-flash", "Gemini Flash", "Hemat", PER_QUESTION)),
                        pools = listOf(AiPool("mitra", "Kredit Mitra", BALANCE)),
                    ),
                models =
                    buildJsonObject {
                        putJsonArray("google") {
                            add(
                                buildJsonObject {
                                    put("model", "gemini-flash")
                                    put("label", "Gemini Flash")
                                },
                            )
                        }
                    },
                types =
                    buildJsonObject {
                        put("mixed", "Campur")
                        put(ExamItemType.SINGLE, "Pilihan ganda")
                        put(ExamItemType.SHORT, "Isian singkat")
                    },
                difficulties =
                    buildJsonObject {
                        put("mixed", "Campur")
                        put("easy", "Mudah")
                        put("medium", "Sedang")
                        put("hard", "Sulit")
                    },
                maxPerRequest = MAX,
                withExplanation = true,
                mixHint = "Campur: 30% mudah, 50% sedang, 20% sulit.",
                remainingToday = TODAY,
                historyUrl = "https://gotest.id/api/v1/mitra/${FakeNoticeStore.SEED_CODE}/bank-soal/ai/riwayat",
            )

        override suspend fun bankPage(code: String): Result<AiPage> {
            simulateLatency()
            return Result.success(AiPage(store.exams.people.organization(code), options(), store.topics.toList(), MAX))
        }

        override suspend fun start(
            code: String,
            target: AiTarget,
            body: JsonObject,
        ): Result<AiGeneration> {
            simulateLatency()
            if (body.text("topic").isNullOrBlank()) return refused("topic", "Tulis topik soalnya.")
            val count = body.long("count")?.toInt() ?: 1
            val id = store.nextId()
            if (body.text("run_mode") == AiGeneration.MODE_BACKGROUND) return startBackground(code, target, id, count)
            val items = (1..count).map { draft(store.nextId(), it, body.text("topic").orEmpty()) }
            val generation =
                AiGeneration(
                    id = id,
                    status = AiGeneration.STATUS_DONE,
                    progress = "$count dari $count soal jadi.",
                    requested = count,
                    produced = count,
                    credentialId = body.long("credential_id") ?: 0,
                    items = items,
                )
            generations[id] = generation
            return Result.success(generation)
        }

        private fun startBackground(
            code: String,
            target: AiTarget,
            id: Long,
            count: Int,
        ): Result<AiGeneration> {
            val generation =
                AiGeneration(
                    id = id,
                    status = AiGeneration.STATUS_RUNNING,
                    progress = "0 dari $count soal jadi.",
                    requested = count,
                    remaining = count,
                    mode = AiGeneration.MODE_BACKGROUND,
                    statusUrl = "https://gotest.id/api/v1/mitra/$code/${target.place()}/ai/$id",
                )
            generations[id] = generation
            background[id] = code to ((target as? AiTarget.Paper)?.paperId ?: 0L)
            return Result.success(generation)
        }

        override suspend fun generation(
            code: String,
            target: AiTarget,
            id: Long,
        ): Result<AiGeneration> {
            simulateLatency()
            val now = generations[id] ?: return notFound()
            notices.seen(id)
            val next = if (now.inBackground) madeMore(now) else now
            generations[id] = next
            return Result.success(next)
        }

        /** One more group of a background generation; a notice when it is done. */
        private fun madeMore(now: AiGeneration): AiGeneration {
            val produced = minOf(now.requested, now.produced + GROUP)
            val items = now.items + (now.produced + 1..produced).map { draft(store.nextId(), it, "latar belakang") }
            val done = produced == now.requested
            if (done) {
                background.remove(now.id)?.let { (code, paper) ->
                    notices.add(code, paper, now.id, "$produced soal selesai dibuat. Periksa draf.", stopped = false)
                }
            }
            return now.copy(
                status = if (done) AiGeneration.STATUS_DONE else AiGeneration.STATUS_RUNNING,
                progress = "$produced dari ${now.requested} soal jadi.",
                produced = produced,
                remaining = now.requested - produced,
                items = items,
            )
        }

        private fun seeded(id: Long): AiGeneration =
            AiGeneration(
                id = id,
                status = AiGeneration.STATUS_DONE,
                progress = "2 dari 2 soal jadi.",
                requested = 2,
                produced = 2,
                mode = AiGeneration.MODE_BACKGROUND,
                items = (1..2).map { draft(id + it, it, "pecahan") },
            )

        override suspend fun proceed(
            code: String,
            target: AiTarget,
            id: Long,
            body: JsonObject,
        ): Result<AiGeneration> = generation(code, target, id)

        override suspend fun revise(
            code: String,
            target: AiTarget,
            id: Long,
            body: JsonObject,
        ): Result<AiGeneration> {
            simulateLatency()
            val generation = generations[id] ?: return notFound()
            val fixed =
                generation.copy(
                    items = generation.items.map { it.copy(passed = true, versions = it.versions + 1) },
                )
            generations[id] = fixed
            return Result.success(fixed)
        }

        override suspend fun save(
            code: String,
            target: AiTarget,
            draft: AiItemRef,
            body: JsonObject,
        ): Result<CreatedReply> {
            simulateLatency()
            val generation = generations[draft.generationId] ?: return notFound()
            generations[generation.id] = generation.copy(items = generation.items.filter { it.id != draft.itemId })
            val id = store.nextId()
            val toBank = target == AiTarget.Bank || draft.toBank
            if (toBank) {
                store.questions[id] =
                    FakeBankQuestion(FakeMitraBankStore.fromBody(id, body), body.long("partnerTopicId"), ai = true)
            }
            return Result.success(
                CreatedReply(if (toBank) "Soal AI disimpan ke Bank Soal." else "Soal AI disimpan ke naskah.", id),
            )
        }

        override suspend fun discard(
            code: String,
            target: AiTarget,
            draft: AiItemRef,
        ): Result<ActionReply> {
            simulateLatency()
            val generation = generations[draft.generationId] ?: return notFound()
            generations[generation.id] = generation.copy(items = generation.items.filter { it.id != draft.itemId })
            return Result.success(ActionReply())
        }

        override suspend fun saveMany(
            code: String,
            target: AiTarget,
            id: Long,
            body: JsonObject,
        ): Result<AiSavedReply> {
            simulateLatency()
            val generation = generations[id] ?: return notFound()
            val toBank = target == AiTarget.Bank
            val ids = if (toBank) generation.items.map { bankQuestion(it.data) } else emptyList()
            generations[id] = generation.copy(items = emptyList())
            return Result.success(AiSavedReply("${generation.items.size} soal AI disimpan.", ids))
        }

        private fun bankQuestion(data: JsonObject): Long {
            val id = store.nextId()
            store.questions[id] = FakeBankQuestion(FakeMitraBankStore.fromBody(id, data), null, ai = true)
            return id
        }

        private fun draft(
            id: Long,
            number: Int,
            topic: String,
        ): AiDraft =
            AiDraft(
                id = id,
                label = if (number == 2) AiDraft.LABEL_CHECK else AiDraft.LABEL_SAFE,
                labelText = if (number == 2) "Perlu dicek" else "Aman",
                labelNote = if (number == 2) "Kunci perlu diperiksa." else "Lolos pemeriksaan dasar.",
                passed = number != 2,
                data =
                    buildJsonObject {
                        put("type", ExamItemType.SINGLE)
                        put("prompt", "<p>Soal $number tentang $topic?</p>")
                        putJsonObject("content") {
                            put(
                                "options",
                                JsonArray(
                                    listOf("a", "b", "c", "d").map { letter ->
                                        buildJsonObject {
                                            put("id", letter)
                                            put("text", "Pilihan ${letter.uppercase()}")
                                        }
                                    },
                                ),
                            )
                        }
                        putJsonObject("answerKey") { put("correct", "b") }
                        put("explanation", "<p>Pilihan B benar.</p>")
                    },
            )

        private companion object {
            const val KEY = 41L
            const val PER_QUESTION = 50L
            const val BALANCE = 12_000L
            const val MAX = 30
            const val TODAY = 40
            const val GROUP = 5
        }
    }

/** Debug Susun paket (debug builds only): drafts kept in the debug Bank Soal store. */
@Singleton
class FakeMitraPackagesRepository
    @Inject
    constructor(
        private val store: FakeMitraBankStore,
    ) : MitraPackagesRepository {
        override suspend fun builder(
            code: String,
            tryout: Boolean,
            questionIds: List<Long>,
        ): Result<BuilderPage> {
            simulateLatency()
            return Result.success(
                page(code, if (tryout) BuilderPage.MODE_TRYOUT else BuilderPage.MODE_PRACTICE, null, questionIds),
            )
        }

        override suspend fun edit(
            code: String,
            id: Long,
            atQuestions: Boolean,
        ): Result<BuilderPage> {
            simulateLatency()
            val pack = store.packages[id] ?: return notFound()
            return Result.success(page(code, pack.mode, pack, emptyList()).copy(startStep = 2.takeIf { atQuestions }))
        }

        private fun page(
            code: String,
            mode: String,
            pack: FakePackage?,
            preselected: List<Long>,
        ): BuilderPage =
            BuilderPage(
                organization = store.exams.people.organization(code),
                mode = mode,
                pack =
                    pack?.let {
                        BuilderPackage(
                            id = it.id,
                            status = if (it.published) "published" else "draft",
                            name = it.name,
                            sections =
                                it.sections.map { (title, ids) ->
                                    BuilderSection(title, null, ids.mapNotNull(store::pickRow))
                                },
                        )
                    },
                preselected = preselected.mapNotNull(store::pickRow),
                max = MAX_QUESTIONS,
                topics = store.topics.toList(),
                classes = listOf(NamedOption(CLASS_ID, "XI IPA 1")),
            )

        override suspend fun create(
            code: String,
            body: PackageBody,
        ): Result<CreatedReply> {
            simulateLatency()
            if (body.name.isBlank()) return refused("name", "Nama latihan wajib diisi.")
            val id = store.nextId()
            store.packages[id] = FakePackage(id, body.mode, body.name, body.sections.map { it.title to it.questions })
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun update(
            code: String,
            id: Long,
            body: PackageBody,
        ): Result<CreatedReply> {
            simulateLatency()
            val pack = store.packages[id] ?: return notFound()
            if (body.name.isBlank()) return refused("name", "Nama latihan wajib diisi.")
            store.packages[id] = pack.copy(name = body.name, sections = body.sections.map { it.title to it.questions })
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun delete(
            code: String,
            id: Long,
        ): Result<ActionReply> {
            simulateLatency()
            store.packages.remove(id) ?: return notFound()
            return Result.success(ActionReply())
        }

        override suspend fun publish(
            code: String,
            id: Long,
            body: PublishBody?,
        ): Result<PublishReply> {
            simulateLatency()
            val pack = store.packages[id] ?: return notFound()
            if (pack.sections.all { it.second.isEmpty() }) return refused("sections", "Tambahkan minimal satu soal.")
            store.packages[id] = pack.copy(published = true)
            val practice = pack.mode == BuilderPage.MODE_PRACTICE
            return Result.success(PublishReply(if (practice) "Latihan diterbitkan." else null, id, pack.mode))
        }

        override suspend fun copy(
            code: String,
            id: Long,
        ): Result<CreatedReply> {
            simulateLatency()
            val pack = store.packages[id] ?: return notFound()
            val copy = store.nextId()
            store.packages[copy] = pack.copy(id = copy, name = "Salinan ${pack.name}", published = false)
            return Result.success(CreatedReply("Salinan dibuat. Anda sedang menyusun salinannya.", copy))
        }

        override suspend fun addQuestions(
            code: String,
            id: Long,
            body: AddQuestionsBody,
        ): Result<ActionReply> {
            simulateLatency()
            val pack = store.packages[id] ?: return notFound()
            val sections =
                pack.sections.mapIndexed { index, part ->
                    if (index == body.section) part.first to (part.second + body.ids).distinct() else part
                }
            store.packages[id] = pack.copy(sections = sections)
            return Result.success(ActionReply("${body.ids.size} soal dimasukkan ke ${pack.name}."))
        }

        override suspend fun communityCheck(
            code: String,
            id: Long,
        ): Result<CommunityCheck> {
            simulateLatency()
            val pack = store.packages[id] ?: return notFound()
            return Result.success(
                CommunityCheck(
                    questionCount = pack.sections.sumOf { it.second.size },
                    categories = listOf(CommunityCategory("1", "UTBK SNBT"), CommunityCategory("2", "TKA SMA")),
                ),
            )
        }

        override suspend fun share(
            code: String,
            id: Long,
            body: CommunityBody,
        ): Result<ActionReply> {
            simulateLatency()
            if (body.categoryId == null) return refused("category_id", "Pilih untuk ujian apa paket ini.")
            if (!body.declaration) {
                return refused(
                    "declaration",
                    "Centang pernyataan bahwa soal-soal ini buatan Mitra sendiri.",
                )
            }
            return Result.success(ActionReply("Paket dikirim untuk diperiksa tim konten."))
        }

        override suspend fun withdraw(
            code: String,
            id: Long,
        ): Result<ActionReply> {
            simulateLatency()
            return Result.success(ActionReply("Paket ditarik dari Komunitas."))
        }

        override suspend fun stats(
            code: String,
            id: Long,
        ): Result<CreatorStats> {
            simulateLatency()
            return Result.success(CreatorStats(StatsSummary(PEOPLE, PEOPLE, AVERAGE), StatsSummary(2, 2, AVERAGE)))
        }

        private companion object {
            const val MAX_QUESTIONS = 100
            const val CLASS_ID = 11L
            const val PEOPLE = 31
            const val AVERAGE = 72.5
        }
    }
