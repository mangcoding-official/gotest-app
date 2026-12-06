package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.days
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.ClassSummary
import com.gotest.app.feature.mitra.domain.FallbackChoice
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.domain.ProgressPlanOption
import com.gotest.app.feature.mitra.domain.ProgressStudent
import com.gotest.app.feature.mitra.domain.ProgressStudentRow
import com.gotest.app.feature.mitra.domain.StudentProgressPage
import com.gotest.app.feature.mitra.domain.StudyTaskForm
import com.gotest.app.feature.mitra.domain.SuggestionReply
import com.gotest.app.feature.mitra.domain.TopicCounts
import com.gotest.app.feature.ruang.domain.MitraProgress
import com.gotest.app.feature.ruang.domain.PlanCompletion
import com.gotest.app.feature.ruang.domain.PlanHead
import com.gotest.app.feature.ruang.domain.PlanProgress
import com.gotest.app.feature.ruang.domain.PlanProgressHistory
import com.gotest.app.feature.ruang.domain.PlanProgressPlan
import com.gotest.app.feature.ruang.domain.PlanProgressTopic
import com.gotest.app.feature.ruang.domain.PlanSuggestion
import com.gotest.app.feature.ruang.domain.PlanWeekProgress
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.feature.ruang.domain.ProgressSubject
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Perkembangan and Progres (debug builds only), over the students of [FakeMitraPeopleStore]: every second child
 * has two plans, the others none; Bahasa Inggris has no Gotest questions, so its suggestion opens the task form.
 */
