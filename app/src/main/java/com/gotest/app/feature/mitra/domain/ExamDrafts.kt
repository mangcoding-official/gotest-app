package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.domain.ExamContent
import com.gotest.app.feature.ruang.domain.ExamItemType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlin.math.floor
import kotlin.math.min

/*
 * Buat/Ubah Jadwal, Perpanjang, and Koreksi poin as typed (web ScheduleDialogs, StudentAnswers), and the key and a
 * student's answer in words (web describe.ts `keyText`, `answerText`).
 */

/**
 * Buat Jadwal ([scheduleId] null) or Ubah Jadwal as typed: the times are `Y-m-d H:i` in WIB. The closing time follows
 * opening plus duration until it is changed by hand (Q9); a started or closed schedule keeps its times ([timesLocked]).
 */
data class ExamScheduleDraft(
    val paperId: Long,
    val paperTitle: String,
    val opensAt: String,
    val duration: String,
    val closesAt: String,
    val scheduleId: Long? = null,
    val closeTouched: Boolean = false,
    /** "Semua siswa"; a pengajar always picks ("Pilih sendiri"). */
    val everyone: Boolean = true,
    val classIds: Set<Long> = emptySet(),
    val studentIds: Set<Long> = emptySet(),
    val showAnswerKey: Boolean = false,
    val timesLocked: Boolean = false,
    val closed: Boolean = false,
    /** The stored opening of a schedule being changed, to tell whether it moved. */
    val storedOpensAt: String? = null,
) {
    val minutes: Int? get() = duration.toIntOrNull()

    fun withOpensAt(value: String): ExamScheduleDraft = copy(opensAt = value).follow()

    fun withDuration(value: String): ExamScheduleDraft =
        copy(duration = value.filter { it.isDigit() }.take(MAX_DIGITS)).follow()

    fun withClosesAt(value: String): ExamScheduleDraft = copy(closesAt = value, closeTouched = true)

    private fun follow(): ExamScheduleDraft =
        if (closeTouched) this else copy(closesAt = addMinutes(opensAt, minutes ?: 0))

    /** What the server stores: no targets when it is for everyone; an empty closing time is opening plus duration. */
    fun body(): ExamScheduleBody =
        ExamScheduleBody(
            opensAt = opensAt,
            durationMinutes = minutes,
            closesAt = closesAt.ifEmpty { addMinutes(opensAt, minutes ?: 0) },
            classIds = if (everyone) emptyList() else classIds.toList(),
            studentIds = if (everyone) emptyList() else studentIds.toList(),
            showAnswerKey = showAnswerKey,
        )

    /**
     * The warning about the times (web `scheduleWarning`), from the rules the server applies: a closing time that has
     * passed; an opening that has passed, opening at once, maybe with fewer minutes; or a window shorter than the
     * duration. None for a schedule whose times are locked.
     */
    fun warning(now: Instant): ScheduleWarning? {
        val duration = minutes?.takeIf { it in 1..MAX_DURATION }
        val open = inputMinutes(opensAt)
        if (duration == null || open == null) return null
        val close = if (closesAt.isEmpty()) open + duration else inputMinutes(closesAt)
        val nowMinutes = LocalDateTime.ofInstant(now, WIB).toEpochSecond(ZoneOffset.UTC) / SECONDS_PER_MINUTE.toDouble()
        val openingChanged = scheduleId == null || opensAt != storedOpensAt
        return when {
            timesLocked || close == null || close <= open -> {
                null
            }

            close <= nowMinutes -> {
                ScheduleWarning.ClosePassed
            }

            openingChanged && open < nowMinutes -> {
                val left = min(duration.toDouble(), floor(close - nowMinutes)).toInt()
                if (left < duration) ScheduleWarning.OpenedShort(left, duration) else ScheduleWarning.Opened
            }

            close - open < duration -> {
                ScheduleWarning.Short((close - open).toInt(), duration)
            }

            else -> {
                null
            }
        }
    }

    companion object {
        private const val MAX_DIGITS = 3
        private const val MAX_DURATION = 600
        private const val DEFAULT_DURATION = 60
        private const val STEP_MINUTES = 5L

        /** A new schedule: opening at the next 5 minutes in WIB, 60 minutes; a pengajar picks the targets. */
        fun new(
            paperId: Long,
            paperTitle: String,
            now: Instant,
            teacher: Boolean,
        ): ExamScheduleDraft {
            val step = STEP_MINUTES * SECONDS_PER_MINUTE
            val next = Instant.ofEpochSecond((now.epochSecond / step + 1) * step)
            val opensAt = LocalDateTime.ofInstant(next, WIB).format(INPUT)
            return ExamScheduleDraft(
                paperId = paperId,
                paperTitle = paperTitle,
                opensAt = opensAt,
                duration = DEFAULT_DURATION.toString(),
                closesAt = addMinutes(opensAt, DEFAULT_DURATION),
                everyone = !teacher,
            )
        }

        /** Ubah Jadwal from a row of the list, with its stored times and targets. */
        fun edit(
            paperId: Long,
            paperTitle: String,
            row: ExamScheduleRow,
        ): ExamScheduleDraft {
            val opensAt = fromServerInput(row.opensAtInput)
            val closesAt = fromServerInput(row.closesAtInput)
            return ExamScheduleDraft(
                paperId = paperId,
                paperTitle = paperTitle,
                opensAt = opensAt,
                duration = row.durationMinutes.toString(),
                closesAt = closesAt,
                scheduleId = row.id,
                closeTouched = closesAt != addMinutes(opensAt, row.durationMinutes),
                everyone = row.targets.all,
                classIds =
                    row.targets.classes
                        .map { it.id }
                        .toSet(),
                studentIds =
                    row.targets.students
                        .map { it.id }
                        .toSet(),
                showAnswerKey = row.showAnswerKey,
                timesLocked = row.hasAttempts || row.state == ExamScheduleState.CLOSED,
                closed = row.state == ExamScheduleState.CLOSED,
                storedOpensAt = opensAt,
            )
        }
    }
}

