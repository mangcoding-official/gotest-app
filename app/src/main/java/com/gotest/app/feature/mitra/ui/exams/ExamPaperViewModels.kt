package com.gotest.app.feature.mitra.ui.exams

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamEntry
import com.gotest.app.feature.mitra.domain.ExamInstructions
import com.gotest.app.feature.mitra.domain.ExamPaperBody
import com.gotest.app.feature.mitra.domain.ExamScheduleDraft
import com.gotest.app.feature.mitra.domain.ExamScheduling
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.MitraExamSchedulesRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.ReorderBody
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject

/** What opens over a paper: Judul dan Petunjuk, Buat Jadwal, and the times of the schedule just made. */
sealed interface ExamPaperDialog {
    /** [formatted] instructions are kept as they are (changed on gotest.id). */
    data class Info(
        val draft: PaperDraft,
        val formatted: Boolean,
    ) : ExamPaperDialog

    data class Schedule(
        val draft: ExamScheduleDraft,
        val scheduling: ExamScheduling,
    ) : ExamPaperDialog

    /** Hapus of a question or a passage, asked first. */
    data class Remove(
        val removal: PaperRemoval,
    ) : ExamPaperDialog

    /** "Jadwal dibuat: … sampai …" with Lihat di daftar Ujian; the times as typed (`Y-m-d H:i`, WIB). */
    data class Scheduled(
        val opensAt: String,
        val closesAt: String,
    ) : ExamPaperDialog
}

/**
 * One Ujian paper (web Mitra/Exams/Edit, T-058 A4-4a and A4-4b): its title and instructions, the questions and
 * passages with their key, their order, Hapus, Salin Naskah, and Jadwalkan. Writing a question or passage and
 * Perbaiki kunci open their own editors; one with a formula or other formatting opens the web editor.
 */
