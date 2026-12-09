package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.TopicPath
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The picker's search and filters, the rows after the first page, and the questions ticked. */
@Immutable
data class PickerState(
    val q: String = "",
    val type: String = "",
    val topicId: Long? = null,
    val more: List<PickRow> = emptyList(),
    val lastPage: Int = 1,
    val selected: Set<Long> = emptySet(),
    val topics: List<TopicPath> = emptyList(),
) {
    fun query(page: Int): Map<String, String> =
        buildMap {
            if (q.isNotBlank()) put("q", q)
            if (type.isNotEmpty()) put("tipe", type)
            topicId?.let { put("topik", it.toString()) }
            if (page > 1) put("page", page.toString())
        }
}

/**
 * Pilih soal from the Bank Soal (web QuestionPicker, T-059), for the package builder and for "Ambil dari Bank Soal" of
 * an Ujian paper or quiz ([paperId]). Questions already in the package show "Sudah ada di paket"; a Try Out takes a
 * passage whole. For a paper, Tambah copies them into it at once (`POST ujian/{a}/ambil-bank`).
 */
@HiltViewModel
class QuestionPickerViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val bank: MitraBankRepository,
        private val library: MitraBankLibraryRepository,
    ) : PortalPageViewModel<Paged<PickRow>, Unit>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        private val paperId: Long = savedStateHandle[ARG_PAPER] ?: 0L
        val wholePassages: Boolean = savedStateHandle[ARG_WHOLE] ?: false
        val exclude: Set<Long> =
            savedStateHandle
                .get<String>(ARG_EXCLUDE)
                .orEmpty()
                .split(',')
                .mapNotNull { it.toLongOrNull() }
                .toSet()
        private val picking = MutableStateFlow(PickerState())
        val picker: StateFlow<PickerState> = picking.asStateFlow()
        private val done = MutableStateFlow<List<Long>?>(null)

        /** The questions chosen for the builder; the screen hands them back and closes. */
        val picked: StateFlow<List<Long>?> = done.asStateFlow()

        val forPaper: Boolean get() = paperId > 0

        /** The server's sentence of the copy into a paper, shown on the paper's page. */
        var notice: String? = null
            private set

        init {
            start()
            viewModelScope.launch {
                library.topics(code).onSuccess { page -> picking.update { it.copy(topics = page.topics) } }
            }
        }

        override suspend fun fetch(): Result<Paged<PickRow>> =
            bank.pick(code, picking.value.query(1)).onSuccess { page ->
                picking.update { it.copy(more = emptyList(), lastPage = page.currentPage) }
            }

        /** The search or a filter changed. */
        fun filter(change: (PickerState) -> PickerState) {
            picking.update { change(it).copy(more = emptyList(), lastPage = 1) }
            retry()
        }

        fun loadMore() {
            val page = state.value.page ?: return
            val now = picking.value
            if (now.lastPage >= page.lastPage) return
            viewModelScope.launch {
                bank
                    .pick(code, now.query(now.lastPage + 1))
                    .onSuccess { next ->
                        picking.update { it.copy(more = it.more + next.data, lastPage = next.currentPage) }
                    }.onFailure { emit(PortalEffect.Failed) }
            }
        }

        /** Ticks or unticks a question; in a Try Out its passage's other questions come along. */
        fun toggle(row: PickRow) {
            if (row.id in exclude) return
            val unit =
                if (wholePassages &&
                    row.passage != null
                ) {
                    (row.passageQuestionIds + row.id).toSet()
                } else {
                    setOf(row.id)
                }
            picking.update { now ->
                now.copy(
                    selected =
                        if (row.id in
                            now.selected
                        ) {
                            now.selected - unit
                        } else {
                            now.selected + (unit - exclude)
                        },
                )
            }
        }

        /** Tambah N soal: back to the builder with them, or copied into the paper. */
        fun submit() {
            val ids = picking.value.selected.toList()
            if (ids.isEmpty()) return
            if (!forPaper) {
                done.value = ids
                return
            }
            write(setOf("questionIds", "plan"), { bank.copyToExam(code, paperId, ids) }, announce = false) { reply ->
                notice = reply.message
                emit(PortalEffect.Closed)
                null
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_PAPER = "paperId"
            const val ARG_WHOLE = "whole"
            const val ARG_EXCLUDE = "exclude"
        }
    }
