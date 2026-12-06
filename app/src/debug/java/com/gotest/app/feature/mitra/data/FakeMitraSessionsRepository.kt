package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MitraSessionsRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.OwnTryout
import com.gotest.app.feature.mitra.domain.PackageDraftRow
import com.gotest.app.feature.mitra.domain.PickStudent
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.SectionAverage
import com.gotest.app.feature.mitra.domain.SessionBody
import com.gotest.app.feature.mitra.domain.SessionDetailPage
import com.gotest.app.feature.mitra.domain.SessionInfo
import com.gotest.app.feature.mitra.domain.SessionPackage
import com.gotest.app.feature.mitra.domain.SessionParticipant
import com.gotest.app.feature.mitra.domain.SessionRow
import com.gotest.app.feature.mitra.domain.SessionState
import com.gotest.app.feature.mitra.domain.SessionSummary
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.domain.SourceLabel
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Try Out sekolah (debug builds only), with the web's sentences. SMA Nusantara has Beranda's two sessions
 * (501 running, 502 scheduled) and one closed with results; Bimbel Prestasi's plan does not let it schedule.
 */
@Singleton
class FakeMitraSessionsRepository
    @Inject
    constructor(
        private val people: FakeMitraPeopleStore,
    ) : MitraSessionsRepository {
        private val sessions: MutableMap<Long, FakeSession> =
            listOf(
                FakeSession(RUNNING_ID, "Try Out UTBK Gelombang 2", PACKAGE_UTBK, -1, SessionState.RUNNING),
                FakeSession(SCHEDULED_ID, "Try Out TKA Matematika", PACKAGE_TKA, DAYS_AHEAD, SessionState.SCHEDULED),
                FakeSession(CLOSED_ID, "Try Out UTBK Gelombang 1", PACKAGE_UTBK, -DAYS_AGO, SessionState.CLOSED),
            ).associateBy { it.id }.toMutableMap()

        override suspend fun sessions(code: String): Result<SessionsPage> {
            simulateLatency()
            val open = code != FakeMitraPortalRepository.TEACHER_CODE
            return Result.success(
                SessionsPage(
                    organization = people.organization(code),
                    sessions = sessions.values.sortedByDescending { it.startsAt }.map { it.row() },
                    packages = packages(),
                    bankOpen = code == FakeMitraPortalRepository.MANAGER_CODE,
                    drafts = listOf(PackageDraftRow(OWN_DRAFT, "Try Out Kimia Bab 3", 12)),
                    ownPackages = listOf(OwnTryout(OWN_PACKAGE, OWN_NAME, OWN_COUNT, 2, OWN_MINUTES, canManage = true)),
                    students = students(code),
                    classes = classes(code),
                    canCreate = open,
                ),
            )
        }

        override suspend fun session(
            code: String,
            sessionId: Long,
        ): Result<SessionDetailPage> {
            simulateLatency()
            val session = sessions[sessionId] ?: return notFound()
            val scheduled = session.state == SessionState.SCHEDULED
            val rows = participants(code, session)
            val finished = rows.filter { it.status == SessionParticipant.FINISHED }
            return Result.success(
                SessionDetailPage(
                    organization = people.organization(code),
                    session = session.info(),
                    summary =
                        SessionSummary(
                            participants = rows.size,
                            notStarted = rows.count { it.status == SessionParticipant.NOT_STARTED },
                            running = rows.count { it.status == SessionParticipant.RUNNING },
                            finished = finished.size,
                            averageScore = finished.mapNotNull { it.score }.average().takeIf { finished.isNotEmpty() },
                            highestScore = finished.mapNotNull { it.score }.maxOrNull(),
                        ),
                    participants = rows,
                    sections = if (session.state == SessionState.CLOSED) SECTIONS else emptyList(),
                    students = if (scheduled) students(code) else emptyList(),
                    classes = if (scheduled) classes(code) else emptyList(),
                    refreshedAt = Instant.now().toString(),
                ),
            )
        }

        override suspend fun createSession(
            code: String,
            body: SessionBody,
        ): Result<CreatedReply> {
            simulateLatency()
            val start = wib(body.startTime)?.takeIf { it.isAfter(Instant.now()) }
            val end = wib(body.endTime)
            val refusal: Result<CreatedReply>? =
                when {
                    body.title.isBlank() -> refused("title", "Isi nama Try Out.")
                    body.packageId == null -> refused("package_id", "Pilih paket Try Out.")
                    start == null -> refused("start_time", "Waktu mulai harus di masa depan.")
                    end?.isAfter(start) != true -> refused("end_time", "Waktu selesai harus setelah waktu mulai.")
                    body.participants.isEmpty() -> refused("participants", "Pilih minimal satu siswa.")
                    else -> null
                }
            if (refusal != null || start == null || end == null) return refusal ?: notFound()
            val id = people.nextId()
            val pack = packages().firstOrNull { it.id == body.packageId }?.name ?: PACKAGE_UTBK
            sessions[id] = FakeSession(id, body.title, pack, 0, SessionState.SCHEDULED, start, end, body.participants)
            return Result.success(CreatedReply(null, id))
        }

        override suspend fun updateParticipants(
            code: String,
            sessionId: Long,
            participants: List<Long>,
        ): Result<ActionReply> {
            simulateLatency()
            val session = sessions[sessionId] ?: return notFound()
            if (participants.isEmpty()) return refused("participants", "Pilih minimal satu siswa.")
            sessions[sessionId] = session.copy(participants = participants)
            return Result.success(ActionReply(null))
        }

        override suspend fun cancelSession(
            code: String,
            sessionId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val session = sessions[sessionId] ?: return notFound()
            if (session.state != SessionState.SCHEDULED) {
                return refused("session", "Try Out yang sudah dimulai tidak bisa dibatalkan.")
            }
            sessions[sessionId] = session.copy(state = SessionState.CANCELLED)
            return Result.success(ActionReply(null))
        }

        override suspend fun exportSession(
            code: String,
            sessionId: Long,
        ): Result<PortalFile> {
            simulateLatency()
            val session = sessions[sessionId] ?: return notFound()
            val lines =
                listOf("Nama,Status,Skor") +
                    participants(code, session).map { "${it.name},${it.status},${it.score ?: ""}" }
            val file = PortalFile(lines.joinToString("\n").toByteArray(), "hasil-${session.id}.csv", MIME_CSV)
            return Result.success(file)
        }

        private fun packages() =
            listOf(
                SessionPackage(OWN_PACKAGE, OWN_NAME, OWN_MINUTES, own = true),
                SessionPackage(GOTEST_UTBK, PACKAGE_UTBK, UTBK_MINUTES, source = SourceLabel("Tim Ahli Gotest")),
                SessionPackage(GOTEST_TKA, PACKAGE_TKA, TKA_MINUTES, source = SourceLabel("Tim Ahli Gotest")),
                SessionPackage(
                    COMMUNITY_TRYOUT,
                    "Try Out Biologi Sel",
                    COMMUNITY_MINUTES,
                    source = SourceLabel(SourceLabel.COMMUNITY, "oleh Bimbel Cerdas"),
                ),
            )

        private fun classes(code: String) = people.classes[code].orEmpty().map { NamedOption(it.id, it.name) }

        private fun students(code: String): List<PickStudent> {
            val classes = people.classes[code].orEmpty()
            return people.people(code).map { person ->
                val ids = classes.filter { person.id in it.studentIds }.map { it.id }
                PickStudent(person.id, person.name, person.email, ids)
            }
        }

        /** Everyone of the Mitra takes part; in a closed session they all finished, in a running one some did. */
        private fun participants(
            code: String,
            session: FakeSession,
        ): List<SessionParticipant> {
            val chosen = people.people(code).filter { session.participants == null || it.id in session.participants }
            return chosen.mapIndexed { index, person ->
                val status =
                    when (session.state) {
                        SessionState.CLOSED -> SessionParticipant.FINISHED
                        SessionState.RUNNING -> RUNNING_STATUSES[index % RUNNING_STATUSES.size]
                        else -> SessionParticipant.NOT_STARTED
                    }
                val done = status == SessionParticipant.FINISHED
                SessionParticipant(
                    userId = person.id,
                    name = person.name,
                    email = person.email,
                    status = status,
                    score = (BASE_SCORE - index * SCORE_STEP).takeIf { done },
                    correct = (BASE_CORRECT - index).takeIf { done },
                    wrong = (index + 2).takeIf { done },
                    empty = 1.takeIf { done },
                    durationUsed = (DURATION - index * MINUTE).takeIf { done },
                    rank = (index + 1).takeIf { done },
                )
            }
        }

        private fun wib(value: String): Instant? =
            try {
                LocalDateTime.parse(value, INPUT).atZone(ZoneId.of("Asia/Jakarta")).toInstant()
            } catch (_: DateTimeParseException) {
                null
            }

        companion object {
            const val RUNNING_ID = 501L
            const val SCHEDULED_ID = 502L
            const val CLOSED_ID = 503L
            private const val OWN_PACKAGE = 951L
            private const val OWN_DRAFT = 952L
            private const val OWN_NAME = "Try Out Fisika Kelas 11"
            private const val OWN_COUNT = 30
            private const val OWN_MINUTES = 60
            private const val GOTEST_UTBK = 911L
            private const val GOTEST_TKA = 912L
            private const val COMMUNITY_TRYOUT = 913L
            private const val UTBK_MINUTES = 195
            private const val TKA_MINUTES = 120
            private const val COMMUNITY_MINUTES = 90
            private const val DAYS_AHEAD = 3L
            private const val DAYS_AGO = 10L
            private const val BASE_SCORE = 712.5
            private const val SCORE_STEP = 41.3
            private const val BASE_CORRECT = 120
            private const val DURATION = 11_400
            private const val MINUTE = 60
            private const val PACKAGE_UTBK = "Try Out UTBK-SNBT Lengkap"
            private const val PACKAGE_TKA = "Try Out TKA Matematika SMA"
            private val INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            private val RUNNING_STATUSES =
                listOf(SessionParticipant.FINISHED, SessionParticipant.RUNNING, SessionParticipant.NOT_STARTED)
            private val SECTIONS =
                listOf(
                    SectionAverage("Penalaran Umum", 18.4, total = 30, averageScore = 612.0, maxScore = 1000.0),
                    SectionAverage("Literasi Bahasa Indonesia", averageCorrect = 20.1, total = 30),
                )
        }
    }

/** One debug session; [participants] null = every student of the Mitra. */
data class FakeSession(
    val id: Long,
    val title: String,
    val packageName: String,
    val daysFromNow: Long,
    val state: String,
    val startsAt: Instant = Instant.now().plus(daysFromNow, ChronoUnit.DAYS),
    val endsAt: Instant = startsAt.plus(2, ChronoUnit.DAYS),
    val participants: List<Long>? = null,
) {
    fun row(): SessionRow =
        SessionRow(
            id = id,
            title = title,
            packageName = packageName,
            state = state,
            startsAt = startsAt.toString(),
            endsAt = endsAt.toString(),
            participantsCount = participants?.size ?: DEFAULT_COUNT,
            finishedCount = if (state == SessionState.CLOSED) participants?.size ?: DEFAULT_COUNT else 0,
        )

    fun info(): SessionInfo =
        SessionInfo(id, title, packageName, state, startsAt.toString(), endsAt.toString(), canManage = true)

    private companion object {
        const val DEFAULT_COUNT = 5
    }
}
