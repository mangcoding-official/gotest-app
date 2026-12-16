package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.BankSentences
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.KeyDraft
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.PortalReply
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.bankQuestionBody
import com.gotest.app.feature.mitra.domain.blank
import com.gotest.app.feature.mitra.domain.said
import com.gotest.app.feature.mitra.domain.sentence
import com.gotest.app.feature.mitra.ui.exams.EditorState
import com.gotest.app.feature.mitra.ui.exams.ImageTarget
import com.gotest.app.feature.mitra.ui.exams.image
import com.gotest.app.feature.mitra.ui.exams.imageError
import com.gotest.app.feature.mitra.ui.exams.placed
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What opens over the editor; each asks first with the web's sentence, or picks a topic. */
enum class BankQuestionDialog { Discard, Archive, Delete, Topic, SaveKey }

/**
 * What follows Simpan of a question: back to the page under it, an empty form ("Simpan & Tulis Lagi", "Soal
 * berikutnya"), or Tinjau with every question written here (a keluarga, T-071 D4).
 */
enum class AfterSave { Close, Again, Review }

/** The editor's rows above the form (Topik, Naratif), whether anything changed, and Perbaiki Kunci while open. */
@Immutable
data class BankQuestionExtras(
    val topicId: Long? = null,
    val passage: PassageChoice? = null,
    val dirty: Boolean = false,
    val fixing: KeyDraft? = null,
)

/**
 * Tulis Soal and one question of the Bank Soal (web Mitra/Bank/Edit, T-059): the Ujian form without points, with
 * Topik and Naratif above it; Simpan and "Simpan & Tulis Lagi". A question students worked, another teacher's, or any
 * after the plan has ended is read only, with Buat Salinan and, for a worked one, Perbaiki Kunci.
 */
