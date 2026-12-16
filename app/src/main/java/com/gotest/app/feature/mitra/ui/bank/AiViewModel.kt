package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.data.PortalUploads
import com.gotest.app.feature.mitra.domain.AiBackgroundRun
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiForm
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiItemRef
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiPool
import com.gotest.app.feature.mitra.domain.AiSavedReply
import com.gotest.app.feature.mitra.domain.AiSource
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiRepository
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.MitraExamEditorRepository
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.TopicPath
import com.gotest.app.feature.mitra.domain.bankQuestionBody
import com.gotest.app.feature.mitra.ui.exams.EditorState
import com.gotest.app.feature.mitra.ui.exams.ImageTarget
import com.gotest.app.feature.mitra.ui.exams.image
import com.gotest.app.feature.mitra.ui.exams.imageError
import com.gotest.app.feature.mitra.ui.exams.placed
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import javax.inject.Inject

/** What Buat dengan AI works with: its options, the Mitra's topics, and how many questions still fit. */
@Immutable
data class AiWorkPage(
    val ai: AiOptions,
    val topics: List<TopicPath>,
    val remainingSlots: Int,
) {
    /** A generation still made in the background here: no new one starts until it is done. */
    val runningInBackground: AiBackgroundRun? get() = ai.background?.current?.takeIf { it.running }
}

/** The form, where the drafts go (a topic; a paper's drafts may go to the Bank Soal), and the balances shown. */
@Immutable
data class AiSettings(
    val form: AiForm = AiForm(),
    val topicId: Long? = null,
    val toBank: Boolean = false,
    val pools: List<AiPool> = emptyList(),
)

/** The drafts on screen, the error of the last request, and "Ubah dulu" of one draft. */
@Immutable
data class AiWork(
    val generation: AiGeneration? = null,
    val error: String? = null,
    /** "Buat N soal saja" after a refusal for the daily limit or the credit. */
    val allowed: Int? = null,
    val editing: AiDraft? = null,
    val editor: EditorState<QuestionDraft> = EditorState(),
    val editErrors: Map<String, String> = emptyMap(),
)

/**
 * Buat dengan AI of the Bank Soal (web Mitra/Bank/Ai) or of an Ujian paper or quiz (web AiGeneratePanel in the editor,
 * through `GET ujian/{a}/sumber-soal`), T-059: the request form, the drafts made one group per request (Buat cepat) or
 * by the server ([follower], Buat di latar belakang), then each draft saved as it came or after "Ubah dulu", several at
 * once, fixed, made again, or thrown away. No price or link to buy credit (API-K12).
 */
