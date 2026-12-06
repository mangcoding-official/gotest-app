package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Rencana Belajar of the portal (T-058 A4-5): `GET rencana` and `GET rencana/{plan}` (API T-038), the web's
 * Mitra/Plans/Index and Mitra/Plans/Show props as StudyPlanPageData builds them, camelCase; dates are plain WIB
 * calendar dates (Y-m-d).
 */

/** `GET rencana`: the plans this member may open, archived last, and what Buat Rencana offers. */
@Serializable
data class PlansPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("plans") val plans: List<StudyPlanRow> = emptyList(),
    /** False while the Mitra's plan does not run: no new plan or task, the old ones still open. */
    @SerialName("canCreate") val canCreate: Boolean = false,
    @SerialName("students") val students: List<PlanStudentOption> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    @SerialName("categories") val categories: List<NamedOption> = emptyList(),
)

/** One plan: a row of the list, and with [countManualScores], [categoryId], [daysPerWeek] the head of Show. */
@Serializable
data class StudyPlanRow(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("examTarget") val examTarget: String? = null,
    @SerialName("examDate") val examDate: String,
    @SerialName("startsOn") val startsOn: String,
    @SerialName("weekCount") val weekCount: Int,
    @SerialName("currentWeek") val currentWeek: Int? = null,
    /** `upcoming`, `running`, `finished`, `archived`. */
    @SerialName("state") val state: String,
    @SerialName("targets") val targets: PlanTargets = PlanTargets(),
    @SerialName("createdBy") val createdBy: String? = null,
    /** This member may change it (TF5); a pengajar only reads a plan someone else made. */
    @SerialName("canManage") val canManage: Boolean = false,
    /** "Rata-rata tugas selesai"; null before anything is due. */
    @SerialName("completionAverage") val completionAverage: Int? = null,
    @SerialName("countManualScores") val countManualScores: Boolean = true,
    @SerialName("categoryId") val categoryId: Long? = null,
    @SerialName("daysPerWeek") val daysPerWeek: Int = DEFAULT_DAYS,
) {
    val archived: Boolean get() = state == STATE_ARCHIVED

    companion object {
        const val STATE_UPCOMING = "upcoming"
        const val STATE_RUNNING = "running"
        const val STATE_ARCHIVED = "archived"
        const val DEFAULT_DAYS = 5
    }
}

@Serializable
data class PlanTargets(
    @SerialName("students") val students: List<NamedOption> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
)

@Serializable
data class NamedOption(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
)

/** A child the plan form offers, with the exam of their profile (F5). */
@Serializable
data class PlanStudentOption(
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    @SerialName("examTarget") val examTarget: String? = null,
    @SerialName("examDate") val examDate: String? = null,
)

/** `GET rencana/{plan}`: the editor per week. */
@Serializable
data class PlanDetailPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("plan") val plan: StudyPlanRow,
    @SerialName("weeks") val weeks: List<PlanWeek> = emptyList(),
    @SerialName("topicOptions") val topicOptions: TopicOptions = TopicOptions(),
    /** Only for a member who may change a running plan. */
    @SerialName("gotestSuggestions") val gotestSuggestions: List<GotestSuggestion> = emptyList(),
    @SerialName("gotestFallback") val gotestFallback: GotestFallback = GotestFallback(),
    @SerialName("canManage") val canManage: Boolean = false,
    @SerialName("canCreate") val canCreate: Boolean = false,
    /** The children this member sees who receive the plan, and whether it is their main plan (K-RB6). */
    @SerialName("recipients") val recipients: List<PlanRecipient> = emptyList(),
    @SerialName("students") val students: List<PlanStudentOption> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    @SerialName("categories") val categories: List<NamedOption> = emptyList(),
    /** "Latihan dari Bank Soal Mitra" (F6-3); empty while the plan leaves out Latihan sekolah. */
    @SerialName("mitraPractices") val mitraPractices: List<PickedPackage> = emptyList(),
) {
    /** Changing tasks needs a plan this member manages and that is not archived. */
    val editable: Boolean get() = canManage && !plan.archived

    /** Adding a task needs, besides, a Mitra whose plan runs. */
    val canAdd: Boolean get() = editable && canCreate

    val tasks: List<PlanTask> get() = weeks.flatMap { it.tasks }
}

@Serializable
data class PlanWeek(
    @SerialName("number") val number: Int,
    @SerialName("startsOn") val startsOn: String,
    @SerialName("endsOn") val endsOn: String,
    @SerialName("isCurrent") val isCurrent: Boolean = false,
    @SerialName("tasks") val tasks: List<PlanTask> = emptyList(),
)

/** The official topics of the plan's category, and the topic texts typed before in this Mitra. */
@Serializable
data class TopicOptions(
    @SerialName("official") val official: List<OfficialTopic> = emptyList(),
    @SerialName("typed") val typed: List<String> = emptyList(),
)

@Serializable
data class OfficialTopic(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("subjectName") val subjectName: String,
)

/** "Tambahkan Latihan Gotest ke minggu ini?" (7.14): [task] is sent as it is to Tambah Tugas. */
@Serializable
data class GotestSuggestion(
    @SerialName("topicId") val topicId: Long,
    @SerialName("topicName") val topicName: String,
    @SerialName("text") val text: String,
    @SerialName("task") val task: TaskBody,
)

/** K-RB9: the sentence and two ways on when Gotest has no questions for a topic, and the questions per topic. */
@Serializable
data class GotestFallback(
    @SerialName("message") val message: String = "",
    @SerialName("choices") val choices: List<FallbackChoice> = emptyList(),
    /** Official topic id (as text) to the Gotest questions it has. */
    @SerialName("questionCounts") val questionCounts: Map<String, Int> = emptyMap(),
)

@Serializable
data class FallbackChoice(
    @SerialName("type") val type: String,
    @SerialName("label") val label: String,
)

@Serializable
data class PlanRecipient(
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    @SerialName("isPrimary") val isPrimary: Boolean = false,
)

/** A Latihan a task gives as it is: one of the Bank Soal Mitra ([own]), or a package chosen in Temukan Soal. */
@Serializable
data class PickedPackage(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("questionCount") val questionCount: Int = 0,
    @SerialName("source") val source: PackageSourceLabel? = null,
    @SerialName("own") val own: Boolean = false,
    /** A Premium package in a Mitra that is not Mitra Plus: students cannot work it. */
    @SerialName("planLocked") val planLocked: Boolean = false,
)

/** The label sumber of a package (PackageSource): "Gotest" or "Komunitas", with its byline; empty for an own one. */
@Serializable
data class PackageSourceLabel(
    @SerialName("label") val label: String = "",
    @SerialName("byline") val byline: String? = null,
    @SerialName("ai") val ai: Boolean = false,
)
