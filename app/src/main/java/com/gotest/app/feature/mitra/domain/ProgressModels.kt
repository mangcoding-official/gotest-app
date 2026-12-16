package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraProgress
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PlanHead
import com.gotest.app.feature.ruang.domain.PlanProgress
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Perkembangan and Progres of the portal (T-058 A4-2b): `GET perkembangan/{student}` (API H1, StudentPortal::progress
 * with StudyProgressPageData::student) and `GET progres` (T-038, StudyProgressPageData::index), the web's
 * Mitra/Students/Progress and Mitra/Progress/Index props, camelCase like the web.
 */

@Serializable
data class StudentProgressPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("student") val student: ProgressStudent,
    /** Try Out and Latihan of the Mitra (DEC-089), the same shape as the student's own. */
    @SerialName("progress") val progress: MitraProgress = MitraProgress(),
    /** The plans this member may open, the main plan first. */
    @SerialName("plans") val plans: List<ProgressPlanOption> = emptyList(),
    /** The chosen plan's progress (`rencana`), the main plan by default; null without a plan. */
    @SerialName("planProgress") val planProgress: PlanProgress? = null,
    /** The Latihan given that this child never finished; null outside a keluarga. */
    @SerialName("openPractice") val openPractice: List<OpenPractice>? = null,
) {
    /** The plan shown, as the web picks it: the one of [planProgress], else the first. */
    val chosenPlan: ProgressPlanOption?
        get() = planProgress?.let { shown -> plans.firstOrNull { it.id == shown.plan.id } ?: plans.firstOrNull() }

    /** Jadikan rencana utama: not for the main plan, a child who left, or an archived plan (web PlanSection). */
    val canMakePrimary: Boolean
        get() {
            val chosen = chosenPlan ?: return false
            return !chosen.isPrimary && !student.former && planProgress?.plan?.state != PLAN_ARCHIVED
        }

    companion object {
        const val PLAN_ARCHIVED = "archived"
    }
}

/** A Latihan the child has not finished yet, given on [givenAt]. */
@Serializable
data class OpenPractice(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("questionCount") val questionCount: Int = 0,
    @SerialName("givenAt") val givenAt: String? = null,
)

@Serializable
data class ProgressStudent(
    /** The account id: the main plan and the suggestion go by it. */
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    /** Empty for a deleted account (DEC-130); null for a child account or an account made with a phone number. */
    @SerialName("email") val email: String? = null,
    @SerialName("former") val former: Boolean = false,
    @SerialName("classes") val classes: List<String> = emptyList(),
)

@Serializable
data class ProgressPlanOption(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("isPrimary") val isPrimary: Boolean = false,
)

/**
 * The suggestion's answer: a Gotest practice was added ([message] says so, [studyTaskForm] null), or Gotest has no
 * questions for the topic ([message] null, [studyTaskForm] the filled-in task form, opened on the plan's page).
 */
@Serializable
data class SuggestionReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("studyTaskForm") val studyTaskForm: StudyTaskForm? = null,
) : PortalReply

/** `GET progres`: every child this member follows, and the average per class. */
@Serializable
data class ProgressListPage(
    @SerialName("organization") val organization: MitraRef,
    /** Active children first, then those who left, by name. */
    @SerialName("students") val students: List<ProgressStudentRow> = emptyList(),
    @SerialName("classSummaries") val classSummaries: List<ClassSummary> = emptyList(),
)

@Serializable
data class ProgressStudentRow(
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    @SerialName("classes") val classes: List<String> = emptyList(),
    /** The plan of their Tugas hari ini; null without one. */
    @SerialName("primaryPlan") val primaryPlan: PlanHead? = null,
    @SerialName("completionPercent") val completionPercent: Int? = null,
    /** `on_track`, `slipping`, `behind`, `nothing_due`, `upcoming`; null without a plan. */
    @SerialName("weekStatus") val weekStatus: String? = null,
    @SerialName("streakDays") val streakDays: Int = 0,
    @SerialName("topicCounts") val topicCounts: TopicCounts = TopicCounts(),
    @SerialName("former") val former: Boolean = false,
)

@Serializable
data class TopicCounts(
    @SerialName("red") val red: Int = 0,
    @SerialName("yellow") val yellow: Int = 0,
    @SerialName("green") val green: Int = 0,
    @SerialName("gray") val gray: Int = 0,
) {
    /** The colours with a topic, in the web's order (red, yellow, green, gray), with their counts. */
    fun shown(): List<Pair<String, Int>> =
        listOf("red" to red, "yellow" to yellow, "green" to green, "gray" to gray).filter { it.second > 0 }
}

@Serializable
data class ClassSummary(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("studentCount") val studentCount: Int = 0,
    /** Null when no student of the class has a task due yet. */
    @SerialName("averageCompletion") val averageCompletion: Int? = null,
)
