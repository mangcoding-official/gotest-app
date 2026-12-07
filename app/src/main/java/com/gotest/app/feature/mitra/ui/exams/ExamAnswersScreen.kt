package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.AnswerItem
import com.gotest.app.feature.mitra.domain.AttemptInfo
import com.gotest.app.feature.mitra.domain.CorrectionDraft
import com.gotest.app.feature.mitra.domain.ExamAttemptPage
import com.gotest.app.feature.mitra.domain.HistoryEntry
import com.gotest.app.feature.mitra.domain.answerText
import com.gotest.app.feature.mitra.domain.attemptHistory
import com.gotest.app.feature.mitra.domain.keyText
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.StatTile
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.ExamAnswer
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/** Everything a student's answers page does. */
data class AnswersActions(
    val frame: PortalFrameActions,
    val onCorrect: (AnswerItem) -> Unit = {},
    val onEditCorrection: (CorrectionDraft) -> Unit = {},
    val onSaveCorrection: () -> Unit = {},
    val onAskClear: (AnswerItem) -> Unit = {},
    val onClear: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

@Composable
fun ExamAnswersRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExamAnswersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    ExamAnswersScreen(
        state = state,
        words = portalWords(viewModel.family),
        actions =
            AnswersActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onCorrect = viewModel::openCorrection,
                onEditCorrection = viewModel::editCorrection,
                onSaveCorrection = viewModel::saveCorrection,
                onAskClear = viewModel::askClear,
                onClear = viewModel::clear,
                onDismiss = { viewModel.open(null) },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * One student's answers (web Mitra/Exams/StudentAnswers): grade, status, and times; Riwayat with violations and
 * device switches; then each answer as the student saw it with the key, the points, and Koreksi poin once handed in.
 */
@Composable
fun ExamAnswersScreen(
    state: PortalPageState<ExamAttemptPage, AnswersDialog>,
    words: PortalWords,
    actions: AnswersActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = page?.attempt?.name ?: stringResource(R.string.exam_answers_title),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = page?.schedule?.title,
    ) { answers ->
        AttemptSummary(answers.attempt, words)
        if (!answers.submitted) {
            val working = stringResource(R.string.exam_answers_working, answers.attempt.name)
            NoticeBox(text = working, tone = NoticeTone.Info)
        }
        History(attemptHistory(answers), words)
        PortalSectionHeader(
            title = stringResource(R.string.exam_answers_title),
            text = stringResource(R.string.exam_answers_order, answers.attempt.name),
        )
        answers.items.forEach { item -> AnswerCard(item, answers, words, actions) }
    }
    if (page != null) AnswersDialogs(state, page, actions)
}

@Composable
private fun AttemptSummary(
    attempt: AttemptInfo,
    words: PortalWords,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            StatTile(stringResource(R.string.exam_recap_grade), examNumber(attempt.grade, 1), Modifier.weight(1f))
            StatTile(
                stringResource(R.string.exam_answers_status),
                stringResource(attemptStatusLabel(attempt.status)),
                Modifier.weight(1f),
            )
        }
        val points = attempt.scorePoints
        val max = attempt.maxPoints
        if (attempt.grade != null && points != null && max != null) {
            Body(stringResource(R.string.exam_answers_points_of, examNumber(points), examNumber(max)))
        }
        submitReasonLabel(attempt.submitReason, words)?.let { Body(it) }
        val times =
            listOfNotNull(
                stringResource(R.string.exam_recap_started, shortWib(attempt.startedAt)),
                stringResource(R.string.exam_recap_handed, shortWib(attempt.submittedAt))
                    .takeIf { attempt.submittedAt != null },
            )
        Body(stringResource(R.string.exam_answers_time) + ": " + times.joinToString(" · "))
    }
}

/** Riwayat, oldest first; violations in red. */
@Composable
private fun History(
    rows: List<HistoryEntry>,
    words: PortalWords,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        PortalSectionHeader(title = stringResource(R.string.exam_answers_history))
        rows.forEach { row ->
            val violation = row is HistoryEntry.Violation
            Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
                Body(shortWib(row.at))
                Text(
                    text = historyText(row, words),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (violation) GotestTheme.colors.statusDanger else GotestTheme.colors.textPrimary,
                )
            }
        }
    }
}

