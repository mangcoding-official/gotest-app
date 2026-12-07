package com.gotest.app.feature.mitra.ui.exams

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.feature.mitra.domain.ExamAttemptStatus
import com.gotest.app.feature.mitra.domain.ExamScheduleState
import com.gotest.app.feature.mitra.domain.ExamSubmitReason
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.ruang.domain.ExamItemType

// The web's words of Ujian schedules and attempts (Components/Exam/schedule.ts), shared by the Ujian screens.

/** Terjadwal, Berjalan, Ditutup. */
@Composable
fun scheduleStateChip(state: String): CardChip =
    when (state) {
        ExamScheduleState.SCHEDULED -> CardChip(stringResource(R.string.exam_state_scheduled), GotestChipTone.Blue)
        ExamScheduleState.RUNNING -> CardChip(stringResource(R.string.exam_state_running), GotestChipTone.Green)
        else -> CardChip(stringResource(R.string.exam_state_closed), GotestChipTone.Grey)
    }

/** Belum mulai, Sedang mengerjakan, Terkumpul. */
@StringRes
fun attemptStatusLabel(status: String): Int =
    when (status) {
        ExamAttemptStatus.SUBMITTED -> R.string.exam_attempt_submitted
        ExamAttemptStatus.IN_PROGRESS -> R.string.exam_attempt_in_progress
        else -> R.string.exam_attempt_not_started
    }

/** The status of an attempt as a badge. */
@Composable
fun attemptStatusChip(status: String): CardChip {
    val tone =
        when (status) {
            ExamAttemptStatus.SUBMITTED -> GotestChipTone.Green
            ExamAttemptStatus.IN_PROGRESS -> GotestChipTone.Blue
            else -> GotestChipTone.Grey
        }
    return CardChip(stringResource(attemptStatusLabel(status)), tone)
}

/** How an attempt was collected (web `submitReasonLabel`), or null without a reason. */
@Composable
fun submitReasonLabel(
    reason: String?,
    words: PortalWords,
): String? =
    when (reason) {
        ExamSubmitReason.MANUAL -> stringResource(R.string.exam_reason_by, words.student)
        ExamSubmitReason.TIME_UP -> stringResource(R.string.exam_reason_time_up)
        ExamSubmitReason.VIOLATION -> stringResource(R.string.exam_reason_violation)
        ExamSubmitReason.TEACHER -> stringResource(R.string.exam_reason_by, words.teacher)
        else -> null
    }

/** The mark of one answer: Benar, Sebagian benar, Salah, Kosong; null without one. */
@Composable
fun markChip(result: String?): CardChip? =
    when (result) {
        "correct" -> CardChip(stringResource(R.string.exam_mark_correct), GotestChipTone.Green)
        "partial" -> CardChip(stringResource(R.string.exam_mark_partial), GotestChipTone.Yellow)
        "wrong" -> CardChip(stringResource(R.string.exam_mark_wrong), GotestChipTone.Red)
        "empty" -> CardChip(stringResource(R.string.exam_mark_empty), GotestChipTone.Grey)
        else -> null
    }

/** Pilihan ganda, Pilihan ganda kompleks, Benar-Salah, Mencocokkan, Isian singkat (web `EXAM_TYPE_LABELS`). */
@Composable
fun questionTypeLabel(type: String): String =
    stringResource(
        when (type) {
            ExamItemType.MULTIPLE -> R.string.plans_qtype_multiple
            ExamItemType.TRUE_FALSE -> R.string.plans_qtype_true_false
            ExamItemType.MATCHING -> R.string.plans_qtype_matching
            ExamItemType.SHORT -> R.string.plans_qtype_short
            else -> R.string.plans_qtype_single
        },
    )
