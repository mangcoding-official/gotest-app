package com.gotest.app.feature.mitra.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.QuizPage
import com.gotest.app.feature.mitra.domain.QuizPreviewPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.bank.PaperSourcesViewModel
import com.gotest.app.feature.mitra.ui.exams.NoticeEffect
import com.gotest.app.feature.mitra.ui.exams.PaperContent
import com.gotest.app.feature.mitra.ui.exams.PaperEditorTarget
import com.gotest.app.feature.mitra.ui.exams.PaperListActions
import com.gotest.app.feature.mitra.ui.exams.PaperListWiring
import com.gotest.app.feature.mitra.ui.exams.PaperQuestions
import com.gotest.app.feature.mitra.ui.exams.RemoveConfirm
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.domain.ExamBlock
import com.gotest.app.feature.ruang.domain.ExamContent
import com.gotest.app.feature.ruang.domain.ExamItem
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.work.ExamAnswerArea
import com.gotest.app.feature.ruang.ui.work.ExamImage

/** Where the quiz page leads: back, its Pratinjau, an editor of its questions, and the web editor. */
data class QuizNavigation(
    val onBack: () -> Unit,
    val onOpenPreview: () -> Unit,
    /** A path under `/mitra/{code}`. */
    val onOpenWeb: (path: String) -> Unit,
    /** An editor of the quiz's own paper [paperId]. */
    val onOpenEditor: (paperId: Long, target: PaperEditorTarget) -> Unit = { _, _ -> },
    /** Ambil dari Bank Soal or Buat dengan AI for the quiz's own paper (T-059). */
    val onOpenBankPick: (paperId: Long) -> Unit = {},
    val onOpenAi: (paperId: Long) -> Unit = {},
)

