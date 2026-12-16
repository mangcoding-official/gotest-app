package com.gotest.app.feature.mitra.ui.practice

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.PracticeBody
import com.gotest.app.feature.mitra.domain.PracticeChildLogin
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.madePractice
import com.gotest.app.feature.mitra.ui.content.toggled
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
import javax.inject.Inject

/**
 * What opens over the Latihan list: how to make one (S7), then the rule form of "Ambil acak dari soal Gotest". In a
 * keluarga the form and [Sent] take the whole screen (T-071 D3).
 */
sealed interface PracticeDialog {
    data object Choose : PracticeDialog

    data class Form(
        val draft: PracticeDraft,
    ) : PracticeDialog

    /** "Latihan terkirim" of a keluarga: what was sent, and how a child signs in once the server has said so. */
    data class Sent(
        val id: Long,
        val draft: PracticeDraft,
        val childLogin: PracticeChildLogin? = null,
    ) : PracticeDialog
}

/**
 * Latihan sekolah (web Mitra/Practice/Index, T-058 A4-3): the Mitra's Latihan, Buat Latihan from Gotest topics, and
 * Buat Salinan of one ([ARG_COPY], web `?salin=`). A Latihan from the Bank Soal is built on gotest.id. In a keluarga
 * [ARG_CREATE] opens Beri Latihan at once, on the pelajaran [ARG_SUBJECT] when given (T-071 D3).
 */
@HiltViewModel
class PracticeViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val practice: MitraPracticeRepository,
        private val familyChildren: FamilyChildren,
    ) : PortalPageViewModel<PracticePage, PracticeDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        /** Buat Salinan opens once (S2): the list loads again without it afterwards. */
        private var copyFrom: Long? = savedStateHandle[ARG_COPY]

        /** The form was opened by the page before this one, so closing it goes back there (a keluarga). */
        private var openedByRoute = false

        /** A Latihan sent without an answer: the server may have made it. */
        private var unanswered: Unanswered? = null

        /** The Latihan made here, also while the list on screen does not show them yet. */
        private val made = mutableSetOf<Long>()

        private val mutableChildren = MutableStateFlow<List<FamilyChild>>(emptyList())

        /** The children of a keluarga, for "Untuk siapa"; empty for any other Mitra and until they are read. */
        val children: StateFlow<List<FamilyChild>> = mutableChildren.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<PracticePage> {
            if (family && mutableChildren.value.isEmpty()) loadChildren()
            return practice.practice(code, copyFrom).onSuccess { page ->
                openCopy(page)
                openFromRoute(page)
            }
        }

        private fun loadChildren() {
            viewModelScope.launch { familyChildren.of(code).onSuccess { mutableChildren.value = it } }
        }

        private fun openCopy(page: PracticePage) {
            if (copyFrom == null) return
            copyFrom = null
            val copy = page.copyFrom
            if (copy == null || !page.canCreate) return
            openedByRoute = family
            val draft =
                if (family) {
                    PracticeDraft.forFamily(page, copy = copy)
                } else {
                    PracticeDraft.of(page.categories, classes(page), copy)
                }
            open(PracticeDialog.Form(draft))
        }

        /** Beri Latihan of the route opens once, also after the app was closed by the system and comes back. */
        private fun openFromRoute(page: PracticePage) {
            if (!family || savedStateHandle.get<Boolean>(ARG_CREATE) != true) return
            savedStateHandle[ARG_CREATE] = false
            if (!page.canCreate) return
            openedByRoute = true
            val subject = savedStateHandle.get<String>(ARG_SUBJECT)
            val form = subject != null && page.categories.isNotEmpty()
            open(
                if (form) PracticeDialog.Form(PracticeDraft.forFamily(page, subject)) else PracticeDialog.Choose,
            )
        }

        /** The classes a Latihan may be given to; none in a Mitra without Kelas (`pages.classes`, a keluarga). */
        private fun classes(page: PracticePage) = if (pages.classes) page.classes else emptyList()

        fun openCreate() {
            openedByRoute = false
            if (state.value.page?.canCreate == true) open(PracticeDialog.Choose)
        }

        /** Closes Beri Latihan of a keluarga: back to the page that opened it, else to the list. */
        fun close() {
            when {
                state.value.busy -> {
                    Unit
                }

                openedByRoute -> {
                    openedByRoute = false
                    emit(PortalEffect.Closed)
                }

                else -> {
                    open(null)
                }
            }
        }

        /** Another way to give a Latihan (a keluarga): its own page, with the list behind it. */
        fun chooseWay(path: String) {
            openedByRoute = false
            open(null)
            emit(PortalEffect.OpenWeb(path))
        }

        /** "Ambil acak dari soal Gotest": the rule form on the first category. */
        fun chooseGotest() {
            val page = state.value.page ?: return
            val draft =
                if (family) PracticeDraft.forFamily(page) else PracticeDraft.of(page.categories, classes(page))
            open(PracticeDialog.Form(draft))
        }

        /** "Dari soal saya": the app's builder picks questions from the Bank Soal (T-059). */
        fun chooseBank() {
            open(null)
            emit(PortalEffect.OpenWeb(BUILD_PATH))
        }

        fun editDraft(change: (PracticeDraft) -> PracticeDraft) =
            updateState { state ->
                val dialog = state.dialog as? PracticeDialog.Form ?: return@updateState state
                state.copy(dialog = dialog.copy(draft = change(dialog.draft)))
            }

        /** Terbitkan: the new Latihan opens, as on the web. Berikan of a keluarga: "Latihan terkirim". */
        fun submit() {
            val form = (state.value.dialog as? PracticeDialog.Form)?.draft ?: return
            val category =
                state.value.page
                    ?.categories
                    ?.firstOrNull { it.id == form.categoryId }
            val draft = if (family) form.named(category) else form
            write(fieldsOf(draft), { send(draft.body()) }, announce = !family) { reply ->
                if (family) {
                    PracticeDialog.Sent(reply.id, draft)
                } else {
                    emit(PortalEffect.OpenItem(reply.id))
                    null
                }
            }
        }

        /**
         * Sends a Latihan once: when the answer got lost, the list says whether the server made it, right away and
         * again before the same Latihan is sent another time. Without the list nothing is sent.
         */
        private suspend fun send(body: PracticeBody): Result<CreatedReply> {
            val earlier = unanswered?.takeIf { it.body == body }
            val found = if (earlier == null) Result.success(null) else find(earlier)
            return found.fold(
                onSuccess = { reply -> reply?.let { Result.success(it) } ?: create(body) },
                onFailure = { Result.failure(it) },
            )
        }

        private suspend fun create(body: PracticeBody): Result<CreatedReply> {
            val listed =
                state.value.page
                    ?.packages
                    .orEmpty()
                    .map { it.id }
            val sent = Unanswered(body, made + listed)
            val reply = practice.createPractice(code, body).onSuccess { made += it.id }
            val error = reply.exceptionOrNull()
            val answered = error == null || (error is ApiError && error.status < SERVER_ERROR)
            unanswered = sent.takeUnless { answered }
            val found = if (answered) null else find(sent).getOrNull()
            return found?.let { Result.success(it) } ?: reply
        }

        private suspend fun find(sent: Unanswered): Result<CreatedReply?> =
            practice.practice(code, null).map { page ->
                madePractice(page, sent.known, sent.body)?.let { row ->
                    unanswered = null
                    made += row.id
                    CreatedReply(id = row.id)
                }
            }

        private data class Unanswered(
            val body: PracticeBody,
            val known: Set<Long>,
        )

        override fun afterWrite() {
            super.afterWrite()
            val sent = state.value.dialog as? PracticeDialog.Sent ?: return
            viewModelScope.launch {
                val login = practice.practicePackage(code, sent.id).getOrNull()?.childLogin ?: return@launch
                updateState { if (it.dialog == sent) it.copy(dialog = sent.copy(childLogin = login)) else it }
            }
        }

        /** A draft from the Bank Soal, continued in the builder (the path opens the app's screen). */
        fun openWeb(path: String) = emit(PortalEffect.OpenWeb(path))

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_COPY = "copyFrom"
            const val ARG_CREATE = "create"
            const val ARG_SUBJECT = "subject"

            /** "Dari soal saya": the builder (web `mitra.packages.create` with `jenis=latihan`). */
            const val BUILD_PATH = "paket/susun?jenis=latihan"

            /** The other ways of "Beri Latihan" in a keluarga. */
            const val DISCOVER_PATH = "temukan-soal"
            const val WRITE_PATH = "bank-soal/tulis"
            const val AI_PATH = "bank-soal/ai"
            const val BANK_PATH = "bank-soal"

            private const val SERVER_ERROR = 500

            private val FORM_FIELDS =
                setOf(
                    "name",
                    "description",
                    "category_id",
                    "timer_mode",
                    "duration_minutes",
                    "per_question_seconds",
                    "allow_retry",
                    "rules",
                    "class_ids",
                )

            /** The fields of the form, with each rule's own (`rules.0.subject_id`, …). */
            fun fieldsOf(draft: PracticeDraft): Set<String> =
                FORM_FIELDS +
                    draft.rules.indices.flatMap { index ->
                        RULE_FIELDS.map { "rules.$index.$it" }
                    }

            private val RULE_FIELDS = listOf("subject_id", "topic_id", "difficulty_level", "question_count")
        }
    }

