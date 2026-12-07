package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.ExamBlock
import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * Ujian of the portal (API H5, T-037; T-058 A4-4a): the pages as ExamPortal and ExamSchedulePortal build the props of
 * Mitra/Exams/Index, Edit, Preview, Recap, and StudentAnswers. A key, a content, or a breakdown the server keeps as a
 * PHP array may come as `[]` when empty, so they are read as [JsonElement] and turned into objects with [asObject].
 */

/** `GET ujian`: the papers with their schedules, and the classes and students Buat Jadwal offers. */
@Serializable
data class ExamsPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("assessments") val assessments: List<ExamPaperRow> = emptyList(),
    /** A new paper or copy may be made (a running plan that includes Ujian). */
    @SerialName("canCreate") val canCreate: Boolean = false,
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    @SerialName("students") val students: List<PickStudent> = emptyList(),
)

@Serializable
data class ExamPaperRow(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("questionCount") val questionCount: Int = 0,
    @SerialName("totalPoints") val totalPoints: Double = 0.0,
    /** Worked by a student: its questions no longer change. */
    @SerialName("locked") val locked: Boolean = false,
    @SerialName("createdBy") val createdBy: String? = null,
    @SerialName("schedules") val schedules: List<ExamScheduleRow> = emptyList(),
)

@Serializable
data class ExamScheduleRow(
    @SerialName("id") val id: Long,
    @SerialName("opensAt") val opensAt: String,
    @SerialName("closesAt") val closesAt: String,
    /** The stored times in WIB as the form reads them (`Y-m-dTH:i`). */
    @SerialName("opensAtInput") val opensAtInput: String = "",
    @SerialName("closesAtInput") val closesAtInput: String = "",
    /** This member may change, delete, open, close, and extend it (a pengajar only their own, R-12). */
    @SerialName("canManage") val canManage: Boolean = false,
    /** Someone started it: its times stay; Perpanjang and Tutup sekarang change them. */
    @SerialName("hasAttempts") val hasAttempts: Boolean = false,
    @SerialName("durationMinutes") val durationMinutes: Int = 0,
    /** [ExamScheduleState]. */
    @SerialName("state") val state: String,
    @SerialName("targets") val targets: ExamTargets = ExamTargets(),
    @SerialName("showAnswerKey") val showAnswerKey: Boolean = false,
    @SerialName("submittedCount") val submittedCount: Int = 0,
    @SerialName("participantCount") val participantCount: Int = 0,
    @SerialName("resultsReleased") val resultsReleased: Boolean = false,
)

object ExamScheduleState {
    const val SCHEDULED = "scheduled"
    const val RUNNING = "running"
    const val CLOSED = "closed"
}

/** Who a schedule is for: everyone ([all]), or the classes and students picked. */
@Serializable
data class ExamTargets(
    @SerialName("all") val all: Boolean = true,
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    @SerialName("students") val students: List<NamedOption> = emptyList(),
)

/** `GET ujian/{assessment}` (Mitra/Exams/Edit), with `scheduleRefusal` and, asked with `?jadwal=1`, `scheduling`. */
@Serializable
data class ExamEditorPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("assessment") val assessment: ExamPaperInfo,
    @SerialName("groups") val groups: List<QuizGroup> = emptyList(),
    @SerialName("questions") val questions: List<ExamQuestion> = emptyList(),
    /** Worked by a student: the questions, passages, and order stay; the key may still be fixed (on the web). */
    @SerialName("locked") val locked: Boolean = false,
    /** Why a new schedule is refused (the plan), or null when it is not. */
    @SerialName("scheduleRefusal") val scheduleRefusal: String? = null,
    @SerialName("scheduling") val scheduling: ExamScheduling? = null,
) {
    /** The paper in its order (web `buildEntries`), see [paperEntries]. */
    fun entries(): List<ExamEntry> = paperEntries(groups, questions)
}

/**
 * A paper or quiz in its order (web `buildEntries`): a passage with its questions is one entry at its first question, a
 * loose question another; a passage without questions comes last.
 */
