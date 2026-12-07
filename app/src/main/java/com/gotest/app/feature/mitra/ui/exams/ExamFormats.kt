package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.ExamSubmitReason
import com.gotest.app.feature.mitra.domain.HistoryEntry
import com.gotest.app.feature.mitra.domain.ScheduleWarning
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.ruang.data.parseServerTime
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.roundToLong

/** A grade or points the Indonesian way, at most [digits] decimals (web `formatNumber`), or "-" without one. */
fun examNumber(
    value: Double?,
    digits: Int = 2,
): String =
    value?.let {
        NumberFormat
            .getNumberInstance(INDONESIAN)
            .apply { maximumFractionDigits = digits }
            .format(it)
    } ?: "-"

/** "13 Nov 08.15" in WIB for a list (web `formatShortWib`), or "-" without a time. */
fun shortWib(value: String?): String {
    if (value.isNullOrBlank()) return "-"
    return try {
        SHORT_WIB.format(parseServerTime(value))
    } catch (_: DateTimeParseException) {
        value
    }
}

/** A WIB time as the form holds it (`Y-m-d H:i`), shown like every schedule time ("8 Des 2026, 07.30 WIB"). */
fun inputWindow(value: String): String =
    try {
        GotestFormat.windowInstant(LocalDateTime.parse(value, INPUT).atZone(WIB).toInstant())
    } catch (_: DateTimeParseException) {
        value
    }

/** The warning of the schedule form (web `scheduleWarning`). */
@Composable
fun scheduleWarningText(
    warning: ScheduleWarning,
    words: PortalWords,
): String {
    val opened = stringResource(R.string.exams_warn_opened)
    return when (warning) {
        ScheduleWarning.ClosePassed -> {
            stringResource(R.string.exams_warn_close_passed)
        }

        ScheduleWarning.Opened -> {
            stringResource(R.string.exams_warn_opened_full, opened)
        }

        is ScheduleWarning.OpenedShort -> {
            stringResource(
                R.string.exams_warn_opened_short,
                opened,
                words.studentCap,
                warning.minutes,
                warning.duration,
            )
        }

        is ScheduleWarning.Short -> {
            stringResource(R.string.exams_warn_short, warning.minutes, words.studentCap, warning.duration)
        }
    }
}

/** One line of Riwayat in the web's sentences (StudentAnswers `history`). */
@Composable
fun historyText(
    entry: HistoryEntry,
    words: PortalWords,
): String =
    when (entry) {
        is HistoryEntry.Started -> {
            stringResource(R.string.exam_history_started)
        }

        is HistoryEntry.Violation -> {
            violationText(entry.awayMs)
        }

        is HistoryEntry.DeviceSwitch -> {
            stringResource(R.string.exam_history_device)
        }

        is HistoryEntry.Reopened -> {
            entry.actor?.let { stringResource(R.string.exam_history_reopened_by, it) }
                ?: stringResource(R.string.exam_history_reopened)
        }

        is HistoryEntry.ForcedSubmit -> {
            entry.actor?.let { stringResource(R.string.exam_history_forced_by, it) }
                ?: stringResource(R.string.exam_history_forced, words.teacher)
        }

        is HistoryEntry.Submitted -> {
            submittedText(entry.reason)
        }
    }

@Composable
private fun violationText(awayMs: Long?): String =
    awayMs?.takeIf { it > 0 }?.let { stringResource(R.string.exam_history_violation_away, awayText(it)) }
        ?: stringResource(R.string.exam_history_violation)

@Composable
private fun submittedText(reason: String?): String =
    stringResource(
        when (reason) {
            ExamSubmitReason.TIME_UP -> R.string.exam_history_time_up
            ExamSubmitReason.VIOLATION -> R.string.exam_history_violation_limit
            else -> R.string.exam_history_submitted
        },
    )

/** "12 detik" or "2 menit 5 detik". */
@Composable
private fun awayText(ms: Long): String {
    val seconds = (ms / MILLIS).roundToLong().toInt()
    val rest = seconds % SECONDS
    return when {
        seconds < SECONDS -> stringResource(R.string.exam_away_seconds, seconds)
        rest > 0 -> stringResource(R.string.exam_away_minutes_seconds, seconds / SECONDS, rest)
        else -> stringResource(R.string.exam_away_minutes, seconds / SECONDS)
    }
}

private const val MILLIS = 1_000.0
private const val SECONDS = 60
private val INDONESIAN: Locale = Locale.forLanguageTag("id-ID")
private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
private val INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val SHORT_WIB: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM HH.mm", INDONESIAN).withZone(WIB)
