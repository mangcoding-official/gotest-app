package com.gotest.app.feature.mitra.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/*
 * "Mulai cepat" of Rencana Belajar in a keluarga (T-071 D7): two or three answers become a plan with a Gotest
 * practice on every study day, repeated weekly. The server has no such route, so the app makes the plan, reads its
 * official topics, then adds one task per study day.
 */

/** What the child prepares for: one of Gotest's exams, or something Gotest has no questions set apart for. */
sealed interface QuickGoal {
    data class Exam(
        val category: NamedOption,
    ) : QuickGoal

    data object School : QuickGoal

    data object Routine : QuickGoal
}

/** The exams a child of [level] (`sd`, `smp`, …) sits: named after it, and UTBK for SMA. All of them when none fit. */
fun examsFor(
    level: String?,
    exams: List<NamedOption>,
): List<NamedOption> {
    val code = level?.uppercase() ?: return exams
    val words = if (code in SENIOR_LEVELS) setOf(code, "SMA", "UTBK") else setOf(code)
    return exams
        .filter { exam ->
            exam.name
                .uppercase()
                .split(NOT_A_WORD)
                .any { it in words }
        }.ifEmpty { exams }
}

private val SENIOR_LEVELS = setOf("SMA", "SMK", "MA")
private val NOT_A_WORD = Regex("[^A-Z0-9]+")

/** The answers of "Mulai cepat". */
data class QuickPlanDraft(
    val startsOn: String,
    val childId: Long? = null,
    val goal: QuickGoal? = null,
    /** `Y-m-d`, or empty: the server then takes the child's profile date or 30 days. */
    val examDate: String = "",
    val daysPerWeek: Int = DEFAULT_DAYS,
) {
    val complete: Boolean get() = childId != null && goal != null

    private val examDateOrDefault: String get() = examDate.ifEmpty { PlanDraft.defaultExamDate(startsOn) }

    /** The days a practice falls on in the first week of the plan, in week order. */
    fun days(): List<LocalDate> = studyDays(daysPerWeek, startsOn, examDateOrDefault)

    /** Chooses a child, with the exam and the date of their profile when those are still ahead and known. */
    fun choose(
        child: PlanStudentOption,
        exams: List<NamedOption>,
    ): QuickPlanDraft {
        val target = child.examTarget?.trim()
        val exam = exams.firstOrNull { it.name.equals(target, ignoreCase = true) }
        return copy(
            childId = child.userId,
            goal = exam?.let { QuickGoal.Exam(it) } ?: goal,
            examDate = child.examDate?.takeIf { fits(it) }.orEmpty(),
        )
    }

    /** A date the server takes: not before the start, and at most 53 weeks ahead. */
    private fun fits(date: String): Boolean = weekCountOf(startsOn, date)?.let { it <= PlanDraft.MAX_WEEKS } == true

    /** "Persiapan TKA SD", "Persiapan ujian sekolah", or "Belajar rutin Raka". */
    fun title(childName: String): String =
        when (goal) {
            is QuickGoal.Exam -> "Persiapan ${goal.category.name}"
            QuickGoal.School -> "Persiapan ujian sekolah"
            QuickGoal.Routine, null -> "Belajar rutin $childName"
        }.take(TaskDraft.TITLE_MAX)

    fun body(childName: String): PlanBody =
        PlanBody(
            title = title(childName),
            examTarget =
                when (goal) {
                    is QuickGoal.Exam -> goal.category.name.take(EXAM_TARGET_MAX)
                    QuickGoal.School -> "Ujian sekolah"
                    QuickGoal.Routine, null -> null
                },
            categoryId = (goal as? QuickGoal.Exam)?.category?.id,
            startsOn = startsOn,
            examDate = examDate.ifEmpty { null },
            daysPerWeek = daysPerWeek,
            countManualScores = true,
            studentIds = listOfNotNull(childId),
            classIds = emptyList(),
        )

    companion object {
        const val DEFAULT_DAYS = 3
        const val MIN_DAYS = 2
        const val MAX_DAYS = 5
        private const val EXAM_TARGET_MAX = 60
    }
}

/** The study days spread over the week, with a day between them where it fits. */
private val WEEK_SPREADS: Map<Int, List<DayOfWeek>> =
    mapOf(
        2 to listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
        3 to listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        4 to listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        5 to
            listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
            ),
    )

/**
 * The first date of each study day, on or after [startsOn] and not after [examDate] (the server refuses a task outside
 * the plan), Monday first. A plan too short to reach any of them uses its own first days.
 */
fun studyDays(
    perWeek: Int,
    startsOn: String,
    examDate: String,
): List<LocalDate> {
    val start = LocalDate.parse(startsOn)
    val exam = LocalDate.parse(examDate)
    val count = perWeek.coerceIn(QuickPlanDraft.MIN_DAYS, QuickPlanDraft.MAX_DAYS)
    val spread =
        WEEK_SPREADS
            .getValue(count)
            .map { start.with(TemporalAdjusters.nextOrSame(it)) }
            .filter { it <= exam }
    return spread.ifEmpty {
        generateSequence(start) { it.plusDays(1) }
            .takeWhile { it <= exam }
            .take(count)
            .toList()
    }
}

