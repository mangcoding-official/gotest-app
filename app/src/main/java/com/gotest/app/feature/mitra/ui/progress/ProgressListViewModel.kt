package com.gotest.app.feature.mitra.ui.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.FamilyResults
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Progres has nothing to open over it. */
enum class ProgressListDialog

/** Progres Siswa or Progres Anak (web Mitra/Progress/Index, T-058 A4-2b): read only; a child opens Perkembangan. */
@HiltViewModel
class ProgressListViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: MitraProgressRepository,
    ) : PortalPageViewModel<ProgressListPage, ProgressListDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()

        /** A pengajar of a sekolah, guru, or bimbel follows the children of their classes only (empty text). */
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        init {
            start()
        }

        private val _latest = MutableStateFlow<Map<Long, ProgressAttempt?>?>(null)

        /**
         * A parent sees each child's last result on the list (T-061 P-22), read from the child's Perkembangan; null
         * until read, so the rows do not jump to "Belum mengerjakan" first.
         */
        val latest: StateFlow<Map<Long, ProgressAttempt?>?> = _latest.asStateFlow()

        override suspend fun fetch(): Result<ProgressListPage> =
            repository.progressList(code).onSuccess { page ->
                // An only child's page opens instead of the list, so the list needs no results.
                if (family && onlyChild(page.students) == null) loadLatest(page)
            }

        private fun loadLatest(page: ProgressListPage) {
            viewModelScope.launch {
                val read =
                    page.students
                        .map { row ->
                            async {
                                val attempts = repository.studentProgress(code, row.userId, null).getOrNull()
                                row.userId to attempts?.let { FamilyResults.latestOf(it.progress.attempts) }
                            }
                        }.map { it.await() }
                _latest.value = read.toMap()
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
        }
    }
