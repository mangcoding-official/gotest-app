package com.gotest.app.feature.mitra.ui.discover

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.feature.mitra.domain.AddToPlanBody
import com.gotest.app.feature.mitra.domain.DiscoverCard
import com.gotest.app.feature.mitra.domain.DiscoverExamMemory
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.DiscoverPlan
import com.gotest.app.feature.mitra.domain.DiscoverPreview
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.portalPages
import com.gotest.app.feature.ruang.domain.PortalPages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** What opens over Temukan Soal: Saring, the pratinjau of a package, and the task of Tambah ke Rencana Belajar. */
sealed interface DiscoverDialog {
    data class Filter(
        val draft: DiscoverFilters,
    ) : DiscoverDialog

    /** [preview] loads after it opens; [failed] when it could not; [planId] the plan chosen for a Latihan. */
    data class Preview(
        val card: DiscoverCard,
        val preview: DiscoverPreview? = null,
        val failed: Boolean = false,
        val planId: Long? = null,
    ) : DiscoverDialog

    /** The task the package becomes: its title (the package's name when empty), its day, and its due date. */
    data class Add(
        val card: DiscoverCard,
        val planId: Long,
        val title: String,
        val workOn: String,
        val dueOn: String = "",
    ) : DiscoverDialog
}

/** The package open on its own page in a keluarga (T-071 D6); [preview] loads after it opens. */
data class DiscoverPackageState(
    val card: DiscoverCard,
    val preview: DiscoverPreview? = null,
    val failed: Boolean = false,
)

/**
 * Temukan Soal (web Mitra/Discover/Index, DEC-171, T-058 A4-3): Gotest.id packages, Tim Ahli Gotest and Komunitas,
 * filtered like the web; a pratinjau; a Latihan given as a task of a Rencana Belajar, which then opens. A Try Out is
 * scheduled in Try Out sekolah. In a keluarga (T-071 D6) the exam chosen last is kept on the phone, and a package opens
 * on its own page, which shares this view model because the server has no page for one package.
 */