/** What is known of the child's results: the average of weak official topics, and the percentage per subject. */
data class ChildStrength(
    val weakTopics: Map<Long, Double> = emptyMap(),
    /** By subject name in lower case. */
    val subjects: Map<String, Int> = emptyMap(),
) {
    companion object {
        private const val OFFICIAL_KEY = "t:"
        private val WEAK_COLORS = setOf("red", "yellow")

        fun of(page: StudentProgressPage): ChildStrength =
            ChildStrength(
                weakTopics =
                    page.planProgress
                        ?.topics
                        .orEmpty()
                        .filter { it.color in WEAK_COLORS }
                        .mapNotNull { topic ->
                            topic.key
                                .removePrefix(OFFICIAL_KEY)
                                .toLongOrNull()
                                ?.takeIf { topic.key.startsWith(OFFICIAL_KEY) }
                                ?.let { it to topic.average }
                        }.toMap(),
                subjects = page.progress.subjects.associate { it.name.lowercase() to it.percent },
            )
    }
}

/**
 * Up to [count] official topics of the plan with enough Gotest questions: the child's weakest first, then one topic per
 * subject in turn, the weaker subject first, so a week does not stay on one subject.
 */
fun quickPlanTopics(
    page: PlanDetailPage,
    strength: ChildStrength,
    count: Int,
): List<OfficialTopic> {
    val stock = page.gotestFallback.questionCounts
    val enough =
        page.topicOptions.official.filter {
            (stock[it.id.toString()] ?: 0) >= PlanTask.DEFAULT_PRACTICE_QUESTIONS
        }
    val weak = enough.filter { it.id in strength.weakTopics }.sortedBy { strength.weakTopics.getValue(it.id) }
    val subjects =
        (enough - weak.toSet())
            .groupBy { it.subjectName.lowercase() }
            .entries
            .sortedBy { strength.subjects[it.key] ?: PlanTask.DEFAULT_MIN_SCORE.toInt() }
            .map { it.value }
    val longest = subjects.maxOfOrNull { it.size } ?: 0
    val inTurn = (0 until longest).flatMap { turn -> subjects.mapNotNull { it.getOrNull(turn) } }
    return (weak + inTurn).take(count)
}

/** One weekly Gotest practice per study day; fewer [topics] than [days] come round again. Empty without a topic. */
fun quickPlanTasks(
    days: List<LocalDate>,
    topics: List<OfficialTopic>,
): List<TaskBody> {
    if (topics.isEmpty()) return emptyList()
    return days.sorted().mapIndexed { index, day ->
        val topic = topics[index % topics.size]
        TaskBody(
            type = PlanTask.TYPE_PRACTICE,
            title = "Latihan ${topic.name}".take(TaskDraft.TITLE_MAX),
            subjectText = topic.subjectName,
            topicId = topic.id,
            targetQuestions = PlanTask.DEFAULT_PRACTICE_QUESTIONS,
            workOn = day.toString(),
            repeatWeekly = true,
        )
    }
}

/** The [wanted] tasks the plan does not have yet: one that arrived although its answer got lost is not sent again. */
fun missingTasks(
    wanted: List<TaskBody>,
    present: List<PlanTask>,
): List<TaskBody> =
    wanted.filter { body ->
        present.none { it.type == body.type && it.topic?.id == body.topicId && it.workOn == body.workOn }
    }

/** The plan [body] made although its answer got lost: new since [known], with the same title, start, and child. */
fun madePlan(
    page: PlansPage,
    known: Set<Long>,
    body: PlanBody,
): StudyPlanRow? =
    page.plans.firstOrNull { row ->
        row.id !in known &&
            row.canManage &&
            row.title == body.title.trim() &&
            row.startsOn == body.startsOn &&
            row.targets.students.map { it.id } == body.studentIds
    }

/** What "Mulai cepat" made: the plan, and which of its practices are in. */
data class QuickPlanResult(
    val planId: Long,
    val title: String,
    /** "TKA SD" when practices were to be filled in; null for a plan made empty on purpose. */
    val examName: String?,
    /** Every practice the plan should get; empty until its topics are read, or when no topic has enough questions. */
    val tasks: List<TaskBody> = emptyList(),
    val missing: List<TaskBody> = emptyList(),
    /** False while the plan's topics could not be read: how many practices are missing is not known yet. */
    val topicsRead: Boolean = true,
) {
    val incomplete: Boolean get() = !topicsRead || missing.isNotEmpty()

    val added: List<TaskBody> get() = tasks - missing.toSet()
}

/** The weekly Gotest practices of a plan: one per series. */
fun PlanDetailPage.weeklyPractices(): Int =
    tasks
        .filter { it.repeat && it.type == PlanTask.TYPE_PRACTICE }
        .mapNotNull { it.seriesKey }
        .distinct()
        .size

/** The week a parent looks at first: the current one, or the first of a plan that still has to start. */
fun PlanDetailPage.weekInFocus(): PlanWeek? =
    weeks.firstOrNull { it.isCurrent } ?: weeks.firstOrNull().takeIf { plan.state == StudyPlanRow.STATE_UPCOMING }

/** The exam date is still the server's default of 30 days, so nobody chose one (it is never sent empty). */
fun StudyPlanRow.examDateUnset(): Boolean = examDate == PlanDraft.defaultExamDate(startsOn)
