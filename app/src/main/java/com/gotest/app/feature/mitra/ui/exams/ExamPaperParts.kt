package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ExamEntry
import com.gotest.app.feature.mitra.domain.ExamQuestion
import com.gotest.app.feature.mitra.domain.GroupDraft
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.QuizGroup
import com.gotest.app.feature.mitra.domain.RichSupport
import com.gotest.app.feature.mitra.domain.keyText
import com.gotest.app.feature.mitra.domain.paperEntries
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/** The questions and passages of an Ujian paper or a quiz, and whether this member may write or fix them. */
@Immutable
data class PaperContent(
    val groups: List<QuizGroup>,
    val questions: List<ExamQuestion>,
    val locked: Boolean,
    /** False for a quiz this member only reads. */
    val canWrite: Boolean,
    val max: Int,
    val quiz: Boolean,
) {
    /** Questions and passages may change: not worked yet. */
    val open: Boolean get() = !locked && canWrite

    /** Perbaiki kunci, on a worked paper. */
    val canFixKey: Boolean get() = locked && canWrite

    val full: Boolean get() = questions.size >= max
}

/** A question or passage to delete, asked first with the web's sentence. */
sealed interface PaperRemoval {
    data class Question(
        val id: Long,
    ) : PaperRemoval

    data class Group(
        val id: Long,
    ) : PaperRemoval
}

/** What the list of questions does; the editors open as their own screens. */
data class PaperListActions(
    val onAddQuestion: (groupId: Long?) -> Unit = {},
    val onAddGroup: () -> Unit = {},
    val onEditQuestion: (Long) -> Unit = {},
    val onEditGroup: (Long) -> Unit = {},
    val onRemove: (PaperRemoval) -> Unit = {},
    val onFixKey: (questionId: Long, number: Int) -> Unit = { _, _ -> },
    val onMove: (entry: Int, delta: Int) -> Unit = { _, _ -> },
    val onMoveInGroup: (entry: Int, question: Int, delta: Int) -> Unit = { _, _, _ -> },
    /** The web editor, for a question or passage with a formula or other formatting (API-K11 = B). */
    val onOpenWeb: () -> Unit = {},
    /** "Ambil dari Bank Soal" when this member may use it (`sumber-soal` `bank`, T-059). */
    val onFromBank: (() -> Unit)? = null,
    /** "Buat dengan AI" when it is open for this member (`sumber-soal` `ai`, T-059). */
    val onAi: (() -> Unit)? = null,
)

/**
 * Soal (n dari max) of a paper or quiz (web Mitra/Exams/Edit list): Tambah Naratif and Tambah Soal while it may
 * change, then the passages and questions in order, each with its key; Naik, Turun, Ubah, and Hapus while open,
 * Perbaiki kunci once worked. A part with a formula or other formatting is changed on gotest.id.
 */
