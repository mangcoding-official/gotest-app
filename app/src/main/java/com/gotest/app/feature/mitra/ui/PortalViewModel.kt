package com.gotest.app.feature.mitra.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.FamilyResults
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.MitraPortalRepository
import com.gotest.app.feature.mitra.domain.MitraProgressRepository
import com.gotest.app.feature.mitra.domain.PortalMenu
import com.gotest.app.feature.mitra.domain.PortalMenuSection
import com.gotest.app.feature.mitra.domain.PortalSeats
import com.gotest.app.feature.mitra.domain.PortalStartPreferences
import com.gotest.app.feature.mitra.domain.StartChecklist
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.PortalPages
import com.gotest.app.feature.ruang.domain.RuangRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What Beranda shows, worked out once from the page and the account's Mitra (web Mitra/Dashboard). */
@Immutable
data class PortalBeranda(
    val page: MitraPortalPage,
    /** This Mitra in `GET /akun`: type, Isi paket, Ujian. */
    val member: MitraMembership,
    val menu: List<PortalMenuSection>,
    val checklist: StartChecklist,
    /** Other Mitra where the account is staff ("Pindah Mitra"), and where it is a student ("Ruang {nama}"). */
    val otherPortals: List<MitraMembership> = emptyList(),
    val studentSpaces: List<MitraMembership> = emptyList(),
    /**
     * False while `GET /akun` does not list this Mitra yet (one made a moment ago): its Isi paket and Ujian are
     * unknown, so the menu waits instead of showing items that move once they are known (review R-3).
     */
    val memberKnown: Boolean = true,
) {
    val family: Boolean get() = member.type == MitraMembership.TYPE_FAMILY

    /** The portal pages this Mitra has (`pages` in `GET /akun`). */
    val pages: PortalPages get() = member.openPages
    val manager: Boolean get() = page.isManager

    /** "Mulai dari sini" shows while the plan runs and a step is left. */
    val startOpen: Boolean get() = StartChecklist.isOpen(page, checklist)

    /** A pengajar learns only that the seats are full (paket-plan 6b.7). */
    val teacherSeatsFull: String?
        get() = page.seats?.takeIf { !manager && it.state == PortalSeats.STATE_FULL }?.message

    /**
     * M5: a pengajar without a class learns it before writing a Latihan or an Ujian that cannot be published; not in
     * a Mitra without Kelas (`pages.classes`, a keluarga), like the web.
     */
    val noClass: Boolean get() = page.planActive && !manager && pages.classes && page.classesCount == 0

    /** "Belum ada {siswa}" shows when "Mulai dari sini" does not, so the page does not ask twice. */
    fun showsNoStudents(startHidden: Boolean): Boolean {
        val seats = page.seats ?: return false
        return manager && seats.used == 0 && seats.pending == 0 && page.subscription != null &&
            (!startOpen || startHidden)
    }

    /** Sisa kursi; null when there is no limit to count against. */
    val remainingSeats: Int?
        get() {
            val seats = page.seats ?: return null
            val limit = seats.limit ?: return null
            val used = seats.used ?: return null
            return (limit - used - seats.pending).coerceAtLeast(0)
        }
}

@Immutable
data class PortalUiState(
    val isLoading: Boolean = true,
    val beranda: PortalBeranda? = null,
    /** The server's sentence for a page that cannot be opened (404), shown with Kembali. */
    val unavailable: String? = null,
    val startHidden: Boolean = false,
    val isRefreshing: Boolean = false,
    val menuOpen: Boolean = false,
    /**
     * What the open menu shows, taken when it opened so its items never move under a finger (review R-3); null while
     * the Mitra's Isi paket is still loading.
     */
    val menu: PortalBeranda? = null,
    /** A parent's "Hasil terbaru anak" (T-061 L6, T-108); null for any other Mitra or before the page loaded. */
    val familyResults: FamilyResults? = null,
)

