package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.AnswerItem
import com.gotest.app.feature.mitra.domain.AttemptAction
import com.gotest.app.feature.mitra.domain.AttemptEvent
import com.gotest.app.feature.mitra.domain.AttemptInfo
import com.gotest.app.feature.mitra.domain.AttemptSchedule
import com.gotest.app.feature.mitra.domain.CorrectionBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.ExamAttemptPage
import com.gotest.app.feature.mitra.domain.ExamAttemptStatus
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.ExamRecapPage
import com.gotest.app.feature.mitra.domain.ExamScheduleBody
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ExamSubmitReason
import com.gotest.app.feature.mitra.domain.ExamTargets
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PortalFile
import com.gotest.app.feature.mitra.domain.RecapManage
import com.gotest.app.feature.mitra.domain.RecapQuestion
import com.gotest.app.feature.mitra.domain.RecapSchedule
import com.gotest.app.feature.mitra.domain.RecapStudent
import com.gotest.app.feature.mitra.domain.RecapSummary
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import com.gotest.app.feature.mitra.domain.TopAnswer
import com.gotest.app.feature.mitra.domain.asObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Ujian schedules (debug builds only), with the web's sentences: the running schedule has one student who
 * handed in, one still working, and one not started; the closed one has everyone handed in, its grades not shown.
 */