fun paperEntries(
    groups: List<QuizGroup>,
    questions: List<ExamQuestion>,
): List<ExamEntry> {
    val known = groups.associateBy { it.id }
    val sorted = questions.sortedBy { it.position }
    val seen = mutableSetOf<Long>()
    val entries =
        sorted.mapNotNull { question ->
            val group = question.groupId?.let { known[it] }
            when {
                group == null -> ExamEntry(null, listOf(question))
                seen.add(group.id) -> ExamEntry(group, sorted.filter { it.groupId == group.id })
                else -> null
            }
        }
    val empty = groups.sortedBy { it.position }.filter { it.id !in seen }.map { ExamEntry(it, emptyList()) }
    return entries + empty
}

/** A passage with its questions, or one loose question. */
data class ExamEntry(
    val group: QuizGroup?,
    val questions: List<ExamQuestion>,
)

@Serializable
data class ExamPaperInfo(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    /** Clean HTML. */
    @SerialName("instructions") val instructions: String? = null,
    @SerialName("copiedFromId") val copiedFromId: Long? = null,
)

@Serializable
data class ExamQuestion(
    @SerialName("id") val id: Long,
    @SerialName("groupId") val groupId: Long? = null,
    @SerialName("position") val position: Int = 0,
    @SerialName("type") val type: String,
    /** Clean HTML. */
    @SerialName("prompt") val prompt: String? = null,
    @SerialName("mediaUrl") val mediaUrl: String? = null,
    /** In the paper's order, the options with their `media_path` and `media_url`. */
    @SerialName("content") val content: JsonElement? = null,
    @SerialName("answerKey") val answerKey: JsonElement? = null,
    @SerialName("points") val points: Double = 0.0,
    /** `all_or_nothing`, or `partial` (dihitung per bagian). */
    @SerialName("scoringMode") val scoringMode: String? = null,
    @SerialName("fixedOptionOrder") val fixedOptionOrder: Boolean = false,
    /** The stored path of [mediaUrl], sent back when the question is saved. */
    @SerialName("mediaPath") val mediaPath: String? = null,
    /** Clean HTML: the pembahasan of a quiz question (K-RB7); an Ujian paper has none. */
    @SerialName("explanation") val explanation: String? = null,
)

/** The classes and students of Buat Jadwal on the paper's page. */
@Serializable
data class ExamScheduling(
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    @SerialName("students") val students: List<PickStudent> = emptyList(),
)

/** `GET ujian/{assessment}/jadwal/{schedule}` (Mitra/Exams/Recap) with `manage`. */
@Serializable
data class ExamRecapPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("schedule") val schedule: RecapSchedule,
    @SerialName("summary") val summary: RecapSummary = RecapSummary(),
    @SerialName("students") val students: List<RecapStudent> = emptyList(),
    @SerialName("questions") val questions: List<RecapQuestion> = emptyList(),
    /** Tampilkan nilai: closed, not shown yet, by the paper's author or the pengelola. */
    @SerialName("canRelease") val canRelease: Boolean = false,
    /** Grades and figures may still change until the schedule closes. */
    @SerialName("provisional") val provisional: Boolean = false,
    @SerialName("manage") val manage: RecapManage = RecapManage(),
) {
    val closed: Boolean get() = schedule.state == ExamScheduleState.CLOSED

    /** While it runs, and until the last attempt is collected after closing, the page follows on its own. */
    val live: Boolean get() = schedule.state == ExamScheduleState.RUNNING || (closed && summary.inProgress > 0)
}

@Serializable
data class RecapSchedule(
    @SerialName("id") val id: Long,
    @SerialName("assessmentId") val assessmentId: Long,
    @SerialName("title") val title: String,
    @SerialName("opensAt") val opensAt: String,
    @SerialName("closesAt") val closesAt: String,
    @SerialName("durationMinutes") val durationMinutes: Int = 0,
    @SerialName("state") val state: String,
    @SerialName("showAnswerKey") val showAnswerKey: Boolean = false,
    @SerialName("resultsReleasedAt") val resultsReleasedAt: String? = null,
)