/** Beranda of the Mitra portal for a pengelola or pengajar (T-058 A4-1). */
@HiltViewModel
class PortalViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: MitraPortalRepository,
        private val memberships: RuangRepository,
        private val startPreferences: PortalStartPreferences,
        private val progress: MitraProgressRepository,
    ) : ViewModel() {
        // Read by name (the MitraPortalDestination field), so the view model also runs in unit tests.
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])

        private val _uiState = MutableStateFlow(PortalUiState(startHidden = startPreferences.isHidden(code)))
        val uiState: StateFlow<PortalUiState> = _uiState.asStateFlow()

        private var request: Job? = null
        private var resultsRequest: Job? = null

        init {
            load()
        }

        fun retry() = load()

        /** Back from a page on gotest.id: the numbers again, keeping what is on screen. */
        fun refresh() {
            if (_uiState.value.beranda == null) return
            fetch()
        }

        fun pullRefresh() {
            if (_uiState.value.beranda == null) return
            _uiState.update { it.copy(isRefreshing = true) }
            fetch()
        }

        /** Coba Lagi on "Hasil terbaru anak". */
        fun retryFamilyResults() {
            _uiState.value.beranda?.let(::loadFamilyResults)
        }

        fun setStartHidden(hidden: Boolean) {
            startPreferences.setHidden(code, hidden)
            _uiState.update { it.copy(startHidden = hidden) }
        }

        fun setMenuOpen(open: Boolean) =
            _uiState.update {
                it.copy(menuOpen = open, menu = if (open) it.beranda?.takeIf(PortalBeranda::memberKnown) else null)
            }

        private fun load() {
            _uiState.update { it.copy(isLoading = true, unavailable = null) }
            fetch()
        }

        private fun fetch() {
            request?.cancel()
            request =
                viewModelScope.launch {
                    val members = async { memberships.memberships() }
                    val page = repository.dashboard(code)
                    // Without `GET /akun` the Mitra's kind, Isi paket, and Ujian are unknown: the page fails like
                    // offline (Coba lagi) rather than calling anak Siswa or hiding Ujian.
                    val all = members.await()
                    val loaded = page.getOrNull()
                    val list = all.getOrNull()
                    if (loaded != null && list != null) {
                        loaded.children?.let { children ->
                            val results = FamilyResults.Loaded(children).takeIf { children.isNotEmpty() }
                            _uiState.update { it.copy(familyResults = results) }
                        }
                        val beranda = beranda(loaded, list)
                        show(beranda)
                        loadFamilyResults(beranda)
                        if (!beranda.memberKnown) awaitMember(loaded)
                    } else {
                        val error = page.exceptionOrNull() ?: all.exceptionOrNull()
                        val gone = (error as? ApiError)?.status == NOT_FOUND
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                beranda = it.beranda.takeUnless { gone },
                                unavailable = error?.message.takeIf { gone },
                            )
                        }
                    }
                }
        }

        private fun show(beranda: PortalBeranda) =
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    beranda = beranda,
                    unavailable = null,
                    // A menu opened while the Mitra was unknown fills in once; one already filled stays as it is.
                    menu = it.menu ?: beranda.takeIf { b -> it.menuOpen && b.memberKnown },
                )
            }

        /**
         * A parent's Beranda shows each child (T-061 L6, T-108). The page's `children` comes with it; from a server
         * without it, the children from Progres, then each child's Perkembangan, side by side. Kept on screen during a
         * refresh; a failure says so with Coba Lagi.
         */
        private fun loadFamilyResults(beranda: PortalBeranda) {
            if (beranda.page.children != null) return
            if (!beranda.family || !beranda.manager || beranda.page.studentsCount == 0) {
                _uiState.update { it.copy(familyResults = null) }
                return
            }
            resultsRequest?.cancel()
            if (_uiState.value.familyResults !is FamilyResults.Loaded) {
                _uiState.update { it.copy(familyResults = FamilyResults.Loading) }
            }
            resultsRequest =
                viewModelScope.launch {
                    val children = progress.progressList(code).getOrNull()?.students
                    if (children == null) {
                        if (_uiState.value.familyResults !is FamilyResults.Loaded) {
                            _uiState.update { it.copy(familyResults = FamilyResults.Failed) }
                        }
                        return@launch
                    }
                    val results =
                        children
                            .map { child ->
                                async {
                                    val page = progress.studentProgress(code, child.userId, null).getOrNull()
                                    val latest = page?.let { FamilyResults.latestOf(it.progress.attempts) }
                                    FamilyResults.childOf(child.userId, child.name, latest)
                                }
                            }.map { it.await() }
                    val loaded = FamilyResults.Loaded(results)
                    _uiState.update { state ->
                        state.copy(
                            familyResults = loaded,
                            beranda = state.beranda?.withResults(loaded),
                        )
                    }
                }
        }

        /** A Mitra made a moment ago reaches `GET /akun` a little later: asked again a few times before giving up. */
        private suspend fun awaitMember(page: MitraPortalPage) {
            repeat(MEMBER_ATTEMPTS) {
                delay(MEMBER_RETRY_MS)
                val list = memberships.memberships().getOrNull()
                if (list != null && list.any { it.code == code }) {
                    show(beranda(page, list))
                    return
                }
            }
        }

        private fun beranda(
            page: MitraPortalPage,
            all: List<MitraMembership>,
        ): PortalBeranda {
            // A Mitra joined a moment ago may not be in the list yet: the page's role, every switch open.
            val listed = all.firstOrNull { it.code == code }
            val member = listed ?: MitraMembership(code = code, name = page.organization.name, role = page.role)
            val family = member.type == MitraMembership.TYPE_FAMILY
            val others = all.filter { it.code != code && !it.former }
            val results = _uiState.value.familyResults as? FamilyResults.Loaded
            return PortalBeranda(
                page = page,
                member = member,
                menu = PortalMenu.sections(member),
                checklist =
                    StartChecklist.of(
                        page,
                        family,
                        member.openPages,
                        results?.childrenWithResults ?: 0,
                        childCards = results?.children?.any { it.needsFirstPractice } == true,
                    ),
                otherPortals = others.filter { it.opensPortal },
                studentSpaces = others.filter { it.role == MitraMembership.ROLE_STUDENT },
                memberKnown = listed != null,
            )
        }

        companion object {
            const val ARG_CODE = "code"
            private const val NOT_FOUND = 404
            private const val MEMBER_ATTEMPTS = 3
            private const val MEMBER_RETRY_MS = 2_000L
        }
    }

/** The checklist again once the children's results are known ("Lihat hasil anak"). */
private fun PortalBeranda.withResults(results: FamilyResults.Loaded): PortalBeranda =
    copy(
        checklist =
            StartChecklist.of(
                page,
                family,
                pages,
                results.childrenWithResults,
                childCards = results.children.any { it.needsFirstPractice },
            ),
    )