/** One Latihan has only the confirmation of Arsipkan to open over it. */
enum class PracticeDetailDialog { Archive, }

/**
 * One Latihan sekolah (web Mitra/Practice/Show): its rules or questions, who gets it, and how the students did. The
 * member who may manage it changes its classes and archives it; Buat Salinan of a Latihan from Gotest topics opens the
 * rule form filled in.
 */
@HiltViewModel
class PracticeDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val practice: MitraPracticeRepository,
    ) : PortalPageViewModel<PracticeDetailPage, PracticeDetailDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true
        val packageId: Long = checkNotNull(savedStateHandle[ARG_PACKAGE])

        private val mutableTargets = MutableStateFlow<Set<Long>>(emptySet())

        /** The classes ticked under Untuk; ticks that differ from the server's are not saved yet. */
        val targets: StateFlow<Set<Long>> = mutableTargets.asStateFlow()

        private var saved: Set<Long>? = null

        init {
            start()
        }

        override suspend fun fetch(): Result<PracticeDetailPage> =
            practice.practicePackage(code, packageId).onSuccess { page ->
                // What the server holds is what the ticks start from (web useForm); unsaved ticks stay through a
                // reload, without classes no longer listed.
                val server = page.practice.targetIds.toSet()
                val ticks = mutableTargets.value
                mutableTargets.value =
                    if (saved == null || ticks == saved) server else ticks intersect page.classes.map { it.id }.toSet()
                saved = server
            }

        fun toggleTarget(id: Long) = mutableTargets.update { it.toggled(id) }

        fun saveTargets() =
            write(setOf(FIELD_CLASSES), { practice.updateTargets(code, packageId, targets.value.toList()) })

        fun archive() = write(call = { practice.archivePractice(code, packageId) })

        /** A part on gotest.id: Ubah Soal, Buat Salinan of a built Latihan, Statistik. */
        fun openWeb(path: String) = emit(PortalEffect.OpenWeb(path))

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_PACKAGE = "packageId"
            const val FIELD_CLASSES = "class_ids"
        }
    }
