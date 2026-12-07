package com.gotest.app.feature.mitra.ui.exams

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalDownloads
import com.gotest.app.feature.mitra.domain.AnswerItem
import com.gotest.app.feature.mitra.domain.AttemptAction
import com.gotest.app.feature.mitra.domain.CorrectionDraft
import com.gotest.app.feature.mitra.domain.ExamAttemptPage
import com.gotest.app.feature.mitra.domain.ExamRecapPage
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.RecapStudent
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import com.gotest.app.feature.mitra.domain.fromServerInput
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** A confirmation of the Rekap. */
sealed interface RecapConfirm {
    data object OpenNow : RecapConfirm

    data object Close : RecapConfirm

    data object Release : RecapConfirm

    /** Kumpulkan or Buka kembali of one student. */
    data class Attempt(
        val student: RecapStudent,
        val action: AttemptAction,
    ) : RecapConfirm
}

/** What opens over the Rekap. */
sealed interface RecapDialog {
    data class Confirm(
        val confirm: RecapConfirm,
    ) : RecapDialog

    data class Extend(
        val draft: ExtendDraft,
    ) : RecapDialog
}

/**
 * The Rekap of one schedule (web Mitra/Exams/Recap): who took it and how, the grades, and each question; Buka sekarang,
 * Tutup sekarang, and Perpanjang for whoever runs it; Kumpulkan and Buka kembali per student; Tampilkan Nilai and the
 * CSV after closing. While it runs the screen loads it again on its own.
 */
@HiltViewModel
class ExamRecapViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val schedules: MitraExamSchedulesRepository,
        private val downloads: PortalDownloads,
    ) : PortalPageViewModel<ExamRecapPage, RecapDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        val target =
            ScheduleRef(checkNotNull(savedStateHandle[ARG_PAPER]), checkNotNull(savedStateHandle[ARG_SCHEDULE]))

        init {
            start()
        }

        override suspend fun fetch(): Result<ExamRecapPage> = schedules.recap(code, target)

        fun ask(confirm: RecapConfirm) = open(RecapDialog.Confirm(confirm))

        fun confirm() {
            val confirm = (state.value.dialog as? RecapDialog.Confirm)?.confirm ?: return
            write(
                call = {
                    when (confirm) {
                        RecapConfirm.OpenNow -> schedules.scheduleAction(code, target, ScheduleAction.OpenNow)
                        RecapConfirm.Close -> schedules.scheduleAction(code, target, ScheduleAction.Close)
                        RecapConfirm.Release -> schedules.scheduleAction(code, target, ScheduleAction.Release)
                        is RecapConfirm.Attempt -> attemptAction(confirm)
                    }
                },
            )
        }

        private suspend fun attemptAction(confirm: RecapConfirm.Attempt) =
            schedules.attemptAction(code, target, checkNotNull(confirm.student.attemptId), confirm.action)

        fun openExtend() {
            val page = state.value.page ?: return
            val schedule = page.schedule
            val newClose = fromServerInput(page.manage.closesAtInput)
            val draft = ExtendDraft(target, schedule.title, schedule.closesAt, newClose)
            open(RecapDialog.Extend(draft))
        }

        fun editExtend(value: String) =
            updateState { state ->
                val dialog = state.dialog as? RecapDialog.Extend ?: return@updateState state
                state.copy(dialog = dialog.copy(draft = dialog.draft.copy(newClose = value)))
            }

        fun submitExtend() {
            val draft = (state.value.dialog as? RecapDialog.Extend)?.draft ?: return
            write(ExamsViewModel.EXTEND_FIELDS, { schedules.extend(code, target, draft.newClose) })
        }

        /** Unduh CSV: to Downloads with Bagikan; before closing the server's sentence shows. */
        fun download() =
            busyWhile {
                schedules
                    .exportRecap(code, target)
                    .onSuccess { file ->
                        downloads
                            .save(file)
                            .onSuccess { emit(PortalEffect.Saved(it, file.mime)) }
                            .onFailure { emit(PortalEffect.SaveFailed) }
                    }.onFailure { error ->
                        emit((error as? ApiError)?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                    }
            }

        /** The page again on its own while it runs, unless a write is on its way. */
        fun tick() {
            if (!state.value.busy) refresh()
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_PAPER = "paperId"
            const val ARG_SCHEDULE = "scheduleId"
        }
    }

/** What opens over a student's answers: Koreksi poin, or the confirmation of Hapus koreksi. */
sealed interface AnswersDialog {
    data class Correct(
        val draft: CorrectionDraft,
    ) : AnswersDialog

    data class Clear(
        val item: AnswerItem,
    ) : AnswersDialog
}

/**
 * One student's answers in a schedule (web Mitra/Exams/StudentAnswers): Riwayat, each answer with its key and points,
 * and Koreksi poin once handed in.
 */
@HiltViewModel
class ExamAnswersViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val schedules: MitraExamSchedulesRepository,
    ) : PortalPageViewModel<ExamAttemptPage, AnswersDialog>() {
        private val code: String = checkNotNull(savedStateHandle[ExamRecapViewModel.ARG_CODE])
        val family: Boolean = savedStateHandle[ExamRecapViewModel.ARG_FAMILY] ?: false
        private val target =
            ScheduleRef(
                checkNotNull(savedStateHandle[ExamRecapViewModel.ARG_PAPER]),
                checkNotNull(savedStateHandle[ExamRecapViewModel.ARG_SCHEDULE]),
            )
        private val attemptId: Long = checkNotNull(savedStateHandle[ARG_ATTEMPT])

        init {
            start()
        }

        override suspend fun fetch(): Result<ExamAttemptPage> = schedules.attempt(code, target, attemptId)

        fun openCorrection(item: AnswerItem) = open(AnswersDialog.Correct(CorrectionDraft.of(item)))

        fun editCorrection(draft: CorrectionDraft) =
            updateState { state ->
                val dialog = state.dialog as? AnswersDialog.Correct ?: return@updateState state
                state.copy(dialog = dialog.copy(draft = draft))
            }

        fun saveCorrection() {
            val draft = (state.value.dialog as? AnswersDialog.Correct)?.draft ?: return
            write(CORRECTION_FIELDS, { schedules.correct(code, target, attemptId, draft.itemId, draft.body()) })
        }

        fun askClear(item: AnswerItem) = open(AnswersDialog.Clear(item))

        /** Hapus koreksi: back to the automatic points, the note goes too. */
        fun clear() {
            val item = (state.value.dialog as? AnswersDialog.Clear)?.item ?: return
            write(call = { schedules.correct(code, target, attemptId, item.id, CorrectionDraft.CLEAR) })
        }

        companion object {
            const val ARG_ATTEMPT = "attemptId"
            val CORRECTION_FIELDS = setOf("points", "note")
        }
    }