@Serializable
data class RecapSummary(
    @SerialName("participants") val participants: Int = 0,
    @SerialName("notStarted") val notStarted: Int = 0,
    @SerialName("inProgress") val inProgress: Int = 0,
    @SerialName("submitted") val submitted: Int = 0,
    @SerialName("average") val average: Double? = null,
    @SerialName("highest") val highest: Double? = null,
    @SerialName("lowest") val lowest: Double? = null,
)

@Serializable
data class RecapStudent(
    /** Null until the student starts. */
    @SerialName("attemptId") val attemptId: Long? = null,
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    @SerialName("className") val className: String? = null,
    /** [ExamAttemptStatus]. */
    @SerialName("status") val status: String,
    /** `manual`, `time_up`, `violation`, `teacher`. */
    @SerialName("submitReason") val submitReason: String? = null,
    @SerialName("grade") val grade: Double? = null,
    @SerialName("violations") val violations: Int = 0,
    @SerialName("deviceSwitches") val deviceSwitches: Int = 0,
    @SerialName("startedAt") val startedAt: String? = null,
    @SerialName("submittedAt") val submittedAt: String? = null,
    @SerialName("lastActivityAt") val lastActivityAt: String? = null,
)

object ExamAttemptStatus {
    const val NOT_STARTED = "not_started"
    const val IN_PROGRESS = "in_progress"
    const val SUBMITTED = "submitted"
}

object ExamSubmitReason {
    const val MANUAL = "manual"
    const val TIME_UP = "time_up"
    const val VIOLATION = "violation"
    const val TEACHER = "teacher"
}

@Serializable
data class RecapQuestion(
    @SerialName("id") val id: Long,
    @SerialName("number") val number: Int,
    @SerialName("type") val type: String,
    @SerialName("points") val points: Double = 0.0,
    @SerialName("correct") val correct: Int = 0,
    @SerialName("partial") val partial: Int = 0,
    @SerialName("wrong") val wrong: Int = 0,
    @SerialName("empty") val empty: Int = 0,
    @SerialName("percentCorrect") val percentCorrect: Double? = null,
    /** `{options: {id: count}}`, `{statements|pairs: {id: percent}}`, or `[]` for a short answer. */
    @SerialName("distribution") val distribution: JsonElement? = null,
    @SerialName("topAnswers") val topAnswers: List<TopAnswer> = emptyList(),
    @SerialName("answerKey") val answerKey: JsonElement? = null,
    /** The texts of the options, statements, and pairs, in paper order. */
    @SerialName("content") val content: JsonElement? = null,
)

@Serializable
data class TopAnswer(
    @SerialName("text") val text: String,
    @SerialName("count") val count: Int = 0,
    @SerialName("accepted") val accepted: Boolean = false,
)

/** Tutup sekarang and Perpanjang: this member runs the schedule, and its planned closing time in WIB. */
@Serializable
data class RecapManage(
    @SerialName("canManage") val canManage: Boolean = false,
    @SerialName("closesAtInput") val closesAtInput: String = "",
)

/** `GET …/jadwal/{schedule}/siswa/{attempt}` (Mitra/Exams/StudentAnswers). */
@Serializable
data class ExamAttemptPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("schedule") val schedule: AttemptSchedule,
    /** Reading passages as the student saw them; a passage comes before its first question. */
    @SerialName("blocks") val blocks: List<ExamBlock> = emptyList(),
    @SerialName("attempt") val attempt: AttemptInfo,
    @SerialName("items") val items: List<AnswerItem> = emptyList(),
    @SerialName("events") val events: List<AttemptEvent> = emptyList(),
) {
    val submitted: Boolean get() = attempt.status == ExamAttemptStatus.SUBMITTED

    /** The passage shown once, above the first of its questions. */
    fun passageBefore(itemId: Long): ExamBlock? =
        blocks.firstOrNull { it.kind == BLOCK_GROUP && it.itemIds.firstOrNull() == itemId }
}

private const val BLOCK_GROUP = "group"

@Serializable
data class AttemptSchedule(
    @SerialName("id") val id: Long,
    @SerialName("assessmentId") val assessmentId: Long,
    @SerialName("title") val title: String,
    @SerialName("state") val state: String,
)

