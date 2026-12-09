package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Susun paket (T-059, web Mitra/Packages/Build): a Latihan "Pilih soal sendiri" or a Try Out built from the Bank Soal
 * with Gotest questions drawn per topic; Bagikan ke Komunitas and Statistik pembuat of a package.
 */

/** `GET paket/susun` and `GET paket/{p}/susun`. */
@Serializable
data class BuilderPage(
    @SerialName("organization") val organization: MitraRef,
    /** `practice` or `tryout`. */
    @SerialName("mode") val mode: String = MODE_PRACTICE,
    @SerialName("package") val pack: BuilderPackage? = null,
    /** "Masukkan ke paket…" from the Bank Soal: the questions a new package starts with. */
    @SerialName("preselected") val preselected: List<PickRow> = emptyList(),
    /** Worked by students: read only, Buat Salinan to change it. */
    @SerialName("frozen") val frozen: Boolean = false,
    @SerialName("max") val max: Int = 0,
    @SerialName("gotest") val gotest: List<PracticeCategory> = emptyList(),
    @SerialName("freeOnly") val freeOnly: Boolean = false,
    @SerialName("topics") val topics: List<TopicPath> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    @SerialName("targetClassIds") val targetClassIds: List<Long> = emptyList(),
    /** 2: open at the Soal step (back from "Tulis soal baru"). */
    @SerialName("startStep") val startStep: Int? = null,
) {
    val tryout: Boolean get() = mode == MODE_TRYOUT

    companion object {
        const val MODE_PRACTICE = "practice"
        const val MODE_TRYOUT = "tryout"
    }
}

@Serializable
data class BuilderPackage(
    @SerialName("id") val id: Long,
    @SerialName("status") val status: String = "draft",
    @SerialName("name") val name: String = "",
    @SerialName("description") val description: String? = null,
    @SerialName("timer_mode") val timerMode: String = PracticeTimer.NONE,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    @SerialName("per_question_seconds") val perQuestionSeconds: Int? = null,
    @SerialName("allow_retry") val allowRetry: Boolean = true,
    @SerialName("category_id") val categoryId: Long? = null,
    @SerialName("sections") val sections: List<BuilderSection> = emptyList(),
) {
    val published: Boolean get() = status == "published"
}

/** A section of a Try Out, or the one part of a Latihan; [questions] are the rows of the Bank Soal. */
@Serializable
data class BuilderSection(
    @SerialName("title") val title: String? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    @SerialName("questions") val questions: List<PickRow> = emptyList(),
    @SerialName("draws") val draws: List<Draw> = emptyList(),
)

/** Gotest questions drawn at random per subject, topic, and level (K-4). */
@Serializable
data class Draw(
    @SerialName("subject_id") val subjectId: Long,
    @SerialName("topic_id") val topicId: Long? = null,
    @SerialName("difficulty_level") val difficultyLevel: String? = null,
    @SerialName("question_count") val questionCount: Int,
)

/** The body of `POST paket` and `PUT paket/{p}` (web `payload()`). */
@Serializable
data class PackageBody(
    @SerialName("mode") val mode: String,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String,
    @SerialName("timer_mode") val timerMode: String,
    @SerialName("duration_minutes") val durationMinutes: Int?,
    @SerialName("per_question_seconds") val perQuestionSeconds: Int?,
    @SerialName("allow_retry") val allowRetry: Boolean,
    @SerialName("category_id") val categoryId: Long?,
    @SerialName("sections") val sections: List<SectionBody>,
)

@Serializable
data class SectionBody(
    @SerialName("title") val title: String?,
    @SerialName("duration_minutes") val durationMinutes: Int?,
    @SerialName("questions") val questions: List<Long>,
    @SerialName("draws") val draws: List<Draw>,
)

/** `POST paket/{p}/terbitkan`: a Latihan's classes. */
@Serializable
data class PublishBody(
    @SerialName("class_ids") val classIds: List<Long>,
)

/** `POST paket/{p}/terbitkan`: Latihan opens `latihan/{id}`, a Try Out is scheduled next. */
@Serializable
data class PublishReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("id") val id: Long,
    @SerialName("mode") val mode: String = BuilderPage.MODE_PRACTICE,
) : PortalReply

/** `POST paket/{p}/soal` ("Masukkan ke paket…"). */
@Serializable
data class AddQuestionsBody(
    @SerialName("ids") val ids: List<Long>,
    @SerialName("section") val section: Int = 0,
)

/** The sharing state of a package (CommunitySharing::statusFor). */
@Serializable
data class CommunityState(
    /** `pending`, `new_version`, `approved`, `rejected`, or null when never shared. */
    @SerialName("state") val state: String? = null,
    @SerialName("live") val live: Boolean = false,
    @SerialName("reason") val reason: String? = null,
    @SerialName("canShare") val canShare: Boolean = false,
    @SerialName("canWithdraw") val canWithdraw: Boolean = false,
) {
    companion object {
        const val PENDING = "pending"
        const val NEW_VERSION = "new_version"
        const val APPROVED = "approved"
        const val REJECTED = "rejected"
    }
}

/** `GET paket/{p}/komunitas`: what the dialog shows before sending. */
@Serializable
data class CommunityCheck(
    @SerialName("questionCount") val questionCount: Int = 0,
    @SerialName("gotestCount") val gotestCount: Int = 0,
    @SerialName("missing") val missing: List<MissingExplanation> = emptyList(),
    @SerialName("categories") val categories: List<CommunityCategory> = emptyList(),
    @SerialName("defaults") val defaults: CommunityDefaults = CommunityDefaults(),
)

@Serializable
data class MissingExplanation(
    @SerialName("id") val id: Long,
    @SerialName("prompt") val prompt: String = "",
)

@Serializable
data class CommunityCategory(
    @SerialName("value") val value: String,
    @SerialName("label") val label: String,
)

@Serializable
data class CommunityDefaults(
    @SerialName("categoryId") val categoryId: Long? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("showPartnerName") val showPartnerName: Boolean = true,
)

/** `POST paket/{p}/komunitas`. */
@Serializable
data class CommunityBody(
    @SerialName("category_id") val categoryId: Long?,
    @SerialName("description") val description: String,
    @SerialName("show_partner_name") val showPartnerName: Boolean,
    @SerialName("declaration") val declaration: Boolean,
)

/** `GET paket/{p}/statistik` (CreatorStats::forPackage), also `stats` of a built Latihan. */
@Serializable
data class CreatorStats(
    @SerialName("community") val community: StatsSummary = StatsSummary(),
    @SerialName("own") val own: StatsSummary = StatsSummary(),
    @SerialName("questions") val questions: List<StatsQuestion> = emptyList(),
) {
    val empty: Boolean get() = community.attempts == 0 && own.attempts == 0 && questions.isEmpty()
}

@Serializable
data class StatsSummary(
    @SerialName("people") val people: Int = 0,
    @SerialName("attempts") val attempts: Int = 0,
    @SerialName("average") val average: Double? = null,
)

@Serializable
data class StatsQuestion(
    @SerialName("questionId") val questionId: Long,
    @SerialName("prompt") val prompt: String = "",
    @SerialName("answered") val answered: Int = 0,
    @SerialName("correctRate") val correctRate: Double = 0.0,
    @SerialName("emptyRate") val emptyRate: Double = 0.0,
    @SerialName("needsReview") val needsReview: Boolean = false,
)
