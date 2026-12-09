package com.gotest.app.feature.mitra.ui.bank

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Riwayat Buat dengan AI of the Bank Soal Mitra ([paperId] 0) or of one Ujian paper or quiz (web AiHistoryList): the
 * generations still made in the background on top, then the others of the last 30 days by page. While one is still
 * made, the page is asked again every 5 seconds, only while the screen is shown (RESUMED); coming back asks at once.
 */
@HiltViewModel
class AiHistoryViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: MitraAiHistoryRepository,
    ) : PortalPageViewModel<AiHistoryPage, Unit>() {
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
