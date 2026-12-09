package com.gotest.app.feature.mitra.ui.build

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.BankSentences
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.Draw
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.domain.PublishBody
import com.gotest.app.feature.mitra.domain.PublishReply
import com.gotest.app.feature.mitra.domain.said
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What opens over the builder: Hapus draf, or "Soal Gotest" of a section with its picks. */
sealed interface BuilderDialog {
    data object Delete : BuilderDialog

    data class Gotest(
        val section: Int,
        val subjectId: Long? = null,
        val topicId: Long? = null,
        val level: String? = null,
        val count: String = DEFAULT_DRAW,
    ) : BuilderDialog
}

private const val DEFAULT_DRAW = "10"

/** The package as typed and the step on screen: 1 Isi dasar, 2 Soal, 3 Periksa & Simpan/Terbitkan. */
@Immutable
data class BuilderState(
    val draft: BuilderDraft? = null,
    val step: Int = 1,
)

/**
 * Penyusun paket (web Mitra/Packages/Build, T-059): a Latihan "Pilih soal sendiri" or a Try Out from the Bank Soal with
 * Gotest questions drawn per topic, in three light steps; the draft is saved at every step. A Latihan is published to
 * its classes and opens; a Try Out is published, then scheduled on the Try Out page.
 */
@HiltViewModel
class BuilderViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val packages: MitraPackagesRepository,
        private val bank: MitraBankRepository,
    ) : PortalPageViewModel<BuilderPage, BuilderDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: true
        private var packageId: Long = savedStateHandle[ARG_PACKAGE] ?: 0L
        private var copyOf: Long = savedStateHandle[ARG_COPY] ?: 0L
        private val tryout: Boolean = savedStateHandle[ARG_TRYOUT] ?: false
        private val atQuestions: Boolean = savedStateHandle[ARG_AT_QUESTIONS] ?: false
        private val chosen: List<Long> =
            savedStateHandle
                .get<String>(ARG_QUESTIONS)
                .orEmpty()
                .split(',')
                .mapNotNull { it.toLongOrNull() }
        private val building = MutableStateFlow(BuilderState())
        val builder: StateFlow<BuilderState> = building.asStateFlow()
        private val publishing = MutableStateFlow<PublishReply?>(null)

        /** The package just published: a Latihan opens, a Try Out goes to scheduling. */
        val published: StateFlow<PublishReply?> = publishing.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<BuilderPage> {
            // Buat Salinan of a worked package (web: the copy's builder opens with "Salinan dibuat. …").
            if (copyOf > 0) {
                val copy = packages.copy(code, copyOf).getOrElse { return Result.failure(it) }
                copyOf = 0
                packageId = copy.id
                copy.message?.let { emit(PortalEffect.Message(it)) }
            }
            val call =
                if (packageId >
                    0
                ) {
                    packages.edit(code, packageId, atQuestions)
                } else {
                    packages.builder(code, tryout, chosen)
                }
            return call.onSuccess { page ->
                if (building.value.draft == null) {
                    val step =
                        if (page.startStep == STEP_QUESTIONS &&
                            page.pack != null
                        ) {
                            STEP_QUESTIONS
                        } else {
                            STEP_BASICS
                        }
                    building.value = BuilderState(BuilderDraft.of(page), step)
                }
            }
        }

        fun edit(change: (BuilderDraft) -> BuilderDraft) =
            building.update { now -> now.copy(draft = now.draft?.let(change)) }

        /** Lanjut: the draft is saved, then the next step shows; Kembali goes back without saving. */
        fun goTo(step: Int) {
            if (step < building.value.step) {
                building.update { it.copy(step = step) }
                return
            }
            saveThen { building.update { it.copy(step = step) } }
        }

        /**
         * Saves the draft (a worked package is not saved) and then runs [next] with its id, such as "Tulis soal baru"
         * which needs the saved draft. A refusal shows under its field or above the buttons.
         */
        fun saveThen(next: (Long) -> Unit) {
            val draft = building.value.draft
            if (draft == null || state.value.busy) return
            if (state.value.page?.frozen == true) {
                draft.id?.let(next)
            } else {
                save(draft, next)
            }
        }

        private fun save(
            draft: BuilderDraft,
            next: (Long) -> Unit,
        ) {
            updateState { it.copy(busy = true, errors = emptyMap()) }
            viewModelScope.launch {
                val id = draft.id
                val result =
                    if (id ==
                        null
                    ) {
                        packages.create(code, draft.body())
                    } else {
                        packages.update(code, id, draft.body())
                    }
                result
                    .onSuccess { reply ->
                        building.update { now -> now.copy(draft = now.draft?.copy(id = reply.id)) }
                        updateState { it.copy(busy = false) }
                        next(reply.id)
                    }.onFailure(::refused)
            }
        }

        private fun refused(error: Throwable) {
            val api = error as? ApiError
            val errors =
                when {
                    api == null -> mapOf(PortalPageState.FORM_ERROR to OFFLINE)
                    api.fieldErrors.isEmpty() -> mapOf(PortalPageState.FORM_ERROR to api.message)
                    else -> api.fieldErrors.mapValues { it.value.first() }
                }
            updateState { it.copy(busy = false, errors = errors) }
        }

        /** Questions picked in the Bank Soal for [section]; a Try Out takes their passages whole. */
        fun addPicked(
            section: Int,
            ids: List<Long>,
        ) {
            if (ids.isEmpty()) return
            busyWhile {
                bank
                    .pick(code, mapOf("ids" to ids.joinToString(",")))
                    .mapCatching { page ->
                        val missing = page.data.flatMap { it.passageQuestionIds }.distinct() - ids.toSet()
                        if (!tryout || missing.isEmpty()) {
                            page.data
                        } else {
                            page.data + bank.pick(code, mapOf("ids" to missing.joinToString(","))).getOrThrow().data
                        }
                    }.onSuccess { rows -> edit { it.addQuestions(section, rows) } }
                    .onFailure { emit(PortalEffect.Failed) }
            }
        }

        fun editGotest(dialog: BuilderDialog.Gotest) = updateState { it.copy(dialog = dialog) }

        /** Ambil N soal acak: the draw joins the section; one category per package. */
        fun addDraw(
            categoryId: Long,
            draw: Draw,
        ) {
            val dialog = state.value.dialog as? BuilderDialog.Gotest ?: return
            edit { draft ->
                draft.copy(categoryId = categoryId).section(dialog.section) {
                    it.copy(
                        draws =
                            it.draws + draw,
                    )
                }
            }
            open(null)
        }

        /** Terbitkan (Latihan, to its classes) or Simpan Paket (Try Out): saved first, then published. */
        fun publish() {
            saveThen { id ->
                val draft = building.value.draft ?: return@saveThen
                val body = if (draft.tryout) null else PublishBody(draft.classIds)
                write(PUBLISH_FIELDS, { packages.publish(code, id, body) }, announce = false) { reply ->
                    reply.message?.let { emit(PortalEffect.Message(it)) }
                    publishing.value = reply
                    null
                }
            }
        }

        /** Hapus draf, confirmed: back to the list. */
        fun delete() {
            val id = building.value.draft?.id ?: return
            write(call = { packages.delete(code, id).said(BankSentences.DRAFT_DELETED) }) { _ ->
                emit(PortalEffect.Closed)
                null
            }
        }

        /** Buat Salinan of a worked package: the copy opens in the builder. */
        fun copy() {
            val id = building.value.draft?.id ?: return
            write(call = { packages.copy(code, id) }) { reply ->
                emit(PortalEffect.OpenItem(reply.id))
                null
            }
        }

        override fun afterWrite() = Unit

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_MANAGER = "manager"
            const val ARG_PACKAGE = "packageId"
            const val ARG_TRYOUT = "tryout"
            const val ARG_QUESTIONS = "questions"
            const val ARG_AT_QUESTIONS = "atQuestions"
            const val ARG_COPY = "copyOf"
            const val STEP_BASICS = 1
            const val STEP_QUESTIONS = 2
            const val STEP_CHECK = 3
            private const val OFFLINE = "Belum tersimpan. Periksa koneksi lalu coba lagi."
            val PUBLISH_FIELDS = setOf("class_ids", "sections", "package", "name", "category_id", "plan")
        }
    }
