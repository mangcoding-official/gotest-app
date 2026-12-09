package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BULK_TOPIC
import com.gotest.app.feature.mitra.domain.FromExamPage
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.MitraBankRepository
import com.gotest.app.feature.mitra.domain.bulkBody
import com.gotest.app.feature.mitra.domain.plainText
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

/** After the copy: "N soal disalin. Beri topik sekarang?", then the topic sheet. */
sealed interface FromExamDialog {
    data class Copied(
        val ids: List<Long>,
        val giving: Boolean = false,
    ) : FromExamDialog
}

/**
 * Ambil dari Ujian (web Mitra/Bank/FromExam, T-059): pick a paper, tick its questions, and copy them into the Bank Soal
 * (a copy; changing it leaves the paper as it was), then give them a topic or leave it for later.
 */
@HiltViewModel
class FromExamViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val bank: MitraBankRepository,
        library: MitraBankLibraryRepository,
    ) : PortalPageViewModel<FromExamPage, FromExamDialog>() {
        val code: String = checkNotNull(savedStateHandle["code"])
        private val paperId = MutableStateFlow<Long?>(null)
        private val ticked = MutableStateFlow<Set<Long>>(emptySet())
        val chosen: StateFlow<Set<Long>> = ticked.asStateFlow()
        val topicMaker = TopicMaker(viewModelScope) { c, s, t -> library.createTopic(code, c, s, t) }

        init {
            start()
        }

        override suspend fun fetch(): Result<FromExamPage> = bank.fromExam(code, paperId.value)

        /** A paper's questions, or back to the papers with null. */
        fun openPaper(id: Long?) {
            paperId.value = id
            ticked.value = emptySet()
            retry()
        }

        fun toggle(id: Long) = ticked.update { if (id in it) it - id else it + id }

        fun toggleAll() {
            val all =
                state.value.page
                    ?.questions
                    ?.map { it.id }
                    .orEmpty()
                    .toSet()
            ticked.value = if (ticked.value == all) emptySet() else all
        }

        /** Salin N soal ke Bank Soal. */
        fun copy() {
            val paper = state.value.page?.paper ?: return
            val body =
                buildJsonObject {
                    put("assessmentId", paper.id)
                    put("questionIds", JsonArray(ticked.value.map(::JsonPrimitive)))
                }
            write(setOf("questionIds", "assessmentId", "plan"), { bank.copyFromExam(code, body) }) { reply ->
                ticked.value = emptySet()
                FromExamDialog.Copied(reply.ids)
            }
        }

        fun give() =
            updateState { state -> state.copy(dialog = (state.dialog as? FromExamDialog.Copied)?.copy(giving = true)) }

        /** Pindahkan: the copies get the topic, then the Bank Soal opens. */
        fun move(topicId: Long?) {
            val dialog = state.value.dialog as? FromExamDialog.Copied ?: return
            write(call = { bank.bulk(code, bulkBody(dialog.ids, BULK_TOPIC, topicId)) }) { done() }
        }

        private fun done(): FromExamDialog? {
            emit(PortalEffect.Closed)
            return null
        }

        /** Nanti: to the Bank Soal. */
        fun later() = emit(PortalEffect.Closed)
    }

