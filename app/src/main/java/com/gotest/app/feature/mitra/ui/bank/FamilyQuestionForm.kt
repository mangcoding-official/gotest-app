package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.blank
import com.gotest.app.feature.mitra.domain.plainText
import com.gotest.app.feature.mitra.ui.exams.AnswerSections
import com.gotest.app.feature.mitra.ui.exams.DraftField
import com.gotest.app.feature.mitra.ui.exams.PromptSection
import com.gotest.app.feature.mitra.ui.exams.QuestionForm
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.exams.under
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalPageState

/**
 * Tulis Soal of a keluarga (T-071 D4): the question and its answers first; Pembahasan, Bacaan pendukung, Pelajaran dan
 * topik, and Bentuk soal closed under them.
 */
@Composable
internal fun FamilyQuestionFields(
    page: BankEditorPage,
    form: QuestionForm,
    view: BankQuestionView,
    actions: BankQuestionActions,
) {
    val errors = form.errors
    PromptSection(form)
    AnswerSections(form)
    FoldCard(
        title = stringResource(R.string.bank_explanation_title),
        summary =
            plainText(form.draft.explanation.html).ifEmpty { stringResource(R.string.family_write_explanation_none) },
        hasError = errors.under("explanation").isNotEmpty(),
    ) {
        DraftField(form, "explanation", stringResource(R.string.editor_explanation_placeholder))
    }
    val passage = view.extras.passage
    FoldCard(
        title = stringResource(R.string.family_passage),
        summary = passage?.let { familyPassageName(it) } ?: stringResource(R.string.family_passage_none),
        hasError = "stimulusId" in errors,
    ) {
        PassageFields(passage, errors["stimulusId"], actions)
    }
    val topics = view.maker.with(page.topics)
    FoldCard(
        title = stringResource(R.string.family_write_topic),
        summary =
            topics.firstOrNull { it.id == view.extras.topicId }?.label ?: stringResource(R.string.bank_no_topic),
        hasError = "partnerTopicId" in errors,
    ) {
        TopicFieldRow(
            topics = topics,
            value = view.extras.topicId,
            onOpen = { actions.onDialog(BankQuestionDialog.Topic) },
            error = errors["partnerTopicId"],
        )
    }
    FoldCard(title = stringResource(R.string.ai_type), summary = questionTypeLabel(form.draft.type)) {
        QuestionTypeChoice(form, view.isNew)
    }
}

/** The text several questions are read with: what it is for, its name, then pick, change, or take away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.PassageFields(
    passage: PassageChoice?,
    error: String?,
    actions: BankQuestionActions,
) {
    Body(passage?.let { familyPassageName(it) } ?: stringResource(R.string.family_passage_hint))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        GotestButton(
            text =
                stringResource(
                    if (passage == null) R.string.family_passage_pick else R.string.family_passage_change,
                ),
            onClick = actions.onPickPassage,
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
        if (passage != null) {
            GotestButton(
                text = stringResource(R.string.bank_passage_release),
                onClick = { actions.onExtras { it.copy(passage = null) } },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
    }
    error?.let { FieldError(it) }
}

/** A passage's name as a parent reads it: "Gotest · Bacaan Tata Surya", or "Bacaan bergambar" without words. */
@Composable
internal fun familyPassageName(passage: PassageChoice): String {
    val name = passage.name ?: stringResource(R.string.family_passage_picture)
    return if (passage.gotest) stringResource(R.string.bank_passage_gotest, name) else name
}

/**
 * The bar under Tulis Soal of a keluarga: "Selesai, tinjau (3 soal)" with "Soal berikutnya", or Simpan for a question
 * that is changed or that goes to the draft being put together (`paket`). The first error shows above them.
 */
@Composable
internal fun FamilyQuestionBar(
    page: BankEditorPage,
    state: PortalPageState<BankEditorPage, BankQuestionDialog>,
    view: BankQuestionView,
    actions: BankQuestionActions,
    modifier: Modifier = Modifier,
) {
    val draft = view.editor.draft ?: return
    val ready = !state.busy && view.editor.uploading == null
    val reviews = view.isNew && page.returnTo == null
    val count = view.written + if (draft.blank) 0 else 1
    val done =
        when {
            state.busy -> stringResource(R.string.editor_saving)
            reviews && count > 0 -> stringResource(R.string.family_write_done, count)
            reviews -> stringResource(R.string.family_write_done_none)
            else -> stringResource(R.string.people_save)
        }
    FamilyBottomBar(
        primary =
            FamilyAction(
                text = done,
                onClick = { actions.onSubmit(if (reviews) AfterSave.Review else AfterSave.Close) },
                enabled = ready && (!reviews || count > 0),
            ),
        modifier = modifier,
        summary = state.errors.values.firstOrNull(),
        secondary =
            FamilyAction(
                text = stringResource(R.string.family_write_next),
                onClick = { actions.onSubmit(AfterSave.Again) },
                enabled = ready && !draft.blank,
                leadingIcon = GotestIcons.Linear.Add,
            ).takeIf { view.isNew },
    )
}
