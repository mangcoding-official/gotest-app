package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.FallbackChoice
import com.gotest.app.feature.mitra.domain.GotestFallback
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.OfficialTopic
import com.gotest.app.feature.mitra.domain.PickedPackage
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanRecipient
import com.gotest.app.feature.mitra.domain.PlanStudentOption
import com.gotest.app.feature.mitra.domain.PlanTargets
import com.gotest.app.feature.mitra.domain.PlanTask
import com.gotest.app.feature.mitra.domain.PlanWeek
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import com.gotest.app.feature.mitra.domain.TaskChild
import com.gotest.app.feature.mitra.domain.TaskQuiz
import com.gotest.app.feature.mitra.domain.TopicOptions
import com.gotest.app.feature.mitra.domain.weekCountOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

/** One debug plan: its row as the list shows it, and its tasks. */
class FakePlan(
    val code: String,
    var row: StudyPlanRow,
    val tasks: MutableList<PlanTask>,
)

/**
 * Debug Rencana Belajar of the portal (debug builds only), over the students and classes of [FakeMitraPeopleStore]:
 * SMA Nusantara has the two plans Perkembangan shows (31, 32) and Keluarga Pratama one. Peluang has no Gotest
 * questions, so a task on it offers the fallback.
 */
@Singleton
class FakeMitraPlanStore
    @Inject
    constructor(
        private val people: FakeMitraPeopleStore,
    ) {
        private val today: LocalDate = LocalDate.now()
        private val monday: LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        val plans: MutableMap<Long, FakePlan> =
            mutableMapOf(
                PLAN_MAIN to schoolPlan(PLAN_MAIN, "Persiapan PTS Semester 1", weeksAhead = WEEKS_MAIN),
                PLAN_OTHER to schoolPlan(PLAN_OTHER, "Kejar UTBK 2027", weeksAhead = WEEKS_OTHER),
                PLAN_FAMILY to familyPlan(),
            )

        fun of(
            code: String,
            planId: Long,
        ): FakePlan? = plans[planId]?.takeIf { it.code == code }

        fun list(code: String): List<FakePlan> = plans.values.filter { it.code == code }

        fun students(code: String): List<PlanStudentOption> =
            people.people(code).map { PlanStudentOption(it.id, it.name) }

        fun classes(code: String): List<NamedOption> =
            people.classes[code].orEmpty().map { NamedOption(it.id, it.name) }

        fun categories(): List<NamedOption> = listOf(NamedOption(CATEGORY_UTBK, "UTBK-SNBT"), NamedOption(2, "TKA SMA"))

        /** The row with its state for today; an archived plan stays archived. */
        fun row(plan: FakePlan): StudyPlanRow {
            val row = plan.row
            val weeks = weekCountOf(row.startsOn, row.examDate) ?: 1
            val state =
                when {
                    row.archived -> StudyPlanRow.STATE_ARCHIVED
                    today.toString() < row.startsOn -> StudyPlanRow.STATE_UPCOMING
                    today.toString() > row.examDate -> "finished"
                    else -> StudyPlanRow.STATE_RUNNING
                }
            val current = weekCountOf(row.startsOn, today.toString())?.takeIf { state == StudyPlanRow.STATE_RUNNING }
            return row.copy(weekCount = weeks, currentWeek = current, state = state)
        }

        fun page(plan: FakePlan): PlanDetailPage {
            val row = row(plan)
            val students = students(plan.code)
            return PlanDetailPage(
                organization = people.organization(plan.code),
                plan = row,
                weeks = weeks(row, plan.tasks),
                topicOptions = TopicOptions(TOPICS, listOf("Bangun datar", "Puisi")),
                gotestFallback =
                    GotestFallback(
                        message = "Belum ada soal Gotest untuk topik ini.",
                        choices =
                            listOf(
                                FallbackChoice(PlanTask.TYPE_QUIZ, "Buat kuis sendiri"),
                                FallbackChoice(PlanTask.TYPE_EXTERNAL, "Catat tugas dari buku"),
                            ),
                        questionCounts = mapOf("12" to STOCK_TRIGONOMETRY, "3" to STOCK_QUADRATIC, "7" to 0),
                    ),
                canManage = row.canManage,
                canCreate = true,
                recipients = row.targets.students.map { PlanRecipient(it.id, it.name, plan.row.id == PLAN_MAIN) },
                students = students,
                classes = classes(plan.code),
                categories = categories(),
                mitraPractices =
                    listOf(PickedPackage(PRACTICE_OWN, "Latihan Bab Trigonometri", STOCK_QUADRATIC, own = true)),
            )
        }

        /** The weeks Monday to Sunday from the start to the exam, as StudyWeeks lists them, with their tasks. */
        private fun weeks(
            row: StudyPlanRow,
            tasks: List<PlanTask>,
        ): List<PlanWeek> {
            val start = LocalDate.parse(row.startsOn)
            val exam = LocalDate.parse(row.examDate)
            val first = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val count = row.weekCount
            return (1..count).map { number ->
                val weekMonday = first.plusWeeks(number - 1L)
                val from = if (number == 1) start else weekMonday
                val to = if (number == count) exam else weekMonday.plusDays(DAYS_TO_SUNDAY)
                PlanWeek(
                    number = number,
                    startsOn = from.toString(),
                    endsOn = to.toString(),
                    isCurrent = number == row.currentWeek,
                    tasks =
                        tasks
                            .filter { it.workOn >= from.toString() && it.workOn <= to.toString() }
                            .sortedBy { it.workOn },
                )
            }
        }

        private fun schoolPlan(
            id: Long,
            title: String,
            weeksAhead: Long,
        ): FakePlan {
            val code = FakeMitraPortalRepository.MANAGER_CODE
            val children = people.people(code).take(CHILDREN)
            val row =
                StudyPlanRow(
                    id = id,
                    title = title,
                    examTarget = if (id == PLAN_OTHER) "UTBK-SNBT" else null,
                    examDate = monday.plusWeeks(weeksAhead).plusDays(DAYS_TO_SATURDAY).toString(),
                    startsOn = monday.minusWeeks(1).toString(),
                    weekCount = 1,
                    state = StudyPlanRow.STATE_RUNNING,
                    targets =
                        PlanTargets(
                            students = children.map { NamedOption(it.id, it.name) },
                            classes = listOf(NamedOption(FakeMitraPeopleStore.CLASS_A, "XI IPA 1")),
                        ),
                    createdBy = "Ibu Sari",
                    canManage = true,
                    completionAverage = if (id == PLAN_MAIN) COMPLETION else null,
                    categoryId = CATEGORY_UTBK,
                )
            val names = children.map { it.id to it.name }
            return FakePlan(code, row, if (id == PLAN_MAIN) schoolTasks(names).toMutableList() else mutableListOf())
        }

        private fun schoolTasks(children: List<Pair<Long, String>>): List<PlanTask> =
            listOf(
                PlanTask(
                    id = TASK_PRACTICE,
                    type = PlanTask.TYPE_PRACTICE,
                    title = "Latihan Trigonometri",
                    subjectText = "Penalaran Matematika",
                    topic = NamedOption(TOPIC_TRIGONOMETRY, "Trigonometri"),
                    targetQuestions = PlanTask.DEFAULT_PRACTICE_QUESTIONS,
                    workOn = monday.toString(),
                    dueOn = monday.plusDays(DAYS_TO_SUNDAY).toString(),
                    hasResults = true,
                    doneCount = 1,
                    assigneeCount = children.size,
                    children = children.mapIndexed { index, (id, name) -> child(id, name, done = index == 0) },
                ),
                PlanTask(
                    id = TASK_EXTERNAL,
                    type = PlanTask.TYPE_EXTERNAL,
                    title = "LKS Bab 3",
                    topicText = "Bangun datar",
                    workOn = monday.plusDays(1).toString(),
                    dueOn = monday.plusDays(DAYS_TO_SUNDAY).toString(),
                    repeat = true,
                    seriesKey = "seri-lks",
                    assigneeCount = children.size,
                    children = children.map { (id, name) -> child(id, name, done = false, canRecord = true) },
                ),
                PlanTask(
                    id = TASK_QUIZ,
                    type = PlanTask.TYPE_QUIZ,
                    title = "Kuis Peluang",
                    topic = NamedOption(TOPIC_CHANCE, "Peluang"),
                    workOn = monday.plusWeeks(1).toString(),
                    dueOn = monday.plusWeeks(1).plusDays(DAYS_TO_SUNDAY).toString(),
                    quiz = TaskQuiz(ASSESSMENT_QUIZ, questionCount = 2),
                    assigneeCount = children.size,
                    children = children.map { (id, name) -> child(id, name, done = false) },
                ),
            )

        private fun familyPlan(): FakePlan {
            val code = FakeMitraPortalRepository.FAMILY_CODE
            val children = people.people(code)
            val row =
                StudyPlanRow(
                    id = PLAN_FAMILY,
                    title = "Persiapan TKA SD",
                    examTarget = "TKA SD",
                    examDate = monday.plusWeeks(WEEKS_FAMILY).toString(),
                    startsOn = today.toString(),
                    weekCount = 1,
                    state = StudyPlanRow.STATE_RUNNING,
                    targets = PlanTargets(students = children.map { NamedOption(it.id, it.name) }),
                    createdBy = "Bapak Pratama",
                    canManage = true,
                )
            return FakePlan(code, row, mutableListOf())
        }

        fun child(
            id: Long,
            name: String,
            done: Boolean,
            canRecord: Boolean = false,
        ): TaskChild =
            TaskChild(
                userId = id,
                name = name,
                status = if (done) "done" else "not_started",
                score = if (done) SCORE else null,
                canRecord = canRecord,
            )

        companion object {
            const val PLAN_MAIN = 31L
            const val PLAN_OTHER = 32L
            const val PLAN_FAMILY = 41L
            const val TASK_PRACTICE = 501L
            const val TASK_EXTERNAL = 502L
            const val TASK_QUIZ = 503L
            const val ASSESSMENT_QUIZ = 701L
            const val PRACTICE_OWN = 801L
            const val CATEGORY_UTBK = 1L
            const val TOPIC_TRIGONOMETRY = 12L
            const val TOPIC_CHANCE = 7L
            private const val WEEKS_MAIN = 4L
            private const val WEEKS_OTHER = 20L
            private const val WEEKS_FAMILY = 6L
            private const val DAYS_TO_SATURDAY = 5L
            private const val DAYS_TO_SUNDAY = 6L
            private const val CHILDREN = 3
            private const val COMPLETION = 60
            private const val SCORE = 82.5
            private const val STOCK_TRIGONOMETRY = 240
            private const val STOCK_QUADRATIC = 35
            val TOPICS =
                listOf(
                    OfficialTopic(TOPIC_TRIGONOMETRY, "Trigonometri", "Penalaran Matematika"),
                    OfficialTopic(3, "Fungsi Kuadrat", "Penalaran Matematika"),
                    OfficialTopic(TOPIC_CHANCE, "Peluang", "Penalaran Matematika"),
                )
        }
    }
