package com.gotest.app.feature.mitra.ui.bank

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
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BankEditorPage
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.keyText
import com.gotest.app.feature.mitra.ui.exams.ExamQuestionBody
import com.gotest.app.feature.mitra.ui.exams.QuestionShown
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.ruang.ui.work.ExamImage

/**
 * A question read only (web Mitra/Bank/Edit `!editable`): why, with Buat Salinan and Perbaiki Kunci; then its type,
 * topic, passage, the question, its key, and its pembahasan.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BankQuestionRead(
    page: BankEditorPage,
    view: BankQuestionView,
    actions: BankQuestionActions,
) {
    val question = page.question ?: return
    val meta = page.meta
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        if (!page.readOnly && meta != null) {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
                Body(
                    if (meta.frozen) {
                        stringResource(R.string.bank_frozen, view.words.student)
                    } else {
                        stringResource(
                            R.string.bank_others,
                            meta.creatorName ?: stringResource(R.string.bank_other_teacher),
                        )
                    },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                    GotestButton(
                        text = stringResource(R.string.content_copy),
                        onClick = actions.onCopy,
                        variant = GotestButtonVariant.Plain,
                        size = GotestButtonSize.Small,
                    )
                    if (meta.canFixKey) {
                        GotestButton(
                            text = stringResource(R.string.bank_fix_key),
                            onClick = { actions.onFix(true) },
                            variant = GotestButtonVariant.Plain,
                            size = GotestButtonSize.Small,
                        )
                    }
                }
            }
        }
        val topic =
            view.maker
                .with(page.topics)
                .firstOrNull { it.id == meta?.topicId }
                ?.label
                ?: stringResource(R.string.bank_no_topic)
        val passage = meta?.passage
        val line =
            listOf(questionTypeLabel(question.type), topic) +
                listOfNotNull(passage?.let { passageLine(it, view.words.family) })
        Body(line.joinToString(" · "))
        if (passage != null) {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
                RichText(content = passage.passage, isHtml = true, style = MaterialTheme.typography.bodyMedium)
                passage.mediaUrl?.let {
                    ExamImage(
                        url = it,
                        description = stringResource(R.string.editor_passage_picture),
                    )
                }
            }
        }
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
            ExamQuestionBody(QuestionShown(1, question.type, question.prompt, question.mediaUrl, question.content))
        }
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
            Heading(stringResource(R.string.bank_key))
            Body(keyText(question.type, question.content, question.answerKey).ifEmpty { "-" })
        }
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
            Heading(stringResource(R.string.bank_explanation_title))
            val explanation = question.explanation
            if (explanation.isNullOrBlank()) {
                Body(stringResource(R.string.bank_explanation_none))
            } else {
                RichText(content = explanation, isHtml = true, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** "Naratif: Teks 1", or "Bacaan: Teks 1" in a keluarga. */
@Composable
private fun passageLine(
    passage: PassageChoice,
    family: Boolean,
): String =
    if (family) {
        stringResource(R.string.family_passage_line, familyPassageName(passage))
    } else {
        stringResource(R.string.bank_passage_line, passageName(passage))
    }

@Composable
private fun Heading(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
}

/** Buang perubahan, Arsipkan, Hapus, Simpan kunci baru, and the topic sheet of the editor. */
@Composable
internal fun BankQuestionDialogs(
    state: PortalPageState<BankEditorPage, BankQuestionDialog>,
    view: BankQuestionView,
    actions: BankQuestionActions,
) {
    val page = state.page ?: return
    val close = { actions.onDialog(null) }
    when (state.dialog) {
        BankQuestionDialog.Discard -> {
            PortalConfirm(
                title = stringResource(R.string.bank_discard_title),
                message = stringResource(R.string.bank_discard_text),
                confirmText = stringResource(R.string.bank_discard),
                onConfirm = actions.onConfirm,
                onDismiss = close,
                danger = true,
            )
        }

        BankQuestionDialog.Archive -> {
            PortalConfirm(
                title = stringResource(R.string.bank_archive_title),
                message = stringResource(R.string.bank_archive_text),
                confirmText = stringResource(R.string.bank_archive),
                onConfirm = actions.onConfirm,
                onDismiss = close,
                danger = true,
            )
        }

        BankQuestionDialog.Delete -> {
            PortalConfirm(
                title = stringResource(R.string.bank_delete_title),
                message = stringResource(R.string.bank_delete_text),
                confirmText = stringResource(R.string.editor_delete),
                onConfirm = actions.onConfirm,
                onDismiss = close,
                danger = true,
            )
        }

        BankQuestionDialog.SaveKey -> {
            PortalConfirm(
                title = stringResource(R.string.bank_key_confirm_title),
                message = stringResource(R.string.bank_key_confirm_text, view.words.student),
                confirmText = stringResource(R.string.editor_key_save),
                onConfirm = actions.onConfirm,
                onDismiss = close,
            )
        }

        BankQuestionDialog.Topic -> {
            TopicPickerSheet(
                topics = view.maker.with(page.topics),
                selected = view.extras.topicId,
                maker = view.maker,
                actions =
                    TopicPickerActions(
                        onPick = { id -> actions.onExtras { it.copy(topicId = id) } },
                        onCreate = actions.onCreateTopic,
                        onDismiss = close,
                    ),
            )
        }

        null -> {
            Unit
        }
    }
}
