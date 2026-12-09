package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.domain.field
import com.gotest.app.feature.mitra.domain.withField
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanRadioRow
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.ExamItemType

/** Where an editor leads: back, done (with a sentence for the page behind), and the web editor. */
data class PaperEditorNavigation(
    val onBack: () -> Unit,
    val onDone: (notice: String?) -> Unit,
    val onOpenWeb: (path: String) -> Unit,
)

/** Everything the question form does. */
data class QuestionEditorActions(
    val frame: PortalFrameActions,
    val onChange: (QuestionDraft) -> Unit = {},
    val onPick: (ImageTarget) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onOpenWeb: () -> Unit = {},
)

/** The question as typed with what the form needs to change it, passed to each part of the form. */
@Immutable
data class QuestionForm(
    val draft: QuestionDraft,
    val errors: Map<String, String>,
    val uploading: ImageTarget?,
    val words: PortalWords,
    val onChange: (QuestionDraft) -> Unit,
    val onPick: (ImageTarget) -> Unit,
)

@Composable
fun QuestionEditorRoute(
    navigation: PaperEditorNavigation,
    modifier: Modifier = Modifier,
    viewModel: QuestionEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(
        viewModel.effects,
        snackbar,
        onClose = { navigation.onDone(null) },
        onOpenWeb = navigation.onOpenWeb,
    )
    ImageErrorEffect(editor.imageError, snackbar, viewModel::clearImageError)
    val pick = rememberImagePicker { target, uri -> viewModel.upload(uri, target) }
    QuestionEditorScreen(
        state = state,
        editor = editor,
        words = portalWords(viewModel.family),
        isNew = viewModel.isNew,
        actions =
            QuestionEditorActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onChange = viewModel::edit,
                onPick = pick,
                onSubmit = viewModel::submit,
                onOpenWeb = viewModel::openWeb,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Tambah Soal or Ubah Soal (web ExamQuestionForm): type, passage, the question, its answers and key, points, and a
 * quiz's pembahasan. A question with a formula or other formatting is only opened on gotest.id.
 */
@Composable
fun QuestionEditorScreen(
    state: PortalPageState<PaperSource, EditorConfirm>,
    editor: EditorState<QuestionDraft>,
    words: PortalWords,
    isNew: Boolean,
    actions: QuestionEditorActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(if (isNew) R.string.editor_add_question else R.string.editor_edit_question),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = state.page?.title,
    ) { source ->
        val draft = editor.draft
        EditorNotice(editor, actions.onOpenWeb)
        if (draft != null) {
            val form = QuestionForm(draft, state.errors, editor.uploading, words, actions.onChange, actions.onPick)
            TypeSection(form, source, isNew)
            PromptSection(form)
            AnswerSections(form)
            ScoringSection(form)
            if (draft.quiz) {
                EditorSection(
                    title = stringResource(R.string.editor_explanation),
                    hint = stringResource(R.string.editor_explanation_hint),
                ) {
                    DraftField(form, "explanation", stringResource(R.string.editor_explanation_placeholder))
                }
            }
            EditorButtons(
                submitText = stringResource(if (isNew) R.string.editor_add_question else R.string.editor_save_question),
                state = state,
                errors = state.errors.elsewhere(FORM_FIELDS),
                uploading = editor.uploading != null,
                actions = EditorButtonActions(actions.frame.onBack, actions.onSubmit),
            )
        }
    }
}

/** One field of the question with formatting, by its key (`prompt`, `options.a`, …), with its server messages. */
@Composable
fun DraftField(
    form: QuestionForm,
    key: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val field = form.draft.field(key) ?: return
    // One editor per field: a removed row's typing never shows in the row that takes its place.
    androidx.compose.runtime.key(key) {
        RichTextField(
            field = field,
            onChange = { form.onChange(form.draft.withField(key, it)) },
            spec = RichFieldSpec(placeholder = placeholder, errors = form.errors.under(key), compact = compact),
            modifier = modifier,
            onPickImage = { at -> form.onPick(ImageTarget.Inline(key, at)) },
            uploading = (form.uploading as? ImageTarget.Inline)?.field == key,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeSection(
    form: QuestionForm,
    source: PaperSource,
    isNew: Boolean,
) {
    val draft = form.draft
    EditorSection(title = stringResource(R.string.editor_type)) {
        if (isNew) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            ) {
                QuestionDraft.TYPES.forEach { type ->
                    GotestFilterPill(
                        questionTypeLabel(type),
                        draft.type == type,
                        { form.onChange(draft.copy(type = type)) },
                    )
                }
            }
        } else {
            Text(
                text = questionTypeLabel(draft.type),
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
            )
        }
        if (source.groups.isNotEmpty()) {
            Text(
                text = stringResource(R.string.editor_group_field),
                style = MaterialTheme.typography.labelLarge,
                color = GotestTheme.colors.textPrimary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            ) {
                val none = stringResource(R.string.editor_group_none)
                GotestFilterPill(none, draft.groupId == null, { form.onChange(draft.copy(groupId = null)) })
                source.groups.forEachIndexed { index, group ->
                    val name =
                        group.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.editor_group_n, index + 1)
                    GotestFilterPill(name, draft.groupId == group.id, { form.onChange(draft.copy(groupId = group.id)) })
                }
            }
            Body(stringResource(R.string.editor_group_hint))
            form.errors.under("groupId").forEach { FieldError(it) }
        }
    }
}

/** Pertanyaan: the question's text, and the picture an older question was saved with. */
@Composable
internal fun PromptSection(form: QuestionForm) {
    val draft = form.draft
    EditorSection(
        title = stringResource(R.string.editor_prompt),
        hint = stringResource(R.string.editor_prompt_hint) + " " + stringResource(R.string.editor_formula_hint),
    ) {
        DraftField(form, "prompt", stringResource(R.string.editor_prompt_placeholder))
        // K-6: a picture of the question goes in its text; this one stays for a question saved with one.
        if (draft.mediaPath != null) {
            EditorImageField(
                image =
                    ImageSlot(
                        draft.mediaPath,
                        draft.mediaUrl,
                        stringResource(R.string.editor_prompt_picture),
                        form.uploading == ImageTarget.Question,
                    ),
                actions =
                    ImageSlotActions(
                        onPick = { form.onPick(ImageTarget.Question) },
                        onRemove = { form.onChange(draft.copy(mediaPath = null, mediaUrl = null)) },
                    ),
            )
        }
        form.errors.under("mediaPath").forEach { FieldError(it) }
    }
}

/** Penilaian: the points, and Cara menilai for the three types that may count per part. */
@Composable
internal fun ScoringSection(form: QuestionForm) {
    val draft = form.draft
    EditorSection(title = stringResource(R.string.editor_scoring)) {
        GotestTextField(
            value = draft.points,
            onValueChange = { typed ->
                form.onChange(draft.copy(points = typed.filter { it.isDigit() || it in ",." }))
            },
            label = stringResource(R.string.editor_points),
            placeholder = "1",
            supportingText = form.errors.under("points").firstOrNull() ?: stringResource(R.string.editor_points_hint),
            isError = form.errors.under("points").isNotEmpty(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        if (draft.partialType) {
            Text(
                text = stringResource(R.string.editor_scoring_mode),
                style = MaterialTheme.typography.labelLarge,
                color = GotestTheme.colors.textPrimary,
            )
            PlanRadioRow(stringResource(R.string.editor_scoring_all), draft.scoringMode == QuestionDraft.SCORING_ALL, {
                form.onChange(draft.copy(scoringMode = QuestionDraft.SCORING_ALL))
            })
            Body(stringResource(R.string.editor_scoring_all_hint))
            PlanRadioRow(
                stringResource(R.string.editor_scoring_partial),
                draft.scoringMode == QuestionDraft.SCORING_PARTIAL,
                { form.onChange(draft.copy(scoringMode = QuestionDraft.SCORING_PARTIAL)) },
            )
            Body(stringResource(partialHint(draft.type)))
            form.errors.under("scoringMode").forEach { FieldError(it) }
        }
    }
}

private fun partialHint(type: String): Int =
    when (type) {
        ExamItemType.MULTIPLE -> R.string.editor_scoring_partial_multiple
        ExamItemType.TRUE_FALSE -> R.string.editor_scoring_partial_tf
        else -> R.string.editor_scoring_partial_matching
    }

/** The fields the form shows its messages under; any other message shows above the buttons (web `elsewhere`). */
private val FORM_FIELDS =
    listOf("prompt", "mediaPath", "content", "answerKey", "points", "scoringMode", "groupId", "explanation")
