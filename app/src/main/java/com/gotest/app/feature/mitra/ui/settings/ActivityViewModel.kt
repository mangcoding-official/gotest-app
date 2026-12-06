package com.gotest.app.feature.mitra.ui.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.ActivityPage
import com.gotest.app.feature.mitra.domain.MitraSettingsRepository
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Catatan Aktivitas has nothing to open over it. */
enum class ActivityDialog

/**
 * Catatan Aktivitas, the pengelola's (web Mitra/Activity, T-058 A4-2b): the newest 50 first, and Muat lebih banyak
 * for the next page in place of the web's Sebelumnya and Berikutnya. Loading again starts from the newest.
 */
@HiltViewModel
class ActivityViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: MitraSettingsRepository,
    ) : PortalPageViewModel<ActivityPage, ActivityDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        private val mutableLoadingMore = MutableStateFlow(false)
        val loadingMore: StateFlow<Boolean> = mutableLoadingMore.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<ActivityPage> = repository.activity(code, 1)

        /** The next page under the rows already shown; a row that moved to it meanwhile shows once. */
        fun loadMore() {
            val page = state.value.page ?: return
            if (!page.entries.hasMore || mutableLoadingMore.value) return
            mutableLoadingMore.value = true
            viewModelScope.launch {
                repository
                    .activity(code, page.entries.currentPage + 1)
                    .onSuccess { next ->
                        updateState { state ->
                            val shown = state.page ?: return@updateState state
                            val ids =
                                shown.entries.data
                                    .map { it.id }
                                    .toSet()
                            val rows = shown.entries.data + next.entries.data.filterNot { it.id in ids }
                            state.copy(page = shown.copy(entries = next.entries.copy(data = rows)))
                        }
                    }.onFailure { error ->
                        emit((error as? ApiError)?.let { PortalEffect.Message(it.message) } ?: PortalEffect.Failed)
                    }
                mutableLoadingMore.value = false
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
        }
    }