@HiltViewModel
class AiViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val ai: MitraAiRepository,
        private val library: MitraBankLibraryRepository,
        private val bank: MitraBankRepository,
        private val parts: MitraExamEditorRepository,
        private val uploads: PortalUploads,
    ) : PortalPageViewModel<AiWorkPage, Unit>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        /** A pengelola: "Pakai kunci sendiri" opens the Mitra's Kunci AI (pengelola only, like its API). */
        val manager: Boolean = savedStateHandle[ARG_MANAGER] ?: false
        private val paperId: Long = savedStateHandle[ARG_PAPER] ?: 0L
        val target: AiTarget = if (paperId > 0) AiTarget.Paper(paperId) else AiTarget.Bank
        private val settingState = MutableStateFlow(AiSettings(toBank = target == AiTarget.Bank))
        val settings: StateFlow<AiSettings> = settingState.asStateFlow()
        private val workState = MutableStateFlow(AiWork())
        val work: StateFlow<AiWork> = workState.asStateFlow()
        val runner = AiRunner(viewModelScope)
        val follower = AiFollower(viewModelScope, runner, { ai.generation(code, target, it) }, ::show, ::failed)
        val topicMaker = TopicMaker(viewModelScope) { c, s, t -> library.createTopic(code, c, s, t) }

        /** "Jadikan Latihan" of a keluarga (T-071 D5). */
        val practice: AiPractice =
            AiPractice(
                basket = PracticeBasket(savedStateHandle),
                generation = { workState.value.generation },
                busyWhile = { block ->
                    workState.update { it.copy(error = null) }
                    busyWhile(block)
                },
                saveAll = { onlyPassed -> keepMany(onlyPassed) },
                saveOne = { draft -> keepOne(draft) },
            )

        /** The drafts go to the Bank Soal: the bank's own page, or a paper's with "Ke Bank Soal". */
        private val toBank: Boolean get() = target == AiTarget.Bank || settingState.value.toBank

        init {
            start()
        }

        override suspend fun fetch(): Result<AiWorkPage> {
            val page =
                when (target) {
                    AiTarget.Bank -> {
                        ai.bankPage(code).map { AiWorkPage(it.ai, it.topics, it.remainingSlots) }
                    }

                    is AiTarget.Paper -> {
                        library.sources(code, target.paperId).mapCatching { sources ->
                            val options = sources.ai ?: throw ApiError(NOT_FOUND, UNAVAILABLE, "ai_unavailable")
                            AiWorkPage(options, sources.bank?.topics.orEmpty(), options.maxPerRequest)
                        }
                    }
                }
            return page.onSuccess { loaded ->
                if (settingState.value.form.model
                        .isEmpty() &&
                    settingState.value.form.creditModel
                        .isEmpty()
                ) {
                    begin(loaded)
                }
            }
        }

        private fun begin(page: AiWorkPage) {
            settingState.update {
                it.copy(
                    form = AiForm.start(page.ai, page.remainingSlots, null),
                    pools = page.ai.credit.pools,
                )
            }
            val asked = savedStateHandle.get<Long>(KEY_GENERATION)?.takeIf { it > 0 }
            // Lanjutkan from the Riwayat (T-069): the server made the next group; the rest goes on as Buat cepat does.
            if (asked != null && savedStateHandle.get<Boolean>(KEY_RESUME) == true) {
                savedStateHandle[KEY_RESUME] = false
                steps(CONTINUE_STEP) { ai.generation(code, target, asked) }
                return
            }
            // Opened again, from a notice, or a generation made in the background that finished and is not opened yet.
            val reopened =
                asked
                    ?: page.ai.background
                        ?.current
                        ?.takeIf { !it.running }
                        ?.id
                    ?: return
            viewModelScope.launch {
                ai.generation(code, target, reopened).onSuccess { generation ->
                    show(generation)
                    if (generation.inBackground) follower.follow(generation.id, waitFirst = true)
                }
            }
        }

        /** The form, the topic, or where the drafts go. */
        fun settings(change: (AiSettings) -> AiSettings) = settingState.update(change)

        /** Buat soal, or "Buat N soal saja" with [count]. */
        fun generate(count: Int? = null) {
            val page = state.value.page ?: return
            val form = settingState.value.form
            if (count != null) settingState.update { it.copy(form = form.copy(count = count.toString())) }
            val body = form.body(page.ai, count ?: form.countValue)
            key = form.credentialId.takeIf { form.sourceFor(page.ai) == AiSource.Key }
            if (form.inBackground) {
                startBackground(body)
            } else {
                steps(FIRST_STEP) { ai.start(code, target, JsonObject(body + ("step" to JsonPrimitive(true)))) }
            }
        }

        /** Buat di latar belakang: the server makes every group; this screen only follows it. */
        private fun startBackground(body: JsonObject) {
            if (runner.state.value.running || state.value.busy) return
            workState.update { it.copy(error = null, allowed = null) }
            busyWhile {
                ai
                    .start(code, target, body)
                    .onSuccess { generation ->
                        show(generation)
                        follower.follow(generation.id, waitFirst = true)
                    }.onFailure(::failed)
            }
        }

        /** The key that pays, kept for Lanjutkan and Perbaiki (a reopened generation says 0). */
        private var key: Long? = null

        /** Lanjutkan N soal lagi. */
        fun proceed() {
            val generation = workState.value.generation ?: return
            steps(CONTINUE_STEP) { ai.proceed(code, target, generation.id, keyBody()) }
        }

        private fun keyBody(): JsonObject =
            buildJsonObject {
                key?.let { put("credential_id", it) }
                put("step", true)
            }

        private fun steps(
            first: String,
            call: suspend () -> Result<AiGeneration>,
        ) {
            if (runner.state.value.running) return
            workState.update { it.copy(error = null, allowed = null) }
            viewModelScope.launch {
                runner
                    .run(first, call, { ai.proceed(code, target, it.id, keyBody()) }) { generation -> show(generation) }
                    .onFailure { error -> failed(error) }
            }
        }

        private fun show(generation: AiGeneration) {
            savedStateHandle[KEY_GENERATION] = generation.id
            workState.update { it.copy(generation = generation) }
            val paid = generation.credit ?: return
            settingState.update { now ->
                now.copy(
                    pools =
                        now.pools.map {
                            if (it.type ==
                                paid.wallet
                            ) {
                                it.copy(balance = paid.balance)
                            } else {
                                it
                            }
                        },
                )
            }
        }

        private fun failed(error: Throwable) {
            val allowed = ((error as? ApiError)?.details?.get("remaining") as? JsonPrimitive)?.intOrNull
            workState.update { it.copy(error = AiRunner.errorText(error), allowed = allowed) }
        }

        /** Perbaiki or Buat ulang ([regenerate]) of drafts that did not pass. */
        fun revise(
            ids: List<Long>,
            regenerate: Boolean,
        ) {
            val generation = workState.value.generation ?: return
            if (ids.isEmpty() || state.value.busy) return
            workState.update { it.copy(error = null) }
            busyWhile {
                runner
                    .revise(ids, regenerate, generation.batchSize) { chunk ->
                        val body =
                            buildJsonObject {
                                put("item_ids", JsonArray(chunk.map(::JsonPrimitive)))
                                put("mode", if (regenerate) "regenerate" else "fix")
                                key?.let { put("credential_id", it) }
                            }
                        ai.revise(code, target, generation.id, body)
                    }?.onSuccess(::show)
                    ?.onFailure(::failed)
            }
        }

        /** Simpan ke Bank Soal or ke naskah, as the draft came. */
        fun saveAsIs(draft: AiDraft) {
            val generation = workState.value.generation ?: return
            val body = JsonObject(draft.data + extra())
            save(AiItemRef(generation.id, draft.id, toBank), body, draft.id)
        }

        /** What every save sends besides the draft: the bank topic. */
        private fun extra(): Map<String, JsonPrimitive> =
            if (toBank) {
                settingState.value.topicId
                    ?.let {
                        mapOf(
                            "partnerTopicId" to JsonPrimitive(it),
                        )
                    }.orEmpty()
            } else {
                emptyMap()
            }

        private fun save(
            item: AiItemRef,
            body: JsonObject,
            draftId: Long,
        ) {
            if (state.value.busy) return
            busyWhile {
                ai
                    .save(code, target, item, body)
                    .onSuccess { reply ->
                        drop(draftId)
                        if (target == AiTarget.Bank) practice.basket.add(listOf(reply.id))
                        workState.update { it.copy(editing = null, editor = EditorState(), editErrors = emptyMap()) }
                        reply.message?.let { emit(PortalEffect.Message(it)) }
                    }.onFailure { error ->
                        val api = error as? ApiError
                        val errors = api?.fieldErrors?.mapValues { it.value.first() }.orEmpty()
                        if (workState.value.editing != null && errors.isNotEmpty()) {
                            workState.update { it.copy(editErrors = errors) }
                        } else {
                            workState.update {
                                it.copy(
                                    error = errors.values.firstOrNull() ?: AiRunner.errorText(error),
                                )
                            }
                        }
                    }
            }
        }

        private fun drop(draftId: Long) =
            workState.update { now ->
                now.copy(
                    generation =
                        now.generation?.let { g ->
                            g.copy(
                                items =
                                    g.items.filter {
                                        it.id !=
                                            draftId
                                    },
                            )
                        },
                )
            }

        /** One ticked draft of "Jadikan Latihan", as it came. */
        private suspend fun keepOne(draft: AiDraft): Result<Unit> {
            val item = AiItemRef(workState.value.generation?.id ?: 0, draft.id, toBank)
            return ai
                .save(code, target, item, JsonObject(draft.data + extra()))
                .onSuccess { reply ->
                    drop(draft.id)
                    practice.basket.add(listOf(reply.id))
                }.onFailure { error -> workState.update { it.copy(error = AiRunner.errorText(error)) } }
                .map { }
        }

        /**
         * Every draft, or those that passed, of "Jadikan Latihan". The server leaves out a draft it cannot save and
         * says how many; those are read again, so they stay on screen.
         */
        private suspend fun keepMany(onlyPassed: Boolean): Result<Unit> {
            val generation = workState.value.generation ?: return Result.success(Unit)
            val asked = generation.items.count { it.passed || !onlyPassed }
            return sendMany(generation, onlyPassed)
                .onSuccess { reply ->
                    practice.basket.add(reply.questionIds)
                    if (reply.questionIds.size < asked) {
                        reply.message?.let { emit(PortalEffect.Message(it)) }
                        ai.generation(code, target, generation.id).onSuccess(::show)
                    }
                }.map { }
        }

        /** "Simpan yang lolos" ([onlyPassed]) or "Simpan semua". */
        fun saveMany(onlyPassed: Boolean) {
            val generation = workState.value.generation ?: return
            busyWhile {
                sendMany(generation, onlyPassed).onSuccess { reply ->
                    reply.message?.let { emit(PortalEffect.Message(it)) }
                }
            }
        }

        private suspend fun sendMany(
            generation: AiGeneration,
            onlyPassed: Boolean,
        ): Result<AiSavedReply> {
            val body =
                buildJsonObject {
                    put("only_passed", onlyPassed)
                    extra().forEach { (name, value) -> put(name, value) }
                    if (toBank && target is AiTarget.Paper) put("tujuan", "bank")
                }
            return ai
                .saveMany(code, target, generation.id, body)
                .onSuccess {
                    val left = if (onlyPassed) generation.items.filter { !it.passed } else emptyList()
                    workState.update { it.copy(generation = generation.copy(items = left)) }
                }.onFailure { error -> workState.update { it.copy(error = AiRunner.errorText(error)) } }
        }

        fun discard(draft: AiDraft) {
            val generation = workState.value.generation ?: return
            viewModelScope.launch {
                ai
                    .discard(code, target, AiItemRef(generation.id, draft.id))
                    .onSuccess { drop(draft.id) }
                    .onFailure { error -> workState.update { it.copy(error = AiRunner.errorText(error)) } }
            }
        }

        /** "Ubah dulu" of [draft] in the usual form, or back to the drafts with null. */
        fun startEdit(draft: AiDraft?) {
            val page = state.value.page
            val question = draft?.asQuestion()
            val form =
                question?.let {
                    QuestionDraft
                        .of(
                            it,
                            page?.ai?.withExplanation == true,
                        )?.copy(bank = toBank, id = null)
                }
            workState.update {
                it.copy(
                    editing = draft,
                    editor = EditorState(draft = form, unsupported = draft != null && form == null),
                    editErrors = emptyMap(),
                )
            }
        }

        fun editDraft(draft: QuestionDraft) = workState.update { it.copy(editor = it.editor.copy(draft = draft)) }

        /** Simpan of the changed draft: to the bank with its topic, or to the paper with its points. */
        fun saveEdit() {
            val now = workState.value
            if (now.editor.uploading != null) return
            val generation = now.generation
            val item = now.editing
            val draft = now.editor.draft
            if (generation == null || item == null || draft == null) return
            val body = if (toBank) bankQuestionBody(draft, settingState.value.topicId, null) else draft.body()
            save(AiItemRef(generation.id, item.id, toBank), body, item.id)
        }

        fun clearImageError() = workState.update { it.copy(editor = it.editor.copy(imageError = null)) }

        /** A picture for the changed draft: the Bank Soal's folder, or the paper's. */
        fun upload(
            uri: String,
            at: ImageTarget,
        ) {
            if (workState.value.editor.uploading != null) return
            workState.update { it.copy(editor = it.editor.copy(uploading = at, imageError = null)) }
            viewModelScope.launch {
                val problem =
                    uploads
                        .image(uri)
                        .mapCatching { file ->
                            if (toBank) {
                                bank
                                    .uploadImage(
                                        code,
                                        file,
                                    ).getOrThrow()
                            } else {
                                parts.uploadImage(code, paperId, file).getOrThrow()
                            }
                        }.fold(
                            onSuccess = { media ->
                                workState.update { now ->
                                    now.copy(editor = now.editor.copy(draft = now.editor.draft?.placed(at, media)))
                                }
                                null
                            },
                            onFailure = ::imageError,
                        )
                workState.update { it.copy(editor = it.editor.copy(uploading = null, imageError = problem)) }
            }
        }

        /** Buat lagi: the form again. */
        fun again() {
            savedStateHandle.remove<Long>(KEY_GENERATION)
            follower.stop()
            runner.reset()
            practice.basket.clear()
            workState.value = AiWork()
        }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_PAPER = "paperId"
            const val ARG_MANAGER = "manager"

            /** The generation to open (a notice): also where the one on screen is kept. */
            const val KEY_GENERATION = "generation"

            /** Lanjutkan from the Riwayat: [KEY_GENERATION] goes on with its next groups once (T-069). */
            const val KEY_RESUME = "resume"
            private const val NOT_FOUND = 404
            private const val UNAVAILABLE = "Pembuatan soal dengan AI belum tersedia untuk akun Anda."
            private const val FIRST_STEP = "Menyiapkan kisi-kisi dan contoh soal"
            private const val CONTINUE_STEP = "Melanjutkan"
        }
    }
