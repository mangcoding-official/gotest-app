package com.gotest.app.feature.mitra.ui.exams

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.ExamInstructions
import com.gotest.app.feature.mitra.domain.ExamPaperBody
import com.gotest.app.feature.mitra.domain.ExamPaperRow
import com.gotest.app.feature.mitra.domain.ExamScheduleDraft
import com.gotest.app.feature.mitra.domain.ExamScheduleRow
import com.gotest.app.feature.mitra.domain.ExamsPage
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.domain.ScheduleRef
import com.gotest.app.feature.mitra.domain.fromServerInput
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject

/** Buat Naskah Ujian as typed: a title and plain instructions. */
data class PaperDraft(
    val title: String = "",
    val instructions: String = "",
) {
    fun body(): ExamPaperBody = ExamPaperBody(title.trim(), ExamInstructions.html(instructions))
}

/** Perpanjang as typed: the new closing time (`Y-m-d H:i`, WIB) of one schedule. */
data class ExtendDraft(
    val target: ScheduleRef,
    val paperTitle: String,
    /** The closing time now, as the server sends it (ISO), for the sentence. */
    val closesAt: String,
    val newClose: String,
)

/** A confirmation of the Ujian pages, with what it acts on. */
sealed interface ExamConfirm {
    data class DeletePaper(
        val paper: ExamPaperRow,
    ) : ExamConfirm

    data class Schedule(
        val paperTitle: String,
        val target: ScheduleRef,
        val action: ScheduleAction,
    ) : ExamConfirm
}

/** What opens over the Ujian list. */
sealed interface ExamsDialog {
    data class CreatePaper(
        val draft: PaperDraft,
    ) : ExamsDialog

    data class Schedule(
        val draft: ExamScheduleDraft,
    ) : ExamsDialog

    data class Extend(
        val draft: ExtendDraft,
    ) : ExamsDialog

    data class Confirm(
        val confirm: ExamConfirm,
    ) : ExamsDialog
}

/**
 * Ujian (web Mitra/Exams/Index, T-058 A4-4a): the papers with their schedules, Buat Naskah, Salin, Hapus, and Buat,
 * Ubah, Buka sekarang, Tutup sekarang, Perpanjang, and Hapus of a schedule. A new paper or copy opens its page.
 */
@HiltViewModel
class ExamsViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val exams: MitraExamsRepository,
        private val schedules: MitraExamSchedulesRepository,
    ) : PortalPageViewModel<ExamsPage, ExamsDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()

        /**
         * A pengajar of classes picks who takes a schedule; the pengelola, and the orang tua dan tutor of a Mitra
         * without Kelas (a keluarga, which sees every child), start with everyone.
         */
        private val picksTargets: Boolean get() = !manager && pages.classes
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        init {
            start()
        }

        override suspend fun fetch(): Result<ExamsPage> = exams.exams(code)

        fun openCreate() {
            if (state.value.page?.canCreate == true) open(ExamsDialog.CreatePaper(PaperDraft()))
        }

        fun editPaper(draft: PaperDraft) = change<ExamsDialog.CreatePaper> { it.copy(draft = draft) }

        /** The new paper opens, as the web goes to its page. */
        fun submitPaper() {
            val dialog = state.value.dialog as? ExamsDialog.CreatePaper ?: return
            write(PAPER_FIELDS, { exams.createPaper(code, dialog.draft.body()) }) { reply ->
                emit(PortalEffect.OpenItem(reply.id))
                null
            }
        }

        /** Salin: the copy opens; a refusal (the plan) shows the server's sentence. */
        fun copy(paper: ExamPaperRow) =
            write(call = { exams.copyPaper(code, paper.id) }) { reply ->
                emit(PortalEffect.OpenItem(reply.id))
                null
            }

        /** Buat Jadwal ([row] null) or Ubah Jadwal; a pengajar picks the classes or students. */
        fun openSchedule(
            paper: ExamPaperRow,
            row: ExamScheduleRow? = null,
            now: Instant = Instant.now(),
        ) {
            val draft =
                if (row == null) {
                    ExamScheduleDraft.new(paper.id, paper.title, now, teacher = picksTargets)
                } else {
                    ExamScheduleDraft.edit(paper.id, paper.title, row)
                }
            open(ExamsDialog.Schedule(draft))
        }

        fun editSchedule(draft: ExamScheduleDraft) = change<ExamsDialog.Schedule> { it.copy(draft = draft) }

        fun submitSchedule() {
            val draft = (state.value.dialog as? ExamsDialog.Schedule)?.draft ?: return
            val id = draft.scheduleId
            if (id == null) {
                write(SCHEDULE_FIELDS, { schedules.createSchedule(code, draft.paperId, draft.body()) })
            } else {
                write(SCHEDULE_FIELDS, { schedules.updateSchedule(code, ScheduleRef(draft.paperId, id), draft.body()) })
            }
        }

        fun openExtend(
            paper: ExamPaperRow,
            row: ExamScheduleRow,
        ) {
            val target = ScheduleRef(paper.id, row.id)
            open(ExamsDialog.Extend(ExtendDraft(target, paper.title, row.closesAt, fromServerInput(row.closesAtInput))))
        }

        fun editExtend(value: String) = change<ExamsDialog.Extend> { it.copy(draft = it.draft.copy(newClose = value)) }

        fun submitExtend() {
            val draft = (state.value.dialog as? ExamsDialog.Extend)?.draft ?: return
            write(EXTEND_FIELDS, { schedules.extend(code, draft.target, draft.newClose) })
        }

        fun ask(confirm: ExamConfirm) = open(ExamsDialog.Confirm(confirm))

        /** The confirmation asked: Hapus naskah, or a schedule's Buka sekarang, Tutup sekarang, Hapus. */
        fun confirm() {
            when (val confirm = (state.value.dialog as? ExamsDialog.Confirm)?.confirm ?: return) {
                is ExamConfirm.DeletePaper -> {
                    write(call = { exams.deletePaper(code, confirm.paper.id) })
                }

                is ExamConfirm.Schedule -> {
                    write(call = { schedules.scheduleAction(code, confirm.target, confirm.action) })
                }
            }
        }

        private inline fun <reified T : ExamsDialog> change(crossinline edit: (T) -> T) =
            updateState { state ->
                val dialog = state.dialog as? T ?: return@updateState state
                state.copy(dialog = edit(dialog))
            }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            val PAPER_FIELDS = setOf("title", "instructions")
            val SCHEDULE_FIELDS =
                setOf("opensAt", "durationMinutes", "closesAt", "classIds", "studentIds", "showAnswerKey", "schedule")
            val EXTEND_FIELDS = setOf("closesAt", "schedule")
        }
    }