@HiltViewModel
class ExamPaperViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val exams: MitraExamsRepository,
        private val schedules: MitraExamSchedulesRepository,
        private val parts: MitraExamEditorRepository,
    ) : PortalPageViewModel<ExamEditorPage, ExamPaperDialog>() {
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
        private val paperId: Long = checkNotNull(savedStateHandle[ARG_PAPER])

        /** The web editor of this paper, where questions and passages are written. */
        val webPath: String get() = "ujian/$paperId"

        init {
            start()
        }

        override suspend fun fetch(): Result<ExamEditorPage> = exams.paper(code, paperId)

        fun openInfo() {
            val paper = state.value.page?.assessment ?: return
            val plain = ExamInstructions.plain(paper.instructions)
            open(ExamPaperDialog.Info(PaperDraft(paper.title, plain.orEmpty()), formatted = plain == null))
        }

        fun editInfo(draft: PaperDraft) =
            updateState { state ->
                val dialog = state.dialog as? ExamPaperDialog.Info ?: return@updateState state
                state.copy(dialog = dialog.copy(draft = draft))
            }

        /** A PUT replaces both fields: formatted instructions are sent back as they are. */
        fun saveInfo() {
            val dialog = state.value.dialog as? ExamPaperDialog.Info ?: return
            val kept =
                state.value.page
                    ?.assessment
                    ?.instructions
            val instructions = if (dialog.formatted) kept else ExamInstructions.html(dialog.draft.instructions)
            val body = ExamPaperBody(dialog.draft.title.trim(), instructions)
            write(ExamsViewModel.PAPER_FIELDS, { exams.updatePaper(code, paperId, body) })
        }

        /** Jadwalkan: the classes and students load first (`?jadwal=1`), then Buat Jadwal opens. */
        fun openSchedule(now: Instant = Instant.now()) {
            val page = state.value.page ?: return
            if (page.scheduleRefusal != null || page.questions.isEmpty()) return
            busyWhile {
                exams
                    .paper(code, paperId, scheduling = true)
                    .onSuccess { fresh ->
                        val draft = ExamScheduleDraft.new(paperId, fresh.assessment.title, now, teacher = picksTargets)
                        val dialog =
                            ExamPaperDialog
                                .Schedule(draft, fresh.scheduling ?: ExamScheduling())
                                .takeIf { fresh.scheduleRefusal == null }
                        updateState { it.copy(page = fresh, dialog = dialog, errors = emptyMap()) }
                        fresh.scheduleRefusal?.let { emit(PortalEffect.Message(it)) }
                    }.onFailure { error ->
                        emit((error as? ApiError)?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                    }
            }
        }

        fun editSchedule(draft: ExamScheduleDraft) =
            updateState { state ->
                val dialog = state.dialog as? ExamPaperDialog.Schedule ?: return@updateState state
                state.copy(dialog = dialog.copy(draft = draft))
            }

        fun submitSchedule() {
            val draft = (state.value.dialog as? ExamPaperDialog.Schedule)?.draft ?: return
            val body = draft.body()
            write(ExamsViewModel.SCHEDULE_FIELDS, { schedules.createSchedule(code, paperId, body) }) {
                ExamPaperDialog.Scheduled(body.opensAt, body.closesAt)
            }
        }

        /** Salin Naskah: the copy opens. */
        fun copy() =
            write(call = { exams.copyPaper(code, paperId) }) { reply ->
                emit(PortalEffect.OpenItem(reply.id))
                null
            }

        /** Naik or Turun of a passage or a loose question ([delta] -1 or 1). */
        fun move(
            entryIndex: Int,
            delta: Int,
        ) {
            val entries = state.value.page?.entries() ?: return
            reorder(entries.swapped(entryIndex, delta))
        }

        /** Naik or Turun of a question inside its passage. */
        fun moveInGroup(
            entryIndex: Int,
            questionIndex: Int,
            delta: Int,
        ) {
            val entries = state.value.page?.entries() ?: return
            val entry = entries.getOrNull(entryIndex) ?: return
            val moved = entry.copy(questions = entry.questions.swapped(questionIndex, delta))
            reorder(entries.mapIndexed { index, item -> if (index == entryIndex) moved else item })
        }

        private fun reorder(entries: List<ExamEntry>) {
            val body =
                ReorderBody(
                    questionIds = entries.flatMap { entry -> entry.questions.map { it.id } },
                    groupIds = entries.mapNotNull { it.group?.id },
                )
            write(call = { exams.reorder(code, paperId, body) })
        }

        /** A question or passage with a formula or other formatting, changed on gotest.id. */
        fun openWeb() = emit(PortalEffect.OpenWeb(webPath))

        /** Hapus: "Hapus soal ini?" or "Hapus naratif ini?". */
        fun ask(removal: PaperRemoval) = open(ExamPaperDialog.Remove(removal))

        fun remove() {
            val removal = (state.value.dialog as? ExamPaperDialog.Remove)?.removal ?: return
            write(call = { removeFrom(parts, code, paperId, removal) })
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_PAPER = "paperId"
        }
    }

/** Pratinjau has nothing to open over it. */
enum class ExamPreviewDialog

/**
 * Pratinjau of a paper (web Mitra/Exams/Preview): the paper as a student works it, shuffled, with the student's
 * question views; answers are only tried here and nothing is saved.
 */
@HiltViewModel
class ExamPreviewViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val exams: MitraExamsRepository,
    ) : PortalPageViewModel<QuizPreviewPage, ExamPreviewDialog>() {
        private val code: String = checkNotNull(savedStateHandle[ExamPaperViewModel.ARG_CODE])
        private val paperId: Long = checkNotNull(savedStateHandle[ExamPaperViewModel.ARG_PAPER])

        init {
            start()
        }

        override suspend fun fetch(): Result<QuizPreviewPage> = exams.preview(code, paperId)
    }

/** The list with the item at [index] swapped with its neighbour [delta] away; unchanged at an edge. */
internal fun <T> List<T>.swapped(
    index: Int,
    delta: Int,
): List<T> {
    val target = index + delta
    if (index !in indices || target !in indices) return this
    return toMutableList().apply {
        this[index] = this@swapped[target]
        this[target] = this@swapped[index]
    }
}