@Singleton
class FakeMitraExamSchedulesRepository
    @Inject
    constructor(
        private val store: FakeMitraExamStore,
    ) : MitraExamSchedulesRepository {
        /** Kumpulkan and Buka kembali per attempt id: true = handed in by the teacher. */
        private val forced = mutableMapOf<Long, Boolean>()

        /** Koreksi poin per attempt and item: points and note. */
        private val corrections = mutableMapOf<Pair<Long, Long>, Pair<Double, String?>>()

        override suspend fun createSchedule(
            code: String,
            paperId: Long,
            body: ExamScheduleBody,
        ): Result<CreatedReply> {
            simulateLatency()
            val paper = store.papers[paperId] ?: return notFound()
            if (!store.open(code)) return refused("opensAt", store.refusal(code).orEmpty())
            if (paper.questions.isEmpty()) return refused("opensAt", "Tambahkan soal dulu sebelum membuat jadwal.")
            val schedule = validated(people().nextId(), body).getOrElse { return Result.failure(it) }
            paper.schedules += schedule
            return Result.success(CreatedReply(null, schedule.id))
        }

        override suspend fun updateSchedule(
            code: String,
            target: ScheduleRef,
            body: ExamScheduleBody,
        ): Result<ActionReply> {
            simulateLatency()
            val (paper, schedule) = find(target) ?: return notFound()
            val next = validated(schedule.id, body).getOrElse { return Result.failure(it) }
            val kept =
                if (schedule.hasAttempts) {
                    next.copy(opensAt = schedule.opensAt, closesAt = schedule.closesAt, hasAttempts = true)
                } else {
                    next
                }
            paper.schedules[paper.schedules.indexOf(schedule)] = kept
            return Result.success(ActionReply(null))
        }

        override suspend fun scheduleAction(
            code: String,
            target: ScheduleRef,
            action: ScheduleAction,
        ): Result<ActionReply> {
            simulateLatency()
            val (paper, schedule) = find(target) ?: return notFound()
            val index = paper.schedules.indexOf(schedule)
            val now = Instant.now()
            when (action) {
                ScheduleAction.Delete -> {
                    if (schedule.hasAttempts) {
                        return refused("schedule", "Jadwal yang sudah dikerjakan tidak bisa dihapus.")
                    }
                    paper.schedules.removeAt(index)
                }

                ScheduleAction.OpenNow -> {
                    if (schedule.state() != ExamScheduleState.SCHEDULED) {
                        return refused("schedule", "Jadwal ini sudah dibuka.")
                    }
                    paper.schedules[index] = schedule.copy(opensAt = now)
                }

                ScheduleAction.Close -> {
                    if (schedule.state() == ExamScheduleState.CLOSED) {
                        return refused("schedule", "Jadwal ini sudah ditutup.")
                    }
                    paper.schedules[index] = schedule.copy(closedAt = now)
                }

                ScheduleAction.Release -> {
                    if (schedule.state() != ExamScheduleState.CLOSED) {
                        return refused("schedule", "Nilai bisa ditampilkan setelah jadwal ditutup.")
                    }
                    paper.schedules[index] = schedule.copy(released = true)
                }
            }
            return Result.success(ActionReply(null))
        }

        override suspend fun extend(
            code: String,
            target: ScheduleRef,
            closesAt: String,
        ): Result<ActionReply> {
            simulateLatency()
            val (paper, schedule) = find(target) ?: return notFound()
            val time = wib(closesAt) ?: return refused("closesAt", "Isi jam tutup yang baru.")
            if (!time.isAfter(schedule.closesAt)) {
                return refused("closesAt", "Jam tutup baru harus setelah jam tutup sekarang.")
            }
            paper.schedules[paper.schedules.indexOf(schedule)] = schedule.copy(closesAt = time)
            return Result.success(ActionReply(null))
        }

        override suspend fun recap(
            code: String,
            target: ScheduleRef,
        ): Result<ExamRecapPage> {
            simulateLatency()
            val (paper, schedule) = find(target) ?: return notFound()
            val students = students(code, target)
            val grades = students.mapNotNull { it.grade }
            val closed = schedule.state() == ExamScheduleState.CLOSED
            return Result.success(
                ExamRecapPage(
                    organization = people().organization(code),
                    schedule =
                        RecapSchedule(
                            id = schedule.id,
                            assessmentId = paper.id,
                            title = paper.title,
                            opensAt = schedule.opensAt.toString(),
                            closesAt = schedule.effectiveClose.toString(),
                            durationMinutes = schedule.durationMinutes,
                            state = schedule.state(),
                            showAnswerKey = schedule.showAnswerKey,
                            resultsReleasedAt = Instant.now().toString().takeIf { schedule.released },
                        ),
                    summary =
                        RecapSummary(
                            participants = students.size,
                            notStarted = students.count { it.status == ExamAttemptStatus.NOT_STARTED },
                            inProgress = students.count { it.status == ExamAttemptStatus.IN_PROGRESS },
                            submitted = students.count { it.status == ExamAttemptStatus.SUBMITTED },
                            average = grades.average().takeIf { grades.isNotEmpty() },
                            highest = grades.maxOrNull(),
                            lowest = grades.minOrNull(),
                        ),
                    students = students,
                    questions = paper.questions.mapIndexed { index, question -> recapQuestion(index, question) },
                    canRelease = closed && !schedule.released,
                    provisional = !closed,
                    manage = RecapManage(true, FakeExamSchedule.input(schedule.closesAt)),
                ),
            )
        }

        override suspend fun exportRecap(
            code: String,
            target: ScheduleRef,
        ): Result<PortalFile> {
            simulateLatency()
            val (paper, schedule) = find(target) ?: return notFound()
            if (schedule.state() != ExamScheduleState.CLOSED) {
                return refused("schedule", "Rekap bisa diunduh setelah jadwal ditutup.")
            }
            val rows = students(code, target).map { "${it.name},${it.status},${it.grade ?: ""}" }
            val lines = listOf("Nama,Status,Nilai") + rows
            return Result.success(PortalFile(lines.joinToString("\n").toByteArray(), "rekap-${paper.id}.csv", MIME_CSV))
        }

        override suspend fun attempt(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
        ): Result<ExamAttemptPage> {
            simulateLatency()
            val (paper, schedule) = find(target) ?: return notFound()
            val student = students(code, target).firstOrNull { it.attemptId == attemptId } ?: return notFound()
            val items =
                paper.questions.mapIndexed { index, question ->
                    val auto = if (index % 2 == 0) question.points else 0.0
                    val correction = corrections[attemptId to question.id]
                    AnswerItem(
                        id = question.id,
                        questionId = question.id,
                        number = index + 1,
                        type = question.type,
                        prompt = question.prompt,
                        content = question.content,
                        answerKey = question.answerKey,
                        points = question.points,
                        scoringMode = question.scoringMode,
                        answer = sampleAnswer(question.answerKey.asObject(), right = index % 2 == 0),
                        autoPoints = auto.takeIf { student.status == ExamAttemptStatus.SUBMITTED },
                        manualPoints = correction?.first,
                        note = correction?.second,
                        result = (if (auto > 0) "correct" else "wrong").takeIf { student.grade != null },
                    )
                }
            return Result.success(
                ExamAttemptPage(
                    organization = people().organization(code),
                    schedule = AttemptSchedule(schedule.id, paper.id, paper.title, schedule.state()),
                    attempt =
                        AttemptInfo(
                            id = attemptId,
                            name = student.name,
                            status = student.status,
                            submitReason = student.submitReason,
                            grade = student.grade,
                            scorePoints = items.mapNotNull { it.finalPoints }.sum().takeIf { student.grade != null },
                            maxPoints = paper.questions.sumOf { it.points },
                            startedAt = student.startedAt,
                            submittedAt = student.submittedAt,
                        ),
                    items = items,
                    events = if (student.violations > 0) listOf(violation(schedule)) else emptyList(),
                ),
            )
        }

        override suspend fun attemptAction(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
            action: AttemptAction,
        ): Result<ActionReply> {
            simulateLatency()
            find(target) ?: return notFound()
            forced[attemptId] = action == AttemptAction.Submit
            return Result.success(ActionReply(null))
        }

        override suspend fun correct(
            code: String,
            target: ScheduleRef,
            attemptId: Long,
            itemId: Long,
            body: CorrectionBody,
        ): Result<ActionReply> {
            simulateLatency()
            val (paper, _) = find(target) ?: return notFound()
            val question = paper.questions.firstOrNull { it.id == itemId } ?: return notFound()
            val text = (body.points as? JsonPrimitive)?.contentOrNull
            if (text == null) {
                corrections.remove(attemptId to itemId)
                return Result.success(ActionReply(null))
            }
            val points = text.toDoubleOrNull() ?: return refused("points", "Isi poin dengan angka.")
            if (points < 0 || points > question.points) {
                return refused("points", "Poin paling besar ${question.points}, sesuai poin soal ini.")
            }
            corrections[attemptId to itemId] = points to body.note
            return Result.success(ActionReply(null))
        }

        private fun people() = store.people

        private fun find(target: ScheduleRef): Pair<FakePaper, FakeExamSchedule>? {
            val paper = store.papers[target.paperId] ?: return null
            val schedule = paper.schedules.firstOrNull { it.id == target.scheduleId } ?: return null
            return paper to schedule
        }

        /** Running: handed in, working, not started in turn; closed: everyone handed in. */
        private fun students(
            code: String,
            target: ScheduleRef,
        ): List<RecapStudent> {
            val (_, schedule) = find(target) ?: return emptyList()
            val closed = schedule.state() == ExamScheduleState.CLOSED
            if (schedule.state() == ExamScheduleState.SCHEDULED) {
                return people().people(code).map { RecapStudent(userId = it.id, name = it.name, status = NOT_STARTED) }
            }
            return people().people(code).mapIndexed { index, person ->
                val attemptId = schedule.id * ATTEMPT_FACTOR + index
                val base = if (closed) ExamAttemptStatus.SUBMITTED else STATUSES[index % STATUSES.size]
                val status =
                    when (forced[attemptId]) {
                        true -> ExamAttemptStatus.SUBMITTED
                        false -> ExamAttemptStatus.IN_PROGRESS
                        null -> base
                    }
                val started = status != NOT_STARTED
                val submitted = status == ExamAttemptStatus.SUBMITTED
                RecapStudent(
                    attemptId = attemptId.takeIf { started },
                    userId = person.id,
                    name = person.name,
                    className = people().classes[code]?.firstOrNull { person.id in it.studentIds }?.name,
                    status = status,
                    submitReason = reason(forced[attemptId], index).takeIf { submitted },
                    grade = (BASE_GRADE - index * GRADE_STEP).takeIf { submitted },
                    violations = if (index == 0) 1 else 0,
                    startedAt =
                        schedule.opensAt
                            .plusSeconds(START_DELAY)
                            .toString()
                            .takeIf { started },
                    submittedAt =
                        schedule.opensAt
                            .plusSeconds(SUBMIT_DELAY)
                            .toString()
                            .takeIf { submitted },
                    lastActivityAt =
                        Instant.now().toString().takeIf {
                            status == ExamAttemptStatus.IN_PROGRESS
                        },
                )
            }
        }

        private fun recapQuestion(
            index: Int,
            question: ExamQuestion,
        ): RecapQuestion {
            val content = question.content.asObject()
            val options = (content["options"] as? JsonArray).orEmpty().mapNotNull { it.asObject()["id"] }
            val counts = options.associate { it.toString().trim('"') to JsonPrimitive(index + 1) }
            val distribution = JsonObject(mapOf("options" to JsonObject(counts)))
            return RecapQuestion(
                id = question.id,
                number = index + 1,
                type = question.type,
                points = question.points,
                correct = 2,
                wrong = 1,
                empty = 0,
                percentCorrect = PERCENT,
                distribution = distribution.takeIf { options.isNotEmpty() },
                topAnswers = if (options.isEmpty()) TOP_ANSWERS else emptyList(),
                answerKey = question.answerKey,
                content = question.content,
            )
        }

        /** The key itself as the right answer, or an empty one as the wrong answer. */
        private fun sampleAnswer(
            key: JsonObject,
            right: Boolean,
        ): JsonObject? {
            if (!right) return null
            return when {
                "correct" in key -> {
                    JsonObject(mapOf("selected" to checkNotNull(key["correct"])))
                }

                "accepted" in key -> {
                    val first = (key["accepted"] as? JsonArray)?.firstOrNull() ?: JsonPrimitive("")
                    JsonObject(mapOf("text" to first))
                }

                else -> {
                    key
                }
            }
        }

        private fun validated(
            id: Long,
            body: ExamScheduleBody,
        ): Result<FakeExamSchedule> {
            val opens = wib(body.opensAt) ?: return refused("opensAt", "Jam buka tidak dikenali.")
            val duration = body.durationMinutes ?: return refused("durationMinutes", "Isi durasi.")
            val closes = wib(body.closesAt) ?: return refused("closesAt", "Jam tutup tidak dikenali.")
            if (!closes.isAfter(opens)) return refused("closesAt", "Jam tutup harus setelah jam buka.")
            if (!closes.isAfter(Instant.now())) return refused("closesAt", "Jam tutup harus setelah sekarang.")
            val targets =
                ExamTargets(
                    all = body.classIds.isEmpty() && body.studentIds.isEmpty(),
                    classes = body.classIds.map { NamedOption(it, "Kelas $it") },
                    students = body.studentIds.map { NamedOption(it, "Siswa $it") },
                )
            val schedule = FakeExamSchedule(id, opens, closes, durationMinutes = duration, targets = targets)
            return Result.success(schedule.copy(showAnswerKey = body.showAnswerKey))
        }

        private fun violation(schedule: FakeExamSchedule) =
            AttemptEvent(AttemptEvent.VIOLATION, schedule.opensAt.plusSeconds(VIOLATION_AT).toString(), AWAY_MS)

        private fun reason(
            forcedSubmit: Boolean?,
            index: Int,
        ): String = if (forcedSubmit == true) ExamSubmitReason.TEACHER else REASONS[index % REASONS.size]

        private fun wib(value: String): Instant? =
            try {
                LocalDateTime.parse(value.replace('T', ' '), INPUT).atZone(ZoneId.of("Asia/Jakarta")).toInstant()
            } catch (_: DateTimeParseException) {
                null
            }

        private companion object {
            const val NOT_STARTED = ExamAttemptStatus.NOT_STARTED
            const val ATTEMPT_FACTOR = 100L
            const val BASE_GRADE = 92.5
            const val GRADE_STEP = 7.5
            const val START_DELAY = 300L
            const val SUBMIT_DELAY = 2_400L
            const val VIOLATION_AT = 900L
            const val AWAY_MS = 12_000L
            const val PERCENT = 66.7
            val INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            val STATUSES = listOf(ExamAttemptStatus.SUBMITTED, ExamAttemptStatus.IN_PROGRESS, NOT_STARTED)
            val REASONS = listOf(ExamSubmitReason.MANUAL, ExamSubmitReason.TIME_UP)
            val TOP_ANSWERS = listOf(TopAnswer("36", 2, accepted = true), TopAnswer("12", 1))
        }
    }
