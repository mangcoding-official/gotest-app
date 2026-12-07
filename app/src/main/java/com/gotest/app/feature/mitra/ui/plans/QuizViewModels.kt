package com.gotest.app.feature.mitra.ui.plans

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.ExamEntry
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.domain.ReorderBody
import com.gotest.app.feature.mitra.ui.exams.PaperRemoval
import com.gotest.app.feature.mitra.ui.exams.removeFrom
import com.gotest.app.feature.mitra.ui.exams.swapped
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** What opens over the quiz page: "Pakai soal ini untuk minggu berikutnya?", or Hapus of a question or passage. */
sealed interface QuizDialog {
    data object Following : QuizDialog

    data class Remove(
        val removal: PaperRemoval,
    ) : QuizDialog
}

/**
 * The quiz of a plan task (web Mitra/Exams/Edit in quiz mode, T-058 A4-5 and A4-4b): its questions in order with
 * Naik, Turun, and Hapus, Pratinjau, and "Pakai soal ini untuk minggu berikutnya". Its questions and passages are
 * written with the Ujian editors through the same routes (H5 takes a quiz, preflight API 11.13), with the quiz's own
 * paper id; one with a formula or other formatting opens the web editor.
 */
@HiltViewModel
class QuizViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val tasks: MitraPlanTasksRepository,
        private val exams: MitraExamsRepository,
        private val parts: MitraExamEditorRepository,
    ) : PortalPageViewModel<QuizPage, QuizDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val planId: Long = checkNotNull(savedStateHandle[ARG_PLAN])
        val taskId: Long = checkNotNull(savedStateHandle[ARG_TASK])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        init {
            start()
        }

        override suspend fun fetch(): Result<QuizPage> = tasks.quiz(code, planId, taskId)

        fun sendFollowing() = write(call = { tasks.quizFollowing(code, planId, taskId) })

        /** The web page of this quiz, for a question or passage with a formula or other formatting. */
        val webPath: String get() = "rencana/$planId/tugas/$taskId/kuis"

        fun openWeb() = emit(PortalEffect.OpenWeb(webPath))

        /** Hapus: "Hapus soal ini?" or "Hapus naratif ini?". */
        fun ask(removal: PaperRemoval) = open(QuizDialog.Remove(removal))

        fun remove() {
            val removal = (state.value.dialog as? QuizDialog.Remove)?.removal ?: return
            val paperId =
                state.value.page
                    ?.assessment
                    ?.id ?: return
            write(call = { removeFrom(parts, code, paperId, removal) })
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
            val paperId =
                state.value.page
                    ?.assessment
                    ?.id ?: return
            val body =
                ReorderBody(
                    questionIds = entries.flatMap { entry -> entry.questions.map { it.id } },
                    groupIds = entries.mapNotNull { it.group?.id },
                )
            write(call = { exams.reorder(code, paperId, body) })
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_PLAN = "planId"
            const val ARG_TASK = "taskId"
            const val ARG_FAMILY = "family"
        }
    }

/** Pratinjau has nothing to open over it. */
enum class QuizPreviewDialog

/**
 * Pratinjau of a quiz (web Mitra/Exams/Preview in quiz mode): the questions in the order and with the options a child
 * sees; answers are only tried here, nothing is saved.
 */
@HiltViewModel
class QuizPreviewViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val tasks: MitraPlanTasksRepository,
    ) : PortalPageViewModel<QuizPreviewPage, QuizPreviewDialog>() {
        private val code: String = checkNotNull(savedStateHandle[QuizViewModel.ARG_CODE])
        private val planId: Long = checkNotNull(savedStateHandle[QuizViewModel.ARG_PLAN])
        private val taskId: Long = checkNotNull(savedStateHandle[QuizViewModel.ARG_TASK])
        val family: Boolean = savedStateHandle[QuizViewModel.ARG_FAMILY] ?: false

        init {
            start()
        }

        override suspend fun fetch(): Result<QuizPreviewPage> = tasks.quizPreview(code, planId, taskId)
    }
