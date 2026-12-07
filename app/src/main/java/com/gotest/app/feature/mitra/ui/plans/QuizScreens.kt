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
import com.gotest.app.feature.mitra.domain.QuizQuestion
import com.gotest.app.feature.mitra.domain.scoreText
import com.gotest.app.feature.mitra.ui.PortalWords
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
import com.gotest.app.feature.ruang.domain.ExamItemType
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.work.ExamAnswerArea
import com.gotest.app.feature.ruang.ui.work.ExamImage

/** Where the quiz page leads: back, its Pratinjau, and the web editor where its questions are written. */
data class QuizNavigation(
    val onBack: () -> Unit,
    val onOpenPreview: () -> Unit,
    /** A path under `/mitra/{code}`. */
    val onOpenWeb: (path: String) -> Unit,
)

@Composable
fun QuizRoute(
    navigation: QuizNavigation,
    modifier: Modifier = Modifier,
    viewModel: QuizViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    // Back from the web editor: the questions written there.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    QuizScreen(
        state = state,
        words = portalWords(viewModel.family),
        frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
        actions =
            QuizActions(
                onPreview = navigation.onOpenPreview,
                onWrite = { navigation.onOpenWeb(viewModel.webPath) },
                onOpen = viewModel::open,
                onFollowing = viewModel::sendFollowing,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

data class QuizActions(
    val onPreview: () -> Unit = {},
    val onWrite: () -> Unit = {},
    val onOpen: (QuizDialog?) -> Unit = {},
    val onFollowing: () -> Unit = {},
)

/**
 * The quiz of a task (web Mitra/Exams/Edit in quiz mode): its notes, Pratinjau and "Pakai soal ini untuk minggu
 * berikutnya", Tulis soal on gotest.id, and its questions in order to read.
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
            if (quiz.canManage) {
                PlainButton(
                    text =
                        stringResource(
                            if (quiz.questions.isEmpty()) R.string.plans_quiz_write else R.string.plans_quiz_edit,
                        ),
                    onClick = actions.onWrite,
                )
            }
            if (quiz.questions.isNotEmpty()) PlainButton(stringResource(R.string.plans_quiz_preview), actions.onPreview)
            if (quiz.canSendFollowing) {
                PlainButton(stringResource(R.string.plans_quiz_following), {
                    actions.onOpen(QuizDialog.Following)
                }, enabled = !state.busy)
            }
        }
        QuizNotes(quiz, words)
        QuizQuestions(quiz, words)
    }
    if (page != null && state.dialog == QuizDialog.Following) {
        PortalConfirm(
            title = stringResource(R.string.plans_quiz_following_title),
            message = stringResource(R.string.plans_quiz_following_text, page.task.followingCount, words.student),
            confirmText = stringResource(R.string.plans_quiz_following_confirm),
            onConfirm = actions.onFollowing,
            onDismiss = { actions.onOpen(null) },
        )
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
    if (quiz.maxQuestions > 0 && quiz.questions.size >= quiz.maxQuestions && !quiz.locked) {
        Body(stringResource(R.string.plans_quiz_max, quiz.maxQuestions))
    }
}

/** The questions numbered as the web numbers them, a passage's questions under its title. */
@Composable
private fun QuizQuestions(
    quiz: QuizPage,
    words: PortalWords,
) {
    if (quiz.questions.isEmpty()) {
        Body(stringResource(R.string.plans_quiz_empty_title))
        if (!quiz.locked && quiz.canManage) Body(stringResource(R.string.plans_quiz_empty_text, words.studentCap))
        return
    }
    var number = 0
    quiz.entries().forEach { entry ->
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
            entry.group?.let { group ->
                group.title?.let {
                    Text(text = it, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.textPrimary)
                }
                group.passage?.let { RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall) }
            }
            entry.questions.forEach { question ->
                number += 1
                QuestionRow(question, number)
            }
        }
    }
}

@Composable
private fun QuestionRow(
    question: QuizQuestion,
    number: Int,
) = Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
    Text(
        text = stringResource(R.string.work_question, number),
        style = MaterialTheme.typography.titleSmall,
        color = GotestTheme.colors.textPrimary,
    )
    val prompt = question.prompt.orEmpty()
    if (prompt.isBlank()) {
        Body(stringResource(R.string.plans_quiz_image))
    } else {
        RichText(content = prompt, isHtml = true, style = MaterialTheme.typography.bodyMedium)
    }
    Body(
        stringResource(
            R.string.plans_quiz_meta,
            stringResource(questionType(question.type)),
            scoreText(question.points),
        ),
    )
    question.explanation?.takeIf { it.isNotBlank() }?.let {
        Text(
            text = stringResource(R.string.quiz_result_explanation),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall)
    }
}

private fun questionType(type: String): Int =
    when (type) {
        ExamItemType.MULTIPLE -> R.string.plans_qtype_multiple
        ExamItemType.TRUE_FALSE -> R.string.plans_qtype_true_false
        ExamItemType.MATCHING -> R.string.plans_qtype_matching
        ExamItemType.SHORT -> R.string.plans_qtype_short
        else -> R.string.plans_qtype_single
    }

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
