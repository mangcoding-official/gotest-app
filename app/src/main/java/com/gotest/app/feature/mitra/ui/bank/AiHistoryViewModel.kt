package com.gotest.app.feature.mitra.ui.bank

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiHistoryRow
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The confirmation open on Riwayat Buat dengan AI (T-069). */
sealed interface AiHistoryDialog {
    /** Hapus riwayat ini? */
    data class Delete(
        val row: AiHistoryRow,
    ) : AiHistoryDialog

    /** Hapus yang sudah selesai? with the count the list gave. */
    data class Clear(
        val count: Int,
    ) : AiHistoryDialog
}

/**
 * Riwayat Buat dengan AI of the Bank Soal Mitra ([paperId] 0) or of one Ujian paper or quiz (web AiHistoryList): the
 * generations still made in the background on top, then the others of the last 30 days by page. While one is still
 * made, the page is asked again every 5 seconds, only while the screen is shown (RESUMED); coming back asks at once.
 * Lanjutkan, Hapus, and Hapus yang sudah selesai (T-069, DEC-191) show the server's sentence and read the list again;
 * a refusal (404, 422, `busy`) does the same. Lanjutkan of a quick generation opens its review ([PortalEffect.OpenItem]
 * with the generation's id), which goes on with the next groups.
 */
@HiltViewModel
class AiHistoryViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: MitraAiHistoryRepository,
    ) : PortalPageViewModel<AiHistoryPage, AiHistoryDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        val paperId: Long = savedStateHandle[ARG_PAPER] ?: 0L
        val target: AiTarget = if (paperId > 0) AiTarget.Paper(paperId) else AiTarget.Bank

        private var pageNumber = 1
        private var shown = false
        private var polling: Job? = null

        init {
            start()
        }

        override suspend fun fetch(): Result<AiHistoryPage> =
            repository.history(code, target, pageNumber).onSuccess { page ->
                pageNumber = page.page.current
                if (page.running.isNotEmpty()) poll()
            }

        /** The screen is shown (RESUMED) or not: what changed meanwhile is read at once on coming back. */
        fun setShown(value: Boolean) {
            if (shown == value) return
            shown = value
            if (value) {
                refresh()
            } else {
                polling?.cancel()
                polling = null
            }
        }

        /** Sebelumnya or Berikutnya. */
        fun goTo(page: Int) {
            val paging = state.value.page?.page ?: return
            if (page < 1 || page > paging.last || page == paging.current) return
            pageNumber = page
            pullRefresh()
        }

        /** Lanjutkan: one at a time; nothing else is sent meanwhile. */
        fun resume(row: AiHistoryRow) {
            if (!row.resumable) return
            busyWhile {
                repository
                    .resume(code, target, row.id)
                    .onSuccess { generation ->
                        // Made in the background: the row moves to Sedang dibuat. Made quickly: its review goes on.
                        if (generation.mode != AiGeneration.MODE_BACKGROUND) emit(PortalEffect.OpenItem(generation.id))
                    }.onFailure { error ->
                        emit((error as? ApiError)?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                    }
                reload()
            }
        }

        /** Hapus of the row in the open confirmation. */
        fun delete() {
            val row = (state.value.dialog as? AiHistoryDialog.Delete)?.row ?: return
            write(call = { repository.delete(code, target, row.id) })
        }

        /** Hapus yang sudah selesai, from its confirmation. */
        fun clear() {
            if (state.value.dialog !is AiHistoryDialog.Clear) return
            write(call = { repository.clear(code, target) })
        }

        private fun poll() {
            if (!shown || polling?.isActive == true) return
            polling =
                viewModelScope.launch {
                    while (true) {
                        delay(REFRESH_MS)
                        val made =
                            state.value.page
                                ?.running
                                .orEmpty()
                        if (!shown || made.isEmpty()) break
                        reload()
                    }
                }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_PAPER = "paperId"

            /** As the web's AiHistoryList and the AI screen. */
            const val REFRESH_MS = 5_000L
        }
    }
