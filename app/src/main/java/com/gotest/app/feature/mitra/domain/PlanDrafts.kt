package com.gotest.app.feature.mitra.domain

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/*
 * What the plan forms of the portal hold while they are open (T-058 A4-5), with the rules of the web's
 * PlanFormModal, TaskFormModal, CopyModal, and RecordModal, so they read and test without a screen.
 */

/** Buat Rencana and Ubah Rencana (web PlanFormModal). */
data class PlanDraft(
    val title: String = "",
    val examTarget: String = "",
    val categoryId: Long? = null,
    val startsOn: String,
    val examDate: String = "",
    val daysPerWeek: Int = StudyPlanRow.DEFAULT_DAYS,
    val studentIds: Set<Long> = emptySet(),
    val classIds: Set<Long> = emptySet(),
    /** True while [examDate] is the filled-in default (start + 30 days), not a date someone chose. */
    val examDateAuto: Boolean = false,
) {
    /**
     * Ticks a child or unticks them. A new plan takes the exam and its date from the child's [profile] (F5, TF7)
     * while those are still empty.
     */
    fun toggleStudent(
        id: Long,
        profile: PlanStudentOption?,
        creating: Boolean,
    ): PlanDraft {
        val chosen = id in studentIds
        val fill = creating && !chosen
        val profileDate = profile?.examDate?.takeIf { fill && (examDate.isEmpty() || examDateAuto) }
        return copy(
            studentIds = if (chosen) studentIds - id else studentIds + id,
            examDate = profileDate ?: examDate,
            examDateAuto = examDateAuto && profileDate == null,
            examTarget = profile?.examTarget?.takeIf { fill && examTarget.isEmpty() } ?: examTarget,
        )
    }

    /** A new start moves a filled-in exam date along with it (start + 30 days). */
    fun withStart(start: String): PlanDraft =
        copy(startsOn = start, examDate = if (examDateAuto) defaultExamDate(start) else examDate)

    /** A date chosen or cleared by hand is kept as it is. */
    fun withExamDate(date: String): PlanDraft = copy(examDate = date, examDateAuto = false)

    fun toggleClass(id: Long): PlanDraft = copy(classIds = if (id in classIds) classIds - id else classIds + id)

    /** The exam date the server keeps: the one chosen, else 30 days after the start (DEC-195); "" without a start. */
    val examDateOrDefault: String
        get() = examDate.ifEmpty { dateOrNull(startsOn)?.plusDays(DEFAULT_EXAM_DAYS)?.toString().orEmpty() }

    /** The weeks from the start to the exam, Monday to Sunday, as the server counts them; null without a date. */
    fun weekCount(): Int? = weekCountOf(startsOn, examDateOrDefault)

    /** Tasks without results whose day falls outside the new dates, removed when saved (7.11). */
    fun tasksOutside(tasks: List<PlanTask>): Int {
        val exam = examDateOrDefault
        return tasks.count { !it.hasResults && (it.workOn < startsOn || (exam.isNotEmpty() && it.workOn > exam)) }
    }

    fun body(): PlanBody =
        PlanBody(
            title = title,
            examTarget = examTarget.trim().ifEmpty { null },
            categoryId = categoryId,
            startsOn = startsOn,
            examDate = examDate.ifEmpty { null },
            daysPerWeek = daysPerWeek,
            countManualScores = true,
            studentIds = studentIds.toList(),
            classIds = classIds.toList(),
        )

    companion object {
        const val MAX_WEEKS = 53
        const val DEFAULT_EXAM_DAYS = 30L

        /** [start] + 30 days, the server's default exam date (DEC-194); "" without a valid start. */
        fun defaultExamDate(start: String): String =
            dateOrNull(start)?.plusDays(DEFAULT_EXAM_DAYS)?.toString().orEmpty()

        /** The form of a new plan ([plan] null, starting [today]) or of [plan]. */
        fun of(
            plan: StudyPlanRow?,
            today: String,
        ): PlanDraft =
            if (plan == null) {
                PlanDraft(startsOn = today, examDate = defaultExamDate(today), examDateAuto = true)
            } else {
                PlanDraft(
                    title = plan.title,
                    examTarget = plan.examTarget.orEmpty(),
                    categoryId = plan.categoryId,
                    startsOn = plan.startsOn,
                    examDate = plan.examDate,
                    daysPerWeek = plan.daysPerWeek,
                    studentIds =
                        plan.targets.students
                            .map { it.id }
                            .toSet(),
                    classIds =
                        plan.targets.classes
                            .map { it.id }
                            .toSet(),
                )
            }
    }
}

