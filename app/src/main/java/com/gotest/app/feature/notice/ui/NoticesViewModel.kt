package com.gotest.app.feature.notice.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.notice.domain.Notice
import com.gotest.app.feature.notice.domain.NoticeGeneration
import com.gotest.app.feature.notice.domain.NoticePage
import com.gotest.app.feature.notice.domain.NoticeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The list of Pemberitahuan: the page once read, and whether the first read failed. */
@Immutable
data class NoticesState(
    val page: NoticePage? = null,
    val failed: Boolean = false,
)

/**
 * Pemberitahuan (keputusan Ardy 9 Desember 2026): read when the screen shows, again each time it comes back. Tapping
 * one marks it read and opens the state and drafts of its generation in the Bank Soal Mitra or the paper.
 */
@HiltViewModel
class NoticesViewModel
    @Inject
    constructor(
        private val repository: NoticeRepository,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(NoticesState())
        val state: StateFlow<NoticesState> = mutable.asStateFlow()
        private val openings = Channel<NoticeGeneration>(Channel.BUFFERED)

        /** The generation to open after a tap. */
        val opens: Flow<NoticeGeneration> = openings.receiveAsFlow()
        private var request: Job? = null

        /** A failed read again keeps the list already shown. */
        fun refresh() {
            request?.cancel()
            request =
                viewModelScope.launch {
                    repository
                        .notices()
                        .onSuccess { page -> mutable.value = NoticesState(page) }
                        .onFailure { mutable.update { it.copy(failed = it.page == null) } }
                }
        }

        fun retry() {
            mutable.value = NoticesState()
            refresh()
        }

        fun open(notice: Notice) {
            if (!notice.read) {
                mutable.update { now ->
                    val page = now.page ?: return@update now
                    val rows = page.data.map { if (it.id == notice.id) it.copy(read = true) else it }
                    now.copy(page = page.copy(data = rows, unread = (page.unread - 1).coerceAtLeast(0)))
                }
            }
            viewModelScope.launch {
                notice.generation?.takeIf { it.opensInApp }?.let { openings.send(it) }
                if (!notice.read) repository.markRead(notice.id)
            }
        }
    }

/** The number of Pemberitahuan not read yet, for the bell on Beranda and on the portal's Beranda. */
@HiltViewModel
class NoticeBellViewModel
    @Inject
    constructor(
        private val repository: NoticeRepository,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(0)
        val unread: StateFlow<Int> = mutable.asStateFlow()

        /** Read again each time Beranda shows; a failure keeps the last number. */
        fun refresh() {
            viewModelScope.launch { repository.notices().onSuccess { mutable.value = it.unread } }
        }
    }