/** What the schedule form warns about its times (web `scheduleWarning`). */
sealed interface ScheduleWarning {
    data object ClosePassed : ScheduleWarning

    /** The opening has passed: it opens once saved. */
    data object Opened : ScheduleWarning

    /** The opening has passed and a student starting now gets [minutes] instead of [duration]. */
    data class OpenedShort(
        val minutes: Int,
        val duration: Int,
    ) : ScheduleWarning

    /** The window is only [minutes] long, shorter than [duration]. */
    data class Short(
        val minutes: Int,
        val duration: Int,
    ) : ScheduleWarning
}

/** Koreksi poin as typed: the points with a decimal comma, and a note. */
data class CorrectionDraft(
    val itemId: Long,
    val number: Int,
    val maxPoints: Double,
    val points: String = "",
    val note: String = "",
) {
    fun body(): CorrectionBody =
        CorrectionBody(JsonPrimitive(points.trim().replace(',', '.')), note.trim().ifEmpty { null })

    companion object {
        /** Ubah koreksi starts from the correction there is, the web's way ("1,5"). */
        fun of(item: AnswerItem): CorrectionDraft =
            CorrectionDraft(
                itemId = item.id,
                number = item.number,
                maxPoints = item.points,
                points = item.manualPoints?.let { plain(it).replace('.', ',') }.orEmpty(),
                note = item.note.orEmpty(),
            )

        /** Hapus koreksi: `{points: null, note: null}`. */
        val CLEAR: CorrectionBody = CorrectionBody(JsonNull, null)
    }
}

/** The key of a question in words (web `keyText`): letters as shown, a label per statement, a letter per pair. */
fun keyText(
    type: String,
    content: JsonElement?,
    key: JsonElement?,
): String {
    val parsed = ExamContent.of(type, content.asObject())
    val answerKey = key.asObject()
    return when (parsed) {
        is ExamContent.Choice -> {
            val ids = answerKey.strings("correct")
            if (type == ExamItemType.SINGLE && answerKey["correct"] !is JsonPrimitive) {
                ""
            } else {
                ids.map { letterOf(parsed.options.map { it.id }, it) }.sorted().joinToString(", ")
            }
        }

        is ExamContent.TrueFalse -> {
            val answers = answerKey["answers"].asObject().mapValues { (it.value as? JsonPrimitive)?.intOrNull }
            trueFalseText(parsed, answers)
        }

        is ExamContent.Matching -> {
            val pairs = answerKey["pairs"].asObject().mapValues { (it.value as? JsonPrimitive)?.contentOrNull }
            matchingText(parsed, pairs)
        }

        is ExamContent.ShortAnswer -> {
            answerKey.strings("accepted").joinToString(" / ")
        }
    }
}

/** A student's answer in the words of [keyText]; empty when nothing was answered. */
fun answerText(
    type: String,
    content: JsonElement?,
    answer: JsonElement?,
): String {
    val parsed = ExamContent.of(type, content.asObject())
    val options = (parsed as? ExamContent.Choice)?.options?.map { it.id }.orEmpty()
    return when (val given = ExamAnswer.fromJson(type, answer)) {
        null -> {
            ""
        }

        is ExamAnswer.Single -> {
            letterOf(options, given.selected)
        }

        is ExamAnswer.Multiple -> {
            given.selected
                .map { letterOf(options, it) }
                .sorted()
                .joinToString(", ")
        }

        is ExamAnswer.TrueFalse -> {
            (parsed as? ExamContent.TrueFalse)?.let { trueFalseText(it, given.answers) }.orEmpty()
        }

        is ExamAnswer.Matching -> {
            (parsed as? ExamContent.Matching)?.let { matchingText(it, given.pairs) }.orEmpty()
        }

        is ExamAnswer.Text -> {
            given.text.trim()
        }
    }
}