@Composable
fun PaperQuestions(
    content: PaperContent,
    words: PortalWords,
    actions: PaperListActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        PortalSectionHeader(title = stringResource(R.string.exam_paper_questions, content.questions.size, content.max))
        if (content.open) AddButtons(content.full, actions)
        if (content.full && content.open) {
            Body(stringResource(if (content.quiz) R.string.plans_quiz_max else R.string.exam_paper_full, content.max))
        }
        val entries = paperEntries(content.groups, content.questions)
        if (entries.isEmpty()) {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
                PortalSectionHeader(title = stringResource(R.string.exam_paper_empty_title))
                if (content.open) {
                    Body(
                        if (content.quiz) {
                            stringResource(R.string.editor_quiz_empty_text, words.studentCap)
                        } else {
                            stringResource(R.string.exam_paper_empty_text)
                        },
                    )
                }
            }
        }
        var number = 0
        entries.forEachIndexed { entryIndex, entry ->
            val first = number + 1
            number += entry.questions.size
            EntryView(entry, EntryPlace(entryIndex, entries.size, first), content, actions)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddButtons(
    full: Boolean,
    actions: PaperListActions,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GotestButton(
            text = stringResource(R.string.exam_paper_add_group),
            onClick = actions.onAddGroup,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
        GotestButton(
            text = stringResource(R.string.exam_paper_add_question),
            onClick = { actions.onAddQuestion(null) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !full,
        )
        actions.onFromBank?.let { open ->
            GotestButton(
                text = stringResource(R.string.paper_from_bank),
                onClick = open,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                enabled = !full,
            )
        }
        actions.onAi?.let { open ->
            GotestButton(
                text = stringResource(R.string.bank_ai),
                onClick = open,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                enabled = !full,
            )
        }
    }
}

/** Where an entry sits: its index of [count], and the number of its first question. */
private data class EntryPlace(
    val index: Int,
    val count: Int,
    val firstNumber: Int,
)

@Composable
private fun EntryView(
    entry: ExamEntry,
    place: EntryPlace,
    content: PaperContent,
    actions: PaperListActions,
) {
    val move = { delta: Int -> actions.onMove(place.index, delta) }
    val group = entry.group
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        if (group != null) GroupHeader(group, place, content, actions)
        entry.questions.forEachIndexed { index, question ->
            val shift: (Int) -> Unit =
                if (group != null) {
                    { delta -> actions.onMoveInGroup(place.index, index, delta) }
                } else {
                    move
                }
            val (at, of) = if (group != null) index to entry.questions.size else place.index to place.count
            val number = place.firstNumber + index
            val cardActions =
                when {
                    content.open -> questionActions(question, Pair(at, of), shift, actions)
                    content.canFixKey -> listOf(fixKeyAction(question, number, actions))
                    else -> emptyList()
                }
            QuestionCard(question, number, content.quiz, cardActions)
        }
        if (group != null && content.open) {
            if (entry.questions.isEmpty()) Body(stringResource(R.string.editor_group_empty))
            GotestButton(
                text = stringResource(R.string.editor_group_add_question),
                onClick = { actions.onAddQuestion(group.id) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                enabled = !content.full,
            )
        }
    }
}

@Composable
private fun GroupHeader(
    group: QuizGroup,
    place: EntryPlace,
    content: PaperContent,
    actions: PaperListActions,
) {
    Text(
        text = stringResource(R.string.exam_paper_group),
        style = MaterialTheme.typography.labelLarge,
        color = GotestTheme.colors.iconBrand,
    )
    PassageCard(
        title = group.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.exam_paper_group_untitled),
        passage = group.passage,
        mediaUrl = group.mediaUrl,
    )
    if (group.passage.isNullOrBlank()) Body(stringResource(R.string.exam_paper_group_image))
    if (content.open) {
        val support = GroupDraft.support(group)
        PortalItemActions(
            listOf(
                CardAction(
                    stringResource(R.string.exam_paper_up),
                    { actions.onMove(place.index, -1) },
                    enabled =
                        place.index > 0,
                ),
                CardAction(
                    stringResource(R.string.exam_paper_down),
                    { actions.onMove(place.index, 1) },
                    enabled = place.index < place.count - 1,
                ),
                editAction(support, { actions.onEditGroup(group.id) }, actions.onOpenWeb),
                CardAction(
                    stringResource(R.string.editor_delete),
                    { actions.onRemove(PaperRemoval.Group(group.id)) },
                    danger = true,
                ),
            ),
        )
    }
}

@Composable
private fun questionActions(
    question: ExamQuestion,
    place: Pair<Int, Int>,
    move: (Int) -> Unit,
    actions: PaperListActions,
): List<CardAction> {
    val (index, count) = place
    return listOf(
        CardAction(stringResource(R.string.exam_paper_up), { move(-1) }, enabled = index > 0),
        CardAction(stringResource(R.string.exam_paper_down), { move(1) }, enabled = index < count - 1),
        editAction(QuestionDraft.support(question), { actions.onEditQuestion(question.id) }, actions.onOpenWeb),
        CardAction(
            stringResource(R.string.editor_delete),
            { actions.onRemove(PaperRemoval.Question(question.id)) },
            danger = true,
        ),
    )
}

/** Ubah in the app, or "Ubah rumus di gotest.id" / "Ubah di gotest.id" for what the phone does not write. */
@Composable
private fun editAction(
    support: RichSupport,
    onEdit: () -> Unit,
    onOpenWeb: () -> Unit,
): CardAction =
    when (support) {
        RichSupport.Editable -> CardAction(stringResource(R.string.editor_edit), onEdit)
        RichSupport.Formula -> CardAction(stringResource(R.string.editor_formula_web), onOpenWeb)
        RichSupport.Other -> CardAction(stringResource(R.string.editor_other_web), onOpenWeb)
    }

@Composable
private fun fixKeyAction(
    question: ExamQuestion,
    number: Int,
    actions: PaperListActions,
): CardAction = CardAction(stringResource(R.string.exam_paper_fix_key), { actions.onFixKey(question.id, number) })

/** One question as a student sees it, with its type, points, key, and a quiz's pembahasan. */
@Composable
private fun QuestionCard(
    question: ExamQuestion,
    number: Int,
    quiz: Boolean,
    actions: List<CardAction>,
) {
    val type = questionTypeLabel(question.type)
    val meta = stringResource(R.string.plans_quiz_meta, type, examNumber(question.points))
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        ExamQuestionBody(QuestionShown(number, question.type, question.prompt, question.mediaUrl, question.content))
        Body(if (question.scoringMode == PARTIAL) stringResource(R.string.exam_paper_partial, meta) else meta)
        val key = keyText(question.type, question.content, question.answerKey)
        NoticeBox(text = stringResource(R.string.exam_paper_key, key.ifEmpty { "-" }), tone = NoticeTone.Info)
        question.explanation?.takeIf { quiz && it.isNotBlank() }?.let {
            Text(
                text = stringResource(R.string.quiz_result_explanation),
                style = MaterialTheme.typography.labelLarge,
                color = GotestTheme.colors.textPrimary,
            )
            RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall)
        }
        if (actions.isNotEmpty()) PortalItemActions(actions)
    }
}

private const val PARTIAL = "partial"