@Composable
fun FromExamRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FromExamViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val chosen by viewModel.chosen.collectAsStateWithLifecycle()
    val maker by viewModel.topicMaker.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onClose = onBack)
    val page = state.page
    FromExamScreen(
        state = state,
        chosen = chosen,
        actions =
            FromExamActions(
                // Back from a paper goes to the papers (web "Pilih naskah lain").
                frame =
                    PortalFrameActions({
                        if (page?.paper !=
                            null
                        ) {
                            viewModel.openPaper(null)
                        } else {
                            onBack()
                        }
                    }, viewModel::retry, viewModel::pullRefresh),
                onOpenPaper = viewModel::openPaper,
                onToggle = viewModel::toggle,
                onToggleAll = viewModel::toggleAll,
                onCopy = viewModel::copy,
                onGive = viewModel::give,
                onMove = viewModel::move,
                onLater = viewModel::later,
                onCreateTopic = { fields -> viewModel.topicMaker.make(fields) { viewModel.move(it.id) } },
            ),
        maker = maker,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Everything Ambil dari Ujian does. */
data class FromExamActions(
    val frame: PortalFrameActions,
    val onOpenPaper: (Long?) -> Unit = {},
    val onToggle: (Long) -> Unit = {},
    val onToggleAll: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onGive: () -> Unit = {},
    val onMove: (Long?) -> Unit = {},
    val onLater: () -> Unit = {},
    val onCreateTopic: (TopicFields) -> Unit = {},
)

/** The papers, or the questions of one with their checks and "Salin N soal ke Bank Soal". */
@Composable
fun FromExamScreen(
    state: PortalPageState<FromExamPage, FromExamDialog>,
    chosen: Set<Long>,
    actions: FromExamActions,
    maker: TopicMakerState,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.bank_from_exam),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = state.page?.paper?.title,
    ) { page ->
        val paper = page.paper
        if (paper == null) {
            if (page.papers.isEmpty()) Body(stringResource(R.string.bank_from_exam_none))
            page.papers.forEach { item ->
                PortalItemCard(
                    title = item.title,
                    onOpen = { actions.onOpenPaper(item.id) },
                    lines = listOf(stringResource(R.string.content_questions, item.questions)),
                )
            }
            return@PortalPageFrame
        }
        FromExamQuestions(page, chosen, actions)
        state.errors.values
            .firstOrNull()
            ?.let { FieldError(it) }
        GotestButton(
            text =
                if (state.busy) {
                    stringResource(R.string.bank_from_exam_copying)
                } else {
                    stringResource(R.string.bank_from_exam_copy, chosen.size)
                },
            onClick = actions.onCopy,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
            enabled = !state.busy && chosen.isNotEmpty(),
        )
    }
    val dialog = state.dialog as? FromExamDialog.Copied
    if (dialog != null) CopiedDialog(dialog, state, maker, actions)
}

/** The paper's questions in order, each with its check and its passage. */
@Composable
private fun FromExamQuestions(
    page: FromExamPage,
    chosen: Set<Long>,
    actions: FromExamActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        Body(stringResource(R.string.bank_from_exam_note))
        val sorted = page.questions.sortedBy { it.position }
        if (sorted.isNotEmpty()) {
            PlanCheckRow(stringResource(R.string.bank_from_exam_all), chosen.size == sorted.size, actions.onToggleAll)
        }
        sorted.forEachIndexed { index, question ->
            val group = page.groups.firstOrNull { it.id == question.groupId }
            val groupName =
                group?.let {
                    it.title?.takeIf(String::isNotBlank)
                        ?: plainText(
                            it.passage,
                        ).take(GROUP_EXCERPT).ifEmpty { stringResource(R.string.bank_picture_passage) }
                }
            QuestionCard(
                spec =
                    QuestionCardSpec(
                        prompt = "${index + 1}. ${question.prompt.orEmpty()}",
                        type = question.type,
                        topicName = null,
                        creatorName = null,
                        note = groupName?.let { stringResource(R.string.bank_passage_line, it) },
                    ),
                onClick = { actions.onToggle(question.id) },
                selected = question.id in chosen,
            )
        }
    }
}

/** "N soal disalin. Beri topik sekarang?" with Nanti, then the topic sheet. */
@Composable
private fun CopiedDialog(
    dialog: FromExamDialog.Copied,
    state: PortalPageState<FromExamPage, FromExamDialog>,
    maker: TopicMakerState,
    actions: FromExamActions,
) {
    if (dialog.giving) {
        TopicPickerSheet(
            topics = maker.with(state.page?.topics.orEmpty()),
            selected = null,
            maker = maker,
            actions = TopicPickerActions(actions.onMove, actions.onCreateTopic, actions.onLater),
        )
    } else {
        PortalFormSheet(
            spec =
                PortalFormSpec(
                    stringResource(R.string.bank_from_exam_done, dialog.ids.size),
                    stringResource(R.string.bank_from_exam_give),
                    "",
                ),
            busy = state.busy,
            onSubmit = actions.onGive,
            onDismiss = actions.onLater,
        ) {
            GotestButton(
                text = stringResource(R.string.bank_from_exam_later),
                onClick = actions.onLater,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
    }
}

private const val GROUP_EXCERPT = 60
