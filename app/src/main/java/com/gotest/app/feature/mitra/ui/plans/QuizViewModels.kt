package com.gotest.app.feature.mitra.ui.plans

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** The quiz page has one confirmation: "Pakai soal ini untuk minggu berikutnya?". */
enum class QuizDialog { Following, }

/**
 * The quiz of a plan task (web Mitra/Exams/Edit in quiz mode, T-058 A4-5): its questions to read, Pratinjau, and
 * "Pakai soal ini untuk minggu berikutnya". Writing the questions is the Ujian editor's, still on gotest.id.
 */
@HiltViewModel
class QuizViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val tasks: MitraPlanTasksRepository,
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

        /** The web page of this quiz, where its questions are written. */
        val webPath: String get() = "rencana/$planId/tugas/$taskId/kuis"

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
