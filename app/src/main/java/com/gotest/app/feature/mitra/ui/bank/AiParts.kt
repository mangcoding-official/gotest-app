package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestProgressBar
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.asObject
import com.gotest.app.feature.mitra.domain.keyText
import com.gotest.app.feature.mitra.ui.exams.AnswerSections
import com.gotest.app.feature.mitra.ui.exams.DraftField
import com.gotest.app.feature.mitra.ui.exams.EditorSection
import com.gotest.app.feature.mitra.ui.exams.PromptSection
import com.gotest.app.feature.mitra.ui.exams.QuestionForm
import com.gotest.app.feature.mitra.ui.exams.ScoringSection
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.ruang.domain.ExamContent
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.work.ExamAnswerArea
import kotlinx.serialization.json.JsonElement

/**
 * The steps, "X dari N soal jadi", the time running, what the way of making means, and Batal while it runs from this
 * screen (web AiProgressView); [retryNote] once a group was asked again.
 */
@Composable
internal fun AiProgress(
    run: AiRunState,
    retryNote: String,
    onCancel: () -> Unit,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text =
                    if (run.requested > 0) {
                        stringResource(R.string.ai_progress, run.produced, run.requested)
                    } else {
                        stringResource(R.string.ai_starting)
                    },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            Body("%d:%02d".format(run.elapsed / SECONDS, run.elapsed % SECONDS))
        }
        GotestProgressBar(progress = if (run.requested > 0) run.produced.toFloat() / run.requested else 0f)
        run.steps.forEach { step ->
            val mark =
                when (step.state) {
                    StepState.Active -> "…"
                    StepState.Done -> "✓"
                    StepState.Error -> "!"
                }
            Text(
                text = "$mark ${step.label}",
                style = MaterialTheme.typography.bodySmall,
                color =
                    when (step.state) {
                        StepState.Error -> GotestTheme.colors.statusDanger
                        StepState.Done -> GotestTheme.colors.textSecondary
                        StepState.Active -> GotestTheme.colors.textPrimary
                    },
            )
        }
        AiProgressEnd(run, retryNote, onCancel)
    }
}

/** What the way of making means while it runs, the retry note, and Batal for Buat cepat. */
@Composable
private fun AiProgressEnd(
    run: AiRunState,
    retryNote: String,
    onCancel: () -> Unit,
) {
    val modeNote = if (run.watching) R.string.ai_run_background_note else R.string.ai_run_quick_note
    if (run.running) Body(stringResource(modeNote))
    if (run.retried && !run.watching) Body(retryNote)
    if (run.running && !run.watching) {
        GotestButton(
            text = stringResource(R.string.people_cancel),
            onClick = onCancel,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
            contentColor = GotestTheme.colors.statusDanger,
        )
    }
}

/**
 * The drafts (web AiGeneratePanel after a request): the progress line with Lanjutkan, then every draft, or with a
 * checker "Lolos pemeriksaan" and "Belum lolos" with Perbaiki semua and Buat ulang semua, and the saves of many.
 */
