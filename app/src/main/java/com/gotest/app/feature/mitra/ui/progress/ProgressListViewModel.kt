package com.gotest.app.feature.mitra.ui.progress

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.ProgressListPage
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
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

        override suspend fun fetch(): Result<ProgressListPage> = repository.progressList(code)

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
        }
    }
