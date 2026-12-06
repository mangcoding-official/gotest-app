package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.ExamBlock
import com.gotest.app.feature.ruang.domain.ExamItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/*
 * The tasks of a portal plan and what the app sends (T-058 A4-5, API T-038): props camelCase, fields snake_case like
 * the web's forms. The app's Json leaves null fields out, which the server reads as empty, as on the web.
 */

/** One task of a week, with its status per child this member sees. */
@Serializable
data class PlanTask(
    @SerialName("id") val id: Long,
    @SerialName("seriesKey") val seriesKey: String? = null,
    /** `family_quiz`, `external`, `gotest_practice`. */
    @SerialName("type") val type: String,
    @SerialName("title") val title: String,
    @SerialName("subjectText") val subjectText: String? = null,
    @SerialName("topic") val topic: NamedOption? = null,
    @SerialName("topicText") val topicText: String? = null,
    @SerialName("targetQuestions") val targetQuestions: Int? = null,
    @SerialName("minScore") val minScore: Double = DEFAULT_MIN_SCORE,
    @SerialName("workOn") val workOn: String,
    @SerialName("dueOn") val dueOn: String,
    /** Ulangi setiap minggu: one task per week of the series. */
    @SerialName("repeat") val repeat: Boolean = false,
    @SerialName("quiz") val quiz: TaskQuiz? = null,
    @SerialName("package") val pack: TaskPackage? = null,
    /** A task with results keeps its type. */
    @SerialName("hasResults") val hasResults: Boolean = false,
    @SerialName("doneCount") val doneCount: Int = 0,
    @SerialName("assigneeCount") val assigneeCount: Int = 0,
    @SerialName("children") val children: List<TaskChild> = emptyList(),
) {
    /** The topic in words: the official one or the typed one. */
    val topicName: String? get() = topic?.name ?: topicText

    /** The questions shown on the card: the quiz's, the package's, or the target. */
    val questions: Int? get() = quiz?.questionCount ?: pack?.questionCount ?: targetQuestions

    companion object {
        const val TYPE_QUIZ = "family_quiz"
        const val TYPE_EXTERNAL = "external"
        const val TYPE_PRACTICE = "gotest_practice"
        const val DEFAULT_MIN_SCORE = 70.0
        const val DEFAULT_PRACTICE_QUESTIONS = 10
        val TYPES = listOf(TYPE_QUIZ, TYPE_EXTERNAL, TYPE_PRACTICE)
    }
}

@Serializable
data class TaskQuiz(
    @SerialName("assessmentId") val assessmentId: Long,
    @SerialName("questionCount") val questionCount: Int = 0,
    /** A child worked it: its questions stay as they are. */
    @SerialName("locked") val locked: Boolean = false,
)

@Serializable
data class TaskPackage(
    @SerialName("id") val id: Long,
    @SerialName("questionCount") val questionCount: Int = 0,
    /** A package chosen in Temukan Soal or a Latihan of the Bank Soal Mitra, given as it is. */
    @SerialName("picked") val picked: Boolean = false,
    @SerialName("own") val own: Boolean = false,
    @SerialName("name") val name: String? = null,
    @SerialName("source") val source: PackageSourceLabel? = null,
    @SerialName("planLocked") val planLocked: Boolean = false,
)

/** One child's status on a task (7.1). */
@Serializable
data class TaskChild(
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    /** `not_started`, `in_progress`, `done`, `late`. */
    @SerialName("status") val status: String,
    @SerialName("belowTarget") val belowTarget: Boolean = false,
    @SerialName("score") val score: Double? = null,
    /** "8 dari 10" for an external task recorded that way. */
    @SerialName("scoreLabel") val scoreLabel: String? = null,
    /** `child`, `staff`, or null. */
    @SerialName("recordedBy") val recordedBy: String? = null,
    @SerialName("note") val note: String? = null,
    /** False for a child who had a result and no longer receives the task (7.12). */
    @SerialName("receives") val receives: Boolean = true,
    /** Catat nilai: an external task of a plan that is not archived (TF9). */
    @SerialName("canRecord") val canRecord: Boolean = false,
)

/** Buat Rencana and Ubah Rencana (`POST rencana`, `PUT rencana/{plan}`). */
@Serializable
data class PlanBody(
    @SerialName("title") val title: String,
    @SerialName("exam_target") val examTarget: String? = null,
    @SerialName("category_id") val categoryId: Long? = null,
    @SerialName("starts_on") val startsOn: String,
    @SerialName("exam_date") val examDate: String,
    @SerialName("days_per_week") val daysPerWeek: Int,
    @SerialName("count_manual_scores") val countManualScores: Boolean,
    @SerialName("student_ids") val studentIds: List<Long>,
    @SerialName("class_ids") val classIds: List<Long>,
)

/** Tambah Tugas and Ubah Tugas; also the task of a Gotest suggestion, which the server sends ready to post. */
@Serializable
data class TaskBody(
    @SerialName("type") val type: String,
    @SerialName("title") val title: String,
    @SerialName("subject_text") val subjectText: String? = null,
    @SerialName("topic_id") val topicId: Long? = null,
    @SerialName("topic_text") val topicText: String? = null,
    @SerialName("target_questions") val targetQuestions: Int? = null,
    @SerialName("min_score") val minScore: Double? = null,
    @SerialName("work_on") val workOn: String,
    @SerialName("due_on") val dueOn: String? = null,
    @SerialName("repeat_weekly") val repeatWeekly: Boolean? = null,
    /** `this` or `following`, for a repeating task only. */
    @SerialName("scope") val scope: String? = null,
    @SerialName("package_id") val packageId: Long? = null,
)

