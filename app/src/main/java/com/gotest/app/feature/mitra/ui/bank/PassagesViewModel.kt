package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.BankSentences
import com.gotest.app.feature.mitra.domain.GroupDraft
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.PassagesPage
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.said
import com.gotest.app.feature.mitra.domain.sentence
import com.gotest.app.feature.mitra.ui.exams.EditorState
import com.gotest.app.feature.mitra.ui.exams.ImageTarget
import com.gotest.app.feature.mitra.ui.exams.image
import com.gotest.app.feature.mitra.ui.exams.imageError
import com.gotest.app.feature.mitra.ui.exams.placed
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What opens over the passages: Tulis or Ubah Naratif, or a confirmation of Arsipkan or Hapus. */
sealed interface PassageDialog {
    /** [id] null for a new passage; [unsupported] when its text holds what the phone does not write. */
    data class Form(
        val id: Long?,
        val unsupported: Boolean = false,
    ) : PassageDialog

    data class Archive(
        val id: Long,
    ) : PassageDialog

    data class Delete(
        val id: Long,
    ) : PassageDialog
}

/** The tab, search, and status of the list, and the rows after its first page. */
@Immutable
data class PassageQuery(
    val tab: String = PassageChoice.SOURCE_MITRA,
    val q: String = "",
    val status: String = BankFilters.ACTIVE,
    val more: List<PassageChoice> = emptyList(),
    val lastPage: Int = 1,
)

/**
 * Naratif (web Mitra/Bank/Passages, T-059): the Mitra's passages and the Gotest narratives, written, changed,
 * archived, or deleted here. Opened to pick ([picking]) from the question editor, a tap picks the passage, and a new
 * one is picked as soon as it is saved (web PassagePicker).
 */
@HiltViewModel
class PassagesViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val library: MitraBankLibraryRepository,
        private val bank: MitraBankRepository,
        private val uploads: PortalUploads,
    ) : PortalPageViewModel<PassagesPage, PassageDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true
        val picking: Boolean = savedStateHandle[ARG_PICK] ?: false
        private val querying = MutableStateFlow(PassageQuery())
        val query: StateFlow<PassageQuery> = querying.asStateFlow()
        private val form = MutableStateFlow(EditorState<GroupDraft>())
        val editor: StateFlow<EditorState<GroupDraft>> = form.asStateFlow()
        private val chosen = MutableStateFlow<PassageChoice?>(null)

        /** The passage picked for the question editor; the screen hands it back and closes. */
        val picked: StateFlow<PassageChoice?> = chosen.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<PassagesPage> =
            library.passages(code, params(1)).onSuccess { page ->
                querying.update { it.copy(more = emptyList(), lastPage = page.passages.currentPage) }
            }

        private fun params(page: Int): Map<String, String> {
            val now = querying.value
            return buildMap {
                put("tab", now.tab)
                if (now.q.isNotBlank()) put("q", now.q)
                if (now.status == BankFilters.ARCHIVED && !picking) put("status", BankFilters.ARCHIVED)
                if (page > 1) put("page", page.toString())
            }
        }

        /** Naratif Mitra or Naratif Gotest, the search, or Aktif or Diarsipkan. */
        fun filter(change: (PassageQuery) -> PassageQuery) {
            querying.update { change(it).copy(more = emptyList(), lastPage = 1) }
            retry()
        }

        fun loadMore() {
            val page = state.value.page ?: return
            val now = querying.value
            if (now.lastPage >= page.passages.lastPage) return
            viewModelScope.launch {
                library
                    .passages(code, params(now.lastPage + 1))
                    .onSuccess { next ->
                        querying.update {
                            it.copy(
                                more = it.more + next.passages.data,
                                lastPage = next.passages.currentPage,
                            )
                        }
                    }.onFailure { emit(PortalEffect.Failed) }
            }
        }

        /** A tap on a passage: picked for the question editor. */
        fun choose(passage: PassageChoice) {
            if (picking) chosen.value = passage
        }

        /** Tulis Naratif, or Ubah of [passage]; one with a formula or a table is changed on gotest.id. */
        fun startForm(passage: PassageChoice?) {
            val draft =
                if (passage == null) {
                    GroupDraft()
                } else {
                    RichField.of(passage.passage)?.let {
                        GroupDraft(passage.id, passage.title.orEmpty(), it, passage.mediaPath, passage.mediaUrl)
                    }
                }
            form.value = EditorState(draft = draft, unsupported = draft == null)
            open(PassageDialog.Form(passage?.id, unsupported = draft == null))
        }

        fun editForm(draft: GroupDraft) = form.update { it.copy(draft = draft) }

        fun clearImageError() = form.update { it.copy(imageError = null) }

        fun upload(
            uri: String,
            target: ImageTarget,
        ) {
            if (form.value.uploading != null) return
            form.update { it.copy(uploading = target, imageError = null) }
            viewModelScope.launch {
                val problem =
                    uploads
                        .image(uri)
                        .mapCatching { file -> bank.uploadImage(code, file).getOrThrow() }
                        .fold(
                            onSuccess = { media ->
                                form.update { now -> now.copy(draft = now.draft?.placed(target, media)) }
                                null
                            },
                            onFailure = ::imageError,
                        )
                form.update { it.copy(uploading = null, imageError = problem) }
            }
        }

        /** Simpan of the form: a new passage is picked at once when the editor asked for one. */
        fun saveForm() {
            val draft = form.value.draft ?: return
            if (form.value.uploading != null) return
            val id = draft.id
            if (id == null) {
                write(PASSAGE_FIELDS, { created(draft) }, announce = !picking) { reply ->
                    if (picking) chosen.value = reply.passage
                    null
                }
            } else {
                write(
                    PASSAGE_FIELDS,
                    { library.updatePassage(code, id, draft.body()).said(BankSentences.PASSAGE_SAVED) },
                )
            }
        }

        private suspend fun created(draft: GroupDraft) =
            library
                .createPassage(
                    code,
                    draft.body(),
                ).map { it.copy(message = it.sentence(BankSentences.PASSAGE_SAVED)) }

        fun restore(id: Long) =
            write(call = {
                library.archivePassage(code, id, archived = false).said(BankSentences.PASSAGE_RESTORED)
            })

        /** Arsipkan or Hapus, confirmed. */
        fun confirm() {
            when (val dialog = state.value.dialog) {
                is PassageDialog.Archive -> {
                    write(
                        call = {
                            library
                                .archivePassage(
                                    code,
                                    dialog.id,
                                    archived = true,
                                ).said(BankSentences.PASSAGE_ARCHIVED)
                        },
                    )
                }

                is PassageDialog.Delete -> {
                    write(call = { library.deletePassage(code, dialog.id).said(BankSentences.PASSAGE_DELETED) })
                }

                else -> {
                    Unit
                }
            }
        }

        /** A passage with a formula is changed on gotest.id. */
        fun openWeb() = emit(PortalEffect.OpenWeb("bank-soal/naratif"))

        companion object {
            const val ARG_CODE = "code"
            const val ARG_MANAGER = "manager"
            const val ARG_PICK = "pick"
            val PASSAGE_FIELDS = setOf("title", "passage", "mediaPath", "plan")
        }
    }