@Composable
fun QuizRoute(
    navigation: QuizNavigation,
    modifier: Modifier = Modifier,
    viewModel: QuizViewModel = hiltViewModel(),
    notice: String? = null,
    onNoticeClear: () -> Unit = {},
    sourcesViewModel: PaperSourcesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sources by sourcesViewModel.sources.collectAsStateWithLifecycle()
    val quizPaper = state.page?.assessment?.id ?: 0L
    LaunchedEffect(viewModel.code, quizPaper) { sourcesViewModel.load(viewModel.code, quizPaper) }
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenWeb = navigation.onOpenWeb)
    NoticeEffect(notice, snackbar, onNoticeClear)
    // Back from an editor or the web editor: the questions written there.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val openEditor = { target: PaperEditorTarget ->
        val paperId = state.page?.assessment?.id
        if (paperId != null) navigation.onOpenEditor(paperId, target) else viewModel.openWeb()
    }
    QuizScreen(
        state = state,
        words = portalWords(viewModel.family),
        frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
        actions =
            QuizActions(
                onPreview = navigation.onOpenPreview,
                onOpen = viewModel::open,
                onFollowing = viewModel::sendFollowing,
                onRemove = viewModel::remove,
                list =
                    PaperListWiring(
                        onOpenEditor = openEditor,
                        onAsk = viewModel::ask,
                        onOpenWeb = viewModel::openWeb,
                        onMove = viewModel::move,
                        onMoveInGroup = viewModel::moveInGroup,
                    ).actions()
                        .copy(
                            onFromBank = { navigation.onOpenBankPick(quizPaper) }.takeIf { sources?.bank != null },
                            onAi = { navigation.onOpenAi(quizPaper) }.takeIf { sources?.ai != null },
                        ),
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

data class QuizActions(
    val onPreview: () -> Unit = {},
    val onOpen: (QuizDialog?) -> Unit = {},
    val onFollowing: () -> Unit = {},
    /** Hapus confirmed. */
    val onRemove: () -> Unit = {},
    val list: PaperListActions = PaperListActions(),
)

/**
 * The quiz of a task (web Mitra/Exams/Edit in quiz mode): its notes, Pratinjau and "Pakai soal ini untuk minggu
 * berikutnya", and its questions and passages in order with Tambah Soal, Tambah Naratif, Ubah, Hapus, Naik, Turun,
 * and Perbaiki kunci once worked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizScreen(
    state: PortalPageState<QuizPage, QuizDialog>,
    words: PortalWords,
    frame: PortalFrameActions,
    actions: QuizActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = page?.task?.title ?: stringResource(R.string.task_type_quiz),
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = page?.let { stringResource(R.string.plans_quiz_subtitle, it.questions.size) },
    ) { quiz ->
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            if (quiz.questions.isNotEmpty()) PlainButton(stringResource(R.string.plans_quiz_preview), actions.onPreview)
            if (quiz.canSendFollowing) {
                PlainButton(stringResource(R.string.plans_quiz_following), {
                    actions.onOpen(QuizDialog.Following)
                }, enabled = !state.busy)
            }
        }
        QuizNotes(quiz, words)
        PaperQuestions(
            content =
                PaperContent(
                    groups = quiz.groups,
                    questions = quiz.questions,
                    locked = quiz.locked,
                    canWrite = quiz.canManage,
                    max = quiz.maxQuestions.takeIf { it > 0 } ?: MAX_QUIZ_QUESTIONS,
                    quiz = true,
                ),
            words = words,
            actions = actions.list,
        )
    }
    QuizDialogs(page, state.dialog, words, actions)
}

@Composable
private fun QuizDialogs(
    page: QuizPage?,
    dialog: QuizDialog?,
    words: PortalWords,
    actions: QuizActions,
) {
    if (page == null) return
    when (dialog) {
        QuizDialog.Following -> {
            PortalConfirm(
                title = stringResource(R.string.plans_quiz_following_title),
                message = stringResource(R.string.plans_quiz_following_text, page.task.followingCount, words.student),
                confirmText = stringResource(R.string.plans_quiz_following_confirm),
                onConfirm = actions.onFollowing,
                onDismiss = { actions.onOpen(null) },
            )
        }

        is QuizDialog.Remove -> {
            RemoveConfirm(
                dialog.removal,
                quiz = true,
                onConfirm = actions.onRemove,
                onDismiss = { actions.onOpen(null) },
            )
        }

        null -> {
            Unit
        }
    }
}

@Composable
private fun QuizNotes(
    quiz: QuizPage,
    words: PortalWords,
) {
    if (quiz.locked && quiz.canManage) NoticeBox(text = stringResource(R.string.plans_quiz_locked, words.student))
    if (!quiz.canManage) NoticeBox(text = stringResource(R.string.plans_quiz_read_only), tone = NoticeTone.Info)
    if (quiz.task.repeat && quiz.canManage) Body(stringResource(R.string.plans_quiz_repeat))
}

/** A quiz holds at most 50 questions (TF2) when the page leaves the number out. */
private const val MAX_QUIZ_QUESTIONS = 50

@Composable
fun QuizPreviewRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: QuizPreviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    QuizPreviewScreen(
        state = state,
        words = portalWords(viewModel.family),
        frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Pratinjau of a quiz (web Mitra/Exams/Preview in quiz mode): the paper as a child works it, with the same question
 * views as the child's quiz; answers are only tried here and nothing is saved.
 */
@Composable
fun QuizPreviewScreen(
    state: PortalPageState<QuizPreviewPage, QuizPreviewDialog>,
    words: PortalWords,
    frame: PortalFrameActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = state.page?.assessment?.title ?: stringResource(R.string.plans_preview_subtitle),
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(R.string.plans_preview_subtitle),
    ) { preview ->
        NoticeBox(text = stringResource(R.string.plans_preview_note, words.student), tone = NoticeTone.Info)
        preview.assessment.instructions?.takeIf { it.isNotBlank() }?.let {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
                Text(
                    text = stringResource(R.string.plans_preview_instructions),
                    style = MaterialTheme.typography.titleSmall,
                    color = GotestTheme.colors.textPrimary,
                )
                RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (preview.items.isEmpty()) Body(stringResource(R.string.plans_preview_empty))
        val items = preview.items.associateBy { it.id }
        preview.blocks.forEach { block -> PreviewBlock(block, items) }
    }
}

/** One screen of the paper: a passage with its items, or one item (the child's WorkBlock without saving). */
@Composable
internal fun PreviewBlock(
    block: ExamBlock,
    items: Map<Long, ExamItem>,
) {
    if (block.kind == BLOCK_GROUP) {
        GotestCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = GotestTheme.colors.bgBlueSoft,
            showBorder = false,
        ) {
            block.title?.let {
                Text(text = it, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.bgBlueDark)
            }
            block.passage?.let { RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall) }
            block.mediaUrl?.let { ExamImage(url = it, description = stringResource(R.string.work_passage_image)) }
        }
    }
    block.itemIds.mapNotNull { items[it] }.forEach { item -> PreviewItem(item) }
}

/** One item to try: its answer stays on screen only. */
@Composable
private fun PreviewItem(item: ExamItem) {
    val content = remember(item) { ExamContent.of(item.type, item.content) }
    var answer by remember(item.id) { mutableStateOf<ExamAnswer?>(null) }
    GotestCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.work_question, item.number),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        RichText(content = item.prompt, isHtml = true, style = MaterialTheme.typography.bodyMedium)
        item.mediaUrl?.let {
            ExamImage(
                url = it,
                description = stringResource(R.string.work_question_image, item.number),
            )
        }
        ExamAnswerArea(content = content, answer = answer, onAnswer = { answer = it })
    }
}

private const val BLOCK_GROUP = "group"