/** Salin ke anak lain: the exam date of the children's profile when left out. */
@Serializable
data class CopyBody(
    @SerialName("student_ids") val studentIds: List<Long>,
    @SerialName("exam_date") val examDate: String? = null,
)

/** Catat tugas luar: a score 0–100 (as typed, "82,5" too), or correct of total, and a note. */
@Serializable
data class RecordBody(
    @SerialName("score") val score: String? = null,
    @SerialName("correct") val correct: String? = null,
    @SerialName("total") val total: String? = null,
    @SerialName("note") val note: String = "",
)

/**
 * The filled-in task form a suggestion answers with when Gotest has no questions for the topic (the web's
 * `flash.studyTaskForm`): the plan page [planId] opens with it, its fallback sentence and two ways.
 */
@Serializable
data class StudyTaskForm(
    @SerialName("planId") val planId: Long,
    @SerialName("title") val title: String = "",
    @SerialName("subject_text") val subjectText: String? = null,
    @SerialName("topic_id") val topicId: Long? = null,
    @SerialName("topic_text") val topicText: String? = null,
    @SerialName("min_score") val minScore: Double = PlanTask.DEFAULT_MIN_SCORE,
    @SerialName("work_on") val workOn: String,
    @SerialName("due_on") val dueOn: String? = null,
    @SerialName("message") val message: String = "",
    @SerialName("choices") val choices: List<FallbackChoice> = emptyList(),
) {
    /** The form as a navigation argument, read back with [fromArgument]. */
    fun toArgument(): String = argumentJson.encodeToString(serializer(), this)

    companion object {
        private val argumentJson = Json { ignoreUnknownKeys = true }

        fun fromArgument(text: String?): StudyTaskForm? =
            text?.let {
                try {
                    argumentJson.decodeFromString(serializer(), it)
                } catch (_: SerializationException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
    }
}

/** `GET rencana/{plan}/tugas/{task}/kuis`: the quiz in the Ujian editor's shape, quiz mode. */
@Serializable
data class QuizPage(
    @SerialName("groups") val groups: List<QuizGroup> = emptyList(),
    @SerialName("questions") val questions: List<QuizQuestion> = emptyList(),
    /** A child worked it: only the key may be fixed (on the web). */
    @SerialName("locked") val locked: Boolean = false,
    @SerialName("maxQuestions") val maxQuestions: Int = 0,
    @SerialName("task") val task: QuizTask,
    /** False for a plan this member only reads, or an archived plan. */
    @SerialName("canManage") val canManage: Boolean = false,
) {
    /** "Pakai soal ini untuk minggu berikutnya": a weekly quiz with later weeks and questions, for its maker. */
    val canSendFollowing: Boolean get() = task.repeat && task.followingCount > 0 && canManage && questions.isNotEmpty()

    /**
     * The questions in the editor's order: by position, a passage's questions together at its first one, as the
     * web numbers them.
     */
    fun entries(): List<QuizEntry> {
        val known = groups.associateBy { it.id }
        val sorted = questions.sortedBy { it.position }
        val seen = mutableSetOf<Long>()
        return sorted.mapNotNull { question ->
            val group = question.groupId?.let { known[it] }
            when {
                group == null -> QuizEntry(null, listOf(question))
                seen.add(group.id) -> QuizEntry(group, sorted.filter { it.groupId == group.id })
                else -> null
            }
        }
    }
}

data class QuizEntry(
    val group: QuizGroup?,
    val questions: List<QuizQuestion>,
)

@Serializable
data class QuizGroup(
    @SerialName("id") val id: Long,
    @SerialName("position") val position: Int = 0,
    @SerialName("title") val title: String? = null,
    /** Clean HTML. */
    @SerialName("passage") val passage: String? = null,
    @SerialName("mediaUrl") val mediaUrl: String? = null,
)

@Serializable
data class QuizQuestion(
    @SerialName("id") val id: Long,
    @SerialName("groupId") val groupId: Long? = null,
    @SerialName("position") val position: Int = 0,
    @SerialName("type") val type: String,
    /** Clean HTML. */
    @SerialName("prompt") val prompt: String? = null,
    @SerialName("mediaUrl") val mediaUrl: String? = null,
    @SerialName("points") val points: Double = 0.0,
    @SerialName("explanation") val explanation: String? = null,
)

@Serializable
data class QuizTask(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("workOn") val workOn: String,
    @SerialName("repeat") val repeat: Boolean = false,
    /** Later weeks of the series not started yet. */
    @SerialName("followingCount") val followingCount: Int = 0,
)

/** `GET …/kuis/pratinjau`: the quiz as a child works it (the work page's blocks and items), without the key. */
@Serializable
data class QuizPreviewPage(
    @SerialName("assessment") val assessment: QuizPaper,
    @SerialName("blocks") val blocks: List<ExamBlock> = emptyList(),
    @SerialName("items") val items: List<ExamItem> = emptyList(),
)

@Serializable
data class QuizPaper(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    /** Clean HTML. */
    @SerialName("instructions") val instructions: String? = null,
)
