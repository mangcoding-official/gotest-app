package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.data.RosterTooLarge
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.MediaReply
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.MitraExamsRepository
import com.gotest.app.feature.mitra.domain.MitraPlanTasksRepository
import com.gotest.app.feature.mitra.domain.PortalReply
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.mitra.domain.RosterUpload
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The paper or quiz an editor works on, as its page sends it. */
@Immutable
data class PaperSource(
    val paperId: Long,
    /** The paper's title, or the quiz's task. */
    val title: String,
    val groups: List<QuizGroup>,
    val questions: List<ExamQuestion>,
    val locked: Boolean,
    val quiz: Boolean,
)

/** Where a picked picture goes. */
sealed interface ImageTarget {
    /** Into the text of a field (`prompt`, `options.a`, `passage`, …) at the cursor [at]. */
    data class Inline(
        val field: String,
        val at: Int,
    ) : ImageTarget

    /** The question's own picture, kept for questions saved with one. */
    data object Question : ImageTarget

    data class Option(
        val id: String,
    ) : ImageTarget

    /** The passage's own picture. */
    data object Passage : ImageTarget

    companion object {
        /** [target] as text kept across a recreated screen while the photo picker is open. */
        fun save(target: ImageTarget): String =
            when (target) {
                is Inline -> "inline:${target.at}:${target.field}"
                Question -> "question"
                is Option -> "option:${target.id}"
                Passage -> "passage"
            }

        /** The target [save] wrote, or null for anything else. */
        fun restore(saved: String): ImageTarget? {
            val rest = saved.substringAfter(':', "")
            return when (saved.substringBefore(':')) {
                "inline" -> rest.substringBefore(':').toIntOrNull()?.let { Inline(rest.substringAfter(':', ""), it) }
                "question" -> Question
                "option" -> Option(rest)
                "passage" -> Passage
                else -> null
            }
        }
    }
}

/** Why a picture was not added (web ExamImageField). */
sealed interface ImageError {
    data object Format : ImageError

    data object TooLarge : ImageError

    data object Failed : ImageError

    /** The server's sentence (422 `image`). */
    data class Server(
        val text: String,
    ) : ImageError
}

/**
 * The form as typed: [draft] null while loading, when [unsupported] (changed on gotest.id only), or when [missing]
 * (the question or passage is no longer on the paper).
 */
@Immutable
data class EditorState<D : Any>(
    val draft: D? = null,
    val unsupported: Boolean = false,
    val missing: Boolean = false,
    val uploading: ImageTarget? = null,
    val imageError: ImageError? = null,
)

/** Perbaiki kunci asks before it saves. */
enum class EditorConfirm { SaveKey, }

/**
 * The shared part of Tambah/Ubah Soal, Tambah/Ubah Naratif, and Perbaiki kunci (web Mitra/Exams/Edit views, T-058
 * A4-4b): the paper or the quiz is read from its page, the form starts from it once, a picture is uploaded to the
 * paper, and a save closes the editor (the page behind loads again when it shows) or keeps the server's sentences
 * under their fields. A quiz is written through the same routes with its own paper's id (H5, preflight API 11.13).
 */
