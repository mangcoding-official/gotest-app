package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Try Out sekolah of the portal (API H4, T-036; T-058 A4-3): `GET simulasi` and `GET simulasi/{session}` as
 * SessionPortal builds the props of Mitra/Sessions/Index and Show, with `canCreate` and `planEnded`
 * (PlanFeatures::createProps).
 */

@Serializable
data class SessionsPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("sessions") val sessions: List<SessionRow> = emptyList(),
    /** What Jadwalkan Try Out offers: the Mitra's own Try Outs first ([SessionPackage.own]), then Gotest's. */
    @SerialName("packages") val packages: List<SessionPackage> = emptyList(),
    /** The Bank Soal is open: "Susun Try Out Sendiri" (on gotest.id). */
    @SerialName("bankOpen") val bankOpen: Boolean = false,
    @SerialName("drafts") val drafts: List<PackageDraftRow> = emptyList(),
    @SerialName("ownPackages") val ownPackages: List<OwnTryout> = emptyList(),
    @SerialName("students") val students: List<PickStudent> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    /** A new Try Out may be scheduled (the plan runs and includes Try Out). */
    @SerialName("canCreate") val canCreate: Boolean = false,
    /** Closed because the plan ended; otherwise the Mitra has no plan yet. */
    @SerialName("planEnded") val planEnded: Boolean = false,
)

@Serializable
data class SessionRow(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("packageName") val packageName: String? = null,
    /** [SessionState]. */
    @SerialName("state") val state: String,
    @SerialName("startsAt") val startsAt: String,
    @SerialName("endsAt") val endsAt: String,
    @SerialName("participantsCount") val participantsCount: Int = 0,
    @SerialName("finishedCount") val finishedCount: Int = 0,
)

object SessionState {
    const val SCHEDULED = "scheduled"
    const val RUNNING = "running"
    const val CLOSED = "closed"
    const val CANCELLED = "cancelled"
    const val DRAFT = "draft"
}

@Serializable
data class SessionPackage(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("durationMinutes") val durationMinutes: Int = 0,
    @SerialName("own") val own: Boolean = false,
    @SerialName("source") val source: SourceLabel? = null,
) {
    val community: Boolean get() = !own && source?.label == SourceLabel.COMMUNITY
}

/** Label sumber of a package (PackageSource): "Tim Ahli Gotest", or "Komunitas" with "oleh {Mitra}". */
@Serializable
data class SourceLabel(
    @SerialName("label") val label: String,
    @SerialName("byline") val byline: String? = null,
    @SerialName("ai") val ai: Boolean = false,
) {
    companion object {
        const val COMMUNITY = "Komunitas"
    }
}

/** A draft of a package built from the Bank Soal (MitraPackages::draftRows), continued in the builder. */
@Serializable
data class PackageDraftRow(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("questionCount") val questionCount: Int = 0,
    @SerialName("updatedAt") val updatedAt: String? = null,
)

/** A Try Out this Mitra built from its Bank Soal (F6-3), built and shared in the app's builder (T-059). */
@Serializable
data class OwnTryout(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("questionCount") val questionCount: Int = 0,
    @SerialName("sections") val sections: Int = 0,
    @SerialName("durationMinutes") val durationMinutes: Int = 0,
    /** Worked or scheduled: its questions no longer change, Buat Salinan instead of Ubah. */
    @SerialName("frozen") val frozen: Boolean = false,
    @SerialName("canManage") val canManage: Boolean = false,
    @SerialName("community") val community: CommunityState? = null,
    /** "Dipakai 312 orang" once shared to the community. */
    @SerialName("people") val people: Int? = null,
    @SerialName("hasStats") val hasStats: Boolean = false,
)

/** A student to pick, by account id, with their classes so a class is picked at once (DEC-089). */
@Serializable
data class PickStudent(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("email") val email: String = "",
    @SerialName("classIds") val classIds: List<Long> = emptyList(),
)