@HiltViewModel
class BankQuestionViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val bank: MitraBankRepository,
        library: MitraBankLibraryRepository,
        private val uploads: PortalUploads,
    ) : PortalPageViewModel<BankEditorPage, BankQuestionDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true
        private val questionId: Long = savedStateHandle[ARG_QUESTION] ?: 0L
        private val packageId: Long = savedStateHandle[ARG_PACKAGE] ?: 0L
        private val section: Int = savedStateHandle[ARG_SECTION] ?: 0
        val isNew: Boolean get() = questionId == 0L

        private val editing = MutableStateFlow(EditorState<QuestionDraft>())
        val editor: StateFlow<EditorState<QuestionDraft>> = editing.asStateFlow()
        private val extraState = MutableStateFlow(BankQuestionExtras())
        val extras: StateFlow<BankQuestionExtras> = extraState.asStateFlow()

        /** The questions saved here since the page opened: "Selesai, tinjau (3 soal)". */
        val written = PracticeBasket(savedStateHandle)
        val topicMaker = TopicMaker(viewModelScope) { c, s, t -> library.createTopic(code, c, s, t) }

        /** The form is written here: a new question, or one this member may still change. */
        val writable: Boolean
            get() {
                val page = state.value.page ?: return false
                val meta = page.meta
                return !page.readOnly && (isNew || (meta?.canEdit == true && !meta.frozen))
            }

        init {
            start()
        }

        override suspend fun fetch(): Result<BankEditorPage> {
            val call =
                bank.editor(
                    code,
                    questionId.takeIf { it > 0 },
                    packageId.takeIf { it > 0 },
                    section.takeIf {
                        packageId >
                            0
                    },
                )
            return call.onSuccess { page -> if (editing.value.draft == null && !editing.value.unsupported) begin(page) }
        }

        private fun begin(page: BankEditorPage) {
            val question = page.question
            val draft =
                if (question ==
                    null
                ) {
                    QuestionDraft(bank = true)
                } else {
                    QuestionDraft.of(question, false)?.copy(bank = true)
                }
            editing.update { it.copy(draft = draft, unsupported = draft == null) }
            extraState.update { it.copy(topicId = page.meta?.topicId, passage = page.meta?.passage) }
        }

        fun edit(draft: QuestionDraft) {
            editing.update { it.copy(draft = draft) }
            extraState.update { it.copy(dirty = true) }
        }

        /** Topik or Naratif changed (picked, made, or Lepas). */
        fun editExtras(change: (BankQuestionExtras) -> BankQuestionExtras) {
            extraState.update { change(it).copy(dirty = true) }
            if (state.value.dialog == BankQuestionDialog.Topic) open(null)
        }

        fun clearImageError() = editing.update { it.copy(imageError = null) }

        /** A picture for the question, an option, or a field's text, uploaded to the Mitra's folder. */
        fun upload(
            uri: String,
            target: ImageTarget,
        ) {
            if (editing.value.uploading != null) return
            editing.update { it.copy(uploading = target, imageError = null) }
            viewModelScope.launch {
                val problem =
                    uploads
                        .image(uri)
                        .mapCatching { file -> bank.uploadImage(code, file).getOrThrow() }
                        .fold(
                            onSuccess = { media ->
                                editing.update { now -> now.copy(draft = now.draft?.placed(target, media)) }
                                null
                            },
                            onFailure = ::imageError,
                        )
                editing.update { it.copy(uploading = null, imageError = problem) }
            }
        }

        /**
         * Simpan, then [next]. After [AfterSave.Again] and [AfterSave.Review] the form starts empty again with the same
         * topic and passage, so a question is never saved twice; an empty form opens Tinjau without saving.
         */
        fun submit(next: AfterSave = AfterSave.Close) {
            val waits = state.value.busy || editing.value.uploading != null
            val draft = editing.value.draft?.takeUnless { waits } ?: return
            if (next == AfterSave.Review && draft.blank) written.openReview() else save(draft, next)
        }

        private fun save(
            draft: QuestionDraft,
            next: AfterSave,
        ) {
            val extras = extraState.value
            val body = bankQuestionBody(draft, extras.topicId, extras.passage?.id, state.value.page?.returnTo)
            val id = draft.id
            send(
                call = { if (id == null) bank.create(code, body) else bank.update(code, id, body) },
                onSaved = { reply ->
                    if (next != AfterSave.Close && id == null) {
                        (reply as? CreatedReply)?.let { written.add(listOf(it.id)) }
                        editing.update { it.copy(draft = QuestionDraft(type = draft.type, bank = true)) }
                        extraState.update { it.copy(dirty = false) }
                        if (next == AfterSave.Review) {
                            written.openReview()
                        } else {
                            emit(PortalEffect.Message(reply.sentence(BankSentences.SAVED_AGAIN)))
                        }
                    } else {
                        emit(PortalEffect.Message(reply.sentence(BankSentences.SAVED)))
                        emit(PortalEffect.Closed)
                    }
                },
            )
        }

        /** Buat Salinan: the copy opens in its place. */
        fun copy() = write(call = { bank.copy(code, questionId) }, announce = false) { reply -> opened(reply.id) }

        private fun opened(id: Long): BankQuestionDialog? {
            emit(PortalEffect.Message(BankSentences.COPIED))
            emit(PortalEffect.OpenItem(id))
            return null
        }

        fun restore() = write(call = { bank.archive(code, questionId, archived = false).said(BankSentences.RESTORED) })

        /** Perbaiki Kunci opens with the key as it is, or closes. */
        fun fix(open: Boolean) {
            val question = state.value.page?.question
            extraState.update { it.copy(fixing = if (open && question != null) KeyDraft.of(question, 1) else null) }
            updateState { it.copy(errors = emptyMap()) }
        }

        fun editKey(draft: KeyDraft) = extraState.update { it.copy(fixing = draft) }

        /** Simpan Kunci asks first, once the key changed. */
        fun askKey() {
            if (extraState.value.fixing?.changed == true) open(BankQuestionDialog.SaveKey)
        }

        /** Kembali: a changed form asks "Buang perubahan?" first. */
        fun back() {
            if (extraState.value.dirty && writable) open(BankQuestionDialog.Discard) else emit(PortalEffect.Closed)
        }

        /** The confirmed action of the open dialog. */
        fun confirm() {
            when (state.value.dialog) {
                BankQuestionDialog.Discard -> {
                    open(null)
                    emit(PortalEffect.Closed)
                }

                BankQuestionDialog.Archive -> {
                    write(call = { bank.archive(code, questionId, archived = true).said(BankSentences.ARCHIVED) })
                }

                BankQuestionDialog.Delete -> {
                    write(call = { bank.delete(code, questionId).said(BankSentences.DELETED) }) { closed() }
                }

                BankQuestionDialog.SaveKey -> {
                    val key = extraState.value.fixing ?: return
                    write(KEY_FIELDS, { bank.fixKey(code, questionId, key.body()) }) { fixed() }
                }

                BankQuestionDialog.Topic, null -> {
                    Unit
                }
            }
        }

        private fun closed(): BankQuestionDialog? {
            emit(PortalEffect.Closed)
            return null
        }

        private fun fixed(): BankQuestionDialog? {
            extraState.update { it.copy(fixing = null) }
            return null
        }

        /** A question with a formula or a table is changed on gotest.id (API-K11 = B). */
        fun openWeb() = emit(PortalEffect.OpenWeb("bank-soal/$questionId"))

        /**
         * Sends a save. 422: each message under its field (`content.options.0.text`), or above the buttons when it
         * names none, such as `plan` after the plan ended. Offline keeps the form as typed.
         */
        private fun <R : PortalReply> send(
            call: suspend () -> Result<R>,
            onSaved: (R) -> Unit,
        ) {
            updateState { it.copy(busy = true, errors = emptyMap()) }
            viewModelScope.launch {
                call()
                    .onSuccess { reply ->
                        updateState { it.copy(busy = false) }
                        onSaved(reply)
                    }.onFailure { error ->
                        val api = error as? ApiError
                        if (api?.status == UNPROCESSABLE) {
                            val errors = api.fieldErrors.mapValues { it.value.first() }.filterValues { it.isNotBlank() }
                            updateState {
                                it.copy(
                                    busy = false,
                                    errors =
                                        errors.ifEmpty {
                                            mapOf(PortalPageState.FORM_ERROR to api.message)
                                        },
                                )
                            }
                        } else {
                            updateState { it.copy(busy = false) }
                            emit(api?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                        }
                    }
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_QUESTION = "questionId"
            const val ARG_PACKAGE = "packageId"
            const val ARG_SECTION = "section"
            private const val UNPROCESSABLE = 422
            val KEY_FIELDS = setOf("answerKey", "note", "plan")
        }
    }