/** The weeks from [startsOn] to [examDate] (7.8), or null while a date is missing or before the start. */
fun weekCountOf(
    startsOn: String,
    examDate: String,
): Int? {
    val start = dateOrNull(startsOn)
    val exam = dateOrNull(examDate)
    if (start == null || exam == null || exam < start) return null
    val monday = { day: LocalDate -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    return (ChronoUnit.DAYS.between(monday(start), monday(exam)) / DAYS_IN_WEEK).toInt() + 1
}

private fun dateOrNull(value: String): LocalDate? =
    try {
        LocalDate.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }

private const val DAYS_IN_WEEK = 7

/** The topic of a task: none, typed freely, or an official topic of the plan's category. */
sealed interface TopicChoice {
    data object None : TopicChoice

    data object Typed : TopicChoice

    data class Official(
        val id: Long,
    ) : TopicChoice
}

/** Tambah Tugas and Ubah Tugas (web TaskFormModal); numbers are kept as typed. */
data class TaskDraft(
    val type: String = "",
    val title: String = "",
    val subjectText: String = "",
    val topic: TopicChoice = TopicChoice.None,
    val topicText: String = "",
    val targetQuestions: String = "",
    val minScore: String = scoreText(PlanTask.DEFAULT_MIN_SCORE),
    val workOn: String,
    val dueOn: String = "",
    val repeatWeekly: Boolean = false,
    val scope: String = SCOPE_THIS,
    /** A suggestion sent back without Gotest questions keeps its fallback until the topic changes (7.6). */
    val forcedFallback: Boolean = false,
    /** A Latihan given as it is (Bank Soal Mitra, or kept by the task). */
    val chosenPackage: PickedPackage? = null,
) {
    val officialId: Long? get() = (topic as? TopicChoice.Official)?.id

    /** A topic is chosen: an official one, or a typed one with its name. */
    val topicChosen: Boolean get() = topic != TopicChoice.None && (topic != TopicChoice.Typed || topicText.isNotBlank())

    /** Picks a topic; an official one fills the subject, and the title while it is empty. */
    fun chooseTopic(
        choice: TopicChoice,
        official: List<OfficialTopic>,
    ): TaskDraft {
        val chosen = (choice as? TopicChoice.Official)?.let { pick -> official.firstOrNull { it.id == pick.id } }
        return copy(
            topic = choice,
            forcedFallback = false,
            subjectText = chosen?.subjectName ?: subjectText,
            title = if (title.isEmpty() && chosen != null) chosen.name else title,
        )
    }

    /** "Atau berikan Latihan dari Bank Soal Mitra": the task becomes that Latihan, its name the title if empty. */
    fun choosePractice(practice: PickedPackage): TaskDraft =
        copy(
            chosenPackage = practice,
            type = PlanTask.TYPE_PRACTICE,
            title = title.ifEmpty { practice.name.take(TITLE_MAX) },
        )

    fun body(editing: PlanTask?): TaskBody =
        TaskBody(
            type = type,
            title = title,
            subjectText = subjectText.trim().ifEmpty { null },
            topicId = officialId,
            topicText = topicText.takeIf { topic == TopicChoice.Typed },
            targetQuestions = targetQuestions.toIntOrNull()?.takeIf { type != PlanTask.TYPE_QUIZ },
            minScore = minScore.replace(',', '.').toDoubleOrNull(),
            workOn = workOn,
            dueOn = dueOn.ifEmpty { null },
            repeatWeekly = if (chosenPackage != null) false else repeatWeekly,
            scope = scope.takeIf { editing?.repeat == true },
            packageId = chosenPackage?.id,
        )

    companion object {
        const val SCOPE_THIS = "this"
        const val SCOPE_FOLLOWING = "following"
        const val TITLE_MAX = 120

        /** A new task of [week] (today within it, else its first day), or of the suggestion's [form]. */
        fun create(
            plan: StudyPlanRow,
            week: PlanWeek?,
            today: String,
            form: StudyTaskForm? = null,
        ): TaskDraft {
            val day =
                if (week != null && today >= week.startsOn && today <= week.endsOn) today else week?.startsOn ?: today
            val workOn = day.coerceIn(plan.startsOn, maxOf(plan.startsOn, plan.examDate))
            if (form == null) return TaskDraft(workOn = workOn)
            return TaskDraft(
                title = form.title,
                subjectText = form.subjectText.orEmpty(),
                topic =
                    when {
                        form.topicId != null -> TopicChoice.Official(form.topicId)
                        !form.topicText.isNullOrEmpty() -> TopicChoice.Typed
                        else -> TopicChoice.None
                    },
                topicText = form.topicText.orEmpty(),
                minScore = scoreText(form.minScore),
                workOn = form.workOn,
                dueOn = form.dueOn.orEmpty(),
                forcedFallback = true,
            )
        }

        fun edit(task: PlanTask): TaskDraft {
            val pack = task.pack
            return TaskDraft(
                type = task.type,
                title = task.title,
                subjectText = task.subjectText.orEmpty(),
                topic =
                    when {
                        task.topic != null -> TopicChoice.Official(task.topic.id)
                        task.topicText != null -> TopicChoice.Typed
                        else -> TopicChoice.None
                    },
                topicText = task.topicText.orEmpty(),
                targetQuestions = task.targetQuestions?.toString().orEmpty(),
                minScore = scoreText(task.minScore),
                workOn = task.workOn,
                dueOn = task.dueOn,
                repeatWeekly = task.repeat,
                chosenPackage =
                    if (pack?.picked == true && pack.name != null) {
                        PickedPackage(pack.id, pack.name, pack.questionCount, pack.source, pack.own, pack.planLocked)
                    } else {
                        null
                    },
            )
        }
    }
}

/**
 * What the task form shows for a [draft] (TaskFormModal): the Gotest choice while no topic is chosen or Gotest has
 * questions for it, otherwise the fallback sentence and its two ways (K-RB9 = A).
 */
data class TaskFormRules(
    val typeLocked: Boolean,
    val gotestStock: Int,
    val showGotest: Boolean,
    val showFallback: Boolean,
) {
    companion object {
        fun of(
            draft: TaskDraft,
            page: PlanDetailPage,
            editing: PlanTask?,
        ): TaskFormRules {
            val typeLocked = editing?.hasResults == true
            val stock = draft.officialId?.let { page.gotestFallback.questionCounts[it.toString()] } ?: 0
            val topicChosen = draft.topicChosen
            val showGotest =
                draft.chosenPackage != null ||
                    keepsGotest(draft, editing, typeLocked) ||
                    (!topicChosen && !draft.forcedFallback) ||
                    gotestAvailable(draft, page, stock)
            return TaskFormRules(
                typeLocked = typeLocked,
                gotestStock = stock,
                showGotest = showGotest,
                showFallback = draft.chosenPackage == null && !showGotest && (topicChosen || draft.forcedFallback),
            )
        }

        /** Gotest has enough questions for the official topic of a plan with a category. */
        private fun gotestAvailable(
            draft: TaskDraft,
            page: PlanDetailPage,
            stock: Int,
        ): Boolean =
            page.plan.categoryId != null &&
                draft.officialId != null &&
                stock >= PlanTask.DEFAULT_PRACTICE_QUESTIONS &&
                !draft.forcedFallback

        /** A task already of the Gotest type keeps it: with results, or on its own topic. */
        private fun keepsGotest(
            draft: TaskDraft,
            editing: PlanTask?,
            typeLocked: Boolean,
        ): Boolean = editing?.type == PlanTask.TYPE_PRACTICE && (typeLocked || draft.officialId == editing.topic?.id)
    }

    /** A Gotest choice that went away with the topic is not sent silently. */
    fun settle(draft: TaskDraft): TaskDraft =
        if (!showGotest && draft.type == PlanTask.TYPE_PRACTICE && !typeLocked) draft.copy(type = "") else draft
}

/** How a staff member records an external task (web RecordModal). */
enum class RecordMode { Score, Count, None }

data class RecordDraft(
    val mode: RecordMode = RecordMode.Score,
    val score: String = "",
    val correct: String = "",
    val total: String = "",
    val note: String = "",
) {
    fun body(): RecordBody =
        RecordBody(
            score = score.takeIf { mode == RecordMode.Score },
            correct = correct.takeIf { mode == RecordMode.Count },
            total = total.takeIf { mode == RecordMode.Count },
            note = note,
        )

    companion object {
        private val counted = Regex("""^(\d+) dari (\d+)$""")

        /** The modes: done without a score only for a task without a target number of questions (K-RB10 = A). */
        fun modes(task: PlanTask): List<RecordMode> =
            if (task.targetQuestions == null) RecordMode.entries else listOf(RecordMode.Score, RecordMode.Count)

        fun of(
            task: PlanTask,
            child: TaskChild,
        ): RecordDraft {
            val count = child.scoreLabel?.let { counted.matchEntire(it) }?.groupValues
            val recorded = child.recordedBy != null
            val mode =
                when {
                    count != null -> RecordMode.Count
                    recorded && child.score == null && task.targetQuestions == null -> RecordMode.None
                    else -> RecordMode.Score
                }
            return RecordDraft(
                mode = mode,
                score =
                    child.score
                        ?.takeIf { count == null }
                        ?.let(::scoreText)
                        .orEmpty(),
                correct = count?.get(1).orEmpty(),
                total = count?.get(2) ?: task.targetQuestions?.toString().orEmpty(),
                note = child.note.orEmpty(),
            )
        }
    }
}

/** Salin ke anak lain (web CopyModal). */
data class CopyDraft(
    val studentIds: Set<Long> = emptySet(),
    val examDate: String = "",
) {
    fun toggle(id: Long): CopyDraft = copy(studentIds = if (id in studentIds) studentIds - id else studentIds + id)

    /** The date used when [examDate] is empty: the chosen children's shared profile date, else the plan's (7.13). */
    fun fallbackDate(
        students: List<PlanStudentOption>,
        plan: StudyPlanRow,
    ): String {
        val dates = students.filter { it.userId in studentIds }.map { it.examDate }.distinct()
        return dates.singleOrNull() ?: plan.examDate
    }

    /** Tasks after the exam date that are not copied. */
    fun skipped(
        tasks: List<PlanTask>,
        date: String,
    ): Int = tasks.count { it.workOn > date }

    fun body(): CopyBody = CopyBody(studentIds.toList(), examDate.ifEmpty { null })
}

/** A score as Indonesians write it: "82,5", "70". */
fun scoreText(score: Double): String =
    NumberFormat
        .getNumberInstance(Locale.forLanguageTag("id-ID"))
        .apply {
            maximumFractionDigits = 1
            isGroupingUsed = false
        }.format(score)
