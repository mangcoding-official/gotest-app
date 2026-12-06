package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.BuiltPractice
import com.gotest.app.feature.mitra.domain.BuiltQuestion
import com.gotest.app.feature.mitra.domain.CopyRule
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PackageDraftRow
import com.gotest.app.feature.mitra.domain.PracticeBody
import com.gotest.app.feature.mitra.domain.PracticeCategory
import com.gotest.app.feature.mitra.domain.PracticeCopy
import com.gotest.app.feature.mitra.domain.PracticeDetail
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.PracticeRow
import com.gotest.app.feature.mitra.domain.PracticeRule
import com.gotest.app.feature.mitra.domain.PracticeStudent
import com.gotest.app.feature.mitra.domain.PracticeSubject
import com.gotest.app.feature.mitra.domain.PracticeSummary
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.domain.PracticeTopic
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Latihan sekolah (debug builds only), with the web's sentences: a Latihan from Gotest topics, one built from the
 * Bank Soal (Kabar komunitas's package 812), and an archived one.
 */
@Singleton
class FakeMitraPracticeRepository
    @Inject
    constructor(
        private val people: FakeMitraPeopleStore,
    ) : MitraPracticeRepository {
        private val packages: MutableMap<Long, PracticeDetail> =
            listOf(topicsPractice(), builtPractice(), archivedPractice()).associateBy { it.id }.toMutableMap()

        override suspend fun practice(
            code: String,
            copyFrom: Long?,
        ): Result<PracticePage> {
            simulateLatency()
            val classes = classes(code)
            return Result.success(
                PracticePage(
                    organization = people.organization(code),
                    packages = packages.values.sortedWith(compareBy({ it.archived }, { -it.id })).map { it.row() },
                    categories = CATEGORIES,
                    classes = classes,
                    bankOpen = code == FakeMitraPortalRepository.MANAGER_CODE,
                    drafts = listOf(PackageDraftRow(DRAFT_ID, "Latihan Vektor", DRAFT_COUNT)),
                    copyFrom = copyFrom?.let { packages[it] }?.takeIf { it.built == null }?.copyInput(),
                    canCreate = code != FakeMitraPortalRepository.TEACHER_CODE,
                ),
            )
        }

        override suspend fun practicePackage(
            code: String,
            packageId: Long,
        ): Result<PracticeDetailPage> {
            simulateLatency()
            val practice = packages[packageId] ?: return notFound()
            val students =
                people.people(code).take(STUDENTS).mapIndexed { index, person ->
                    PracticeStudent(
                        userId = person.id,
                        name = person.name,
                        email = person.email,
                        attempts = index + 1,
                        lastScore = LAST_SCORE - index * SCORE_STEP,
                        bestScore = BEST_SCORE - index * SCORE_STEP,
                        lastSubmittedAt = Instant.now().minus(index + 1L, ChronoUnit.DAYS).toString(),
                    )
                }
            return Result.success(
                PracticeDetailPage(
                    organization = people.organization(code),
                    practice = practice,
                    summary = PracticeSummary(students.size, students.sumOf { it.attempts }, AVERAGE),
                    students = students,
                    classes = classes(code),
                    canCreate = code != FakeMitraPortalRepository.TEACHER_CODE,
                ),
            )
        }

        override suspend fun createPractice(
            code: String,
            body: PracticeBody,
        ): Result<CreatedReply> {
            simulateLatency()
            val refusal: Result<CreatedReply>? =
                when {
                    body.name.isBlank() -> refused("name", "Isi nama latihan.")
                    body.categoryId == null -> refused("category_id", "Pilih kategori.")
                    body.rules.any { it.subjectId == null } -> refused("rules.0.subject_id", "Pilih subtes.")
                    body.rules.any { it.questionCount == null } -> refused("rules.0.question_count", "Isi jumlah soal.")
                    else -> null
                }
            if (refusal != null) return refusal
            val id = people.nextId()
            packages[id] =
                PracticeDetail(
                    id = id,
                    name = body.name,
                    description = body.description,
                    categoryName = CATEGORIES.firstOrNull { it.id == body.categoryId }?.name,
                    timerMode = body.timerMode,
                    allowRetry = body.allowRetry,
                    canManage = true,
                    targetIds = body.classIds,
                    rules = body.rules.map { PracticeRule(PU_NAME, null, it.difficultyLevel, it.questionCount ?: 0) },
                )
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun updateTargets(
            code: String,
            packageId: Long,
            classIds: List<Long>,
        ): Result<ActionReply> {
            simulateLatency()
            val practice = packages[packageId] ?: return notFound()
            val names =
                people.classes[code]
                    .orEmpty()
                    .filter { it.id in classIds }
                    .map { it.name }
            packages[packageId] = practice.copy(targetIds = classIds, targets = names, targetsArchived = false)
            return Result.success(ActionReply(null))
        }

        override suspend fun archivePractice(
            code: String,
            packageId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val practice = packages[packageId] ?: return notFound()
            packages[packageId] = practice.copy(archived = true)
            return Result.success(ActionReply(null))
        }

        private fun classes(code: String) = people.classes[code].orEmpty().map { NamedOption(it.id, it.name) }

        private fun PracticeDetail.row() =
            PracticeRow(
                id = id,
                name = name,
                categoryName = categoryName,
                questionCount = questionTotal,
                built = built != null,
                targets = targets,
                targetsArchived = targetsArchived,
                archived = archived,
                stockShort = stockShort,
                finishedCount = if (id == TOPICS_ID) FINISHED else 0,
                people = BUILT_PEOPLE.takeIf { built != null },
            )

        private fun PracticeDetail.copyInput() =
            PracticeCopy(
                id = id,
                name = "Salinan $name",
                description = description,
                categoryId = UTBK,
                timerMode = timerMode,
                durationMinutes = durationSeconds?.let { it / SECONDS_PER_MINUTE },
                allowRetry = allowRetry,
                rules = listOf(CopyRule(PU, PU_SEQUENCE, "medium", RULE_COUNT, "Penalaran Umum", "Penalaran Deduktif")),
                classIds = targetIds,
            )

        private companion object {
            const val TOPICS_ID = 701L
            const val BUILT_ID = 812L
            const val ARCHIVED_ID = 703L
            const val DRAFT_ID = 704L
            const val DRAFT_COUNT = 8
            const val UTBK = 3L
            const val PU = 11L
            const val PK = 12L
            const val PU_SEQUENCE = 101L
            const val PU_LOGIC = 102L
            const val PK_ALGEBRA = 103L
            const val RULE_COUNT = 10
            const val STUDENTS = 3
            const val LAST_SCORE = 80.0
            const val BEST_SCORE = 90.0
            const val SCORE_STEP = 7.5
            const val AVERAGE = 72.5
            const val FINISHED = 14
            const val BUILT_PEOPLE = 312
            const val SECONDS_PER_MINUTE = 60
            const val TOPICS_MINUTES = 1_800
            const val PU_NAME = "Penalaran Umum"

            fun levels(
                easy: Int,
                medium: Int,
                hard: Int,
            ) = mapOf("easy" to easy, "medium" to medium, "hard" to hard)

            val CATEGORIES =
                listOf(
                    PracticeCategory(
                        UTBK,
                        "UTBK-SNBT",
                        listOf(
                            PracticeSubject(
                                PU,
                                "Penalaran Umum",
                                available = 140,
                                levels = mapOf("easy" to 50, "medium" to 60, "hard" to 30),
                                topics =
                                    listOf(
                                        PracticeTopic(PU_SEQUENCE, "Penalaran Deduktif", 80, levels(30, 40, 10)),
                                        PracticeTopic(PU_LOGIC, "Penalaran Induktif", 60, levels(20, 20, 20)),
                                    ),
                            ),
                            PracticeSubject(
                                PK,
                                "Pengetahuan Kuantitatif",
                                available = 8,
                                levels = mapOf("easy" to 5, "medium" to 3, "hard" to 0),
                                topics = listOf(PracticeTopic(PK_ALGEBRA, "Aljabar", 8, levels(5, 3, 0))),
                            ),
                        ),
                    ),
                )

            fun topicsPractice() =
                PracticeDetail(
                    id = TOPICS_ID,
                    name = "Latihan Penalaran Umum Mingguan",
                    description = "Kerjakan sebelum Jumat.",
                    categoryName = "UTBK-SNBT",
                    timerMode = PracticeTimer.PACKAGE,
                    durationSeconds = TOPICS_MINUTES,
                    allowRetry = true,
                    canManage = true,
                    targetIds = listOf(FakeMitraPeopleStore.CLASS_A),
                    targets = listOf("XI IPA 1"),
                    rules =
                        listOf(
                            PracticeRule("Penalaran Umum", "Penalaran Deduktif", "medium", RULE_COUNT),
                            PracticeRule("Pengetahuan Kuantitatif", null, null, 5),
                        ),
                )

            fun builtPractice() =
                PracticeDetail(
                    id = BUILT_ID,
                    name = "Latihan Trigonometri Dasar",
                    allowRetry = true,
                    canManage = true,
                    built =
                        BuiltPractice(
                            questions =
                                listOf(
                                    BuiltQuestion(1, "<p>Nilai sin 30° adalah …</p>", "single_choice"),
                                    BuiltQuestion(2, "<p>Pasangkan sudut dengan nilai cos-nya.</p>", "matching"),
                                ),
                            frozen = true,
                            canCopy = true,
                        ),
                    stats = kotlinx.serialization.json.JsonObject(emptyMap()),
                )

            fun archivedPractice() =
                PracticeDetail(
                    id = ARCHIVED_ID,
                    name = "Latihan Aljabar Semester Lalu",
                    categoryName = "UTBK-SNBT",
                    archived = true,
                    canManage = true,
                    stockShort = true,
                    rules = listOf(PracticeRule("Pengetahuan Kuantitatif", "Aljabar", "hard", RULE_COUNT)),
                )
        }
    }
