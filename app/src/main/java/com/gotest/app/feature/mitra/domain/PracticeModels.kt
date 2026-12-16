package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/*
 * Latihan sekolah of the portal (API H4, T-036; T-058 A4-3): `GET latihan` and `GET latihan/{package}` as
 * PracticePortal builds the props of Mitra/Practice/Index and Show, with `canCreate` and `planEnded`, and
 * `copyFrom` for `?salin=` (Buat Salinan of a Latihan from Gotest topics, N2a).
 */

@Serializable
data class PracticePage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("packages") val packages: List<PracticeRow> = emptyList(),
    /** The official taxonomy with the Gotest questions each part has, for the rule form. */
    @SerialName("categories") val categories: List<PracticeCategory> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    /** The Bank Soal is open: "Dari soal saya" (on gotest.id). */
    @SerialName("bankOpen") val bankOpen: Boolean = false,
    @SerialName("drafts") val drafts: List<PackageDraftRow> = emptyList(),
    /** Only in the answer to `?salin=`: the rule form filled in from that Latihan, or null when it cannot be copied. */
    @SerialName("copyFrom") val copyFrom: PracticeCopy? = null,
    @SerialName("canCreate") val canCreate: Boolean = false,
    @SerialName("planEnded") val planEnded: Boolean = false,
    /** The level codes (`sd`, `smp`, …) of the children this member sees: the first Jenjang of a keluarga's form. */
    @SerialName("childLevels") val childLevels: List<String> = emptyList(),
)

@Serializable
data class PracticeRow(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("categoryName") val categoryName: String? = null,
    @SerialName("questionCount") val questionCount: Int = 0,
    /** Built from the Bank Soal with "Pilih soal sendiri" (F6-3). */
    @SerialName("built") val built: Boolean = false,
    /** The active classes it is given to; none = every student. */
    @SerialName("targets") val targets: List<String> = emptyList(),
    /** Given only to classes since archived: no student can open it. */
    @SerialName("targetsArchived") val targetsArchived: Boolean = false,
    @SerialName("archived") val archived: Boolean = false,
    /** Gotest questions changed since it was made; students cannot start it. */
    @SerialName("stockShort") val stockShort: Boolean = false,
    @SerialName("finishedCount") val finishedCount: Int = 0,
    @SerialName("people") val people: Int? = null,
)

@Serializable
data class PracticeCategory(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("subjects") val subjects: List<PracticeSubject> = emptyList(),
)

@Serializable
data class PracticeSubject(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("available") val available: Int = 0,
    /** Questions per level (`easy`, `medium`, `hard`), since a school rule keeps its level exactly. */
    @SerialName("levels") val levels: Map<String, Int> = emptyMap(),
    @SerialName("topics") val topics: List<PracticeTopic> = emptyList(),
)

@Serializable
data class PracticeTopic(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("available") val available: Int = 0,
    @SerialName("levels") val levels: Map<String, Int> = emptyMap(),
)

/** Buat Salinan (N2a): the source as the rule form sends it, snake_case like the web's form data. */
@Serializable
data class PracticeCopy(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String? = null,
    @SerialName("category_id") val categoryId: Long? = null,
    @SerialName("timer_mode") val timerMode: String = PracticeTimer.NONE,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    @SerialName("per_question_seconds") val perQuestionSeconds: Int? = null,
    @SerialName("allow_retry") val allowRetry: Boolean = true,
    @SerialName("rules") val rules: List<CopyRule> = emptyList(),
    @SerialName("class_ids") val classIds: List<Long> = emptyList(),
)

@Serializable
data class CopyRule(
    @SerialName("subject_id") val subjectId: Long,
    @SerialName("topic_id") val topicId: Long? = null,
    @SerialName("difficulty_level") val difficultyLevel: String? = null,
    @SerialName("question_count") val questionCount: Int = 0,
    /** The names, so a rule Gotest no longer offers still shows what it sends (S3). */
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("topic_name") val topicName: String? = null,
)

object PracticeTimer {
    const val NONE = "none"
    const val PACKAGE = "package"
    const val PER_QUESTION = "per_question"
}

@Serializable
data class PracticeDetailPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("package") val practice: PracticeDetail,
    @SerialName("summary") val summary: PracticeSummary = PracticeSummary(),
    @SerialName("students") val students: List<PracticeStudent> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    /** A new Latihan may be made: Buat Salinan of a Latihan from Gotest topics. */
    @SerialName("canCreate") val canCreate: Boolean = false,
    /** How a child signs in, for a keluarga with a family code only; never a PIN. */
    @SerialName("childLogin") val childLogin: PracticeChildLogin? = null,
)

