package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestSegmentedControl
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ChoiceRow
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.addLeft
import com.gotest.app.feature.mitra.domain.addOption
import com.gotest.app.feature.mitra.domain.addRight
import com.gotest.app.feature.mitra.domain.addStatement
import com.gotest.app.feature.mitra.domain.removeOption
import com.gotest.app.feature.mitra.domain.removeRow
import com.gotest.app.feature.mitra.domain.removeStatement
import com.gotest.app.feature.mitra.domain.setPair
import com.gotest.app.feature.mitra.domain.toggleCorrect
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.ruang.domain.ExamItemType

/** The answers and key of the question's type (web ExamQuestionForm). */
@Composable
fun AnswerSections(
    form: QuestionForm,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        when (form.draft.type) {
            ExamItemType.SINGLE, ExamItemType.MULTIPLE -> ChoiceSection(form)
            ExamItemType.TRUE_FALSE -> TrueFalseSection(form)
            ExamItemType.MATCHING -> MatchingSection(form)
            else -> ShortSection(form)
        }
    }
}

@Composable
private fun ChoiceSection(form: QuestionForm) {
    val draft = form.draft
    val single = draft.type == ExamItemType.SINGLE
    EditorSection(
        title = stringResource(R.string.editor_options),
        hint = stringResource(if (single) R.string.editor_options_single else R.string.editor_options_multiple),
    ) {
        draft.options.forEachIndexed { index, option -> OptionCard(form, option, LETTERS[index].toString()) }
        if (draft.options.size <
            MAX_OPTIONS
        ) {
            AddButton(stringResource(R.string.editor_option_add)) { form.onChange(draft.addOption()) }
        }
        form.errors.under("content.options", "answerKey.correct").forEach { FieldError(it) }
        // The order of the options belongs to an Ujian paper; the Bank Soal has none (web `bank`).
        if (!draft.bank) {
            PlanCheckRow(
                label = stringResource(R.string.editor_fixed_order),
                checked = draft.fixedOptionOrder,
                onToggle = { form.onChange(draft.copy(fixedOptionOrder = !draft.fixedOptionOrder)) },
                hint = stringResource(R.string.editor_fixed_order_hint, form.words.student),
            )
        }
    }
}

@Composable
private fun OptionCard(
    form: QuestionForm,
    option: ChoiceRow,
    letter: String,
) {
    val draft = form.draft
    RowCard(
        title = letter,
        onRemove = { form.onChange(draft.removeOption(option.id)) }.takeIf { draft.options.size > 2 },
    ) {
        PlanCheckRow(
            label = stringResource(R.string.editor_option_correct),
            checked = option.id in draft.correct,
            onToggle = { form.onChange(draft.toggleCorrect(option.id)) },
        )
        DraftField(
            form,
            "options.${option.id}",
            stringResource(R.string.editor_option_placeholder, letter),
            compact = true,
        )
        EditorImageField(
            image =
                ImageSlot(
                    option.mediaPath,
                    option.mediaUrl,
                    stringResource(R.string.editor_picture_upload),
                    form.uploading == ImageTarget.Option(option.id),
                    hint = false,
                ),
            actions =
                ImageSlotActions(
                    onPick = { form.onPick(ImageTarget.Option(option.id)) },
                    onRemove = {
                        val options =
                            draft.options.map {
                                if (it.id ==
                                    option.id
                                ) {
                                    it.copy(mediaPath = null, mediaUrl = null)
                                } else {
                                    it
                                }
                            }
                        form.onChange(draft.copy(options = options))
                    },
                ),
        )
    }
}

@Composable
private fun TrueFalseSection(form: QuestionForm) {
    val draft = form.draft
    EditorSection(
        title = stringResource(R.string.editor_statements),
        hint = stringResource(R.string.editor_statements_hint, form.words.studentCap),
    ) {
        draft.labels.forEachIndexed { index, label ->
            GotestTextField(
                value = label,
                onValueChange = { typed ->
                    form.onChange(
                        draft.copy(
                            labels =
                                draft.labels.mapIndexed { at, old ->
                                    if (at ==
                                        index
                                    ) {
                                        typed.take(LABEL_MAX)
                                    } else {
                                        old
                                    }
                                },
                        ),
                    )
                },
                label = stringResource(R.string.editor_label_n, index + 1),
            )
        }
        Body(stringResource(R.string.editor_labels_hint))
        draft.statements.forEachIndexed { index, statement ->
            RowCard(
                title = (index + 1).toString(),
                onRemove = { form.onChange(draft.removeStatement(statement.id)) }.takeIf { draft.statements.size > 1 },
            ) {
                DraftField(
                    form,
                    "statements.${statement.id}",
                    stringResource(
                        R.string.editor_statement_placeholder,
                        index + 1,
                    ),
                    compact = true,
                )
                LabelPills(form, statement.id)
            }
        }
        if (draft.statements.size <
            MAX_STATEMENTS
        ) {
            AddButton(stringResource(R.string.editor_statement_add)) { form.onChange(draft.addStatement()) }
        }
        form.errors.under("content.labels", "content.statements", "answerKey.answers").forEach { FieldError(it) }
    }
}