@Composable
internal fun AiDrafts(
    generation: AiGeneration,
    view: AiView,
    busy: Boolean,
    actions: AiActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        val place = stringResource(if (view.toBank) R.string.bank_title else R.string.ai_place_paper)
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
            Text(
                text = generation.progress,
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            generation.message?.let { Body(it) }
            ContinueButton(generation, view.work.error != null, busy, actions)
        }
        view.work.error?.let { FieldError(it) }
        val items = generation.items
        when {
            items.isEmpty() -> {
                Body(stringResource(R.string.ai_no_drafts))
            }

            !generation.checking -> {
                items.forEach { AiDraftCard(it, items.indexOf(it) + 1, place, fixable = false, busy, actions) }
            }

            else -> {
                CheckedDrafts(items, place, busy, actions)
            }
        }
        view.run.revising?.let { line ->
            NoticeBox(text = line, tone = NoticeTone.Info)
            GotestButton(
                text = stringResource(R.string.people_cancel),
                onClick = actions.onCancel,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
        GotestButton(
            text = stringResource(R.string.ai_again),
            onClick = actions.onAgain,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !busy,
        )
    }
}

/**
 * Lihat perkembangan of a generation still made in the background, else Lanjutkan, or Coba lagi after a failure (the
 * drafts already made stay above).
 */
@Composable
internal fun ContinueButton(
    generation: AiGeneration,
    failed: Boolean,
    busy: Boolean,
    actions: AiActions,
) {
    val text =
        when {
            generation.inBackground -> {
                stringResource(R.string.ai_background_follow)
            }

            !generation.canContinue -> {
                return
            }

            failed || generation.status == AiGeneration.STATUS_FAILED -> {
                stringResource(R.string.ai_try_again_n, generation.remaining)
            }

            else -> {
                stringResource(R.string.ai_continue, generation.remaining)
            }
        }
    GotestButton(
        text = text,
        onClick = { if (generation.inBackground) actions.onFollow(generation.id) else actions.onProceed() },
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        enabled = !busy,
    )
}

/** Lolos pemeriksaan and Belum lolos with Perbaiki semua and Buat ulang semua, then the saves of many. */
@Composable
private fun CheckedDrafts(
    items: List<AiDraft>,
    place: String,
    busy: Boolean,
    actions: AiActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        val passed = items.filter { it.passed }
        val notPassed = items.filter { !it.passed }
        Text(
            text = stringResource(R.string.ai_passed, passed.size),
            style = MaterialTheme.typography.titleSmall,
        )
        if (passed.isEmpty()) Body(stringResource(R.string.ai_none_yet))
        passed.forEach { AiDraftCard(it, items.indexOf(it) + 1, place, fixable = false, busy, actions) }
        Text(
            text = stringResource(R.string.ai_not_passed, notPassed.size),
            style = MaterialTheme.typography.titleSmall,
        )
        if (notPassed.isEmpty()) Body(stringResource(R.string.ai_all_passed))
        if (notPassed.isNotEmpty()) ReviseAll(notPassed.map { it.id }, busy, actions)
        notPassed.forEach { AiDraftCard(it, items.indexOf(it) + 1, place, fixable = true, busy, actions) }
        GotestButton(
            text = stringResource(R.string.ai_save_passed, place),
            onClick = { actions.onSaveMany(true) },
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
            enabled = !busy && passed.isNotEmpty(),
        )
        GotestButton(
            text = stringResource(R.string.ai_save_all),
            onClick = { actions.onSaveMany(false) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
            enabled = !busy && notPassed.isNotEmpty(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviseAll(
    ids: List<Long>,
    busy: Boolean,
    actions: AiActions,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        GotestButton(
            text = stringResource(R.string.ai_fix_all),
            onClick = { actions.onRevise(ids, false) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !busy,
        )
        GotestButton(
            text = stringResource(R.string.ai_redo_all),
            onClick = { actions.onRevise(ids, true) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            enabled = !busy,
        )
    }
}

/** One draft: its number and check label, the reasons, the question with its key, and what can be done with it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiDraftCard(
    draft: AiDraft,
    number: Int,
    place: String,
    fixable: Boolean,
    busy: Boolean,
    actions: AiActions,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        ) {
            Body(stringResource(R.string.ai_draft_n, number))
            GotestChip(text = draft.labelText, tone = labelTone(draft))
        }
        AiDraftQuestion(draft)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            AiButton(stringResource(R.string.ai_save_to_place, place), !busy) { actions.onSave(draft) }
            AiButton(stringResource(R.string.ai_edit_first), !busy) { actions.onEdit(draft) }
            if (fixable) {
                AiButton(stringResource(R.string.ai_fix), !busy) { actions.onRevise(listOf(draft.id), false) }
                AiButton(stringResource(R.string.ai_redo), !busy) { actions.onRevise(listOf(draft.id), true) }
            }
            GotestButton(
                text = stringResource(R.string.ai_discard),
                onClick = { actions.onDiscard(draft) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                enabled = !busy,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
    }
}

/** What the check says about a draft, then its question, key, and pembahasan. */
@Composable
internal fun AiDraftQuestion(draft: AiDraft) {
    val question = draft.asQuestion()
    val notes =
        listOfNotNull(
            draft.labelNote.takeIf { it.isNotBlank() },
            draft.cognitiveLevel,
            stringResource(R.string.ai_versions, draft.versions).takeIf { draft.versions > 0 },
            draft.rubricSummary,
        )
    if (notes.isNotEmpty()) Body(notes.joinToString(" · "))
    draft.reasons.forEach { Body("• $it") }
    Body(questionTypeLabel(question.type))
    RichText(content = question.prompt.orEmpty(), isHtml = true, style = MaterialTheme.typography.bodyMedium)
    DraftChoices(question.type, question.content)
    val key = keyText(question.type, question.content, question.answerKey).ifEmpty { "-" }
    Body(stringResource(R.string.exam_paper_key, key))
    question.explanation?.takeIf { it.isNotBlank() }?.let {
        Body(stringResource(R.string.ai_explanation))
        RichText(content = it, isHtml = true, style = MaterialTheme.typography.bodySmall)
    }
}

/** The options, statements, or pairs of a draft, read only, drawn like the question itself (web DraftBody). */
@Composable
private fun DraftChoices(
    type: String,
    content: JsonElement?,
) {
    val parsed = remember(type, content) { ExamContent.of(type, content.asObject()) }
    if (parsed !is ExamContent.ShortAnswer) ExamAnswerArea(content = parsed, answer = null, onAnswer = null)
}

@Composable
internal fun AiButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        enabled = enabled,
    )
}

internal fun labelTone(draft: AiDraft): GotestChipTone =
    when {
        !draft.aiChecked && draft.label == AiDraft.LABEL_SAFE -> GotestChipTone.Grey
        draft.label == AiDraft.LABEL_SAFE -> GotestChipTone.Grey
        draft.label == AiDraft.LABEL_CHECK -> GotestChipTone.Yellow
        else -> GotestChipTone.Red
    }

/** "Ubah dulu" (web ExamQuestionForm with the draft): the usual form, saved to the bank or to the paper. */
@Composable
internal fun AiEditForm(
    view: AiView,
    busy: Boolean,
    actions: AiActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        val editor = view.work.editor
        val draft = editor.draft
        if (draft == null) {
            NoticeBox(text = stringResource(R.string.editor_unsupported), tone = NoticeTone.Info)
            GotestButton(
                text = stringResource(R.string.people_back),
                onClick = { actions.onEdit(null) },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
            )
            return@Column
        }
        val errors = view.work.editErrors
        val form = QuestionForm(draft, errors, editor.uploading, view.words, actions.onEditDraft, actions.onPick)
        EditorSection(title = stringResource(R.string.editor_type)) { Body(questionTypeLabel(draft.type)) }
        PromptSection(form)
        AnswerSections(form)
        if (!view.toBank && view.target is AiTarget.Paper) ScoringSection(form)
        if (draft.bank || draft.quiz) {
            EditorSection(title = stringResource(R.string.bank_explanation)) {
                DraftField(form, "explanation", stringResource(R.string.editor_explanation_placeholder))
            }
        }
        errors
            .filterKeys { key ->
                FIELDS.none { key == it || key.startsWith("$it.") }
            }.values
            .distinct()
            .forEach { FieldError(it) }
        val place =
            stringResource(
                when {
                    view.familyBank -> R.string.family_bank_title
                    view.toBank -> R.string.bank_title
                    else -> R.string.ai_place_paper
                },
            )
        GotestButton(
            text =
                if (busy) {
                    stringResource(
                        R.string.editor_saving,
                    )
                } else {
                    stringResource(R.string.ai_save_to_place, place)
                },
            onClick = actions.onSaveEdit,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
            enabled = !busy && editor.uploading == null,
        )
        GotestButton(
            text = stringResource(R.string.people_cancel),
            onClick = { actions.onEdit(null) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
            enabled = !busy,
        )
    }
}

private const val SECONDS = 60
private val FIELDS = listOf("prompt", "mediaPath", "content", "answerKey", "points", "scoringMode", "explanation")