@Serializable
data class AttemptInfo(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("status") val status: String,
    @SerialName("submitReason") val submitReason: String? = null,
    @SerialName("grade") val grade: Double? = null,
    @SerialName("scorePoints") val scorePoints: Double? = null,
    @SerialName("maxPoints") val maxPoints: Double? = null,
    @SerialName("startedAt") val startedAt: String? = null,
    @SerialName("submittedAt") val submittedAt: String? = null,
)

/** One answer in the order the student saw it, with its key, points, and the teacher's correction. */
@Serializable
data class AnswerItem(
    @SerialName("id") val id: Long,
    @SerialName("questionId") val questionId: Long? = null,
    @SerialName("number") val number: Int,
    @SerialName("type") val type: String,
    @SerialName("prompt") val prompt: String? = null,
    @SerialName("mediaUrl") val mediaUrl: String? = null,
    @SerialName("content") val content: JsonElement? = null,
    @SerialName("answerKey") val answerKey: JsonElement? = null,
    @SerialName("points") val points: Double = 0.0,
    @SerialName("scoringMode") val scoringMode: String? = null,
    @SerialName("answer") val answer: JsonElement? = null,
    @SerialName("autoPoints") val autoPoints: Double? = null,
    @SerialName("manualPoints") val manualPoints: Double? = null,
    @SerialName("note") val note: String? = null,
    /** `correct`, `partial`, `wrong`, `empty`, or null. */
    @SerialName("result") val result: String? = null,
) {
    /** The points that count: the teacher's correction, else the automatic ones. */
    val finalPoints: Double? get() = manualPoints ?: autoPoints
}

/** `violation`, `device_switch`, `reopened`, `forced_submit`. */
@Serializable
data class AttemptEvent(
    @SerialName("kind") val kind: String,
    @SerialName("occurredAt") val occurredAt: String? = null,
    @SerialName("awayMs") val awayMs: Long? = null,
    @SerialName("actor") val actor: String? = null,
) {
    companion object {
        const val VIOLATION = "violation"
        const val DEVICE_SWITCH = "device_switch"
        const val REOPENED = "reopened"
    }
}

/** `POST ujian` and `PUT ujian/{assessment}`: a PUT replaces both, so the instructions are always sent. */
@Serializable
data class ExamPaperBody(
    @SerialName("title") val title: String,
    @SerialName("instructions") val instructions: String? = null,
)

/**
 * `POST ujian/{a}/jadwal` and `PUT …/jadwal/{s}`: the times in WIB as `Y-m-d H:i`; empty targets = everyone. The
 * fields have no defaults so the Json always sends them (a PUT replaces every field, as the web form).
 */
@Serializable
data class ExamScheduleBody(
    @SerialName("opensAt") val opensAt: String,
    /** Null when the field is empty: the server answers "Isi durasi.". */
    @SerialName("durationMinutes") val durationMinutes: Int? = null,
    @SerialName("closesAt") val closesAt: String,
    @SerialName("classIds") val classIds: List<Long>,
    @SerialName("studentIds") val studentIds: List<Long>,
    @SerialName("showAnswerKey") val showAnswerKey: Boolean,
)

@Serializable
data class ExtendBody(
    @SerialName("closesAt") val closesAt: String,
)

/** `PUT ujian/{a}/urutan`: every question and passage of the paper in the new order. */
@Serializable
data class ReorderBody(
    @SerialName("questionIds") val questionIds: List<Long>,
    @SerialName("groupIds") val groupIds: List<Long>,
)

/**
 * Koreksi poin: [points] is the typed number as a string (the web sends it so), or JsonNull to clear the correction.
 * Not a Kotlin null: the app's Json drops null fields, and the server needs `"points": null` (`present`).
 */
@Serializable
data class CorrectionBody(
    @SerialName("points") val points: JsonElement,
    @SerialName("note") val note: String? = null,
)

/** A field a PHP array may send as `[]` when empty, as an object. */
fun JsonElement?.asObject(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())