/** The key of one statement: one of the two labels. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabelPills(
    form: QuestionForm,
    statementId: String,
) {
    val draft = form.draft
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        draft.labels.forEachIndexed { index, label ->
            GotestFilterPill(
                text = label.trim().ifEmpty { stringResource(R.string.editor_label_fallback, index + 1) },
                selected = draft.tfAnswers[statementId] == index,
                onClick = { form.onChange(draft.copy(tfAnswers = draft.tfAnswers + (statementId to index))) },
            )
        }
    }
}

@Composable
private fun MatchingSection(form: QuestionForm) {
    val draft = form.draft
    EditorSection(title = stringResource(R.string.editor_left), hint = stringResource(R.string.editor_left_hint)) {
        draft.left.forEachIndexed { index, row ->
            RowCard(
                title = (index + 1).toString(),
                onRemove =
                    {
                        form.onChange(
                            draft.removeRow(leftSide = true, id = row.id),
                        )
                    }.takeIf { draft.left.size > 2 },
            ) {
                DraftField(
                    form,
                    "left.${row.id}",
                    stringResource(R.string.editor_statement_placeholder, index + 1),
                    compact = true,
                )
                PairPills(form, row.id)
            }
        }
        if (draft.left.size <
            MAX_LEFT
        ) {
            AddButton(stringResource(R.string.editor_statement_add)) { form.onChange(draft.addLeft()) }
        }
        form.errors.under("content.left", "answerKey.pairs").forEach { FieldError(it) }
    }
    EditorSection(
        title = stringResource(R.string.editor_right),
        hint = stringResource(R.string.editor_right_hint, form.words.student),
    ) {
        draft.right.forEachIndexed { index, row ->
            val letter = LETTERS[index].toString()
            RowCard(
                title = letter,
                onRemove =
                    { form.onChange(draft.removeRow(leftSide = false, id = row.id)) }
                        .takeIf { draft.right.size > maxOf(2, draft.left.size) },
            ) {
                DraftField(
                    form,
                    "right.${row.id}",
                    stringResource(R.string.editor_right_placeholder, letter),
                    compact = true,
                )
            }
        }
        if (draft.right.size <
            MAX_RIGHT
        ) {
            AddButton(stringResource(R.string.editor_right_add)) { form.onChange(draft.addRight()) }
        }
        form.errors.under("content.right").forEach { FieldError(it) }
    }
}

/** Pasangannya of a left row: a letter of the right column; one used by another row is not offered. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PairPills(
    form: QuestionForm,
    leftId: String,
) {
    val draft = form.draft
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(text = stringResource(R.string.editor_pair), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            draft.right.forEachIndexed { index, right ->
                val mine = draft.pairs[leftId] == right.id
                val taken = !mine && draft.pairs.values.contains(right.id)
                if (!taken) {
                    GotestFilterPill(
                        text = LETTERS[index].toString(),
                        selected = mine,
                        onClick = { form.onChange(draft.setPair(leftId, if (mine) null else right.id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortSection(form: QuestionForm) {
    val draft = form.draft
    val numeric = draft.answerType == QuestionDraft.ANSWER_NUMBER
    EditorSection(
        title = stringResource(R.string.editor_accepted),
        hint = stringResource(R.string.editor_accepted_hint),
    ) {
        GotestSegmentedControl(
            options =
                listOf(
                    stringResource(R.string.editor_answer_text),
                    stringResource(R.string.editor_answer_number),
                ),
            selectedIndex = if (numeric) 1 else 0,
            onSelect = { index ->
                form.onChange(
                    draft.copy(
                        answerType =
                            if (index ==
                                1
                            ) {
                                QuestionDraft.ANSWER_NUMBER
                            } else {
                                QuestionDraft.ANSWER_TEXT
                            },
                    ),
                )
            },
        )
        Body(stringResource(if (numeric) R.string.editor_answer_number_hint else R.string.editor_answer_text_hint))
        AcceptedFields(
            accepted = draft.accepted,
            numeric = numeric,
            onChange = { form.onChange(draft.copy(accepted = it)) },
        )
        form.errors.under("content.answer_type", "answerKey.accepted").forEach { FieldError(it) }
    }
}

/** Jawaban yang diterima: up to 5, 50 characters of text or 20 of a number (also Perbaiki kunci). */
@Composable
fun AcceptedFields(
    accepted: List<String>,
    numeric: Boolean,
    onChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        accepted.forEachIndexed { index, value ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                GotestTextField(
                    value = value,
                    onValueChange = { typed ->
                        val limited = typed.take(if (numeric) NUMBER_MAX else TEXT_MAX)
                        onChange(accepted.mapIndexed { at, old -> if (at == index) limited else old })
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = stringResource(R.string.editor_accepted_n, index + 1),
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text,
                        ),
                )
                GotestButton(
                    text = stringResource(R.string.editor_delete),
                    onClick = { onChange(accepted.filterIndexed { at, _ -> at != index }) },
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                    enabled = accepted.size > 1,
                    contentColor = GotestTheme.colors.statusDanger,
                )
            }
        }
        if (accepted.size <
            MAX_ACCEPTED
        ) {
            AddButton(stringResource(R.string.editor_accepted_add)) { onChange(accepted + "") }
        }
    }
}

/** A row of the form (an option, a statement, a pair) as a card: its letter or number, Hapus, and its fields. */
@Composable
private fun RowCard(
    title: String,
    onRemove: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgSubtle,
        showBorder = false,
        verticalSpacing = GotestTheme.spacing.sm,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = GotestTheme.colors.iconBrand,
            )
            GotestButton(
                text = stringResource(R.string.editor_delete),
                onClick = { onRemove?.invoke() },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                enabled = onRemove != null,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
        content()
    }
}

@Composable
private fun AddButton(
    text: String,
    onClick: () -> Unit,
) {
    GotestButton(text = text, onClick = onClick, variant = GotestButtonVariant.Text, size = GotestButtonSize.Small)
}

private const val LETTERS = "ABCDEFGHIJ"
private const val MAX_OPTIONS = 6
private const val MAX_STATEMENTS = 10
private const val MAX_LEFT = 8
private const val MAX_RIGHT = 10
private const val MAX_ACCEPTED = 5
private const val LABEL_MAX = 30
private const val TEXT_MAX = 50
private const val NUMBER_MAX = 20