@Singleton
class FakeMitraProgressRepository
    @Inject
    constructor(
        private val store: FakeMitraPeopleStore,
    ) : MitraProgressRepository {
        /** The main plan per child, changed by Jadikan rencana utama. */
        private val primary = mutableMapOf<Long, Long>()

        override suspend fun studentProgress(
            code: String,
            studentId: Long,
            planId: Long?,
        ): Result<StudentProgressPage> {
            simulateLatency()
            val student = store.students[code]?.students?.firstOrNull { it.userId == studentId } ?: return notFound()
            val plans = plansOf(studentId)
            val chosen = plans.firstOrNull { it.id == planId } ?: plans.firstOrNull()
            return Result.success(
                StudentProgressPage(
                    organization = store.organization(code),
                    student = ProgressStudent(studentId, student.name.orEmpty(), student.email.orEmpty()),
                    progress = if (studentId % 2 == 0L) attempts() else MitraProgress(),
                    plans = plans,
                    planProgress = chosen?.let { planProgress(it, studentId) },
                ),
            )
        }

        override suspend fun progressList(code: String): Result<ProgressListPage> {
            simulateLatency()
            val page = store.students[code] ?: return notFound()
            val rows =
                page.students.map { student ->
                    val plan = plansOf(student.userId).firstOrNull()
                    ProgressStudentRow(
                        userId = student.userId,
                        name = student.name.orEmpty(),
                        classes =
                            if (code ==
                                FakeMitraPortalRepository.FAMILY_CODE
                            ) {
                                emptyList()
                            } else {
                                listOf("XI IPA 1")
                            },
                        primaryPlan = plan?.let { PlanHead(it.id, it.title) },
                        completionPercent = plan?.let { COMPLETION },
                        weekStatus = plan?.let { "slipping" },
                        streakDays = if (plan != null) STREAK else 0,
                        topicCounts = if (plan != null) TopicCounts(red = 1, yellow = 1, green = 2) else TopicCounts(),
                    )
                }
            val summaries =
                if (code == FakeMitraPortalRepository.FAMILY_CODE) {
                    emptyList()
                } else {
                    listOf(ClassSummary(61, "XI IPA 1", 3, COMPLETION), ClassSummary(63, "XII IPA 1", 0, null))
                }
            return Result.success(ProgressListPage(store.organization(code), rows, summaries))
        }

        override suspend fun setPrimaryPlan(
            code: String,
            studentId: Long,
            planId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            if (plansOf(studentId).none { it.id == planId }) return notFound()
            primary[studentId] = planId
            val word = if (code == FakeMitraPortalRepository.FAMILY_CODE) "anak" else "siswa"
            return Result.success(ActionReply("Rencana utama $word disimpan."))
        }

        override suspend fun suggest(
            code: String,
            studentId: Long,
            topicKey: String,
            planId: Long,
        ): Result<SuggestionReply> {
            simulateLatency()
            if (topicKey == FORM_TOPIC) {
                val monday = LocalDate.now().let { it.minusDays(it.dayOfWeek.value - 1L) }.plusWeeks(1)
                val form =
                    StudyTaskForm(
                        planId = planId,
                        title = "Latihan Bahasa Inggris",
                        topicText = "Bahasa Inggris",
                        workOn = monday.toString(),
                        dueOn = monday.plusDays(SUNDAY_OFFSET).toString(),
                        message = "Belum ada soal Gotest untuk topik ini.",
                        choices =
                            listOf(
                                FallbackChoice("family_quiz", "Buat kuis sendiri"),
                                FallbackChoice("external", "Catat tugas dari buku"),
                            ),
                    )
                return Result.success(SuggestionReply(studyTaskForm = form))
            }
            return Result.success(SuggestionReply("Latihan Gotest Trigonometri ditambahkan ke rencana."))
        }

        private fun plansOf(studentId: Long): List<ProgressPlanOption> {
            if (studentId % 2 != 0L) return emptyList()
            val main = primary[studentId] ?: PLAN_MAIN
            return listOf(
                ProgressPlanOption(PLAN_MAIN, "Persiapan PTS Semester 1", main == PLAN_MAIN),
                ProgressPlanOption(PLAN_OTHER, "Kejar UTBK 2027", main == PLAN_OTHER),
            ).sortedByDescending { it.isPrimary }
        }

        private fun planProgress(
            plan: ProgressPlanOption,
            studentId: Long,
        ): PlanProgress {
            val today = LocalDate.now()
            val monday = today.minusDays(today.dayOfWeek.value - 1L)
            val weak = if (studentId % 4 == 0L) "t:12" else FORM_TOPIC
            val weakName = if (weak == FORM_TOPIC) "Bahasa Inggris" else "Trigonometri"
            return PlanProgress(
                plan =
                    PlanProgressPlan(
                        plan.id,
                        plan.title,
                        monday.minusWeeks(2).toString(),
                        today.plusWeeks(5).toString(),
                        "running",
                    ),
                completion = PlanCompletion(done = 6, counted = 10, percent = COMPLETION),
                week = PlanWeekProgress(3, monday.toString(), monday.plusDays(6).toString(), 1, 3, "slipping"),
                averageScore = 71.5,
                streakDays = STREAK,
                topics =
                    listOf(
                        PlanProgressTopic(weak, weakName, "red", 52.0, 20, 2),
                        PlanProgressTopic("t:7", "Peluang", "yellow", 64.0, 15, 2),
                        PlanProgressTopic("t:3", "Fungsi Kuadrat", "green", 86.5, 30, 3),
                        PlanProgressTopic("x:Puisi", "Puisi", "gray", 0.0, 4, 1),
                    ),
                history = history(monday),
                suggestion =
                    PlanSuggestion(
                        topicKey = weak,
                        topicName = weakName,
                        text = "Tambah latihan $weakName minggu depan.",
                        action = if (weak == FORM_TOPIC) "form" else PlanSuggestion.ACTION_GOTEST,
                        workOn = monday.plusWeeks(1).toString(),
                        dueOn = monday.plusWeeks(1).plusDays(6).toString(),
                    ),
            )
        }

        private fun history(monday: LocalDate) =
            listOf(
                PlanProgressHistory(
                    901,
                    "Latihan Fungsi Kuadrat",
                    "gotest_practice",
                    "Gotest",
                    "Fungsi Kuadrat",
                    monday.toString(),
                    monday.plusDays(2).toString(),
                    score = 86.5,
                    status = "done",
                    completedAt = days(-1),
                ),
                PlanProgressHistory(
                    902,
                    "LKS Bab 3",
                    "external",
                    "Dicatat manual",
                    workOn = monday.plusDays(1).toString(),
                    dueOn = monday.plusDays(6).toString(),
                    scoreLabel = "8 dari 10",
                    status = "done",
                    recordedBy = "staff",
                    completedAt = days(0),
                ),
                PlanProgressHistory(
                    903,
                    "Kuis Peluang",
                    "family_quiz",
                    "Buatan guru",
                    "Peluang",
                    monday.plusDays(3).toString(),
                    monday.plusDays(6).toString(),
                    status = "not_started",
                ),
            )

        private fun attempts() =
            MitraProgress(
                attempts =
                    listOf(
                        ProgressAttempt(1, "simulasi", "Try Out UTBK 1", days(-20), 60, 100, 60, 612.0),
                        ProgressAttempt(2, "latihan", "Latihan Fungsi", days(-12), 14, 20, 70, 70.0),
                        ProgressAttempt(3, "simulasi", "Try Out UTBK 2", days(-3), 72, 100, 72, 688.4),
                    ),
                subjects =
                    listOf(
                        ProgressSubject("Penalaran Matematika", 40, 60, 67),
                        ProgressSubject("Literasi Bahasa Indonesia", 52, 70, 74),
                    ),
            )

        private companion object {
            const val PLAN_MAIN = 31L
            const val PLAN_OTHER = 32L
            const val COMPLETION = 60
            const val STREAK = 4
            const val FORM_TOPIC = "x:Bahasa Inggris"
            const val SUNDAY_OFFSET = 6L
        }
    }
