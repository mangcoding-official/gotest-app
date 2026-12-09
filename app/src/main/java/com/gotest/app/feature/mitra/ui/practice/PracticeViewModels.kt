package com.gotest.app.feature.mitra.ui.practice

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticePage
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
import javax.inject.Inject

/** What opens over the Latihan list: how to make one (S7), then the rule form of "Ambil acak dari soal Gotest". */
sealed interface PracticeDialog {
    data object Choose : PracticeDialog

    data class Form(
        val draft: PracticeDraft,
    ) : PracticeDialog
}

/**
 * Latihan sekolah (web Mitra/Practice/Index, T-058 A4-3): the Mitra's Latihan, Buat Latihan from Gotest topics, and
 * Buat Salinan of one ([ARG_COPY], web `?salin=`). A Latihan from the Bank Soal is built on gotest.id.
 */
@HiltViewModel
class PracticeViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val practice: MitraPracticeRepository,
    ) : PortalPageViewModel<PracticePage, PracticeDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** The portal pages the Mitra has (`pages` in `GET /akun`), from the route. */
        val pages: PortalPages = savedStateHandle.portalPages()
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true

        /** Buat Salinan opens once (S2): the list loads again without it afterwards. */
        private var copyFrom: Long? = savedStateHandle[ARG_COPY]

        init {
            start()
        }

        override suspend fun fetch(): Result<PracticePage> =
            practice.practice(code, copyFrom).onSuccess { page ->
                if (copyFrom == null) return@onSuccess
                copyFrom = null
                val copy = page.copyFrom
                if (copy != null && page.canCreate) {
                    open(PracticeDialog.Form(PracticeDraft.of(page.categories, classes(page), copy)))
                }
            }

        /** The classes a Latihan may be given to; none in a Mitra without Kelas (`pages.classes`, a keluarga). */
        private fun classes(page: PracticePage) = if (pages.classes) page.classes else emptyList()

        fun openCreate() {
            if (state.value.page?.canCreate == true) open(PracticeDialog.Choose)
        }

        /** "Ambil acak dari soal Gotest": the rule form on the first category. */
        fun chooseGotest() {
            val page = state.value.page ?: return
            open(PracticeDialog.Form(PracticeDraft.of(page.categories, classes(page))))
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

        /** Terbitkan: the new Latihan opens, as on the web. */
        fun submit() {
            val dialog = state.value.dialog as? PracticeDialog.Form ?: return
            write(fieldsOf(dialog.draft), { practice.createPractice(code, dialog.draft.body()) }) { reply ->
                emit(PortalEffect.OpenItem(reply.id))
                null
            }
        }

        /** A draft from the Bank Soal, continued in the builder (the path opens the app's screen). */
        fun openWeb(path: String) = emit(PortalEffect.OpenWeb(path))

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_COPY = "copyFrom"

            /** "Dari soal saya": the builder (web `mitra.packages.create` with `jenis=latihan`). */
            const val BUILD_PATH = "paket/susun?jenis=latihan"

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