/** One answer: the passage before its first question, the question with the student's choice, then the marks. */
@Composable
private fun AnswerCard(
    item: AnswerItem,
    page: ExamAttemptPage,
    words: PortalWords,
    actions: AnswersActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        page.passageBefore(item.id)?.let { PassageCard(it.title, it.passage, it.mediaUrl) }
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
            val answer = ExamAnswer.fromJson(item.type, item.answer)
            ExamQuestionBody(QuestionShown(item.number, item.type, item.prompt, item.mediaUrl, item.content, answer))
            val given = answerText(item.type, item.content, item.answer)
            Mark(stringResource(R.string.exam_answers_given, words.student), given.ifEmpty { null })
            Mark(stringResource(R.string.exam_answers_key), keyText(item.type, item.content, item.answerKey))
            Mark(stringResource(R.string.exam_answers_points), pointsText(item))
            markChip(item.result)?.let { ChipRow(listOf(it)) }
            if (item.manualPoints != null && !item.note.isNullOrBlank()) {
                Mark(stringResource(R.string.exam_answers_note), item.note)
            }
            if (page.submitted) {
                val corrected = item.manualPoints != null
                val correctLabel = if (corrected) R.string.exam_answers_change else R.string.exam_answers_correct
                PortalItemActions(
                    listOfNotNull(
                        CardAction(stringResource(correctLabel), { actions.onCorrect(item) }),
                        CardAction(
                            stringResource(R.string.exam_answers_clear),
                            { actions.onAskClear(item) },
                            danger = true,
                        ).takeIf { item.manualPoints != null },
                    ),
                )
            }
        }
    }
}

/** "2 dari 3", with "(dikoreksi, otomatis 1)" after a correction; "-" before grading. */
@Composable
private fun pointsText(item: AnswerItem): String {
    val final = item.finalPoints ?: return "-"
    val value = stringResource(R.string.exam_answers_points_value, examNumber(final), examNumber(item.points))
    return if (item.manualPoints != null) {
        stringResource(R.string.exam_answers_corrected, value, examNumber(item.autoPoints))
    } else {
        value
    }
}

/** A label and its value, or "Tidak dijawab". */
@Composable
private fun Mark(
    label: String,
    value: String?,
) {
    Column {
        Body(label)
        Text(
            text = value ?: stringResource(R.string.exam_answers_none),
            style = MaterialTheme.typography.bodyMedium,
            color = if (value == null) GotestTheme.colors.textSecondary else GotestTheme.colors.textPrimary,
        )
    }
}

@Composable
private fun AnswersDialogs(
    state: PortalPageState<ExamAttemptPage, AnswersDialog>,
    page: ExamAttemptPage,
    actions: AnswersActions,
) {
    when (val dialog = state.dialog) {
        is AnswersDialog.Correct -> {
            CorrectionSheet(dialog.draft, state, actions)
        }

        is AnswersDialog.Clear -> {
            PortalConfirm(
                title = stringResource(R.string.exam_answers_clear_title, dialog.item.number),
                message =
                    stringResource(
                        R.string.exam_answers_clear_text,
                        examNumber(dialog.item.autoPoints),
                        page.attempt.name,
                    ),
                confirmText = stringResource(R.string.exam_answers_clear_confirm),
                onConfirm = actions.onClear,
                onDismiss = actions.onDismiss,
                danger = true,
            )
        }

        null -> {
            Unit
        }
    }
}

/** Koreksi poin (web CorrectionForm): 0 up to the question's points, at most two decimals, and a note. */
@Composable
private fun CorrectionSheet(
    draft: CorrectionDraft,
    state: PortalPageState<ExamAttemptPage, AnswersDialog>,
    actions: AnswersActions,
) {
    val max = examNumber(draft.maxPoints)
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.exam_answers_correct),
                submitText = stringResource(R.string.exam_answers_save),
                busyText = stringResource(R.string.exams_busy),
                description = stringResource(R.string.work_question, draft.number),
                submitEnabled = draft.points.isNotBlank(),
            ),
        busy = state.busy,
        onSubmit = actions.onSaveCorrection,
        onDismiss = actions.onDismiss,
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        GotestTextField(
            value = draft.points,
            onValueChange = { actions.onEditCorrection(draft.copy(points = it)) },
            label = stringResource(R.string.exam_answers_field_points),
            placeholder = stringResource(R.string.exam_answers_points_placeholder, max),
            supportingText = state.error("points") ?: stringResource(R.string.exam_answers_points_hint, max),
            isError = state.error("points") != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        GotestTextField(
            value = draft.note,
            onValueChange = { actions.onEditCorrection(draft.copy(note = it.take(NOTE_MAX))) },
            label = stringResource(R.string.exam_answers_field_note),
            isError = state.error("note") != null,
            singleLine = false,
        )
        state.error("note")?.let { FieldError(it) }
    }
}

private const val NOTE_MAX = 500