/** Where a child signs in and the family code to type there, for the WhatsApp message about a Latihan. */
@Serializable
data class PracticeChildLogin(
    @SerialName("url") val url: String,
    @SerialName("familyCode") val familyCode: String,
)

@Serializable
data class PracticeDetail(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String? = null,
    @SerialName("categoryName") val categoryName: String? = null,
    @SerialName("timerMode") val timerMode: String = PracticeTimer.NONE,
    @SerialName("durationSeconds") val durationSeconds: Int? = null,
    @SerialName("perQuestionDurationSeconds") val perQuestionDurationSeconds: Int? = null,
    @SerialName("allowRetry") val allowRetry: Boolean = false,
    @SerialName("archived") val archived: Boolean = false,
    @SerialName("canManage") val canManage: Boolean = false,
    @SerialName("targetIds") val targetIds: List<Long> = emptyList(),
    @SerialName("targets") val targets: List<String> = emptyList(),
    @SerialName("targetsArchived") val targetsArchived: Boolean = false,
    @SerialName("stockShort") val stockShort: Boolean = false,
    @SerialName("rules") val rules: List<PracticeRule> = emptyList(),
    /** A Latihan built from the Bank Soal; its questions are changed on gotest.id. */
    @SerialName("built") val built: BuiltPractice? = null,
    /** Statistik pembuat for the pengelola (F6-5); its screen reads it again from this page (T-059). */
    @SerialName("stats") val stats: JsonElement? = null,
) {
    val editable: Boolean get() = canManage && !archived
    val questionTotal: Int get() = rules.sumOf { it.questionCount } + (built?.questions?.size ?: 0)
}

@Serializable
data class PracticeRule(
    @SerialName("subject") val subject: String? = null,
    @SerialName("topic") val topic: String? = null,
    @SerialName("difficultyLevel") val difficultyLevel: String? = null,
    @SerialName("questionCount") val questionCount: Int = 0,
)

@Serializable
data class BuiltPractice(
    @SerialName("questions") val questions: List<BuiltQuestion> = emptyList(),
    @SerialName("frozen") val frozen: Boolean = false,
    @SerialName("canCopy") val canCopy: Boolean = false,
    /** Bagikan ke Komunitas (F6-4): the state for everyone, the actions for the pengelola. */
    @SerialName("community") val community: CommunityState? = null,
)

/** One question of the Bank Soal in a built Latihan (BankPortal::pickRows): its prompt (HTML) and type. */
@Serializable
data class BuiltQuestion(
    @SerialName("id") val id: Long,
    @SerialName("prompt") val prompt: String = "",
    @SerialName("type") val type: String = "",
)

@Serializable
data class PracticeSummary(
    @SerialName("students") val students: Int = 0,
    @SerialName("attempts") val attempts: Int = 0,
    @SerialName("averageScore") val averageScore: Double? = null,
)

@Serializable
data class PracticeStudent(
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    @SerialName("email") val email: String = "",
    @SerialName("attempts") val attempts: Int = 0,
    @SerialName("lastScore") val lastScore: Double? = null,
    @SerialName("bestScore") val bestScore: Double? = null,
    @SerialName("lastSubmittedAt") val lastSubmittedAt: String? = null,
)

/** `POST latihan`: an empty [classIds] gives it to every student (the pengelola only). */
@Serializable
data class PracticeBody(
    @SerialName("name") val name: String,
    @SerialName("description") val description: String? = null,
    @SerialName("category_id") val categoryId: Long? = null,
    @SerialName("timer_mode") val timerMode: String,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    @SerialName("per_question_seconds") val perQuestionSeconds: Int? = null,
    @SerialName("allow_retry") val allowRetry: Boolean,
    @SerialName("rules") val rules: List<RuleBody>,
    @SerialName("class_ids") val classIds: List<Long>,
)

@Serializable
data class RuleBody(
    @SerialName("subject_id") val subjectId: Long? = null,
    @SerialName("topic_id") val topicId: Long? = null,
    @SerialName("difficulty_level") val difficultyLevel: String? = null,
    @SerialName("question_count") val questionCount: Int? = null,
)

/** `PUT latihan/{package}/kelas`. */
@Serializable
data class TargetsBody(
    @SerialName("class_ids") val classIds: List<Long>,
)