private fun trueFalseText(
    content: ExamContent.TrueFalse,
    answers: Map<String, Int?>,
): String =
    content.statements
        .mapIndexed { index, statement ->
            "${index + 1}. ${answers[statement.id]?.let(content.labels::getOrNull) ?: "-"}"
        }.joinToString("; ")

private fun matchingText(
    content: ExamContent.Matching,
    pairs: Map<String, String?>,
): String =
    content.left
        .mapIndexed { index, row -> "${index + 1} - ${letterOf(content.right.map { it.id }, pairs[row.id])}" }
        .joinToString("; ")

/** The letter of [id] in [ids] (A for the first), or "-" when it is not there. */
private fun letterOf(
    ids: List<String>,
    id: String?,
): String {
    val index = ids.indexOf(id)
    return if (index < 0) "-" else ('A' + index).toString()
}

/** A key field that is one string or a list of strings (`correct`, `accepted`). */
internal fun JsonObject.strings(name: String): List<String> =
    when (val value = this[name]) {
        is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        is JsonPrimitive -> listOfNotNull(value.contentOrNull)
        else -> emptyList()
    }

/** One line of the attempt's Riwayat (web `history`), oldest first. */
sealed interface HistoryEntry {
    val at: String

    data class Started(
        override val at: String,
    ) : HistoryEntry

    data class Violation(
        override val at: String,
        val awayMs: Long?,
    ) : HistoryEntry

    data class DeviceSwitch(
        override val at: String,
    ) : HistoryEntry

    data class Reopened(
        override val at: String,
        val actor: String?,
    ) : HistoryEntry

    data class ForcedSubmit(
        override val at: String,
        val actor: String?,
    ) : HistoryEntry

    /** Handed in by the student, the clock, or the third violation; a teacher's is [ForcedSubmit]. */
    data class Submitted(
        override val at: String,
        val reason: String?,
    ) : HistoryEntry
}

/** What happened during the attempt, oldest first; events without a time are left out, as on the web. */
fun attemptHistory(page: ExamAttemptPage): List<HistoryEntry> {
    val attempt = page.attempt
    val rows = mutableListOf<HistoryEntry?>()
    rows += attempt.startedAt?.let { HistoryEntry.Started(it) }
    page.events.forEach { event ->
        val at = event.occurredAt ?: return@forEach
        rows +=
            when (event.kind) {
                AttemptEvent.VIOLATION -> HistoryEntry.Violation(at, event.awayMs)
                AttemptEvent.DEVICE_SWITCH -> HistoryEntry.DeviceSwitch(at)
                AttemptEvent.REOPENED -> HistoryEntry.Reopened(at, event.actor)
                else -> HistoryEntry.ForcedSubmit(at, event.actor)
            }
    }
    if (page.submitted && attempt.submitReason != ExamSubmitReason.TEACHER) {
        rows += attempt.submittedAt?.let { HistoryEntry.Submitted(it, attempt.submitReason) }
    }
    return rows.filterNotNull().withIndex().sortedWith(compareBy({ instantOf(it.value.at) }, { it.index })).map {
        it.value
    }
}

private fun instantOf(value: String): Instant =
    try {
        OffsetDateTime.parse(value).toInstant()
    } catch (_: DateTimeParseException) {
        Instant.EPOCH
    }

/** A number without trailing zeros ("2", "1.5"). */
private fun plain(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
private val INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private const val SECONDS_PER_MINUTE = 60L

/** `2026-12-10T08:00` as the server sends its WIB times, in the form's `2026-12-10 08:00`. */
fun fromServerInput(value: String): String = value.take(INPUT_LENGTH).replace('T', ' ')

private const val INPUT_LENGTH = 16

/** A `Y-m-d H:i` time plus [minutes], clock arithmetic only; empty for an unreadable time. */
fun addMinutes(
    value: String,
    minutes: Int,
): String =
    try {
        LocalDateTime.parse(value, INPUT).plusMinutes(minutes.toLong()).format(INPUT)
    } catch (_: DateTimeParseException) {
        ""
    }

/** A `Y-m-d H:i` time in minutes, for comparing times as typed. */
private fun inputMinutes(value: String): Double? =
    try {
        (LocalDateTime.parse(value, INPUT).toEpochSecond(ZoneOffset.UTC) / SECONDS_PER_MINUTE).toDouble()
    } catch (_: DateTimeParseException) {
        null
    }
