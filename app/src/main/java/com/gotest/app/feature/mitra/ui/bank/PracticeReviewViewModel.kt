package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import com.gotest.app.core.network.ApiError
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.FamilyChildren
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.PublishBody
import com.gotest.app.feature.mitra.domain.SectionDraft
import com.gotest.app.feature.mitra.domain.keepPassagesTogether
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Who the Latihan is for; empty when the children cannot be read, and it then says "Semua anak". */
@Immutable
data class PracticeReviewPage(
    val children: List<FamilyChild> = emptyList(),
)

/** The Latihan as it is put together, and how giving it went. */
@Immutable
data class PracticeReview(
    val draft: BuilderDraft? = null,
    /** The last try did not get through: the bar says so with "Coba lagi". */
    val failed: Boolean = false,
    /** The server's sentence for it; null when offline. */
    val reason: String? = null,
    val sent: Boolean = false,
)

/**
 * Tinjau Latihan of a keluarga (T-071 D4): questions of the Bank Soal become one Latihan through the package builder,
 * saved as a draft with its questions and then published to every child. The draft's id is kept, so "Coba lagi" goes
 * on with the same draft and never makes a second one.
 */
@HiltViewModel
class PracticeReviewViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val bank: MitraBankRepository,
        private val packages: MitraPackagesRepository,
        private val family: FamilyChildren,
    ) : PortalPageViewModel<PracticeReviewPage, Unit>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        private val questions: String = savedStateHandle[ARG_QUESTIONS] ?: ""
        private val reviewing = MutableStateFlow(PracticeReview())
        val review: StateFlow<PracticeReview> = reviewing.asStateFlow()

        init {
            start()
        }

        override suspend fun fetch(): Result<PracticeReviewPage> {
            val known = reviewing.value.draft != null || questions.isEmpty()
            val rows: Result<List<PickRow>> = if (known) Result.success(emptyList()) else pickedRows()
            return rows.map { found ->
                if (reviewing.value.draft == null) reviewing.update { it.copy(draft = reviewDraft(found, today())) }
                PracticeReviewPage(family.of(code).getOrDefault(emptyList()))
            }
        }

        private suspend fun pickedRows(): Result<List<PickRow>> =
            bank.pick(code, mapOf("ids" to questions)).map { it.data }

        fun edit(change: (BuilderDraft) -> BuilderDraft) =
            reviewing.update { now -> now.copy(draft = now.draft?.let(change)) }

        /** "Berikan ke Raka", or "Coba lagi": the draft is saved (made once), then published. */
        fun give() {
            val draft = reviewing.value.draft?.takeIf { it.total > 0 && !state.value.busy } ?: return
            updateState { it.copy(errors = emptyMap()) }
            reviewing.update { it.copy(failed = false, reason = null) }
            busyWhile {
                save(draft)
                    .mapCatching { id -> packages.publish(code, id, PublishBody(emptyList())).getOrThrow() }
                    .onSuccess { reviewing.update { it.copy(sent = true) } }
                    .onFailure(::notSent)
            }
        }

        private suspend fun save(draft: BuilderDraft): Result<Long> {
            val made = savedStateHandle.get<Long>(KEY_DRAFT)
            val saved =
                if (made == null) packages.create(code, draft.body()) else packages.update(code, made, draft.body())
            return saved.map { it.id }.onSuccess { savedStateHandle[KEY_DRAFT] = it }
        }

        private fun notSent(error: Throwable) {
            val api = error as? ApiError
            val errors = api?.fieldErrors?.mapValues { it.value.first() }.orEmpty()
            updateState { it.copy(errors = errors) }
            reviewing.update { it.copy(failed = true, reason = errors.values.firstOrNull() ?: api?.message) }
        }

        private fun today(): LocalDate = LocalDate.now(ZoneId.of("Asia/Jakarta"))

        companion object {
            const val ARG_CODE = "code"
            const val ARG_QUESTIONS = "questions"
            private const val KEY_DRAFT = "practice_draft"
        }
    }

/** The Latihan as it opens: "Latihan 21 Okt" with [rows] in the order they came, a bacaan kept together. */
internal fun reviewDraft(
    rows: List<PickRow>,
    today: LocalDate,
): BuilderDraft =
    BuilderDraft(
        tryout = false,
        name = "Latihan ${GotestFormat.shortDate(today)}",
        sections = listOf(SectionDraft(questions = keepPassagesTogether(rows))),
    )
