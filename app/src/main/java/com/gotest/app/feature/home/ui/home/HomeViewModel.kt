package com.gotest.app.feature.home.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.domain.repository.UserRepository
import com.gotest.app.core.model.PackageType
import com.gotest.app.core.session.SessionNotices
import com.gotest.app.feature.home.domain.DashboardPage
import com.gotest.app.feature.home.domain.DashboardRepository
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.mitra.domain.GateProgressStore
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.RuangRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5_000L

/**
 * Beranda (T-026 A2c-1 = a): `GET /dashboard`, read when the page opens and again each time the student comes back
 * to it, as the web reloads the page; the name and photo in the greeting come from `/akun`.
 */
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        userRepository: UserRepository,
        private val repository: DashboardRepository,
        notices: SessionNotices,
        private val memberships: RuangRepository,
        private val gateProgress: GateProgressStore,
    ) : ViewModel() {
        /** Why the sign-up's Mitra link was dropped, right after the email was verified (DEC-154); shown once. */
        val emailVerifiedReason: String? = notices.takeEmailVerified()

        private val page = MutableStateFlow<PageLoad>(PageLoad.Loading)
        private val packageType = MutableStateFlow(PackageType.Practice)
        private val activityType = MutableStateFlow(PackageType.Practice)
        private val refreshing = MutableStateFlow(false)
        private var request: Job? = null

        private val profile =
            userRepository
                .observeProfile()
                .map<_, HomeProfileSummary?> {
                    HomeProfileSummary(
                        firstName = it.firstName,
                        avatarUrl = it.avatarUrl,
                        hasUnreadNotifications = false,
                        access = homeAccessLine(it.subscription),
                    )
                }.onStart { emit(null) }
                // The greeting waits for `/akun`; Beranda itself does not.
                .catch { emit(null) }

        val uiState: StateFlow<HomeUiState> =
            combine(
                profile,
                page,
                packageType,
                activityType,
                refreshing,
            ) { profile, load, packages, activity, pulling ->
                when (load) {
                    PageLoad.Loading -> {
                        HomeUiState.Loading
                    }

                    PageLoad.Failed -> {
                        HomeUiState.Error
                    }

                    is PageLoad.Loaded -> {
                        HomeUiState.Ready(
                            profile = profile ?: HomeProfileSummary("", null, false),
                            page = load.page,
                            noSessionSpaces = load.noSessionSpaces,
                            pendingGate = load.pendingGate,
                            packageType = packages,
                            activityType = activity,
                            isRefreshing = pulling,
                        )
                    }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

        init {
            fetch()
        }

        fun onEvent(event: HomeUiEvent) {
            when (event) {
                is HomeUiEvent.SelectRecommendedType -> packageType.value = event.type
                is HomeUiEvent.SelectActivityType -> activityType.value = event.type
                HomeUiEvent.Retry -> retry()
                HomeUiEvent.Refresh -> if (page.value is PageLoad.Loaded) fetch()
                HomeUiEvent.PullRefresh -> pullRefresh()
                HomeUiEvent.DismissMitraGate -> dismissGate()
            }
        }

        /** Batal on "Pendaftaran Mitra belum selesai": the kept gate step is forgotten. */
        private fun dismissGate() {
            gateProgress.clear()
            page.update { if (it is PageLoad.Loaded) it.copy(pendingGate = null) else it }
        }

        private fun pullRefresh() {
            if (page.value !is PageLoad.Loaded) return
            refreshing.value = true
            fetch()
        }

        private fun retry() {
            page.value = PageLoad.Loading
            fetch()
        }

        /** A failed reload keeps the page already shown; only a first load that fails shows the error. */
        private fun fetch() {
            request?.cancel()
            request =
                viewModelScope.launch {
                    val members = async { memberships.memberships().getOrNull() }
                    repository
                        .dashboard()
                        .onSuccess { loaded ->
                            page.value = PageLoad.Loaded(loaded, noSessionSpaces(members.await()), gateProgress.saved())
                        }.onFailure { page.update { if (it is PageLoad.Loaded) it else PageLoad.Failed } }
                    refreshing.value = false
                }
        }

        private sealed interface PageLoad {
            data object Loading : PageLoad

            data object Failed : PageLoad

            data class Loaded(
                val page: DashboardPage,
                val noSessionSpaces: Set<String> = emptySet(),
                val pendingGate: GateProgress? = null,
            ) : PageLoad
        }

        private companion object {
            /**
             * Mitra without Try Out sekolah (`pages.sessions` false in `GET /akun`, a keluarga): their card does not
             * speak of Try Out (review T-12). Unknown when `/akun` fails: the card stays as before.
             */
            fun noSessionSpaces(list: List<MitraMembership>?): Set<String> =
                list
                    .orEmpty()
                    .filter { it.pages?.sessions == false }
                    .map { it.code }
                    .toSet()
        }
    }