@HiltViewModel
class DiscoverViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val discover: MitraDiscoverRepository,
        private val exams: DiscoverExamMemory,
        private val familyChildren: FamilyChildren,
    ) : PortalPageViewModel<DiscoverPage, DiscoverDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        private val mutableFilters = MutableStateFlow(DiscoverFilters(ujian = if (family) exams.exam(code) else null))

        /** The query the list was asked with, as the web keeps it in the address. */
        val filters: StateFlow<DiscoverFilters> = mutableFilters.asStateFlow()

        private val mutableChildren = MutableStateFlow<List<FamilyChild>>(emptyList())

        /** The children of a keluarga; empty in any other Mitra. */
        val children: StateFlow<List<FamilyChild>> = mutableChildren.asStateFlow()

        private val mutableOpened = MutableStateFlow(savedCard()?.let { DiscoverPackageState(it) })

        /** The package on its own page, kept when Android closes the app behind it. */
        val opened: StateFlow<DiscoverPackageState?> = mutableOpened.asStateFlow()

        init {
            start()
            if (family) loadChildren()
            if (mutableOpened.value != null) loadOpened()
        }

        /** The list; an exam remembered on the phone that the catalog no longer has is forgotten, not left empty. */
        override suspend fun fetch(): Result<DiscoverPage> {
            val result = ask()
            val exam = mutableFilters.value.ujian
            val categories = result.getOrNull()?.options?.categories
            val gone = family && exam != null && categories != null && categories.none { it.id == exam }
            if (!gone) return result
            exams.remember(code, null)
            mutableFilters.update { it.copy(ujian = null, mapel = null, topik = null) }
            return ask()
        }

        /** Without Try Out sekolah (`pages.sessions`, a keluarga) the list holds Latihan only, like the server's. */
        private suspend fun ask(): Result<DiscoverPage> =
            discover.discover(
                code,
                mutableFilters.value.let { if (pages.sessions) it else it.copy(jenis = DiscoverFilters.KIND_PRACTICE) },
            )

        /** Cari, Saring, Urutkan, or a removed chip: the first page again. */
        fun apply(next: DiscoverFilters) {
            if (family) exams.remember(code, next.ujian)
            mutableFilters.value = next.copy(halaman = 1)
            open(null)
            updateState { it.copy(isRefreshing = it.page != null) }
            reload()
        }

        fun search(text: String) = apply(mutableFilters.value.copy(q = text.trim().take(MAX_SEARCH)))

        /** Muat lagi: the list with one page more. */
        fun loadMore() {
            mutableFilters.update { it.copy(halaman = it.halaman + 1) }
            updateState { it.copy(isRefreshing = it.page != null) }
            reload()
        }

        fun openFilter() = open(DiscoverDialog.Filter(mutableFilters.value))

        fun editFilter(draft: DiscoverFilters) =
            updateState { state ->
                if (state.dialog is DiscoverDialog.Filter) state.copy(dialog = DiscoverDialog.Filter(draft)) else state
            }

        /** The pratinjau opens at once and fills in when the questions arrive; one plan is chosen already. */
        fun openPreview(card: DiscoverCard) {
            val plans =
                state.value.page
                    ?.plans
                    .orEmpty()
            open(DiscoverDialog.Preview(card, planId = plans.singleOrNull()?.id))
            viewModelScope.launch {
                val result = discover.preview(code, card.id)
                updateState { state ->
                    val dialog = state.dialog as? DiscoverDialog.Preview
                    if (dialog == null || dialog.card.id != card.id) {
                        state
                    } else {
                        state.copy(dialog = dialog.copy(preview = result.getOrNull(), failed = result.isFailure))
                    }
                }
            }
        }

        /** Opens [card] on its own page (a keluarga); again for Coba lagi of its sample questions. */
        fun openPackage(card: DiscoverCard) {
            savedStateHandle[KEY_OPENED] = Json.encodeToString(DiscoverCard.serializer(), card)
            mutableOpened.value = DiscoverPackageState(card)
            loadOpened()
        }

        private fun loadOpened() {
            val id = mutableOpened.value?.card?.id ?: return
            viewModelScope.launch {
                val result = discover.preview(code, id)
                mutableOpened.update {
                    if (it?.card?.id == id) it.copy(preview = result.getOrNull(), failed = result.isFailure) else it
                }
            }
        }

        /** Masukkan ke Rencana Belajar: the first plan is chosen, another one can be picked in the sheet. */
        fun openAddOpened() {
            val card = mutableOpened.value?.card ?: return
            val plans =
                state.value.page
                    ?.plans
                    .orEmpty()
            val plan = plans.firstOrNull() ?: return
            open(DiscoverDialog.Add(card, plan.id, card.name.take(MAX_TITLE), today()))
        }

        /** A plan made over the package is offered at once, so a slow refresh does not ask for a second plan. */
        fun planMade(
            id: Long,
            title: String,
        ) {
            updateState { state ->
                val page = state.page ?: return@updateState state
                if (page.plans.any { it.id == id }) return@updateState state
                state.copy(page = page.copy(plans = page.plans + DiscoverPlan(id, title)))
            }
            refresh()
        }

        private fun loadChildren() {
            viewModelScope.launch { mutableChildren.value = familyChildren.of(code).getOrNull().orEmpty() }
        }

        private fun savedCard(): DiscoverCard? =
            savedStateHandle.get<String>(KEY_OPENED)?.let {
                try {
                    Json.decodeFromString(DiscoverCard.serializer(), it)
                } catch (_: SerializationException) {
                    null
                }
            }

        fun pickPlan(id: Long?) =
            updateState { state ->
                val dialog = state.dialog as? DiscoverDialog.Preview ?: return@updateState state
                state.copy(dialog = dialog.copy(planId = id))
            }

        /** Tambah ke Rencana Belajar: the task's day starts today (WIB) and its title as the package's name. */
        fun openAdd() {
            val dialog = state.value.dialog as? DiscoverDialog.Preview ?: return
            val planId = dialog.planId ?: return
            open(DiscoverDialog.Add(dialog.card, planId, dialog.card.name.take(MAX_TITLE), today()))
        }

        fun editAdd(change: (DiscoverDialog.Add) -> DiscoverDialog.Add) =
            updateState { state ->
                val dialog = state.dialog as? DiscoverDialog.Add ?: return@updateState state
                state.copy(dialog = change(dialog))
            }

        /** The task is made; its plan opens with the server's sentence, as the plan page shows it. */
        fun submitAdd() {
            val dialog = state.value.dialog as? DiscoverDialog.Add ?: return
            val body =
                AddToPlanBody(
                    planId = dialog.planId,
                    title = dialog.title.trim().ifEmpty { null },
                    workOn = dialog.workOn,
                    dueOn = dialog.dueOn.ifEmpty { null },
                )
            write(ADD_FIELDS, { discover.addToPlan(code, dialog.card.id, body) }, announce = false) { reply ->
                emit(PortalEffect.OpenPlan(reply.planId, reply.message))
                null
            }
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            private const val KEY_OPENED = "openedPackage"
            private const val MAX_SEARCH = 100
            private const val MAX_TITLE = 120
            val ADD_FIELDS = setOf("plan_id", "title", "work_on", "due_on", "package_id", "type", "min_score")

            /** Today in WIB, as plan dates are counted (Aturan 10.5). */
            fun today(): String = LocalDate.now(ZoneId.of("Asia/Jakarta")).toString()
        }
    }
