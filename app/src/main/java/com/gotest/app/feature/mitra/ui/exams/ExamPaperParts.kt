package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ExamEditorPage
import com.gotest.app.feature.mitra.domain.ExamEntry
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.keyText
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/**
 * Soal (n dari 200): Tambah Naratif and Tambah Soal on gotest.id while the paper is open, then the passages and
 * questions in order, each with its key; Naik, Turun, and Ubah while open, Perbaiki kunci once worked.
 */
@Composable
fun PaperQuestions(
    paper: ExamEditorPage,
    actions: ExamPaperActions,
    modifier: Modifier = Modifier,
) {
    val open = !paper.locked
    val full = paper.questions.size >= MAX_QUESTIONS
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        PortalSectionHeader(
            title = stringResource(R.string.exam_paper_questions, paper.questions.size, MAX_QUESTIONS),
            text = stringResource(R.string.content_on_web).takeIf { open },
        )
        if (open) AddButtons(full, actions)
        if (full && open) Body(stringResource(R.string.exam_paper_full, MAX_QUESTIONS))
        val entries = paper.entries()
        if (entries.isEmpty()) {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
                PortalSectionHeader(title = stringResource(R.string.exam_paper_empty_title))
                if (open) Body(stringResource(R.string.exam_paper_empty_text))
            }
        }
        var number = 0
        entries.forEachIndexed { entryIndex, entry ->
            val first = number + 1
            number += entry.questions.size
            EntryView(entry, EntryPlace(entryIndex, entries.size, first, open), actions)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddButtons(
    full: Boolean,
    actions: ExamPaperActions,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GotestButton(
            text = stringResource(R.string.exam_paper_add_group),
            onClick = actions.onWrite,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
        GotestButton(
            text = stringResource(R.string.exam_paper_add_question),
            onClick = actions.onWrite,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !full,
        )
    }
}

/** Where an entry sits: its index of [count], the number of its first question, and whether the paper may change. */
private data class EntryPlace(
    val index: Int,
    val count: Int,
    val firstNumber: Int,
    val open: Boolean,
)

@Composable
private fun EntryView(
    entry: ExamEntry,
    place: EntryPlace,
    actions: ExamPaperActions,
) {
    val move = { delta: Int -> actions.onMove(place.index, delta) }
    val group = entry.group
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        if (group != null) {
            Text(
                text = stringResource(R.string.exam_paper_group),
                style = MaterialTheme.typography.labelLarge,
                color = GotestTheme.colors.iconBrand,
            )
            val hasText = !group.passage.isNullOrBlank()
            PassageCard(
                title = group.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.exam_paper_group_untitled),
                passage = group.passage,
                mediaUrl = group.mediaUrl,
            )
            if (!hasText) Body(stringResource(R.string.exam_paper_group_image))
            if (place.open) PortalItemActions(moveActions(place.index, place.count, move, actions))
        }
        entry.questions.forEachIndexed { index, question ->
            val inGroup = group != null
            val shift: (Int) -> Unit =
                if (inGroup) {
                    { delta -> actions.onMoveInGroup(place.index, index, delta) }
                } else {
                    move
                }
            val (at, of) = if (inGroup) index to entry.questions.size else place.index to place.count
            val cardActions = if (place.open) moveActions(at, of, shift, actions) else listOf(fixKeyAction(actions))
            QuestionCard(question, place.firstNumber + index, cardActions)
        }
    }
}

@Composable
private fun moveActions(
    index: Int,
    count: Int,
    move: (Int) -> Unit,
    actions: ExamPaperActions,
): List<CardAction> =
    listOf(
        CardAction(stringResource(R.string.exam_paper_up), { move(-1) }, enabled = index > 0),
        CardAction(stringResource(R.string.exam_paper_down), { move(1) }, enabled = index < count - 1),
        CardAction(stringResource(R.string.exams_edit), actions.onWrite),
    )

@Composable
private fun fixKeyAction(actions: ExamPaperActions): CardAction =
    CardAction(stringResource(R.string.exam_paper_fix_key), actions.onWrite)

/** One question as a student sees it, with its type, points, and key. */
@Composable
private fun QuestionCard(
    question: ExamQuestion,
    number: Int,
    actions: List<CardAction>,
) {
    val type = questionTypeLabel(question.type)
    val meta = stringResource(R.string.plans_quiz_meta, type, examNumber(question.points))
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        ExamQuestionBody(QuestionShown(number, question.type, question.prompt, question.mediaUrl, question.content))
        Body(if (question.scoringMode == PARTIAL) stringResource(R.string.exam_paper_partial, meta) else meta)
        val key = keyText(question.type, question.content, question.answerKey)
        NoticeBox(text = stringResource(R.string.exam_paper_key, key.ifEmpty { "-" }), tone = NoticeTone.Info)
        PortalItemActions(actions)
    }
}

/** One paper holds at most 200 questions (web `MAX_QUESTIONS`). */
private const val MAX_QUESTIONS = 200
private const val PARTIAL = "partial"