abstract class PaperPartViewModel<D : Any>(
    savedStateHandle: SavedStateHandle,
    private val exams: MitraExamsRepository,
    private val tasks: MitraPlanTasksRepository,
    protected val parts: MitraExamEditorRepository,
    private val uploads: PortalUploads,
) : PortalPageViewModel<PaperSource, EditorConfirm>() {
    val code: String = checkNotNull(savedStateHandle[ARG_CODE])
    val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
    private val givenPaperId: Long = checkNotNull(savedStateHandle[ARG_PAPER])

    /** The paper written to: the quiz's own paper as its page names it, else the one opened. */
    protected val paperId: Long get() = state.value.page?.paperId ?: givenPaperId
    private val planId: Long = savedStateHandle[ARG_PLAN] ?: 0L
    private val taskId: Long = savedStateHandle[ARG_TASK] ?: 0L
    private val editing = MutableStateFlow(EditorState<D>())
    val editor: StateFlow<EditorState<D>> = editing.asStateFlow()

    /** The web editor of the paper or quiz, for what the phone does not write. */
    val webPath: String get() = if (taskId > 0) "rencana/$planId/tugas/$taskId/kuis" else "ujian/$givenPaperId"

    protected val draft: D? get() = editing.value.draft

    /** The form for [source], or null when what it changes cannot be written on a phone (or is gone). */
    protected abstract fun draftOf(source: PaperSource): D?

    /** Whether what the editor changes is still in [source]; a new question or passage always is. */
    protected open fun exists(source: PaperSource): Boolean = true

    /** [draft] with an uploaded picture in [target]. */
    protected open fun place(
        draft: D,
        target: ImageTarget,
        media: MediaReply,
    ): D = draft

    override suspend fun fetch(): Result<PaperSource> =
        (if (taskId > 0) quizSource() else paperSource()).onSuccess { source ->
            val now = editing.value
            if (now.draft == null && !now.unsupported && !now.missing) {
                val start = draftOf(source)
                val gone = start == null && !exists(source)
                editing.update { it.copy(draft = start, unsupported = start == null && !gone, missing = gone) }
            }
        }

    private suspend fun paperSource(): Result<PaperSource> =
        exams.paper(code, givenPaperId).map { page ->
            PaperSource(page.assessment.id, page.assessment.title, page.groups, page.questions, page.locked, false)
        }

    private suspend fun quizSource(): Result<PaperSource> =
        tasks.quiz(code, planId, taskId).map { page ->
            val id = page.assessment?.id ?: givenPaperId
            PaperSource(id, page.task.title, page.groups, page.questions, page.locked, quiz = true)
        }

    fun edit(draft: D) {
        editing.update { it.copy(draft = draft) }
    }

    fun openWeb() = emit(PortalEffect.OpenWeb(webPath))

    /** The picture's failure was shown. */
    fun clearImageError() {
        editing.update { it.copy(imageError = null) }
    }

    /** Uploads the picture at [uri] to the paper and puts it in [target] (web ExamImageField, RichTextEditor). */
    fun upload(
        uri: String,
        target: ImageTarget,
    ) {
        if (editing.value.uploading != null) return
        editing.update { it.copy(uploading = target, imageError = null) }
        viewModelScope.launch {
            val problem =
                picked(uri).fold(
                    onSuccess = { file -> send(file, target) },
                    onFailure = { error -> if (error is ImageProblem) error.kind else ImageError.Failed },
                )
            editing.update { it.copy(uploading = null, imageError = problem) }
        }
    }

    /** The picked file, checked as the web checks it before uploading: JPG, PNG, or WebP up to 2 MB. */
    private suspend fun picked(uri: String): Result<RosterUpload> =
        uploads.read(uri, MAX_IMAGE_BYTES).fold(
            onSuccess = { file ->
                val type = uploads.type(uri) ?: typeOf(file.fileName)
                val extension = IMAGE_TYPES[type]
                val name = if (file.fileName.contains('.')) file.fileName else "gambar.$extension"
                if (extension == null) {
                    Result.failure(ImageProblem(ImageError.Format))
                } else {
                    Result.success(RosterUpload(file.bytes, name, type))
                }
            },
            onFailure = { error -> Result.failure(ImageProblem(tooLarge(error))) },
        )

    private suspend fun send(
        file: RosterUpload,
        target: ImageTarget,
    ): ImageError? =
        parts.uploadImage(code, paperId, file).fold(
            onSuccess = { media ->
                editing.update { state -> state.copy(draft = state.draft?.let { place(it, target, media) }) }
                null
            },
            onFailure = { error ->
                val api = error as? ApiError
                api?.let { ImageError.Server(it.fieldError("image") ?: it.message) } ?: ImageError.Failed
            },
        )

    /**
     * Sends a save. Saved: the editor closes. 422: every message under its field (`content.options.0.text`), or above
     * the buttons when it names none. Any other refusal is the server's sentence; offline keeps the form as typed.
     * Nothing is sent while a picture is still uploading, so it is never saved without it.
     */
    protected fun save(call: suspend () -> Result<PortalReply>) {
        if (state.value.busy || editing.value.uploading != null) return
        updateState { it.copy(busy = true, errors = emptyMap()) }
        viewModelScope.launch {
            call()
                .onSuccess { reply ->
                    updateState { it.copy(busy = false, dialog = null) }
                    reply.message?.let { emit(PortalEffect.Message(it)) }
                    emit(PortalEffect.Closed)
                }.onFailure { error -> refused(error) }
        }
    }

    private fun refused(error: Throwable) {
        val api = error as? ApiError
        when {
            api?.status == UNPROCESSABLE -> {
                val errors = api.fieldErrors.mapValues { it.value.first() }.filterValues { it.isNotBlank() }
                updateState {
                    it.copy(
                        busy = false,
                        dialog = null,
                        errors = errors.ifEmpty { mapOf(PortalPageState.FORM_ERROR to api.message) },
                    )
                }
            }

            api != null -> {
                updateState { it.copy(busy = false, dialog = null) }
                emit(PortalEffect.Message(api.message))
            }

            else -> {
                updateState { it.copy(busy = false, dialog = null) }
                emit(PortalEffect.Failed)
            }
        }
    }

    private class ImageProblem(
        val kind: ImageError,
    ) : Exception()

    companion object {
        const val ARG_CODE = "code"
        const val ARG_FAMILY = "family"
        const val ARG_PAPER = "paperId"
        const val ARG_PLAN = "planId"
        const val ARG_TASK = "taskId"
        const val ARG_QUESTION = "questionId"
        const val ARG_GROUP = "groupId"
        const val ARG_NUMBER = "number"

        private const val UNPROCESSABLE = 422
        private const val MAX_IMAGE_BYTES = 2L * 1024 * 1024
        private val IMAGE_TYPES = mapOf("image/jpeg" to "jpg", "image/png" to "png", "image/webp" to "webp")

        private fun tooLarge(error: Throwable): ImageError =
            if (error is RosterTooLarge) ImageError.TooLarge else ImageError.Failed

        private fun typeOf(name: String): String =
            when (name.substringAfterLast('.', "").lowercase()) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> ""
            }
    }
}