@Serializable
data class SessionDetailPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("session") val session: SessionInfo,
    @SerialName("summary") val summary: SessionSummary = SessionSummary(),
    /** Ranked as the web (DEC-034); a pengajar sees the students of their classes only. */
    @SerialName("participants") val participants: List<SessionParticipant> = emptyList(),
    /** Averages per subtes, once the session is closed. */
    @SerialName("sections") val sections: List<SectionAverage> = emptyList(),
    /** Filled only while scheduled and [SessionInfo.canManage]: Ubah Peserta. */
    @SerialName("students") val students: List<PickStudent> = emptyList(),
    @SerialName("classes") val classes: List<NamedOption> = emptyList(),
    @SerialName("refreshedAt") val refreshedAt: String? = null,
)

@Serializable
data class SessionInfo(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("packageName") val packageName: String? = null,
    @SerialName("state") val state: String,
    @SerialName("startsAt") val startsAt: String,
    @SerialName("endsAt") val endsAt: String,
    /** The pengelola, or the pengajar who made it: Ubah Peserta and Batalkan. */
    @SerialName("canManage") val canManage: Boolean = false,
)

@Serializable
data class SessionSummary(
    @SerialName("participants") val participants: Int = 0,
    @SerialName("notStarted") val notStarted: Int = 0,
    @SerialName("running") val running: Int = 0,
    @SerialName("finished") val finished: Int = 0,
    @SerialName("averageScore") val averageScore: Double? = null,
    @SerialName("highestScore") val highestScore: Double? = null,
)

@Serializable
data class SessionParticipant(
    @SerialName("userId") val userId: Long,
    @SerialName("name") val name: String,
    /** Null for a deleted account. */
    @SerialName("email") val email: String? = null,
    /** `not_started`, `running`, `finished`. */
    @SerialName("status") val status: String,
    @SerialName("score") val score: Double? = null,
    @SerialName("correct") val correct: Int? = null,
    @SerialName("wrong") val wrong: Int? = null,
    @SerialName("empty") val empty: Int? = null,
    /** Seconds. */
    @SerialName("durationUsed") val durationUsed: Int? = null,
    /** Taken out of the ranking by the Gotest team (DEC-092). */
    @SerialName("disqualified") val disqualified: Boolean = false,
    @SerialName("rank") val rank: Int? = null,
) {
    companion object {
        const val NOT_STARTED = "not_started"
        const val RUNNING = "running"
        const val FINISHED = "finished"
    }
}

@Serializable
data class SectionAverage(
    @SerialName("name") val name: String,
    @SerialName("averageCorrect") val averageCorrect: Double = 0.0,
    @SerialName("total") val total: Int = 0,
    @SerialName("averageScore") val averageScore: Double? = null,
    @SerialName("maxScore") val maxScore: Double? = null,
)

/** `POST simulasi`: the times as typed in WIB (`Y-m-d H:i`), participants by account id. */
@Serializable
data class SessionBody(
    @SerialName("title") val title: String,
    @SerialName("package_id") val packageId: Long? = null,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    @SerialName("participants") val participants: List<Long>,
)

/** `PUT simulasi/{session}/peserta`. */
@Serializable
data class ParticipantsBody(
    @SerialName("participants") val participants: List<Long>,
)

/** Jadwalkan Try Out as typed: the times are `Y-m-d H:i` in WIB, empty until picked. */
data class SessionDraft(
    val title: String = "",
    val packageId: Long? = null,
    val startTime: String = "",
    val endTime: String = "",
    val participants: Set<Long> = emptySet(),
) {
    fun body(): SessionBody =
        SessionBody(
            title = title.trim(),
            packageId = packageId,
            startTime = startTime,
            endTime = endTime,
            participants = participants.toList(),
        )

    companion object {
        /** Every student chosen, as the web's form starts; [packageId] from Temukan Soal or Jadwalkan of a row. */
        fun of(
            page: SessionsPage,
            packageId: Long?,
        ): SessionDraft {
            val chosen = packageId?.takeIf { id -> page.packages.any { it.id == id } }
            return SessionDraft(
                packageId = chosen ?: page.packages.firstOrNull()?.id,
                participants = page.students.map { it.id }.toSet(),
            )
        }
    }
}
