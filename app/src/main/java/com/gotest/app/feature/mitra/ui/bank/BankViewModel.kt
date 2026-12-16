package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.AddQuestionsBody
import com.gotest.app.feature.mitra.domain.BULK_ARCHIVE
import com.gotest.app.feature.mitra.domain.BULK_TOPIC
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.BankRow
import com.gotest.app.feature.mitra.domain.BankSentences
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.domain.bulkBody
import com.gotest.app.feature.mitra.domain.said
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What opens over the list: Saring soal, a confirmation of Arsipkan, Pindah topik, or "Masukkan ke paket…". */
sealed interface BankDialog {
    data class Filter(
        val draft: BankFilters,
    ) : BankDialog

    data class Archive(
        val ids: List<Long>,
    ) : BankDialog

    data object Move : BankDialog

    data class Place(
        val ids: List<Long>,
        val packageId: Long?,
        val section: Int = 0,
    ) : BankDialog
}

/** The rows after the first page ("Muat lagi") and the questions chosen for a bulk action. */
@Immutable
data class BankListState(
    val more: List<BankRow> = emptyList(),
    val lastPage: Int = 1,
    val loadingMore: Boolean = false,
    val selecting: Boolean = false,
    val selected: Set<Long> = emptySet(),
)

/**
 * Bank Soal Mitra (web Mitra/Bank/Index, T-059): the Mitra's own questions with search and filters, archive and
 * restore, a copy, bulk Pindah topik and Arsipkan, and "Masukkan ke paket…". Read only after the plan has ended.
 */
@HiltViewModel
class BankViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val bank: MitraBankRepository,
        library: MitraBankLibraryRepository,
        private val packages: MitraPackagesRepository,
    ) : PortalPageViewModel<BankPage, BankDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true
        private val applied = MutableStateFlow(BankFilters())
        private val listing = MutableStateFlow(BankListState())
        val list: StateFlow<BankListState> = listing.asStateFlow()
        val topicMaker = TopicMaker(viewModelScope) { c, s, t -> library.createTopic(code, c, s, t) }

        init {
            start()
        }

        override suspend fun fetch(): Result<BankPage> =
            bank.bank(code, applied.value.query()).onSuccess { page ->
                listing.update {
                    it.copy(
                        more = emptyList(),
                        lastPage = page.questions.currentPage,
                        selected = emptySet(),
                    )
                }
            }

        /** Cari soal: the typed text with the filters on. */
        fun search(text: String) = apply(applied.value.copy(q = text.trim()))

        /** Terapkan of Saring soal, a chip taken away, or Hapus saringan. */
        fun apply(filters: BankFilters) {
            applied.value = filters
            listing.update { BankListState() }
            open(null)
            retry()
        }

        /** Muat lagi: the next page under the rows on screen. */
        fun loadMore() {
            val page = state.value.page ?: return
            val now = listing.value
            if (now.loadingMore || now.lastPage >= page.questions.lastPage) return
            listing.update { it.copy(loadingMore = true) }
            viewModelScope.launch {
                bank
                    .bank(code, applied.value.query(now.lastPage + 1))
                    .onSuccess { next ->
                        listing.update {
                            it.copy(more = it.more + next.questions.data, lastPage = next.questions.currentPage)
                        }
                    }.onFailure { emit(PortalEffect.Failed) }
                listing.update { it.copy(loadingMore = false) }
            }
        }

        /** A long press starts choosing several (web), with that question chosen; "Pilih soal" starts with none. */
        fun startSelecting(id: Long? = null) {
            if (state.value.page?.readOnly != false) return
            listing.update { it.copy(selecting = true, selected = it.selected + listOfNotNull(id)) }
        }

        fun toggle(id: Long) =
            listing.update { now ->
                now.copy(
                    selected =
                        if (id in
                            now.selected
                        ) {
                            now.selected - id
                        } else {
                            now.selected + id
                        },
                )
            }

        fun stopSelecting() = listing.update { it.copy(selecting = false, selected = emptySet()) }

        /** Buat Salinan: the copy opens, as the web goes to it. */
        fun copy(id: Long) = write(call = { bank.copy(code, id) }, announce = false) { reply -> openCopy(reply.id) }

        private fun openCopy(id: Long): BankDialog? {
            emit(PortalEffect.Message(BankSentences.COPIED))
            emit(PortalEffect.OpenItem(id))
            return null
        }

        /** Pulihkan of an archived question. */
        fun restore(id: Long) = write(call = { bank.archive(code, id, archived = false).said(BankSentences.RESTORED) })

        /** Arsipkan, asked first: one question, or the ones chosen. */
        fun confirmArchive() {
            val dialog = state.value.dialog as? BankDialog.Archive ?: return
            val call =
                if (dialog.ids.size == 1 && !listing.value.selecting) {
                    suspend { bank.archive(code, dialog.ids.first(), archived = true).said(BankSentences.ARCHIVED) }
                } else {
                    suspend { bank.bulk(code, bulkBody(dialog.ids, BULK_ARCHIVE)) }
                }
            write(call = call)
        }

        /** Pindah topik of the chosen questions; null takes their topic away. */
        fun move(topicId: Long?) {
            val ids = listing.value.selected.toList()
            if (ids.isEmpty()) return
            write(call = { bank.bulk(code, bulkBody(ids, BULK_TOPIC, topicId)) })
        }

        fun editPlace(dialog: BankDialog.Place) = updateState { it.copy(dialog = dialog) }

        /** Masukkan: the questions go to the end of the draft (a Try Out: of the section chosen). */
        fun place() {
            val dialog = state.value.dialog as? BankDialog.Place ?: return
            val id = dialog.packageId ?: return
            write(PLACE_FIELDS, { packages.addQuestions(code, id, AddQuestionsBody(dialog.ids, dialog.section)) })
        }

        override fun afterWrite() {
            listing.update { it.copy(selecting = false, selected = emptySet()) }
            super.afterWrite()
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            val PLACE_FIELDS = setOf("ids", "section", "package", "plan")
        }
    }
