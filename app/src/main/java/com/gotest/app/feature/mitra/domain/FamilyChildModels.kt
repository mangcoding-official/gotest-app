package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * One child on a keluarga's Beranda, `children[]` of `GET /mitra/{code}` (T-060 BE-1, T-108 / DEC-194). Every field
 * added by T-108 is optional, so a server without them still reads: the card then shows what it has.
 */

@Serializable
data class FamilyChildRow(
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    @SerialName("educationLevel") val educationLevel: String? = null,
    @SerialName("educationLevelLabel") val educationLevelLabel: String? = null,
    @SerialName("lastAttempt") val lastAttempt: ChildLastAttempt? = null,
    @SerialName("openPracticeCount") val openPracticeCount: Int = 0,
    /** The main Rencana Belajar plan in short; null without one. */
    @SerialName("plan") val plan: ChildPlan? = null,
    /** Days (WIB) of the last 7 with practice; null from a server before T-108. */
    @SerialName("activeDays7") val activeDays7: Int? = null,
    @SerialName("lastActiveAt") val lastActiveAt: String? = null,
    /** Per pelajaran in the last 30 days; sent only for a child without a plan. */
    @SerialName("weakestSubject") val weakestSubject: ChildSubject? = null,
    @SerialName("strongestSubject") val strongestSubject: ChildSubject? = null,
) {
    /** When the child last practiced; a server before T-108 only knows the last attempt. */
    val lastSeenAt: String? get() = lastActiveAt ?: lastAttempt?.submittedAt

    val practiced: Boolean get() = lastSeenAt != null

    /** The card offers "Beri latihan pertama": no plan yet and never practised (web childGivesPractice, 2320dfce). */
    val needsFirstPractice: Boolean get() = plan == null && !practiced

    val subjects: List<ChildSubject> get() = listOfNotNull(weakestSubject, strongestSubject)
}

@Serializable
data class ChildLastAttempt(
    @SerialName("practiceName") val practiceName: String,
    @SerialName("score") val score: Double = 0.0,
    @SerialName("scale") val scale: Double? = null,
    @SerialName("submittedAt") val submittedAt: String? = null,
    /** Null from a server before T-108: the "benar · salah · kosong" line is left out. */
    @SerialName("correct") val correct: Int? = null,
    @SerialName("wrong") val wrong: Int? = null,
    @SerialName("empty") val empty: Int? = null,
)

@Serializable
data class ChildPlan(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("examTarget") val examTarget: String? = null,
    /** Y-m-d. */
    @SerialName("examDate") val examDate: String,
    @SerialName("daysLeft") val daysLeft: Int = 0,
    @SerialName("percentDone") val percentDone: Double? = null,
    /** `on_track`, `slipping`, `behind`, `nothing_due`, `upcoming`. */
    @SerialName("weekStatus") val weekStatus: String = "nothing_due",
    @SerialName("weekDone") val weekDone: Int = 0,
    @SerialName("weekCounted") val weekCounted: Int = 0,
    /** At most two red topics, then one green. */
    @SerialName("topics") val topics: List<ChildTopic> = emptyList(),
    @SerialName("suggestionTopic") val suggestionTopic: ChildTopicRef? = null,
)

@Serializable
data class ChildTopic(
    @SerialName("key") val key: String,
    @SerialName("name") val name: String,
    /** `red`, `yellow`, `green`, or `gray`. */
    @SerialName("color") val color: String = "gray",
)

@Serializable
data class ChildTopicRef(
    @SerialName("key") val key: String,
    @SerialName("name") val name: String,
)

@Serializable
data class ChildSubject(
    @SerialName("name") val name: String,
    @SerialName("percent") val percent: Double,
    @SerialName("total") val total: Int = 0,
)

/**
 * A child's kabar on the keluarga Anak page, `students[].stats` of `GET /mitra/{code}/siswa` (uji ruang keluarga
 * putaran 2): the same numbers as the Beranda card. Null for other kinds of Mitra and from a server without it.
 */
@Serializable
data class ChildStats(
    @SerialName("activeDays7") val activeDays7: Int = 0,
    @SerialName("lastAttempt") val lastAttempt: ChildLastAttempt? = null,
    @SerialName("weakestSubject") val weakestSubject: ChildSubject? = null,
    @SerialName("strongestSubject") val strongestSubject: ChildSubject? = null,
)
